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
        player.addListener(AutoplayRadio(player, serviceScope, container.jioSaavn))
        restoreQueue(player, container.queueState)
        session = MediaSession.Builder(this, player).setCallback(SessionCallback()).build()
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
            player.setMediaItems(saved.tracks.map(QueueBuilder::mediaItem), saved.index, saved.positionMs)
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
     * screen off. On the last song the player just stays in its error state. Either way the UI is told
     * through [onError] so it can show a message.
     */
    private class SkipOnError(
        private val player: ExoPlayer,
        private val onError: (String) -> Unit,
    ) : Player.Listener {
        override fun onPlayerError(error: PlaybackException) {
            val title = player.currentMediaItem?.mediaMetadata?.title?.toString()
            val hasNext = player.hasNextMediaItem()
            if (hasNext) {
                player.seekToNextMediaItem()
                player.prepare()
            }
            onError(PlaybackErrors.message(title, hasNext))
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
     * Connections use Media3's default `onConnect` (since 1.11: full access for this app and trusted system
     * controllers, read-only for other apps), so only [onAddMediaItems] is customised.
     */
    private class SessionCallback : MediaSession.Callback {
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
    val tracks = List(player.mediaItemCount) { QueueBuilder.track(player.getMediaItemAt(it)) }
    val ended = player.playbackState == Player.STATE_ENDED
    return QueueSnapshot(tracks, player.currentMediaItemIndex, if (ended) 0L else player.currentPosition)
}
