package com.sahaj.naad.playback

import android.content.Intent
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.sahaj.naad.NaadApplication

/**
 * Owns the ExoPlayer and the MediaSession. The UI only talks to it through a MediaController
 * (see [PlayerConnection]); the notification, lock screen and Bluetooth buttons share this engine.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val container = (application as NaadApplication).container
        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(this)
                    .setDataSourceFactory(container.dataSourceFactory)
                    // Keep retrying transient load errors (backoff capped at 5 s) so a dropped
                    // connection shows as buffering and resumes by itself; the default policy gives
                    // up after a few tries and leaves the player in an error state.
                    .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(Int.MAX_VALUE)),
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
        session = MediaSession.Builder(this, player).setCallback(SessionCallback()).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    /** Swiping the app away stops the service unless something is actually playing. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        session?.run {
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

    private var errorSeq = 0

    private fun publishError(message: String) {
        session?.setSessionExtras(
            Bundle().apply {
                putString(PlaybackErrors.EXTRA_MESSAGE, message)
                putInt(PlaybackErrors.EXTRA_SEQ, ++errorSeq)
            },
        )
    }

    private class SessionCallback : MediaSession.Callback {
        /** Controllers send items without a URI; the media id *is* the `saavn:` URI. */
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
        ): ListenableFuture<List<MediaItem>> = Futures.immediateFuture(
            mediaItems.map { item ->
                item.buildUpon().setUri(item.mediaId).setMimeType(MimeTypes.AUDIO_MP4).build()
            },
        )
    }
}
