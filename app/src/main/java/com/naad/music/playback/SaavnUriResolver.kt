package com.naad.music.playback

import android.net.Uri
import android.util.LruCache
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.ResolvingDataSource
import com.naad.music.data.SourceError
import com.naad.music.data.SourceResult
import com.naad.music.data.jiosaavn.JioSaavnClient
import kotlinx.coroutines.runBlocking
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InterruptedIOException

/**
 * Resolves `saavn:<id>` URIs to a CDN URL at the moment ExoPlayer opens the data source, so queue items stay valid
 * even if CDN URLs expire. The bitrate comes from [quality]: the user's choice for the network, or lower for a song
 * whose file at that bitrate is missing. Runs on
 * ExoPlayer's loader thread, which is why blocking here is fine. Other URIs pass through untouched.
 */
@UnstableApi
class SaavnUriResolver(
    private val client: JioSaavnClient,
    private val cache: ExpiringCache<String, Uri> = ExpiringCache(ttlMs = 5 * 60_000L),
    private val quality: StreamQuality = StreamQuality(),
) : ResolvingDataSource.Resolver {
    /** The bitrate each song is open at: the one playing, and the next one being buffered. */
    private val openKbps = LruCache<String, Int>(8)

    override fun resolveDataSpec(dataSpec: DataSpec): DataSpec {
        if (dataSpec.uri.scheme != SCHEME) return dataSpec
        val trackId = dataSpec.uri.toString()
        // A song opened partway (a seek, a retry) must go on in the file it started in: another bitrate is another file,
        // where the same byte is a different moment. So a new quality applies from the next song.
        val kbps = (if (dataSpec.position > 0) openKbps[trackId] else null) ?: quality.kbpsFor(trackId)
        openKbps.put(trackId, kbps)
        val link = linkKey(trackId, kbps)
        return dataSpec.withUri(cache.get(link) ?: resolve(trackId, kbps).also { cache.put(link, it) })
    }

    /** Forgets the CDN URL resolved for [uri] (a `saavn:` URI), so the next open asks the API again. */
    fun invalidate(uri: Uri) {
        val trackId = uri.toString()
        openKbps[trackId]?.let { cache.remove(linkKey(trackId, it)) }
    }

    /**
     * The CDN has no file at the current bitrate for [uri]: use the next lower bitrate on the next open. False when there
     * is no lower bitrate left (or [uri] isn't a `saavn:` URI).
     */
    fun stepDown(uri: Uri): Boolean = uri.scheme == SCHEME && quality.stepDown(uri.toString())

    private fun linkKey(trackId: String, kbps: Int) = "$trackId@$kbps"

    private fun resolve(trackId: String, kbps: Int): Uri {
        val result = try {
            runBlocking { client.resolveStream(trackId, kbps) }
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw InterruptedIOException("Interrupted while resolving $trackId")
        }
        return when (result) {
            is SourceResult.Success -> result.value
            is SourceResult.Failure -> throw streamFailure(trackId, result.error)
        }
    }

    private companion object {
        const val SCHEME = "saavn"
    }
}

/**
 * How a failed resolve is reported to ExoPlayer. Its load-error policy retries a plain [IOException]
 * (network trouble, 5xx, rate limiting) and gives up on a [FileNotFoundException] (the track has no
 * stream, or the API said no), so the first keeps buffering until the network is back and the
 * second surfaces as a playback error instead of retrying forever.
 */
internal fun streamFailure(trackId: String, error: SourceError): IOException {
    val message = "Could not resolve $trackId: $error"
    return when (error) {
        SourceError.Network, SourceError.Unavailable -> IOException(message)
        is SourceError.Http -> if (error.code >= 500) IOException(message) else FileNotFoundException(message)
        is SourceError.Api, SourceError.BadPayload -> FileNotFoundException(message)
    }
}
