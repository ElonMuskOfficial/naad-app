package com.naad.music.playback

import android.os.Bundle
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import com.naad.music.model.ArtistRef
import com.naad.music.model.Track
import com.naad.music.model.MAX_ARTWORK_PX
import com.naad.music.model.sized
import java.util.UUID

/**
 * Turns tracks into Media3 [MediaItem]s and back. The `mediaId` is the track id (`saavn:<id>`); the
 * same string is the item's URI, which [SaavnUriResolver] resolves at play time.
 *
 * A controller's `MediaItem.localConfiguration` (the URI) is dropped when it crosses to the session,
 * so the session re-adds it from the media id (see `PlaybackService`).
 */
object QueueBuilder {
    private const val EXTRA_ALBUM_ID = "albumId"
    private const val EXTRA_ARTIST_IDS = "artistIds"
    private const val EXTRA_ARTIST_NAMES = "artistNames"
    private const val EXTRA_AUTOPLAY = "autoplay"
    private const val EXTRA_EXPLICIT = "explicit"
    private const val EXTRA_PLAY_COUNT = "playCount"
    private const val EXTRA_LABEL = "label"
    private const val EXTRA_RELEASE_DATE = "releaseDate"
    private const val EXTRA_COMPOSER = "composer"
    private const val EXTRA_HAS_LYRICS = "hasLyrics"
    private const val EXTRA_STATION = "stationId"
    private const val EXTRA_KEY = "queueKey"

    /**
     * [autoplay] marks a song the radio added after the user's own queue (see `AutoplayRadio`). [stationId] is the
     * JioSaavn station that picked it, so a like or a removal is reported to that station and not to a later one.
     */
    fun mediaItem(track: Track, autoplay: Boolean = false, stationId: String? = null): MediaItem = MediaItem.Builder()
        .setMediaId(track.id)
        .setUri(track.id)
        .setMimeType(MimeTypes.AUDIO_MP4)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.artists)
                .setAlbumTitle(track.album)
                .setArtworkUri(track.imageUrl?.sized(MAX_ARTWORK_PX)?.toUri())
                .setDurationMs(track.durationSec.takeIf { it > 0 }?.let { it * 1000L })
                .setExtras(
                    Bundle().apply {
                        putString(EXTRA_KEY, UUID.randomUUID().toString())
                        putString(EXTRA_ALBUM_ID, track.albumId)
                        // Two parallel arrays: a Bundle carries these across to the controller without a custom type.
                        putStringArray(EXTRA_ARTIST_IDS, track.artistRefs.map { it.id }.toTypedArray())
                        putStringArray(EXTRA_ARTIST_NAMES, track.artistRefs.map { it.name }.toTypedArray())
                        if (autoplay) putBoolean(EXTRA_AUTOPLAY, true)
                        stationId?.let { putString(EXTRA_STATION, it) }
                        putBoolean(EXTRA_EXPLICIT, track.explicit)
                        track.playCount?.let { putLong(EXTRA_PLAY_COUNT, it) }
                        putString(EXTRA_LABEL, track.label)
                        putString(EXTRA_RELEASE_DATE, track.releaseDate)
                        putString(EXTRA_COMPOSER, track.composer)
                        track.hasLyrics?.let { putBoolean(EXTRA_HAS_LYRICS, it) }
                    },
                )
                .setIsPlayable(true)
                .setIsBrowsable(false)
                .build(),
        )
        .build()

    fun build(tracks: List<Track>): List<MediaItem> = tracks.map { mediaItem(it) }

    /** True for a song the radio added. The saved queue keeps which songs these were (`QueueSnapshot.autoplay`). */
    fun isAutoplay(item: MediaItem): Boolean = item.mediaMetadata.extras?.getBoolean(EXTRA_AUTOPLAY) == true

    /** This queue entry's own key: two copies of a song are two entries, each with its own row in the queue. */
    fun key(item: MediaItem): String = item.mediaMetadata.extras?.getString(EXTRA_KEY) ?: item.mediaId

    /** The station that added this song, if a station did (see [mediaItem]). */
    fun stationId(item: MediaItem): String? = item.mediaMetadata.extras?.getString(EXTRA_STATION)

    /**
     * The track behind a queue item, for the player's like button. The artwork URL is the 500px one;
     * rows resize it with `sized`, so it works anywhere a list URL does.
     */
    fun track(item: MediaItem): Track {
        val metadata = item.mediaMetadata
        return Track(
            id = item.mediaId,
            title = metadata.title?.toString().orEmpty(),
            artists = metadata.artist?.toString().orEmpty(),
            album = metadata.albumTitle?.toString(),
            albumId = metadata.extras?.getString(EXTRA_ALBUM_ID),
            durationSec = ((metadata.durationMs ?: 0L) / 1000).toInt(),
            imageUrl = metadata.artworkUri?.toString(),
            artistRefs = artistRefs(metadata.extras),
            explicit = metadata.extras?.getBoolean(EXTRA_EXPLICIT) == true,
            playCount = metadata.extras?.takeIf { it.containsKey(EXTRA_PLAY_COUNT) }?.getLong(EXTRA_PLAY_COUNT),
            label = metadata.extras?.getString(EXTRA_LABEL),
            releaseDate = metadata.extras?.getString(EXTRA_RELEASE_DATE),
            composer = metadata.extras?.getString(EXTRA_COMPOSER),
            hasLyrics = metadata.extras?.takeIf { it.containsKey(EXTRA_HAS_LYRICS) }?.getBoolean(EXTRA_HAS_LYRICS),
        )
    }

    private fun artistRefs(extras: Bundle?): List<ArtistRef> {
        val ids = extras?.getStringArray(EXTRA_ARTIST_IDS) ?: return emptyList()
        val names = extras.getStringArray(EXTRA_ARTIST_NAMES) ?: return emptyList()
        return ids.zip(names) { id, name -> ArtistRef(id, name) }
    }
}
