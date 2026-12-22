package com.naad.music.ui.common

/* Numbers, lengths and dates as every screen writes them. Pure functions, unit tested. */

/** `268` -> `4:28`, `3725` -> `1:02:05`. */
fun formatDuration(totalSec: Int): String {
    val s = totalSec.coerceAtLeast(0)
    val h = s / 3600
    val m = s % 3600 / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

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

/** "7 songs", "1 song". */
fun songCountText(count: Int): String = if (count == 1) "1 song" else "$count songs"

/** "110.8M Followers", "1 Follower" (JioSaavn's word). */
fun followersText(count: Long): String = if (count == 1L) "1 Follower" else "${formatCount(count)} Followers"

/**
 * A length as the design writes it, to the nearest minute and at least one: "33 min", "4 hr 10 min", "2 hr". Null for
 * nothing (no length known).
 */
fun totalLengthText(totalSec: Int): String? {
    if (totalSec <= 0) return null
    val minutes = ((totalSec + 30) / 60).coerceAtLeast(1)
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours == 0 -> "$minutes min"
        rest == 0 -> "$hours hr"
        else -> "$hours hr $rest min"
    }
}
