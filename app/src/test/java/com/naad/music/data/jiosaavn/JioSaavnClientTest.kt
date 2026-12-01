package com.naad.music.data.jiosaavn

import com.naad.music.data.SourceError
import com.naad.music.data.SourceResult
import com.naad.music.model.Album
import com.naad.music.model.Artist
import com.naad.music.model.Playlist
import com.naad.music.model.SearchType
import com.naad.music.model.Track
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every v1 call, run through the real HTTP layer against recorded fixtures. */
class JioSaavnClientTest {
    private val server = FakeServer.fixtures()
    private val client = server.jioSaavn()

    private fun <T> SourceResult<T>.value(): T = (this as SourceResult.Success).value
    private fun SourceResult<*>.error(): SourceError = (this as SourceResult.Failure).error

    @Test
    fun `home returns the known sections in a fixed order with fixed titles`() = runTest {
        val sections = client.home().value()

        assertEquals(listOf("Trending now", "New releases", "Top playlists", "Charts"), sections.map { it.title })
        assertTrue(sections.all { it.items.isNotEmpty() })
        assertTrue(sections.single { it.title == "Top playlists" }.items.all { it is Playlist })
        assertTrue(sections.flatMap { it.items }.all { it.id.startsWith(ID_PREFIX) })
        assertTrue(sections.flatMap { it.items }.all { it.imageUrl?.startsWith("https://") != false })
    }

    @Test
    fun `autocomplete flattens the groups in a fixed order, decodes entities and drops repeats`() = runTest {
        val suggestions = client.autocomplete("tum").value()

        assertEquals(
            listOf(SearchType.Songs, SearchType.Artists, SearchType.Albums, SearchType.Playlists),
            suggestions.map { it.type }.distinct(),
        )
        assertEquals(
            listOf("Tum Hi Ho", "Tum Hi Ho (From \"Aashiqui 2\")", "Tum Ho Toh"),
            suggestions.filter { it.type == SearchType.Songs }.map { it.title },
        )
        assertTrue(suggestions.none { "&quot;" in it.title })
        assertTrue(suggestions.groupBy { it.type }.values.all { it.size <= 3 })
        assertEquals("Aashiqui 2", suggestions.first { it.type == SearchType.Songs }.detail)
        assertEquals("singer", suggestions.first { it.type == SearchType.Artists }.detail)
        assertEquals("Pritam", suggestions.first { it.type == SearchType.Albums }.detail)
        assertEquals("autocomplete.get", server.requests.last().url.queryParameter("__call"))
        assertEquals("tum", server.requests.last().url.queryParameter("query"))
    }

    @Test
    fun `autocomplete is not retried when it fails`() = runTest {
        val failing = FakeServer { textResponse(it, "oops", code = 500) }
        assertTrue(failing.jioSaavn().autocomplete("tum") is SourceResult.Failure)
        assertEquals(1, failing.requests.size)

        // The same failure for a call a screen waits on is retried (1 s and 2 s waits, here instant).
        val retried = FakeServer { textResponse(it, "oops", code = 500) }
        retried.jioSaavn().search("tum", SearchType.Songs)
        assertEquals(3, retried.requests.size)
    }

    @Test
    fun `autocomplete with no groups or odd items is just an empty list`() = runTest {
        val empty = FakeServer { textResponse(it, "{}") }.jioSaavn()
        assertEquals(emptyList<Any>(), empty.autocomplete("x").value())

        val odd = FakeServer { textResponse(it, """{"songs":{"data":[{"id":"1"},{"title":"  "},"text",{"title":"Real"}]}}""") }.jioSaavn()
        assertEquals(listOf("Real"), odd.autocomplete("x").value().map { it.title })
    }

    @Test
    fun `home order does not depend on the order of keys in the response`() = runTest {
        val original = JioSaavnJson.parseToJsonElement(fixture("app_getLaunchData.json")).jsonObject
        val reversed = JsonObject(original.entries.reversed().associate { it.key to it.value })
        val c = FakeServer { textResponse(it, reversed.toString()) }.jioSaavn()

        assertEquals(
            listOf("Trending now", "New releases", "Top playlists", "Charts"),
            c.home().value().map { it.title },
        )
    }

