package com.thethinkers.naad.data

sealed interface SourceError {
    data object Network : SourceError
    data class Http(val code: Int) : SourceError
    /** An error reported inside a 200 body (`status: failure` or an `error` object). */
    data class Api(val code: String?, val message: String?) : SourceError
    data object BadPayload : SourceError
    /** HTTP 403/429. */
    data object Unavailable : SourceError
}

sealed interface SourceResult<out T> {
    data class Success<T>(val value: T) : SourceResult<T>
    data class Failure(val error: SourceError) : SourceResult<Nothing>
}

inline fun <T, R> SourceResult<T>.map(transform: (T) -> R): SourceResult<R> = when (this) {
    is SourceResult.Success -> SourceResult.Success(transform(value))
    is SourceResult.Failure -> this
}

/** Like [map], but the transform may itself fail (e.g. an unexpected payload shape). */
inline fun <T, R> SourceResult<T>.flatMap(transform: (T) -> SourceResult<R>): SourceResult<R> = when (this) {
    is SourceResult.Success -> transform(value)
    is SourceResult.Failure -> this
}
