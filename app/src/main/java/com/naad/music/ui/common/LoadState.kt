package com.naad.music.ui.common

import com.naad.music.data.SourceError
import com.naad.music.data.SourceResult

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

/** `215189082` -> `215M plays`, `12345` -> `12.3K plays`, `1` -> `1 play`. */
fun formatPlayCount(count: Long): String = if (count == 1L) "1 play" else "${formatCount(count)} plays"

/** `96769024` -> `96.7M`, `266950` -> `266.9K`, `12000` -> `12K`, `999` -> `999`: one decimal, cut (never rounded up). */
fun formatCount(count: Long): String {
    fun cut(unit: Long, suffix: String): String {
        val tenths = count * 10 / unit
        return if (tenths % 10 == 0L) "${tenths / 10}$suffix" else "${tenths / 10}.${tenths % 10}$suffix"
    }
    return when {
        count >= 1_000_000_000 -> cut(1_000_000_000, "B")
        count >= 1_000_000 -> cut(1_000_000, "M")
        count >= 1_000 -> cut(1_000, "K")
        else -> count.coerceAtLeast(0).toString()
    }
}

private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

/** `2022-10-06` -> `Released 6 Oct 2022`; a bare year -> `Released 2022`; anything else is shown as it came. */
fun formatReleaseDate(date: String): String = "Released ${formatDate(date)}"

/** `2022-10-06` -> `6 Oct 2022`; a bare year, or anything else, is shown as it came. */
fun formatDate(date: String): String {
    val parts = date.trim().split('-')
    val day = parts.getOrNull(2)?.toIntOrNull()
    val month = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..12 }
    return when {
        parts.size == 3 && day != null && month != null -> "$day ${MONTHS[month - 1]} ${parts[0]}"
        else -> date.trim()
    }
}
