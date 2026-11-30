package com.thethinkers.naad.ui.common

import com.thethinkers.naad.data.SourceError
import com.thethinkers.naad.data.SourceResult

/** What a screen that loads one thing from the network is showing. Empty is the screen's own call. */
sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data class Failed(val error: SourceError) : LoadState<Nothing>
    data class Loaded<T>(val value: T) : LoadState<T>
}

fun <T> SourceResult<T>.toLoadState(): LoadState<T> = when (this) {
    is SourceResult.Success -> LoadState.Loaded(value)
    is SourceResult.Failure -> LoadState.Failed(error)
}

fun SourceError.userMessage(): String = when (this) {
    SourceError.Network -> "No connection. Check your network and try again."
    SourceError.Unavailable -> "JioSaavn is unavailable right now."
    is SourceError.Http, is SourceError.Api, SourceError.BadPayload -> "Something went wrong loading this."
}

/** `268` -> `4:28`, `3725` -> `1:02:05`. */
fun formatDuration(totalSec: Int): String {
    val s = totalSec.coerceAtLeast(0)
    val h = s / 3600
    val m = s % 3600 / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}
