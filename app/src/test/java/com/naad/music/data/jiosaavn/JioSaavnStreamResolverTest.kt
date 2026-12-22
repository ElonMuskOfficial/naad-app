package com.naad.music.data.jiosaavn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JioSaavnStreamResolverTest {
    // Known vector: a real encrypted media URL and its plaintext, checked against an independent DES implementation.
    private val token =
        "ID2ieOjCrwfgWvL5sXl4B1ImC5QfbsDyryhkSYK5IH2E7FCO52VR6yhNbcEbes5iCcja4+W8xhE0SwtCJToN4Bw7tS9a8Gtq"
    private val decrypted = "https://aac.saavncdn.com/871/c2febd353f3a076a406fa37510f31f9f_96.mp4"

    @Test
    fun `decrypts the known test vector`() {
        assertEquals(decrypted, JioSaavnStreamResolver.decrypt(token))
    }

    @Test
    fun `tolerates surrounding whitespace`() {
        assertEquals(decrypted, JioSaavnStreamResolver.decrypt("  $token\n"))
    }

    @Test
    fun `decrypts the token from the recorded song fixture`() {
        val fromFixture = Regex("\"encrypted_media_url\":\"([^\"]+)\"").find(fixture("song_getDetails.json"))!!
            .groupValues[1]
        assertEquals(decrypted, JioSaavnStreamResolver.decrypt(fromFixture))
    }

    @Test
    fun `invalid input returns null instead of throwing`() {
        assertNull(JioSaavnStreamResolver.decrypt(""))
        assertNull(JioSaavnStreamResolver.decrypt("not base64 !!!"))
        assertNull(JioSaavnStreamResolver.decrypt("AAAAAAAAAAAAAAAA"))
    }

    @Test
    fun `swaps any bitrate suffix for 320`() {
        for (kbps in listOf(12, 48, 96, 160, 320)) {
            assertEquals(
                "https://aac.saavncdn.com/871/abc_320.mp4",
                JioSaavnStreamResolver.toBitrate("https://aac.saavncdn.com/871/abc_$kbps.mp4", 320),
            )
        }
    }

    @Test
    fun `appends 320 when there is no bitrate suffix`() {
        assertEquals("https://x/y_320.mp4", JioSaavnStreamResolver.toBitrate("https://x/y.mp4", 320))
    }

    @Test
    fun `builds the lower bitrates used when 320 is missing`() {
        assertEquals("https://x/abc_160.mp4", JioSaavnStreamResolver.toBitrate("https://x/abc_96.mp4", 160))
        assertEquals("https://x/abc_96.mp4", JioSaavnStreamResolver.toBitrate("https://x/abc_320.mp4", 96))
    }
}
