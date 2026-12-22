package com.naad.music.data.jiosaavn

import com.naad.music.data.SourceError
import com.naad.music.data.SourceResult
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType
import okhttp3.ResponseBody
import okio.Buffer
import okio.BufferedSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class JioSaavnHttpTest {

    private fun failure(result: SourceResult<JsonObject>): SourceError =
        (result as SourceResult.Failure).error

    @Test
    fun `sends the default parameters and user agent`() = runTest {
        val server = FakeServer { textResponse(it, """{"ok":"1"}""") }
        val result = server.http().get("search.getResults", mapOf("q" to "kesariya"))

        assertTrue(result is SourceResult.Success)
        val request = server.requests.single()
        assertEquals("search.getResults", request.url.queryParameter("__call"))
        assertEquals("json", request.url.queryParameter("_format"))
        assertEquals("0", request.url.queryParameter("_marker"))
        assertEquals("android", request.url.queryParameter("ctx"))
        assertEquals("4", request.url.queryParameter("api_version"))
        assertEquals("kesariya", request.url.queryParameter("q"))
        assertEquals("Naad/test", request.header("User-Agent"))
        assertEquals("GET", request.method)
    }

    @Test
    fun `status failure in a 200 body is an Api error and is not retried`() = runTest {
        val server = FakeServer { textResponse(it, """{"status":"failure","msg":"nope","code":"X1"}""") }
        val result = server.http().get("song.getDetails")

        assertEquals(SourceError.Api("X1", "nope"), failure(result))
        assertEquals(1, server.requests.size)
    }

    @Test
    fun `error object in a 200 body is an Api error`() = runTest {
        val server = FakeServer { textResponse(it, """{"error":{"code":"INPUT_INVALID","msg":"bad input"}}""") }

        assertEquals(SourceError.Api("INPUT_INVALID", "bad input"), failure(server.http().get("x")))
    }

    @Test
    fun `500 then 200 retries once and succeeds`() = runTest {
        var calls = 0
        val server = FakeServer { request ->
            if (calls++ == 0) textResponse(request, "oops", code = 500) else textResponse(request, """{"a":"b"}""")
        }
        val sleeps = mutableListOf<Long>()
        val result = server.http(sleeps = sleeps).get("x")

        assertTrue(result is SourceResult.Success)
        assertEquals(2, server.requests.size)
        assertEquals(listOf(1_000L), sleeps)
    }

    @Test
    fun `persistent 500 gives up after two retries with 1s then 2s backoff`() = runTest {
        val server = FakeServer { textResponse(it, "oops", code = 503) }
        val sleeps = mutableListOf<Long>()
        val result = server.http(sleeps = sleeps).get("x")

        assertEquals(SourceError.Http(503), failure(result))
        assertEquals(3, server.requests.size)
        assertEquals(listOf(1_000L, 2_000L), sleeps)
    }

    @Test
    fun `network errors are retried then reported as Network`() = runTest {
        val server = FakeServer { throw IOException("offline") }
        val result = server.http().get("x")

        assertEquals(SourceError.Network, failure(result))
        assertEquals(3, server.requests.size)
    }

    @Test
    fun `429 and 403 are Unavailable and not retried`() = runTest {
        for (code in listOf(429, 403)) {
            val server = FakeServer { textResponse(it, "", code = code) }
            assertEquals(SourceError.Unavailable, failure(server.http().get("x")))
            assertEquals(1, server.requests.size)
        }
    }

    @Test
    fun `other 4xx is an Http error without retry`() = runTest {
        val server = FakeServer { textResponse(it, "", code = 404) }

        assertEquals(SourceError.Http(404), failure(server.http().get("x")))
        assertEquals(1, server.requests.size)
    }

    @Test
    fun `a body that is not a JSON object is BadPayload`() = runTest {
        for (body in listOf("<html>blocked</html>", "[1,2]", "{not json", "")) {
            val server = FakeServer { textResponse(it, body) }
            assertEquals("body=$body", SourceError.BadPayload, failure(server.http().get("x")))
        }
    }

    @Test
    fun `junk before the first brace is tolerated`() = runTest {
        val server = FakeServer { textResponse(it, "﻿  {\"a\":\"b\"}") }

        assertTrue(server.http().get("x") is SourceResult.Success)
    }

    @Test
    fun `bodies are read off the caller's thread`() = runTest {
        var reader: Thread? = null
        val server = FakeServer { request ->
            val body = object : ResponseBody() {
                override fun contentType(): MediaType? = null
                override fun contentLength() = -1L
                override fun source(): BufferedSource {
                    reader = Thread.currentThread()
                    return Buffer().writeUtf8("{}")
                }
            }
            textResponse(request, "").newBuilder().body(body).build()
        }

        assertTrue(server.http().get("x") is SourceResult.Success)
        assertNotNull(reader)
        assertNotSame(Thread.currentThread(), reader)

        reader = null
        assertTrue(server.http().fetchText("https://cdn.test/a.lrc") is SourceResult.Success)
        assertNotNull(reader)
        assertNotSame(Thread.currentThread(), reader)
    }

    @Test
    fun `every recorded fixture passes error detection`() = runTest {
        val names = listOf(
            "search_getResults", "search_getMoreResults_albums", "search_getMoreResults_artists",
            "search_getMoreResults_playlists", "song_getDetails", "content_getAlbumDetails",
            "artist_getArtistPageDetails", "playlist_getDetails", "app_getLaunchData",
        )
        for (name in names) {
            val server = FakeServer { textResponse(it, fixture("$name.json")) }
            assertTrue("$name flagged as an error", server.http().get("x") is SourceResult.Success)
        }
    }
}
