package com.naad.music.data.jiosaavn

import com.naad.music.data.SourceError
import com.naad.music.data.SourceResult
import com.naad.music.model.LyricLine
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lyrics parsing and the `lyrics.getLyrics` flow. The lyric text here is placeholder text, not real lyrics. */
class LyricsTest {
    @Test
    fun `lrc lines become timed lines in order`() {
        val lines = parseLrc(
            """
            [00:10.98] First line
            [00:15.79]Second &amp; line
            [01:02.5] Third
            [00:03] Zero
            [04:08.12]
            """.trimIndent(),
        )
        assertEquals(
            listOf(
                LyricLine(3_000, "Zero"),
                LyricLine(10_980, "First line"),
                LyricLine(15_790, "Second & line"),
                LyricLine(62_500, "Third"),
            ),
            lines,
        )
    }

    @Test
    fun `a line with several timestamps repeats, and tag lines are dropped`() {
        val lines = parseLrc("[ar:Someone]\n[00:01.000][00:20.000] Chorus\n[00:05.00] Verse")
        assertEquals(listOf(1_000L, 5_000L, 20_000L), lines.map { it.startMs })
        assertEquals(listOf("Chorus", "Verse", "Chorus"), lines.map { it.text })
    }

    @Test
    fun `plain lyrics are untimed lines without blanks or br tags`() {
        val lines = parsePlainLyrics("One<br>Two<BR/>\n\n  Three  \n")
        assertEquals(listOf("One", "Two", "Three"), lines.map { it.text })
        assertTrue(lines.all { it.startMs == null })
    }

    @Test
    fun `the current line is the last one that has started`() {
        val lines = listOf(LyricLine(1_000, "a"), LyricLine(5_000, "b"), LyricLine(9_000, "c"))
        assertEquals(-1, currentLyricIndex(lines, 500))
        assertEquals(0, currentLyricIndex(lines, 1_000))
        assertEquals(1, currentLyricIndex(lines, 8_999))
        assertEquals(2, currentLyricIndex(lines, 600_000))
        assertEquals(-1, currentLyricIndex(listOf(LyricLine(null, "plain")), 5_000))
    }

    // --- JioSaavnClient.lyrics ------------------------------------------------------------

    private val links = """{"lyrics_cdn_uri":"https://cdn.test/plain.txt","subtitles_cdn_uri":"https://cdn.test/synced.lrc",""" +
        """"lyrics_copyright":"Lyrics powered by JioSaavn","snippet":"First line"}"""

    /** api.php answers [api]; the CDN answers [cdn] by file name, or 404. */
    private fun server(api: String, cdn: Map<String, String>) = FakeServer { request ->
        if (request.url.host == "cdn.test") {
            val file = request.url.pathSegments.last()
            cdn[file]?.let { textResponse(request, it) } ?: textResponse(request, "", code = 404)
        } else {
            textResponse(request, api)
        }
    }

    @Test
    fun `synced lyrics come from the subtitles file`() = runTest {
        val s = server(links, mapOf("synced.lrc" to "[00:01.00] First line\n[00:04.00] Second line"))
        val lyrics = (s.jioSaavn().lyrics("saavn:abc") as SourceResult.Success).value!!

        assertTrue(lyrics.synced)
        assertEquals(listOf("First line", "Second line"), lyrics.lines.map { it.text })
        assertEquals("Lyrics powered by JioSaavn", lyrics.copyright)
        assertEquals("abc", s.requests.first().url.queryParameter("lyrics_id"))
        assertEquals(listOf("synced.lrc"), s.requests.filter { it.url.host == "cdn.test" }.map { it.url.pathSegments.last() })
    }

    @Test
    fun `without a synced file the plain lyrics are used`() = runTest {
        val s = server(links, mapOf("plain.txt" to "First line\nSecond line"))
        val lyrics = (s.jioSaavn().lyrics("saavn:abc") as SourceResult.Success).value!!

        assertEquals(false, lyrics.synced)
        assertEquals(listOf("First line", "Second line"), lyrics.lines.map { it.text })
    }

    @Test
    fun `a song without lyrics is no lyrics, not an error`() = runTest {
        val s = server("""{"status":"failure","error":{"msg":"Invalid CDN Signature"}}""", emptyMap())
        assertNull((s.jioSaavn().lyrics("saavn:abc") as SourceResult.Success).value)
    }

    @Test
    fun `files that can't be downloaded are an error that can be retried`() = runTest {
        val s = server(links, emptyMap())
        assertEquals(SourceError.Http(404), (s.jioSaavn().lyrics("saavn:abc") as SourceResult.Failure).error)
    }
}
