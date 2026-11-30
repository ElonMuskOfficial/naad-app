package com.sahaj.naad.ui.common

import com.sahaj.naad.data.SourceError
import com.sahaj.naad.data.SourceResult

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
