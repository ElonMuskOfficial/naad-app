package com.thethinkers.naad.playback

import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy

/**
 * Keeps retrying transient load errors (backoff capped at 5 s) so a dropped connection shows as buffering and resumes
 * by itself, but not a CDN that refuses the stream. Media3 retries an HTTP error status like any other I/O error, and
 * with an unlimited retry count a 403/404 from the CDN would buffer forever, never reaching [PlaybackService]'s skip.
 *
 * On the first 4xx the resolved URL is dropped from the [SaavnUriResolver] cache and the load is retried at once, so an
 * expired CDN link is fetched afresh; a second 4xx gives up and surfaces as a playback error.
 */
@UnstableApi
class StreamLoadErrorPolicy(
    private val resolver: SaavnUriResolver,
) : DefaultLoadErrorHandlingPolicy(Int.MAX_VALUE) {

    override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
        val status = httpStatus(loadErrorInfo.exception)
            ?: return super.getRetryDelayMsFor(loadErrorInfo)
        return when (cdnErrorAction(status, loadErrorInfo.errorCount)) {
            CdnErrorAction.Default -> super.getRetryDelayMsFor(loadErrorInfo)
            CdnErrorAction.RefreshAndRetry -> {
                resolver.invalidate(loadErrorInfo.loadEventInfo.dataSpec.uri)
                0L
            }
            CdnErrorAction.GiveUp -> {
                resolver.invalidate(loadErrorInfo.loadEventInfo.dataSpec.uri)
                C.TIME_UNSET
            }
        }
    }

    private fun httpStatus(error: Throwable?): Int? {
        var cause = error
        while (cause != null) {
            if (cause is HttpDataSource.InvalidResponseCodeException) return cause.responseCode
            cause = cause.cause
        }
        return null
    }
}

internal enum class CdnErrorAction { Default, RefreshAndRetry, GiveUp }

/**
 * What to do about an HTTP [status] from the CDN on the [errorCount]th failed attempt. 4xx means the link is bad
 * (expired, or the track has no stream), except 408 and 429, which are worth waiting out like a 5xx.
 */
internal fun cdnErrorAction(status: Int, errorCount: Int): CdnErrorAction = when {
    status !in 400..499 || status == 408 || status == 429 -> CdnErrorAction.Default
    errorCount <= 1 -> CdnErrorAction.RefreshAndRetry
    else -> CdnErrorAction.GiveUp
}
