package com.naad.music.playback

import com.naad.music.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExplicitFilterTest {
    private fun track(id: String, explicit: Boolean = false) =
        Track(id = "saavn:$id", title = id, artists = "", album = null, albumId = null, durationSec = 0, imageUrl = null, explicit = explicit)

    private val list = listOf(track("a"), track("b", explicit = true), track("c"), track("d", explicit = true), track("e"))

    private fun ids(playable: PlayableList?) = playable?.tracks?.map { it.title }

    @Test
    fun `with the setting off everything plays from the chosen song`() {
        val playable = playableList(list, 3, skip = false)!!
        assertEquals(listOf("a", "b", "c", "d", "e"), ids(playable))
        assertEquals(3, playable.startIndex)
    }

    @Test
    fun `with the setting on explicit songs are left out and the chosen song still starts`() {
        val playable = playableList(list, 2, skip = true)!!
        assertEquals(listOf("a", "c", "e"), ids(playable))
        assertEquals("c", playable.tracks[playable.startIndex].title)
    }

    @Test
    fun `a skipped chosen song starts at the next one that plays, or the last before it`() {
        val fromB = playableList(list, 1, skip = true)!!
        assertEquals("c", fromB.tracks[fromB.startIndex].title)

        val endsExplicit = listOf(track("a"), track("b"), track("x", explicit = true))
        val fromX = playableList(endsExplicit, 2, skip = true)!!
        assertEquals("b", fromX.tracks[fromX.startIndex].title)
    }

    @Test
    fun `nothing to play when every song is explicit or the list is empty`() {
        assertNull(playableList(listOf(track("x", explicit = true)), 0, skip = true))
        assertNull(playableList(emptyList(), 0, skip = false))
    }

    @Test
    fun `an out of range start index is clamped`() {
        assertEquals(4, playableList(list, 99, skip = false)!!.startIndex)
        assertEquals(0, playableList(list, -1, skip = true)!!.startIndex)
    }

    @Test
    fun `explicit queue items are removed last first`() {
        assertEquals(listOf(3, 1), explicitIndicesToRemove(listOf(false, true, false, true, false)))
        assertEquals(emptyList<Int>(), explicitIndicesToRemove(listOf(false, false)))
    }
}
