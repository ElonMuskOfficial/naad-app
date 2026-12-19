package com.naad.music.playback

import com.naad.music.model.Track
import org.junit.Assert.assertEquals
import org.junit.Test

class AutoplayRadioTest {
    private fun track(id: String) = Track(id, id, "", null, null, 0, null)

    @Test
    fun `seeds are the user's songs, not the radio's`() {
        val items = listOf("a" to false, "b" to false, "r1" to true, "r2" to true)
        assertEquals(listOf("a", "b"), radioSeedIds(items))
    }

    @Test
    fun `seeds keep the last songs, each once`() {
        val items = listOf("a", "b", "a", "c", "d").map { it to false }
        assertEquals(listOf("a", "b", "c", "d"), radioSeedIds(items))
        assertEquals(listOf("c", "d"), radioSeedIds(items, max = 2))
    }

    @Test
    fun `with only radio songs left, they seed the station`() {
        assertEquals(listOf("r1", "r2"), radioSeedIds(listOf("r1" to true, "r2" to true)))
    }

    @Test
    fun `an empty queue has no seeds`() {
        assertEquals(emptyList<String>(), radioSeedIds(emptyList()))
    }

    @Test
    fun `adding a song to the queue changes the seeds, so a new station is made`() {
        val before = radioSeedIds(listOf("a" to false, "r1" to true))
        val after = radioSeedIds(listOf("a" to false, "r1" to true, "b" to false))
        assertEquals(listOf("a"), before)
        assertEquals(listOf("a", "b"), after)
    }

    @Test
    fun `radio songs already queued or repeated are dropped, order kept`() {
        val fresh = newRadioTracks(listOf(track("a"), track("x"), track("y"), track("x"), track("z")), listOf("a", "z"))
        assertEquals(listOf("x", "y"), fresh.map { it.id })
    }
}
