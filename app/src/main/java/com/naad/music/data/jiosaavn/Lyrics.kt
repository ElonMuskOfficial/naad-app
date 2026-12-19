package com.naad.music.data.jiosaavn

import com.naad.music.model.LyricLine

/** `[mm:ss]`, `[mm:ss.x]`, `[mm:ss.xx]` or `[mm:ss.xxx]` (also with `:` before the fraction). */
private val TIMESTAMP = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")

/**
 * Parses time-synced lyrics in LRC form, as JioSaavn's `subtitles_cdn_uri` serves them: lines like
 * `[00:10.98] Tere bina…`, possibly with several timestamps for a repeated line. Tag lines (`[ar:…]`) and lines with no
 * text are dropped. Lines come back in time order; text is trimmed and HTML entities decoded.
 */
fun parseLrc(text: String): List<LyricLine> = text.lineSequence().flatMap { raw ->
    val line = raw.trim()
    val stamps = mutableListOf<Long>()
    var rest = line
    while (true) {
        val match = TIMESTAMP.matchAt(rest, 0) ?: break
        val (min, sec, frac) = match.destructured
        stamps += min.toLong() * 60_000 + sec.toLong() * 1_000 + fractionMs(frac)
        rest = rest.substring(match.range.last + 1)
    }
    val lyric = decodeHtmlEntities(rest).trim()
    if (stamps.isEmpty() || lyric.isEmpty()) emptySequence() else stamps.asSequence().map { LyricLine(it, lyric) }
}.sortedBy { it.startMs }.toList()

/** "9" is 900 ms, "98" is 980 ms, "985" is 985 ms. */
private fun fractionMs(frac: String): Long = when (frac.length) {
    0 -> 0
    1 -> frac.toLong() * 100
    2 -> frac.toLong() * 10
    else -> frac.toLong()
}

/** Plain lyrics (`lyrics_cdn_uri`): one line per line of text, untimed, blank lines kept out. */
fun parsePlainLyrics(text: String): List<LyricLine> =
    text.replace(Regex("(?i)<br\\s*/?>"), "\n").lineSequence()
        .map { decodeHtmlEntities(it).trim() }
        .filter { it.isNotEmpty() }
        .map { LyricLine(startMs = null, text = it) }
        .toList()

/** The line playing at [positionMs]: the last one that has started, or -1 before the first (or for untimed lyrics). */
fun currentLyricIndex(lines: List<LyricLine>, positionMs: Long): Int {
    var current = -1
    for ((index, line) in lines.withIndex()) {
        val start = line.startMs ?: return -1
        if (start > positionMs) break
        current = index
    }
    return current
}
