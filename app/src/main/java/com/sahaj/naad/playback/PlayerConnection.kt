package com.sahaj.naad.playback

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.sahaj.naad.model.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ExecutionException

/** What the mini player (and later the full player) needs to draw. */
data class PlayerState(
    val mediaId: String? = null,
    val title: String? = null,
    val artist: String? = null,
    val artworkUrl: String? = null,
    /** True while playing or about to play (buffering with play requested). */
    val isPlaying: Boolean = false,
    val hasNext: Boolean = false,
)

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

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = publish(player)
    }

    fun connect() {
        if (future != null) return
        val token = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        val pending = MediaController.Builder(appContext, token).buildAsync()
        future = pending
        pending.addListener({
            val connected = try {
                pending.get()
            } catch (_: ExecutionException) {
                future = null // service refused or failed; the next connect() tries again
                return@addListener
            }
            controller = connected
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

    fun previous() = withController { it.seekToPreviousMediaItem() }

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
        val metadata = player.mediaMetadata
        val buffering = player.playWhenReady && player.playbackState == Player.STATE_BUFFERING
        _state.value = PlayerState(
            mediaId = item?.mediaId,
            title = metadata.title?.toString(),
            artist = metadata.artist?.toString(),
            artworkUrl = metadata.artworkUri?.toString(),
            isPlaying = player.isPlaying || buffering,
            hasNext = player.hasNextMediaItem(),
        )
    }
}
