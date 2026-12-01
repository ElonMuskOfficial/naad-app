package com.naad.music.playback

import androidx.media3.common.MimeTypes
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.naad.music.model.ArtistRef
import com.naad.music.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** Instrumented because MediaItem/Uri need the real Android framework (no Robolectric in this project). */
@RunWith(AndroidJUnit4::class)
class QueueBuilderTest {
    private fun track(id: String, image: String? = "https://c.saavncdn.com/871/x-150x150.webp", duration: Int = 268) =
        Track(
            id = id,
            title = "Title $id",
            artists = "A, B",
            album = "Album",
            albumId = "saavn:1",
            durationSec = duration,
            imageUrl = image,
        )

    @Test
    fun mediaItemCarriesIdUriAndMetadata() {
        val item = QueueBuilder.mediaItem(track("saavn:abc"))

        assertEquals("saavn:abc", item.mediaId)
        assertEquals("saavn:abc", item.localConfiguration!!.uri.toString())
        assertEquals("saavn", item.localConfiguration!!.uri.scheme)
        assertEquals(MimeTypes.AUDIO_MP4, item.localConfiguration!!.mimeType)
        assertEquals("Title saavn:abc", item.mediaMetadata.title.toString())
        assertEquals("A, B", item.mediaMetadata.artist.toString())
        assertEquals("Album", item.mediaMetadata.albumTitle.toString())
        assertEquals(268_000L, item.mediaMetadata.durationMs)
    }

    @Test
    fun artworkIsRequestedAt500px() {
        val item = QueueBuilder.mediaItem(track("saavn:abc"))

        assertEquals("https://c.saavncdn.com/871/x-500x500.webp", item.mediaMetadata.artworkUri.toString())
    }

    @Test
    fun missingArtworkAndDurationAreLeftUnset() {
        val item = QueueBuilder.mediaItem(track("saavn:abc", image = null, duration = 0))

        assertNull(item.mediaMetadata.artworkUri)
        assertNull(item.mediaMetadata.durationMs)
    }

    @Test
    fun trackRoundTripsThroughAMediaItem() {
        val original = track("saavn:abc")

        val restored = QueueBuilder.track(QueueBuilder.mediaItem(original))

        // Everything survives; the artwork comes back as the 500px URL it was requested at.
        assertEquals(original.copy(imageUrl = "https://c.saavncdn.com/871/x-500x500.webp"), restored)
    }

    @Test
    fun trackRoundTripKeepsMissingFieldsMissing() {
        val original = track("saavn:abc", image = null, duration = 0).copy(album = null, albumId = null)

        assertEquals(original, QueueBuilder.track(QueueBuilder.mediaItem(original)))
    }

    @Test
    fun buildKeepsOrderAndSize() {
        val items = QueueBuilder.build(listOf(track("saavn:1"), track("saavn:2"), track("saavn:3")))

        assertEquals(listOf("saavn:1", "saavn:2", "saavn:3"), items.map { it.mediaId })
    }

    @Test
    fun artistIdsGoThroughTheQueue() {
        val original = track("saavn:abc", image = null)
            .copy(artistRefs = listOf(ArtistRef("saavn:1", "Pritam"), ArtistRef("saavn:2", "Arijit Singh")))

        assertEquals(original.artistRefs, QueueBuilder.track(QueueBuilder.mediaItem(original)).artistRefs)
    }

    @Test
    fun aSongWithoutArtistIdsComesBackWithout() {
        assertEquals(emptyList<ArtistRef>(), QueueBuilder.track(QueueBuilder.mediaItem(track("saavn:abc"))).artistRefs)
    }
}
