package com.thethinkers.naad.playback

import android.net.Uri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.ResolvingDataSource
import com.thethinkers.naad.data.SourceError
import com.thethinkers.naad.data.SourceResult
import com.thethinkers.naad.data.jiosaavn.JioSaavnClient
import kotlinx.coroutines.runBlocking
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InterruptedIOException

/**
 * Resolves `saavn:<id>` URIs to the 320 kbps CDN URL at the moment ExoPlayer opens the data source, so
 * queue items stay valid even if CDN URLs expire. Runs on ExoPlayer's loader
 * thread, which is why blocking here is fine. Other URIs pass through untouched.
 */
@UnstableApi
class SaavnUriResolver(
    private val client: JioSaavnClient,
    private val cache: ExpiringCache<String, Uri> = ExpiringCache(ttlMs = 5 * 60_000L),
) : ResolvingDataSource.Resolver {

    override fun resolveDataSpec(dataSpec: DataSpec): DataSpec {
        if (dataSpec.uri.scheme != SCHEME) return dataSpec
        val trackId = dataSpec.uri.toString()
        val resolved = cache.get(trackId) ?: resolve(trackId).also { cache.put(trackId, it) }
        return dataSpec.withUri(resolved)
    }

    /** Forgets the CDN URL resolved for [uri] (a `saavn:` URI), so the next open asks the API again. */
    fun invalidate(uri: Uri) {
        if (uri.scheme == SCHEME) cache.remove(uri.toString())
    }

    private fun resolve(trackId: String): Uri {
        val result = try {
            runBlocking { client.resolveStream(trackId) }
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
