package com.naad.music.playback

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.Util
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.naad.music.model.Track
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.CancellationException
import java.util.concurrent.ExecutionException

/** What the mini player and the full player need to draw. */
data class PlayerState(
    /** The track in the player, or null when nothing is loaded. */
    val track: Track? = null,
    /** True while playing or about to play (buffering with play requested). */
    val isPlaying: Boolean = false,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val shuffle: Boolean = false,
    /** One of [Player.REPEAT_MODE_OFF], [Player.REPEAT_MODE_ALL], [Player.REPEAT_MODE_ONE]. */
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    /** The whole queue in list order (with shuffle on, playback order differs). */
    val queue: List<QueueItem> = emptyList(),
    /** Index of the current song in [queue], or -1. */
    val currentIndex: Int = -1,
    /** [queue] indices still to play after the current song, in the order they will play (Media3's play order). */
    val upcoming: List<Int> = emptyList(),
    /**
     * Where the music comes from, for Now Playing's "Playing from": the row, album, playlist or station it was
     * started from, or "Autoplay" once the radio plays on after the user's own songs. Null when unknown (a queue
     * restored after a restart).
     */
    val source: String? = null,
) {
    val mediaId: String? get() = track?.id
}

/**
 * The UI's only way to the player: a [MediaController] bound to [PlaybackService].
 * Call [connect] when an activity starts and [disconnect] when it stops; playback itself lives in
 * the service and carries on in between. [skipExplicit] is the "Explicit content" setting: while it is on, explicit
 * songs are left out of what gets queued (see `ExplicitFilter`).
 */
class PlayerConnection(context: Context, private val skipExplicit: () -> Boolean = { false }) {
    private val appContext = context.applicationContext
    private val mainExecutor = ContextCompat.getMainExecutor(appContext)

    private var future: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    private val _player = MutableStateFlow<Player?>(null)

