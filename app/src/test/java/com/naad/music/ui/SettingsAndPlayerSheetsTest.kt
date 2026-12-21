package com.naad.music.ui

import com.naad.music.model.SongDetails
import com.naad.music.model.Track
import com.naad.music.ui.common.formatCount
import com.naad.music.ui.common.formatDate
import com.naad.music.ui.feature.languages.toggleLanguage
import com.naad.music.ui.feature.player.artistsSummary
import com.naad.music.ui.feature.player.songDetailRows
import com.naad.music.ui.feature.settings.qualityDetail
import com.naad.music.ui.feature.settings.qualityName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsAndPlayerSheetsTest {
    @Test
    fun `streaming qualities use JioSaavn's names`() {
        assertEquals(
            listOf("Super Duper High", "Really High", "Pretty High", "Low"),
            com.naad.music.data.QUALITY_CHOICES.map(::qualityName),
        )
        assertEquals("320 kbps", qualityDetail(320))
        assertEquals("48 kbps · saves data", qualityDetail(48))
    }

    @Test
    fun `the last language can't be unselected`() {
        assertEquals(listOf("hindi", "punjabi"), toggleLanguage(listOf("hindi"), "punjabi"))
        assertEquals(listOf("punjabi"), toggleLanguage(listOf("hindi", "punjabi"), "hindi"))
        assertNull(toggleLanguage(listOf("hindi"), "hindi"))
    }

    @Test
    fun `artists show the first two names and how many more`() {
        assertEquals("Arijit Singh", artistsSummary(listOf("Arijit Singh")))
        assertEquals("A, B", artistsSummary(listOf("A", "B")))
        assertEquals("Tanishk Bagchi, Faheem Abdullah +2", artistsSummary(listOf("Tanishk Bagchi", "Faheem Abdullah", "Arslan Nizami", "Irshad Kamil")))
    }

    @Test
    fun `counts and dates read as in the Song Details sheet`() {
        assertEquals("96.7M", formatCount(96_769_024))
        assertEquals("9.6M", formatCount(9_676_902))
        assertEquals("12.3K", formatCount(12_345))
        assertEquals("999", formatCount(999))
        assertEquals("4 Jul 2025", formatDate("2025-07-04"))
        assertEquals("2025", formatDate("2025"))
    }

    private val saiyaara = Track(
        id = "saavn:K7pHpFNL",
        title = "Saiyaara",
        artists = "Tanishk Bagchi, Faheem Abdullah, Arslan Nizami",
        album = "Saiyaara",
        albumId = "saavn:1",
        durationSec = 370,
        imageUrl = null,
        playCount = 96_769_024,
        label = "YRF Music",
        releaseDate = "2025-07-04",
        composer = "Tanishk Bagchi, Faheem Abdullah, Arslan Nizami",
    )

    @Test
    fun `song details list every row the song has, in the design's order`() {
        val details = SongDetails(
            track = saiyaara,
            language = "hindi",
            music = listOf("Tanishk Bagchi", "Faheem Abdullah", "Arslan Nizami"),
            lyricists = listOf("Irshad Kamil"),
            singers = listOf("Faheem Abdullah"),
            starring = listOf("Aneet Padda", "Ahaan Panday"),
            copyright = "© 2025 YRF Music",
        )
        assertEquals(
            listOf(
                "Album" to "Saiyaara",
                "Release Date" to "4 Jul 2025",
                "Language" to "Hindi",
                "Duration" to "6:10",
                "Label" to "YRF Music",
                "Plays" to "96.7M",
                "Music" to "Tanishk Bagchi, Faheem Abdullah, Arslan Nizami",
                "Lyricist" to "Irshad Kamil",
                "Singer" to "Faheem Abdullah",
                "Starring" to "Aneet Padda, Ahaan Panday",
                "Copyright" to "© 2025 YRF Music",
            ),
            songDetailRows(saiyaara, details),
        )
    }

    @Test
    fun `before the details load, the queue's own facts show and empty ones are left out`() {
        val bare = saiyaara.copy(label = null, playCount = null)
        assertEquals(
            listOf("Album", "Release Date", "Duration", "Music"),
            songDetailRows(bare, details = null).map { it.first },
        )
    }
}
