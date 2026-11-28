package com.sahaj.naad.data.jiosaavn

import kotlin.io.encoding.Base64
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/**
 * Turns a song's `encrypted_media_url` into a playable CDN URL (plan §4.2).
 * Base64 -> DES/ECB/PKCS5Padding with the constant key -> UTF-8 URL -> `_320.mp4`.
 */
object JioSaavnStreamResolver {
    private const val DES_KEY = "38346591"
    private val BITRATE_SUFFIX = Regex("""_\d+\.mp4$""")

    /** Returns the decrypted direct URL, or null if [encrypted] isn't valid. */
    fun decrypt(encrypted: String): String? = try {
        val cipher = Cipher.getInstance("DES/ECB/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(DES_KEY.toByteArray(Charsets.UTF_8), "DES"))
        val bytes = cipher.doFinal(Base64.Mime.decode(encrypted.trim()))
        String(bytes, Charsets.UTF_8).takeIf { it.startsWith("http") }
    } catch (_: java.security.GeneralSecurityException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    /** `..._96.mp4` -> `..._320.mp4`. */
    fun to320(directUrl: String): String = when {
        BITRATE_SUFFIX.containsMatchIn(directUrl) -> directUrl.replace(BITRATE_SUFFIX, "_320.mp4")
        directUrl.endsWith(".mp4") -> directUrl.removeSuffix(".mp4") + "_320.mp4"
        else -> directUrl
    }
}
