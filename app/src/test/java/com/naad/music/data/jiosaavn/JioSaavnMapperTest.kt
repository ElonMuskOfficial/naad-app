package com.naad.music.data.jiosaavn

import com.naad.music.data.jiosaavn.dto.ArtistMapDto
import com.naad.music.data.jiosaavn.dto.ArtistRefDto
import com.naad.music.data.jiosaavn.dto.ItemDto
import com.naad.music.data.jiosaavn.dto.MoreInfoDto
import com.naad.music.model.Album
import com.naad.music.model.Artist
import com.naad.music.model.ArtistRef
import com.naad.music.model.Playlist
import com.naad.music.model.Track
import com.naad.music.model.sized
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JioSaavnMapperTest {

    @Test
    fun `decodes named, decimal and hex entities`() {
        assertEquals("Daddy Cool (From \"KING\")", decodeHtmlEntities("Daddy Cool (From &quot;KING&quot;)"))
        assertEquals("Rock & Roll <3>", decodeHtmlEntities("Rock &amp; Roll &lt;3&gt;"))
        assertEquals("It's", decodeHtmlEntities("It&#039;s"))
        assertEquals("It's", decodeHtmlEntities("It&#x27;s"))
        assertEquals("a b", decodeHtmlEntities("a&nbsp;b"))
    }

    @Test
    fun `entity decoding is single pass`() {
        assertEquals("&quot;", decodeHtmlEntities("&amp;quot;"))
    }

    @Test
    fun `leaves unknown or invalid entities alone`() {
        assertEquals("&bogus; &#99999999;", decodeHtmlEntities("&bogus; &#99999999;"))
        assertEquals("no entities", decodeHtmlEntities("no entities"))
    }

    @Test
    fun `image size token is replaced only before the extension`() {
        val url = "https://c.saavncdn.com/871/Brahmastra-2022-20221006155213-150x150.webp"
        assertEquals("https://c.saavncdn.com/871/Brahmastra-2022-20221006155213-500x500.webp", url.sized(500))
        assertEquals("https://c/a-150x150.jpg?bch=1", "https://c/a-50x50.jpg?bch=1".sized(150))
    }

    @Test
    fun `image without a size token is unchanged`() {
        val url = "https://c.saavncdn.com/editorial/BestOfDanceHindi_20261021051947.jpg"
        assertEquals(url, url.sized(500))
    }

    @Test
    fun `ids get the saavn prefix and can be stripped`() {
        assertEquals("saavn:abc", prefixId("abc"))
        assertEquals("abc", stripIdPrefix("saavn:abc"))
        assertEquals("abc", stripIdPrefix("abc"))
    }

    private fun songDto() = ItemDto(
        id = "rjkrTnma",
        title = "Kesariya &amp; More",
        type = "song",
        image = "http://c.saavncdn.com/871/x-150x150.webp",
        more_info = MoreInfoDto(
            album = "Brahmastra",
            album_id = "38845390",
            duration = "268",
            music = "fallback",
            artistMap = ArtistMapDto(
                primary_artists = listOf(ArtistRefDto(name = "Pritam"), ArtistRefDto(name = "Arijit Singh")),
            ),
        ),
    )

    @Test
    fun `maps a song to a Track`() {
        val track = songDto().toTrack()!!
        assertEquals(
            Track(
                id = "saavn:rjkrTnma",
                title = "Kesariya & More",
                artists = "Pritam, Arijit Singh",
                album = "Brahmastra",
                albumId = "saavn:38845390",
                durationSec = 268,
                imageUrl = "https://c.saavncdn.com/871/x-150x150.webp",
                composer = "fallback",
            ),
            track,
        )
    }

    @Test
    fun `song details come from the row and its more_info`() {
        val track = songDto().copy(
            play_count = "215189082",
            explicit_content = "1",
            year = "2022",
            more_info = MoreInfoDto(label = "Sony Music &amp; Co", release_date = "2022-10-06", music = "Pritam"),
        ).toTrack()!!

        assertEquals(true, track.explicit)
        assertEquals(215_189_082L, track.playCount)
        assertEquals("Sony Music & Co", track.label)
        assertEquals("2022-10-06", track.releaseDate)
        assertEquals("Pritam", track.composer)

        // No release date (search rows): the year stands in. No plays, or "0": none.
        val sparse = songDto().copy(year = "2022", play_count = "0", explicit_content = "0").toTrack()!!
        assertEquals("2022", sparse.releaseDate)
        assertEquals(null, sparse.playCount)
        assertEquals(false, sparse.explicit)
    }

    @Test
    fun `has_lyrics is true, false or unknown`() {
        assertEquals(true, songDto().copy(more_info = MoreInfoDto(has_lyrics = "true")).toTrack()!!.hasLyrics)
        assertEquals(false, songDto().copy(more_info = MoreInfoDto(has_lyrics = "false")).toTrack()!!.hasLyrics)
        assertEquals(null, songDto().copy(more_info = MoreInfoDto()).toTrack()!!.hasLyrics)
    }

    @Test
    fun `artist text falls back to music then subtitle`() {
        val noMap = songDto().copy(more_info = MoreInfoDto(music = "Pritam"))
        assertEquals("Pritam", noMap.toTrack()!!.artists)
        assertEquals("Sub", ItemDto(id = "1", title = "t", subtitle = "Sub").toTrack()!!.artists)
        assertEquals("", ItemDto(id = "1", title = "t").toTrack()!!.artists)
    }

    @Test
    fun `non-numeric duration becomes zero`() {
        assertEquals(0, songDto().copy(more_info = MoreInfoDto(duration = "abc")).toTrack()!!.durationSec)
    }

    @Test
    fun `rows without an id or title are dropped`() {
        assertNull(ItemDto(title = "x").toTrack())
        assertNull(ItemDto(id = "1").toTrack())
        assertNull(ItemDto(id = " ", title = "x").toTrack())
    }

    @Test
    fun `toEntity maps by type and drops unsupported types`() {
        assertTrue(ItemDto(id = "1", title = "t", type = "song").toEntity() is Track)
        assertTrue(ItemDto(id = "1", title = "t", type = "album").toEntity() is Album)
        assertTrue(ItemDto(id = "1", name = "n", type = "artist").toEntity() is Artist)
        assertTrue(ItemDto(id = "1", title = "t", type = "playlist").toEntity() is Playlist)
        assertNull(ItemDto(id = "1", title = "t", type = "channel").toEntity())
        assertNull(ItemDto(id = "1", title = "t", type = "radio_station").toEntity())
        assertNull(ItemDto(id = "1", title = "t").toEntity())
    }

    @Test
    fun `playlist song count comes from more_info`() {
        val playlist = ItemDto(id = "9", title = "P", more_info = MoreInfoDto(song_count = "30")).toPlaylist()!!
        assertEquals(30, playlist.songCount)
    }

    @Test
    fun `description whitespace is collapsed`() {
        assertEquals(
            "Top dance songs in Hindi.\nArtists On Cover: Bobby Deol",
            cleanDescription("Top dance songs in Hindi.      \nArtists On Cover:   Bobby Deol  "),
        )
        assertNull(cleanDescription("   "))
        assertNull(cleanDescription(null))
    }

    @Test
    fun `pipe-joined artist names read as a list`() {
        assertEquals("Sachin-Jigar, Arijit Singh", artistName("Sachin-Jigar|Arijit Singh"))
        assertEquals("A, B", artistName(" A | | B "))
        assertEquals("Arijit Singh", artistName("Arijit Singh"))
        val artist = ItemDto(id = "1", name = "Pritam|Arijit Singh", type = "artist").toArtist()!!
        assertEquals("Pritam, Arijit Singh", artist.name)
    }

    @Test
    fun `a title keeps a pipe it uses on purpose`() {
        val playlist = ItemDto(id = "1", title = "Top 50 | Hindi", type = "playlist").toPlaylist()!!
        assertEquals("Top 50 | Hindi", playlist.title)
    }

    @Test
    fun `main artists keep their ids, each once, for the artist links`() {
        val dto = songDto().copy(
            more_info = MoreInfoDto(
                artistMap = ArtistMapDto(
                    primary_artists = listOf(
                        ArtistRefDto(id = "459320", name = "Pritam"),
                        ArtistRefDto(id = "459320", name = "Pritam"),
                        ArtistRefDto(id = "", name = "No id"),
                        ArtistRefDto(id = "455130", name = "Sachin-Jigar|Arijit Singh"),
                    ),
                ),
            ),
        )
        assertEquals(
            listOf(ArtistRef("saavn:459320", "Pritam"), ArtistRef("saavn:455130", "Sachin-Jigar, Arijit Singh")),
            dto.toTrack()!!.artistRefs,
        )
    }

    @Test
    fun `a song whose artists have no ids has no artist links`() {
        assertEquals(emptyList<ArtistRef>(), songDto().toTrack()!!.artistRefs)
    }

    @Test
    fun `song details group the credits by role, in order, each name once`() {
        val dto = songDto().copy(
            language = "hindi",
            perma_url = "https://www.jiosaavn.com/s/song/hindi/saiyaara/saiyaara/O18beQR2eX8",
            more_info = songDto().more_info!!.copy(
                copyright_text = "(P) 2025 YRF Music",
                artistMap = ArtistMapDto(
                    artists = listOf(
                        ArtistRefDto(name = "Tanishk Bagchi", role = "music"),
                        ArtistRefDto(name = "Faheem Abdullah", role = "music"),
                        ArtistRefDto(name = "Faheem Abdullah", role = "singer"),
                        ArtistRefDto(name = "Irshad Kamil", role = "lyricist"),
                        ArtistRefDto(name = "Aneet Padda", role = "starring"),
                        ArtistRefDto(name = "Ahaan Panday", role = "starring"),
                        ArtistRefDto(name = "Aneet Padda", role = "starring"),
                    ),
                ),
            ),
        )
        val details = dto.toSongDetails()!!
        assertEquals("hindi", details.language)
        assertEquals(listOf("Tanishk Bagchi", "Faheem Abdullah"), details.music)
        assertEquals(listOf("Irshad Kamil"), details.lyricists)
        assertEquals(listOf("Faheem Abdullah"), details.singers)
        assertEquals(listOf("Aneet Padda", "Ahaan Panday"), details.starring)
        assertEquals("\u2117 2025 YRF Music", details.copyright)
        assertEquals("https://www.jiosaavn.com/s/song/hindi/saiyaara/saiyaara/O18beQR2eX8", details.shareUrl)
    }

    @Test
    fun `song details without credits fall back to the music line and leave the rest empty`() {
        val details = songDto().toSongDetails()!!
        assertEquals(listOf("fallback"), details.music)
        assertEquals(emptyList<String>(), details.lyricists + details.singers + details.starring)
        assertNull(details.language)
        assertNull(details.copyright)
        assertNull(details.shareUrl)
    }
}
