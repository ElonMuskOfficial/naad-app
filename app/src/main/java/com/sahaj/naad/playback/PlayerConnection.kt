package com.sahaj.naad.playback

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.sahaj.naad.model.Track
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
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
) {
    val mediaId: String? get() = track?.id
}

data class PlaybackPosition(val positionMs: Long, val durationMs: Long) {
    /** 0..1; 0 while the duration is unknown. */
    val fraction: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

/**
 * The UI's only way to the player: a [MediaController] bound to [PlaybackService].
 * Call [connect] when an activity starts and [disconnect] when it stops; playback itself lives in
 * the service and carries on in between.
 */
class PlayerConnection(context: Context) {
    private val appContext = context.applicationContext
    private val mainExecutor = ContextCompat.getMainExecutor(appContext)

    private var future: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val _errors = MutableSharedFlow<String>(extraBufferCapacity = 4)

    /** One-line messages for playback errors, for a snackbar. The service skips ahead on its own. */
    val errors: SharedFlow<String> = _errors.asSharedFlow()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = publish(player)
    }

    /** The newest playback-error sequence number already handled (or already present when we connected). */
    private var lastErrorSeq = 0

    private val controllerListener = object : MediaController.Listener {
        override fun onExtrasChanged(controller: MediaController, extras: Bundle) = handleExtras(extras)
    }

    private fun handleExtras(extras: Bundle) {
        val seq = extras.getInt(PlaybackErrors.EXTRA_SEQ, 0)
        if (seq <= lastErrorSeq) return
        lastErrorSeq = seq
        extras.getString(PlaybackErrors.EXTRA_MESSAGE)?.let(_errors::tryEmit)
    }

    fun connect() {
        if (future != null) return
        val token = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        val pending = MediaController.Builder(appContext, token).setListener(controllerListener).buildAsync()
        future = pending
        pending.addListener({
            val connected = try {
                pending.get()
            } catch (_: ExecutionException) {
                future = null // service refused or failed; the next connect() tries again
                return@addListener
            }
            controller = connected
            // Whatever error is already in the extras happened before we connected: don't replay it.
            lastErrorSeq = connected.sessionExtras.getInt(PlaybackErrors.EXTRA_SEQ, 0)
            connected.addListener(listener)
            publish(connected)
        }, mainExecutor)
    }

    fun disconnect() {
        controller?.removeListener(listener)
        future?.let { MediaController.releaseFuture(it) }
        controller = null
        future = null
    }

    /** Plays [tracks] starting at [startIndex]; the queue is just that list (album, playlist, results). */
    fun play(tracks: List<Track>, startIndex: Int = 0, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        val items = QueueBuilder.build(tracks)
        withController { c ->
            c.shuffleModeEnabled = shuffle
            c.setMediaItems(items, startIndex.coerceIn(items.indices), /* startPositionMs = */ 0L)
            c.prepare()
            c.play()
        }
    }

    fun togglePlayPause() = withController { c ->
        if (c.playWhenReady && c.playbackState != Player.STATE_ENDED) c.pause() else c.play()
    }

    fun next() = withController { it.seekToNextMediaItem() }

    /** Restarts the song if it has played a few seconds, otherwise goes back (standard player behaviour). */
    fun previous() = withController { it.seekToPrevious() }

    fun seekTo(positionMs: Long) = withController { it.seekTo(positionMs.coerceAtLeast(0L)) }

    fun toggleShuffle() = withController { it.shuffleModeEnabled = !it.shuffleModeEnabled }

    /** Off -> all -> one -> off. */
    fun cycleRepeat() = withController {
        it.repeatMode = when (it.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    /**
     * Position and duration while collected. The controller is only touched from the collector's
     * (main) thread; the full player collects this only while it is on screen.
     */
    fun positionUpdates(intervalMs: Long = 500L): Flow<PlaybackPosition> = flow {
        while (true) {
            controller?.let { emit(position(it)) }
            delay(intervalMs)
        }
    }

    /**
     * Playback progress, 0..1, read on demand (main thread). The mini player calls this once per
     * frame while playing; it's cheap because the controller extrapolates the position locally.
     */
    fun progress(): Float = controller?.let { position(it).fraction } ?: 0f

    private fun position(c: MediaController): PlaybackPosition {
        val metadataDuration = c.mediaMetadata.durationMs ?: 0L
        val duration = c.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: metadataDuration
        return PlaybackPosition(c.currentPosition.coerceAtLeast(0L), duration)
    }

    /** Runs [block] on the controller now, or as soon as it has connected. */
    private fun withController(block: (MediaController) -> Unit) {
        controller?.let { return block(it) }
        val pending = future ?: return
        pending.addListener({
            try {
                block(pending.get())
            } catch (_: ExecutionException) {
                // never connected: nothing to control
            }
        }, mainExecutor)
    }

    private fun publish(player: Player) {
        val item: MediaItem? = player.currentMediaItem
        val buffering = player.playWhenReady && player.playbackState == Player.STATE_BUFFERING
        _state.value = PlayerState(
            track = item?.let(QueueBuilder::track),
            isPlaying = player.isPlaying || buffering,
            hasNext = player.hasNextMediaItem(),
            hasPrevious = player.hasPreviousMediaItem(),
            shuffle = player.shuffleModeEnabled,
            repeatMode = player.repeatMode,
        )
    }
}
