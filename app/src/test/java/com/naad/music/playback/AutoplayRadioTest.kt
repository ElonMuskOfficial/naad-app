package com.naad.music.playback

import com.naad.music.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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

    @Test
    fun `with explicit content skipped, explicit radio songs are dropped too`() {
        val tracks = listOf(track("x"), track("e").copy(explicit = true), track("y"))
        assertEquals(listOf("x", "e", "y"), newRadioTracks(tracks, emptyList()).map { it.id })
        assertEquals(listOf("x", "y"), newRadioTracks(tracks, emptyList(), skipExplicit = true).map { it.id })
    }

    // --- which station to ask (bugs 3, 8, 11 of the 2026-12-20 queue audit) ---

    private fun user(id: String) = QueueEntry(id, autoplay = false)
    private fun radio(id: String, station: String? = "st1") = QueueEntry(id, autoplay = true, stationId = station)

    @Test
    fun `a Home station keeps playing from that station, even with the switch off`() {
        val plan = radioPlan(listOf(radio("r1", "home"), radio("r2", "home")), enabled = false)
        assertEquals(RadioPlan.Station("home"), plan)
    }

    @Test
    fun `a queue with the user's songs uses a queue station, only with the switch on`() {
        val entries = listOf(user("a"), user("b"), radio("r1"))
        assertEquals(RadioPlan.Queue(listOf("a", "b")), radioPlan(entries, enabled = true))
        assertEquals(null, radioPlan(entries, enabled = false))
    }

    @Test
    fun `reordering the user's songs keeps the same station`() {
        val before = radioPlan(listOf(user("a"), user("b"), user("c")), enabled = true)!!
        val after = radioPlan(listOf(user("c"), user("a"), user("b")), enabled = true)!!
        assertEquals(before.key, after.key)
    }

    @Test
    fun `adding a song of the user's changes the station`() {
        val before = radioPlan(listOf(user("a")), enabled = true)!!
        val after = radioPlan(listOf(user("a"), user("b")), enabled = true)!!
        assertNotEquals(before.key, after.key)
    }

    @Test
    fun `an empty queue asks nothing`() {
        assertEquals(null, radioPlan(emptyList(), enabled = true))
    }

    // --- carrying on after the queue stopped (bugs 1, 6) ---

    @Test
    fun `after the queue stopped, playback carries on with the song right after the current one`() {
        // [a(current, ended), Y (added by the user after it ended), r1, r2]: Y plays, not r1.
        assertEquals(1, resumeIndex(currentIndex = 0, itemCount = 4))
    }

    @Test
    fun `nothing to carry on with when no song follows`() {
        assertEquals(null, resumeIndex(currentIndex = 3, itemCount = 4))
    }

    // --- long radio sessions stay bounded ---

    @Test
    fun `only radio songs far behind the current song are removed, never the user's`() {
        val autoplay = listOf(false, true, true, false, true, true, true)
        assertEquals(listOf(1, 2), playedRadioSongsToDrop(autoplay, currentIndex = 6, keep = 3))
    }

    @Test
    fun `nothing is removed near the start of the queue`() {
        assertEquals(emptyList<Int>(), playedRadioSongsToDrop(List(10) { true }, currentIndex = 5, keep = 50))
    }
}
