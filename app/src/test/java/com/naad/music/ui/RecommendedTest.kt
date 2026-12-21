package com.naad.music.ui

import com.naad.music.model.Album
import com.naad.music.model.Section
import com.naad.music.model.Track
import com.naad.music.ui.feature.player.withoutSong
import org.junit.Assert.assertEquals
import org.junit.Test

class RecommendedTest {
    private fun track(id: String) = Track(id, "T$id", "A", null, null, 200, null)

    @Test
    fun `the playing song is left out of its own recommendations`() {
        val rows = listOf(Section("You Might Like", listOf(track("a"), track("playing"), track("b"))))
        assertEquals(listOf("a", "b"), withoutSong(rows, "playing").single().items.map { (it as Track).id })
    }

    @Test
    fun `a row left empty goes, other rows stay`() {
        val album = Album("al", "Album", "Artist", null, null)
        val rows = listOf(Section("Only it", listOf(track("playing"))), Section("Albums", listOf(album)))
        assertEquals(listOf("Albums"), withoutSong(rows, "playing").map { it.title })
    }
}
