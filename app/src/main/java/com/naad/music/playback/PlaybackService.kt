package com.naad.music.playback

import android.content.Intent
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.naad.music.NaadApplication
import com.naad.music.data.QueueSnapshot
import com.naad.music.data.QueueStateStore
import com.naad.music.data.jiosaavn.ID_PREFIX
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Owns the ExoPlayer and the MediaSession. The UI only talks to it through a MediaController
 * (see [PlayerConnection]); the notification, lock screen and Bluetooth buttons share this engine.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private fun container() = (application as NaadApplication).container

    override fun onCreate() {
        super.onCreate()
        val container = (application as NaadApplication).container
        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(this)
                    .setDataSourceFactory(container.dataSourceFactory)
                    // Retries transient errors indefinitely, but not a CDN that refuses the stream.
                    .setLoadErrorHandlingPolicy(StreamLoadErrorPolicy(container.uriResolver)),
            )
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        player.addListener(SkipOnError(player, ::publishError))
        player.addListener(QueueSaver(player, container.queueState))
        player.addListener(PlayHistory(player) { track -> serviceScope.launch { container.library.recordPlayed(track) } })
        val radio = AutoplayRadio(player, serviceScope, container.jioSaavn, enabled = { container.settings.autoplay.value })
        player.addListener(radio)
        // Turning the switch on near the end of the queue adds songs at once, not only at the next song change.
        serviceScope.launch { container.settings.autoplay.collect { if (it) radio.refillIfNeeded(switchedOn = true) } }
        restoreQueue(player, container.queueState)
        session = MediaSession.Builder(this, player)
            .setCallback(SessionCallback(packageName, onRadioFeedback = radio::feedback))
            .build()
    }

    /**
     * After the process was killed the player starts empty. Put the queue it had back, paused on the song and
     * position it stopped at, and prepare it without playing (Media3's way to resume), so the song's length is known.
     * Preparing fetches the stream address and a little buffer; nothing plays until Play is pressed.
     */
    private fun restoreQueue(player: ExoPlayer, store: QueueStateStore) {
        serviceScope.launch {
            val saved = store.load().forResume() ?: return@launch
            // A controller may have queued something while the file was being read: that wins.
            if (player.mediaItemCount > 0) return@launch
            val items = saved.tracks.mapIndexed { i, track -> QueueBuilder.mediaItem(track, autoplay = i in saved.autoplay) }
            player.setMediaItems(items, saved.index, saved.positionMs)
            player.playWhenReady = false
            player.prepare()
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    /** Swiping the app away stops the service unless something is actually playing. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        session?.run {
            // The last position, in case the last event that saved it was a while ago. Not when the queue is empty:
            // an emptied queue was already saved by its own change, and an empty player here may just not have
            // been restored yet, which must not wipe what is on disk.
            if (player.mediaItemCount > 0) container().queueState.save(queueSnapshot(player))
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    /**
     * A song that can't be played (no stream, rejected by the CDN, undecodable) moves on to the next
     * one instead of leaving the player stuck. Done here, not in the UI, so it also works with the
     * screen off. On the last song the player just stays in its error state (autoplay may then add songs
     * and carry on). Either way the UI is told through [onError] so it can show a message.
     *
     * - Only while the user is listening: a paused player (the queue restored at launch) stays on its song,
     *   which is tried again when Play is pressed, instead of silently moving to another one.
     * - At most one lap: with repeat-all on, a queue where nothing plays would otherwise loop forever.
     */
    private class SkipOnError(
        private val player: ExoPlayer,
        private val onError: (String) -> Unit,
    ) : Player.Listener {
        private val streak = ErrorStreak()

        override fun onPlayerError(error: PlaybackException) {
            val title = player.currentMediaItem?.mediaMetadata?.title?.toString()
            val hasNext = player.playWhenReady && player.hasNextMediaItem() && streak.failed(player.mediaItemCount)
            if (hasNext) {
                player.seekToNextMediaItem()
                player.prepare()
            }
            onError(PlaybackErrors.message(title, hasNext))
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) streak.reset()
        }
    }

    /**
     * Writes the queue and the position down when they change, so a restart can pick up where it left off. It
     * saves on edits to the queue, song changes, pauses, seeks and the end of the queue; a song that is
     * playing is not saved every second, so a kill mid-song resumes from the last of those events.
     */
    private class QueueSaver(private val player: ExoPlayer, private val store: QueueStateStore) : Player.Listener {
        override fun onTimelineChanged(timeline: Timeline, reason: Int) = save()
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = save()
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying) save()
        }
        override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) = save()
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) save()
        }

        private fun save() = store.save(queueSnapshot(player))
    }

    /**
     * Adds a song to Recently Played when it actually starts playing (not when a queue is restored paused at launch),
     * once per song change: pausing and resuming the same song doesn't count it again.
     */
    private class PlayHistory(private val player: ExoPlayer, private val record: (com.naad.music.model.Track) -> Unit) : Player.Listener {
        private var lastRecorded: String? = null

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) recordCurrent()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            // A new song (or the same one again, on repeat-one) starts a new play.
            lastRecorded = null
            if (player.isPlaying) recordCurrent()
        }

        private fun recordCurrent() {
            val item = player.currentMediaItem ?: return
            if (item.mediaId == lastRecorded) return
            lastRecorded = item.mediaId
            record(QueueBuilder.track(item))
        }
    }

    private var errorSeq = 0

    private fun publishError(message: String) {
        session?.setSessionExtras(
            Bundle().apply {
                putString(PlaybackErrors.EXTRA_MESSAGE, message)
                putInt(PlaybackErrors.EXTRA_SEQ, ++errorSeq)
            },
        )
    }

    /**
     * Connections keep Media3's default (since 1.11: full access for this app and trusted system controllers, read-only
     * for other apps); this app's own controller also gets [RadioFeedback.COMMAND].
     */
    private class SessionCallback(
        private val appPackage: String,
        private val onRadioFeedback: (trackId: String, like: Boolean) -> Unit,
    ) : MediaSession.Callback {
        override fun onConnectAsync(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.ConnectionResult> {
            val default = super.onConnectAsync(session, controller)
            if (controller.packageName != appPackage) return default
            return Futures.transform(default, { result ->
                if (!result.isAccepted) return@transform result
                MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
                    .setAvailableSessionCommands(result.availableSessionCommands.buildUpon().add(RadioFeedback.COMMAND).build())
                    .setAvailablePlayerCommands(result.availablePlayerCommands)
                    .build()
            }, MoreExecutors.directExecutor())
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            if (customCommand.customAction != RadioFeedback.ACTION) return super.onCustomCommand(session, controller, customCommand, args)
            val trackId = args.getString(RadioFeedback.EXTRA_TRACK_ID)
                ?: return Futures.immediateFuture(SessionResult(SessionError.ERROR_BAD_VALUE))
            onRadioFeedback(trackId, args.getBoolean(RadioFeedback.EXTRA_LIKE))
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }

        /**
         * Controllers send items without a URI; the media id *is* the `saavn:` URI. Anything else is dropped, so a
         * controller can't make the player fetch an arbitrary URL (or have it saved into the restored queue).
         */
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
        ): ListenableFuture<List<MediaItem>> = Futures.immediateFuture(
            mediaItems.filter { isPlayableMediaId(it.mediaId) }.map { item ->
                item.buildUpon().setUri(item.mediaId).setMimeType(MimeTypes.AUDIO_MP4).build()
            },
        )
    }
}

/** True for the media ids the player can stream: `saavn:` followed by a non-blank track id. */
internal fun isPlayableMediaId(mediaId: String): Boolean =
    mediaId.startsWith(ID_PREFIX) && mediaId.removePrefix(ID_PREFIX).isNotBlank()

/** The player's queue and position as they are now. Once the queue has ended the position is the song's start. */
internal fun queueSnapshot(player: Player): QueueSnapshot {
    val items = List(player.mediaItemCount) { player.getMediaItemAt(it) }
    val ended = player.playbackState == Player.STATE_ENDED
    return QueueSnapshot(
        tracks = items.map(QueueBuilder::track),
        index = player.currentMediaItemIndex,
        positionMs = if (ended) 0L else player.currentPosition,
        autoplay = items.indices.filterTo(HashSet()) { QueueBuilder.isAutoplay(items[it]) },
    )
}

/** Songs that failed in a row. Skipping on stops once every song of the queue has failed once. */
internal class ErrorStreak {
    private var count = 0

    /** Counts a failure; true if skipping to the next song should still be tried. */
    fun failed(queueSize: Int): Boolean = ++count < queueSize.coerceAtLeast(1)

    fun reset() {
        count = 0
    }
}