    @Test
    fun `search songs`() = runTest {
        val page = client.search("kesariya", SearchType.Songs).value()

        assertEquals(SearchType.Songs, page.type)
        assertEquals(1371, page.total)
        assertEquals(20, page.items.size)
        val first = page.items.first() as Track
        assertEquals("saavn:rjkrTnma", first.id)
        assertEquals("Kesariya", first.title)
        assertEquals("Pritam, Arijit Singh, Amitabh Bhattacharya", first.artists)
        assertEquals("Brahmastra", first.album)
        assertEquals(268, first.durationSec)
        assertEquals("search.getResults", server.requests.last().url.queryParameter("__call"))
        assertEquals("20", server.requests.last().url.queryParameter("n"))
    }

    @Test
    fun `search albums, artists and playlists use getMoreResults with the type`() = runTest {
        val albums = client.search("kesariya", SearchType.Albums).value()
        assertTrue(albums.items.isNotEmpty() && albums.items.all { it is Album })
        assertEquals("""{"type":"albums"}""", server.requests.last().url.queryParameter("params"))
        assertEquals("kesariya", server.requests.last().url.queryParameter("query"))

        val artists = client.search("arijit", SearchType.Artists).value()
        assertTrue(artists.items.isNotEmpty() && artists.items.all { it is Artist })
        assertEquals("Arijit Singh", (artists.items.first() as Artist).name)

        val playlists = client.search("love", SearchType.Playlists).value()
        assertTrue(playlists.items.isNotEmpty() && playlists.items.all { it is Playlist })
        assertEquals("""{"type":"playlists"}""", server.requests.last().url.queryParameter("params"))
    }

    @Test
    fun `album`() = runTest {
        val details = client.album("saavn:38845390").value()

        assertEquals("saavn:38845390", details.album.id)
        assertEquals("Brahmastra", details.album.title)
        assertEquals("2022", details.album.year)
        assertEquals(9, details.tracks.size)
        assertTrue(details.tracks.all { it.durationSec > 0 && it.artists.isNotEmpty() })
        assertTrue(details.copyright!!.contains("Sony Music"))
        assertEquals("38845390", server.requests.last().url.queryParameter("albumid"))
    }

    @Test
    fun `artist`() = runTest {
        val details = client.artist("saavn:456323").value()

        assertEquals("saavn:456323", details.artist.id)
        assertEquals("Pritam", details.artist.name)
        assertEquals(10, details.topSongs.size)
        assertEquals(12, details.topAlbums.size)
        assertEquals("456323", server.requests.last().url.queryParameter("artistId"))
    }

    @Test
    fun `playlist that fits in one page is one request`() = runTest {
        val details = client.playlist("saavn:932189657").value()

        assertEquals("Best Of Dance - Hindi", details.playlist.title)
        assertEquals(50, details.playlist.songCount)
        assertEquals(50, details.tracks.size)
        assertTrue(details.description!!.startsWith("Top dance songs in Hindi."))
        assertEquals("932189657", server.requests.last().url.queryParameter("listid"))
        assertEquals("100", server.requests.last().url.queryParameter("n"))
        assertEquals("1", server.requests.last().url.queryParameter("p"))
        assertEquals(1, server.requests.count { it.url.queryParameter("__call") == "playlist.getDetails" })
    }

    /** A playlist of [total] songs served [pageSize] at a time; [pageFor] can override what a page returns. */
    private fun pagedPlaylist(
        total: Int,
        pageSize: Int = 100,
        pageFor: (Int) -> IntRange? = { p -> ((p - 1) * pageSize until minOf(p * pageSize, total)) },
    ) = FakeServer { request ->
        val page = request.url.queryParameter("p")!!.toInt()
        val range = pageFor(page)
        if (range == null) {
            textResponse(request, "", code = 500)
        } else {
            val songs = range.joinToString(",") { """{"id":"s$it","title":"Song $it","type":"song"}""" }
            textResponse(
                request,
                """{"id":"77","title":"Big list","type":"playlist","list_count":"$total","list":[$songs]}""",
            )
        }
    }