    /** The connected controller as a [Player], for Media3's Compose UI; null until the service has connected. */
    val player: StateFlow<Player?> = _player.asStateFlow()

    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)

    /**
     * One-line messages for a snackbar: playback errors (the service skips ahead on its own) and
     * confirmations like "Added to queue".
     */
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _sleepTimer = MutableStateFlow<SleepTimerState?>(null)

    /** The sleep timer running in the service, or null when it is off (or not connected). */
    val sleepTimer: StateFlow<SleepTimerState?> = _sleepTimer.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) =
            publish(player, rebuildQueue = events.contains(Player.EVENT_TIMELINE_CHANGED))
    }

    /** Rebuilt only when the timeline changes, not on every play/pause or position event. */
    private var cachedQueue: List<QueueItem> = emptyList()


    /** The newest playback-error sequence number already handled (or already present when we connected). */
    private var lastErrorSeq = 0

    private val controllerListener = object : MediaController.Listener {
        override fun onExtrasChanged(controller: MediaController, extras: Bundle) = handleExtras(extras)
    }

    private fun handleExtras(extras: Bundle) {
        _sleepTimer.value = SleepTimerCommand.read(extras)
        val seq = extras.getInt(PlaybackErrors.EXTRA_SEQ, 0)
        if (seq <= lastErrorSeq) return
        lastErrorSeq = seq
        extras.getString(PlaybackErrors.EXTRA_MESSAGE)?.let(_messages::tryEmit)
    }

    fun connect() {
        if (future != null) return
        val token = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        val pending = MediaController.Builder(appContext, token).setListener(controllerListener).buildAsync()
        future = pending
        pending.addListener({
            // disconnect() (the activity stopping, e.g. the screen going off) cancels a connection still in progress,
            // and a later connect() replaces it: either way this one is no longer wanted.
            if (future !== pending || pending.isCancelled) return@addListener
            val connected = try {
                pending.get()
            } catch (_: ExecutionException) {
                future = null // service refused or failed; the next connect() tries again
                return@addListener
            } catch (_: CancellationException) {
                return@addListener
            }
            controller = connected
            _player.value = connected
            // Whatever error is already in the extras happened before we connected: don't replay it.
            lastErrorSeq = connected.sessionExtras.getInt(PlaybackErrors.EXTRA_SEQ, 0)
            _sleepTimer.value = SleepTimerCommand.read(connected.sessionExtras)
            connected.addListener(listener)
            publish(connected, rebuildQueue = true)
        }, mainExecutor)
    }

    fun disconnect() {
        controller?.removeListener(listener)
        future?.let { MediaController.releaseFuture(it) }
        controller = null
        _player.value = null
        _sleepTimer.value = null
        future = null
        cachedQueue = emptyList()
    }

    /**
     * Plays [tracks] starting at [startIndex]; the queue is just that list (album, playlist, results). [shuffle] is what
     * the Play and Shuffle buttons choose; a song tapped in a list (null) leaves Shuffle as the user set it. [source] is
     * what Now Playing shows under "Playing from" (Media3's playlist title).
     */
    fun play(tracks: List<Track>, startIndex: Int = 0, shuffle: Boolean? = null, source: String? = null) {
        if (tracks.isEmpty()) return
        // The song already playing, tapped in the list it plays from: carry on, don't start it over.
        val picked = tracks.getOrNull(startIndex)?.id
        if (shuffle == null && source != null && source == queueTitle(controller) && picked == controller?.currentMediaItem?.mediaId) {
            return withController(Util::handlePlayButtonAction)
        }
        val playable = playableList(tracks, startIndex, skipExplicit())
            ?: return explicitSkipped()
        // The song picked was skipped (the rest of the list plays on): say why.
        if (isSkipped(tracks[startIndex.coerceIn(tracks.indices)])) explicitSkipped()
        val items = QueueBuilder.build(playable.tracks)
        withController { c ->
            c.playlistMetadata = MediaMetadata.Builder().setTitle(source).build()
            if (shuffle != null) c.shuffleModeEnabled = shuffle
            c.setMediaItems(items, playable.startIndex, /* startPositionMs = */ 0L)
            c.prepare()
            c.play()
        }
    }

    /**
     * "Start radio": plays [track] on its own, and autoplay (`AutoplayRadio`, in the service) follows it with a JioSaavn
     * station made from it. Repeat and shuffle are turned off, since autoplay doesn't run with either on.
     */
    fun startRadio(track: Track) {
        if (isSkipped(track)) return explicitSkipped()
        withController { c -> startRadioWith(c, track) }
    }

    private fun startRadioWith(c: MediaController, track: Track) {
        c.playlistMetadata = MediaMetadata.Builder().setTitle("${track.title} Radio").build()
        c.repeatMode = Player.REPEAT_MODE_OFF
        c.shuffleModeEnabled = false
        c.setMediaItems(listOf(QueueBuilder.mediaItem(track)), 0, 0L)
        c.prepare()
        c.play()
        _messages.tryEmit("Radio from “${track.title}”")
    }

    /**
     * Tells the radio the user liked or removed [trackId], if autoplay added that song (other songs have no station to
     * tell). Call before removing the song, while it is still in the queue.
     */
    fun radioFeedback(trackId: String, like: Boolean) {
        if (state.value.queue.none { it.autoplay && it.track.id == trackId }) return
        val c = controller ?: return
        if (!c.isSessionCommandAvailable(RadioFeedback.COMMAND)) return
        c.sendCustomCommand(RadioFeedback.COMMAND, RadioFeedback.args(trackId, like))
    }

    /** Queues [track] right after the current song, with Shuffle on too ([QueueShuffleOrder]). */
    fun playNext(track: Track) {
        if (isSkipped(track)) return explicitSkipped()
        withController { c -> playNextWith(c, track) }
    }

    private fun playNextWith(c: MediaController, track: Track) {
        if (c.mediaItemCount == 0) return startWith(c, track)
        val index = c.currentMediaItemIndex + 1
        c.addMediaItem(index, QueueBuilder.mediaItem(track))
        playIfStopped(c, index)
        _messages.tryEmit("Playing next: “${track.title}”")
    }

    /** Queues [track] after the user's own songs, before any autoplay songs ([addToQueueIndex]). */
    fun addToQueue(track: Track) {
        if (isSkipped(track)) return explicitSkipped()
        withController { c -> addToQueueWith(c, track) }
    }

    private fun addToQueueWith(c: MediaController, track: Track) {
        if (c.mediaItemCount == 0) return startWith(c, track)
        val index = addToQueueIndex(
            autoplay = List(c.mediaItemCount) { QueueBuilder.isAutoplay(c.getMediaItemAt(it)) },
            order = playOrder(c.currentTimeline, c.shuffleModeEnabled),
            current = c.currentMediaItemIndex,
        )
        c.addMediaItem(index, QueueBuilder.mediaItem(track))
        playIfStopped(c, index)
        _messages.tryEmit("Added to queue")
    }

    private fun startWith(c: MediaController, track: Track) {
        c.setMediaItems(listOf(QueueBuilder.mediaItem(track)))
        c.prepare()
        c.play()
    }

    /**
     * A song added to a queue that had finished (or stopped on a song that couldn't play) is what the user wants to hear
     * now: play it, rather than leaving the player silent.
     */
    private fun playIfStopped(c: MediaController, index: Int) {
        val stopped = c.playbackState == Player.STATE_ENDED || (c.playbackState == Player.STATE_IDLE && c.playerError != null)
        if (!stopped) return
        c.seekToDefaultPosition(index)
        if (c.playbackState == Player.STATE_IDLE) c.prepare()
        c.play()
    }

    /**
     * Plays a radio station started from Home: its songs are marked as the station's, so autoplay keeps asking the same
     * station for more and likes and removals reach it. Repeat and shuffle are turned off, since the radio doesn't run
     * with either on.
     */
    fun playStation(stationId: String, tracks: List<Track>, title: String) {
        if (tracks.isEmpty()) return
        val playable = playableList(tracks, 0, skipExplicit()) ?: return explicitSkipped()
        val items = playable.tracks.map { QueueBuilder.mediaItem(it, autoplay = true, stationId = stationId) }
        withController { c ->
            c.playlistMetadata = MediaMetadata.Builder().setTitle(title).build()
            c.repeatMode = Player.REPEAT_MODE_OFF
            c.shuffleModeEnabled = false
            c.setMediaItems(items, 0, 0L)
            c.prepare()
            c.play()
            _messages.tryEmit("Playing “$title”")
        }
    }

    /** Sets the sleep timer in the service to [minutes] from now; 0 turns it off. */
    fun setSleepTimer(minutes: Int) = withController { c ->
        if (c.isSessionCommandAvailable(SleepTimerCommand.COMMAND)) {
            c.sendCustomCommand(SleepTimerCommand.COMMAND, SleepTimerCommand.args(minutes.coerceAtLeast(0)))
        }
    }

    private fun isSkipped(track: Track): Boolean = track.explicit && skipExplicit()

    private fun explicitSkipped() {
        _messages.tryEmit(EXPLICIT_SKIPPED_MESSAGE)
    }

    fun removeQueueItem(index: Int) = withController { c ->
        if (index in 0 until c.mediaItemCount) c.removeMediaItem(index)
    }

    /**
     * Puts [item] back at [index], which is how a removal is undone. It comes back as it was: an autoplay song stays an
     * autoplay song of the same station. With Shuffle on it plays next, as its old place may have been played already. If
     * the queue emptied in the meantime it starts again, paused.
     */
    fun insertQueueItem(index: Int, item: QueueItem) = withController { c ->
        val mediaItem = QueueBuilder.mediaItem(item.track, autoplay = item.autoplay, stationId = item.stationId)
        if (c.mediaItemCount == 0) {
            c.setMediaItems(listOf(mediaItem))
            c.prepare()
            return@withController
        }
        c.addMediaItem(if (c.shuffleModeEnabled) c.currentMediaItemIndex + 1 else index.coerceIn(0, c.mediaItemCount), mediaItem)
    }

    /**
     * Moves the queued song at [index] to play right after the current one. An Autoplay suggestion moved this way becomes
     * one of the user's own songs: they chose it. Taken out and added again, so it is next with Shuffle on too.
     */
    fun playQueueItemNext(index: Int) = withController { c ->
        if (index !in 0 until c.mediaItemCount || index == c.currentMediaItemIndex) return@withController
        val track = QueueBuilder.track(c.getMediaItemAt(index))
        c.removeMediaItem(index)
        c.addMediaItem(c.currentMediaItemIndex + 1, QueueBuilder.mediaItem(track))
    }

    /** Jumps to the song at [index] in the queue and plays it. */
    fun skipTo(index: Int) = withController { c ->
        if (index in 0 until c.mediaItemCount) {
            c.seekToDefaultPosition(index)
            c.play()
        }
    }

    /**
     * Runs [block] on the controller now, or as soon as it has connected. If an earlier connection attempt failed,
     * this tries again rather than dropping the user's action. (Actions come from the UI, so the activity is started
     * and its onStop will release this connection as usual.)
     */
    private fun withController(block: (MediaController) -> Unit) {
        controller?.let { return block(it) }
        if (future == null) connect()
        val pending = future ?: return
        pending.addListener({
            try {
                block(pending.get())
            } catch (_: ExecutionException) {
                // never connected: nothing to control
            } catch (_: CancellationException) {
                // disconnected before it connected (the activity stopped): nothing to control
            }
        }, mainExecutor)
    }

    private fun buildQueue(player: Player): List<QueueItem> {
        val items = (0 until player.mediaItemCount).map { player.getMediaItemAt(it) }
        return items.map { QueueItem(QueueBuilder.key(it), QueueBuilder.track(it), QueueBuilder.isAutoplay(it), QueueBuilder.stationId(it)) }
    }

    /** What the queue plays from ([play]'s source). */
    private fun queueTitle(player: Player?): String? = player?.playlistMetadata?.title?.toString()?.takeIf { it.isNotBlank() }

    private fun publish(player: Player, rebuildQueue: Boolean = false) {
        val item: MediaItem? = player.currentMediaItem
        val buffering = player.playWhenReady && player.playbackState == Player.STATE_BUFFERING
        if (rebuildQueue) cachedQueue = buildQueue(player)
        _state.value = PlayerState(
            track = item?.let(QueueBuilder::track),
            isPlaying = player.isPlaying || buffering,
            hasNext = player.hasNextMediaItem(),
            hasPrevious = player.hasPreviousMediaItem(),
            shuffle = player.shuffleModeEnabled,
            repeatMode = player.repeatMode,
            queue = cachedQueue,
            currentIndex = if (item == null) -1 else player.currentMediaItemIndex,
            upcoming = if (item == null) {
                emptyList()
            } else {
                upcomingIndices(playOrder(player.currentTimeline, player.shuffleModeEnabled), player.currentMediaItemIndex, player.mediaItemCount)
            },
            source = playingFrom(
                queueTitle = queueTitle(player),
                currentIsAutoplay = item != null && QueueBuilder.isAutoplay(item),
                queueHasUserSongs = cachedQueue.any { !it.autoplay },
            ),
        )
    }
}

/**
 * Now Playing's "Playing from": "Autoplay" while the radio plays on after the user's own songs; otherwise the queue's
 * title (a Home station's queue is all radio songs, and its title is the station's).
 */
internal fun playingFrom(queueTitle: String?, currentIsAutoplay: Boolean, queueHasUserSongs: Boolean): String? =
    if (currentIsAutoplay && queueHasUserSongs) "Autoplay" else queueTitle
