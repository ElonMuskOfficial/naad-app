package com.naad.music.data.jiosaavn

import com.naad.music.data.jiosaavn.dto.ArtistMapDto
import com.naad.music.data.jiosaavn.dto.ArtistRefDto
import com.naad.music.data.jiosaavn.dto.ItemDto
import com.naad.music.data.jiosaavn.dto.MoreInfoDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The album, playlist and artist page fields added for the redesign. */
class PageDetailsMappingTest {
    private fun song(vararg artists: Pair<String, String>) = ItemDto(
        id = "s",
        title = "Song",
        type = "song",
        more_info = MoreInfoDto(
            artistMap = ArtistMapDto(
                primary_artists = artists.map { (id, name) -> ArtistRefDto(id = id, name = name, image = "http://c.saavncdn.com/$id-150x150.jpg") },
            ),
        ),
    )

    @Test
    fun `song artists are each main artist once, in song order, with their pictures`() {
        val artists = songArtists(
            listOf(
                song("1" to "Tanishk Bagchi", "2" to "Faheem Abdullah"),
                song("3" to "The Rish", "1" to "Tanishk Bagchi"),
                song(),
                song("" to "No Id", "4" to "Mithoon"),
            ),
        )

        assertEquals(listOf("saavn:1", "saavn:2", "saavn:3", "saavn:4"), artists.map { it.id })
        assertEquals("Tanishk Bagchi", artists.first().name)
        assertEquals("https://c.saavncdn.com/1-150x150.jpg", artists.first().imageUrl)
    }

    @Test
    fun `copyright marks become the real signs`() {
        assertEquals("\u00A9 2025 YRF Music", copyrightText("(C) 2025 YRF Music"))
        assertEquals("\u2117 2022 Sony Music", copyrightText("(P) 2022 Sony Music"))
        assertEquals("\u00A9 2025 T-Series", copyrightText("\u00A9 2025 T-Series"))
        assertNull(copyrightText("  "))
        assertNull(copyrightText(null))
    }

    @Test
    fun `owner joins first and last name, skipping blanks`() {
        assertEquals("JioSaavn", ownerName("JioSaavn", ""))
        assertEquals("Asha Rao", ownerName("Asha", "Rao"))
        assertNull(ownerName("", null))
    }
}
