package com.sahaj.naad.playback

import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import com.sahaj.naad.model.Track
import com.sahaj.naad.model.sized

/**
 * Turns tracks into Media3 [MediaItem]s. The `mediaId` is the track id (`saavn:<id>`); the same
 * string is the item's URI, which [SaavnUriResolver] resolves at play time.
 *
 * A controller's `MediaItem.localConfiguration` (the URI) is dropped when it crosses to the session,
 * so the session re-adds it from the media id (see `PlaybackService`).
 */
object QueueBuilder {
    fun mediaItem(track: Track): MediaItem = MediaItem.Builder()
        .setMediaId(track.id)
        .setUri(track.id)
        .setMimeType(MimeTypes.AUDIO_MP4)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.artists)
                .setAlbumTitle(track.album)
                .setArtworkUri(track.imageUrl?.sized(ARTWORK_PX)?.toUri())
                .setDurationMs(track.durationSec.takeIf { it > 0 }?.let { it * 1000L })
                .setIsPlayable(true)
                .setIsBrowsable(false)
                .build(),
        )
        .build()

    fun build(tracks: List<Track>): List<MediaItem> = tracks.map(::mediaItem)

    /** 500x500 serves the notification, lock screen and (later) the full player. */
    private const val ARTWORK_PX = 500
}