    @Test
    fun `playlist over 100 songs loads every page in order`() = runTest {
        val server = pagedPlaylist(total = 250)
        val details = server.jioSaavn().playlist("saavn:77").value()

        assertEquals(250, details.tracks.size)
        assertEquals((0 until 250).map { "saavn:s$it" }, details.tracks.map { it.id })
        assertEquals(listOf("1", "2", "3"), server.requests.map { it.url.queryParameter("p") })
    }

    @Test
    fun `playlist paging stops when the api repeats a page`() = runTest {
        // The API ignores p and always sends the first 100: no duplicates, and no endless loop.
        val server = pagedPlaylist(total = 300, pageFor = { 0 until 100 })
        val details = server.jioSaavn().playlist("saavn:77").value()

        assertEquals(100, details.tracks.size)
        assertEquals(2, server.requests.size)
    }

    @Test
    fun `playlist paging stops at the page limit`() = runTest {
        val server = pagedPlaylist(total = 5_000)
        val details = server.jioSaavn().playlist("saavn:77").value()

        assertEquals(1_000, details.tracks.size)
        assertEquals(10, server.requests.size)
    }

    @Test
    fun `a later playlist page that fails keeps what loaded`() = runTest {
        val server = pagedPlaylist(total = 250, pageFor = { p -> if (p == 1) 0 until 100 else null })
        val details = server.jioSaavn().playlist("saavn:77").value()

        assertEquals(100, details.tracks.size)
    }

    @Test
    fun `resolveStreamUrl decrypts and asks for 320`() = runTest {
        val url = client.resolveStreamUrl("saavn:rjkrTnma").value()

        assertEquals("https://aac.saavncdn.com/871/c2febd353f3a076a406fa37510f31f9f_320.mp4", url)
        assertEquals("rjkrTnma", server.requests.last().url.queryParameter("pids"))
    }

    @Test
    fun `resolveStreamUrl asks for a lower bitrate when told to`() = runTest {
        assertEquals(
            "https://aac.saavncdn.com/871/c2febd353f3a076a406fa37510f31f9f_160.mp4",
            client.resolveStreamUrl("saavn:rjkrTnma", kbps = 160).value(),
        )
    }

    @Test
    fun `resolveStreamUrl fails with BadPayload when the song has no media url`() = runTest {
        val noUrl = """{"abc":{"id":"abc","title":"t","more_info":{}}}"""
        val c = FakeServer { textResponse(it, noUrl) }.jioSaavn()

        assertEquals(SourceError.BadPayload, c.resolveStreamUrl("saavn:abc").error())
    }

    @Test
    fun `resolveStreamUrl accepts the songs array shape`() = runTest {
        val token = Regex("\"encrypted_media_url\":\"([^\"]+)\"").find(fixture("song_getDetails.json"))!!.groupValues[1]
        val body = """{"songs":[{"id":"abc","title":"t","more_info":{"encrypted_media_url":"$token"}}]}"""
        val c = FakeServer { textResponse(it, body) }.jioSaavn()

        assertTrue(c.resolveStreamUrl("saavn:abc").value().endsWith("_320.mp4"))
    }

    @Test
    fun `api errors surface from every call instead of crashing`() = runTest {
        val c = FakeServer { textResponse(it, """{"status":"failure","msg":"down"}""") }.jioSaavn()

        assertTrue(c.home().error() is SourceError.Api)
        assertTrue(c.search("q", SearchType.Songs).error() is SourceError.Api)
        assertTrue(c.album("saavn:1").error() is SourceError.Api)
        assertTrue(c.artist("saavn:1").error() is SourceError.Api)
        assertTrue(c.playlist("saavn:1").error() is SourceError.Api)
        assertTrue(c.resolveStreamUrl("saavn:1").error() is SourceError.Api)
    }

    @Test
    fun `429 becomes Unavailable`() = runTest {
        val c = FakeServer { textResponse(it, "", code = 429) }.jioSaavn()

        assertEquals(SourceError.Unavailable, c.home().error())
    }

    @Test
    fun `a payload of the wrong shape is BadPayload`() = runTest {
        val c = FakeServer { textResponse(it, """{"results":"not a list"}""") }.jioSaavn()

        assertEquals(SourceError.BadPayload, c.search("q", SearchType.Songs).error())
        assertEquals(SourceError.BadPayload, c.home().error())
    }
}
