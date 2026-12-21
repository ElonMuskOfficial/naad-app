package com.naad.music.ui.feature.search

import androidx.compose.ui.unit.dp
import com.naad.music.data.SourceError
import com.naad.music.data.SourceResult
import com.naad.music.model.Artist
import com.naad.music.model.Channel
import com.naad.music.ui.feature.browse.gridColumns
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchRulesTest {
    @Test
    fun `a search is trimmed, its spaces collapsed, and a blank one is not recorded`() {
        assertEquals(RecentSearchUpdate("arijit singh", emptyList()), recentSearchUpdate(emptyList(), "  arijit \t  singh "))
        assertEquals(RecentSearchUpdate(null, emptyList()), recentSearchUpdate(listOf("x"), "   "))
    }

    @Test
    fun `the same search in other letter case replaces the older spellings`() {
        val existing = listOf("Saiyaara", "arijit singh", "SAIYAARA", "saiyaara")
        assertEquals(
            RecentSearchUpdate("saiyaara", listOf("Saiyaara", "SAIYAARA")),
            recentSearchUpdate(existing, "saiyaara"),
        )
        // Different text is left alone.
        assertEquals(emptyList<String>(), recentSearchUpdate(existing, "saiyaara title track").replaced)
    }

    private val artist = Artist("saavn:1", "Arijit Singh", null)
    private val channel = Channel("saavn:27", "Romance", null, badge = null, kind = "mood")

    @Test
    fun `Search's idle page shows what loaded and fails only when both calls fail`() {
        val failure = SourceResult.Failure(SourceError.Network)
        assertEquals(
            SourceResult.Success(SearchHome(listOf(artist), listOf(channel))),
            searchHome(SourceResult.Success(listOf(artist)), SourceResult.Success(listOf(channel))),
        )
        assertEquals(SourceResult.Success(SearchHome(emptyList(), listOf(channel))), searchHome(failure, SourceResult.Success(listOf(channel))))
        assertEquals(SourceResult.Success(SearchHome(listOf(artist), emptyList())), searchHome(SourceResult.Success(listOf(artist)), failure))
        assertEquals(failure, searchHome(failure, SourceResult.Failure(SourceError.BadPayload)))
    }

    @Test
    fun `the Browse grid fits as many 116 dp columns as the width allows, at least one`() {
        // A 412 dp phone less its 16 dp margins: three tiles of 121 dp.
        assertEquals(3, gridColumns(380.dp, 116.dp, 8.dp))
        assertEquals(4, gridColumns(496.dp, 116.dp, 8.dp))
        assertEquals(1, gridColumns(80.dp, 116.dp, 8.dp))
    }
}
