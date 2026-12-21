package com.naad.music.playback

import com.naad.music.model.Track

/*
 * JioSaavn's "Explicit content" setting: "Turn this ON to skip Explicit Content." With it on, songs JioSaavn marks
 * explicit (`Track.explicit`) are left out of everything that gets queued: lists played from any screen and song actions
 * ([PlayerConnection]), the songs autoplay adds (`AutoplayRadio`), and the queue restored at launch or already playing
 * when the switch is turned on (`PlaybackService`).
 */

/** JioSaavn's message when the user picks a song the setting skips. */
const val EXPLICIT_SKIPPED_MESSAGE = "This content is explicit."

/** What to queue when a list is played: the songs and the index to start at. */
internal data class PlayableList(val tracks: List<Track>, val startIndex: Int)

/**
 * [tracks] played from [startIndex], without the explicit songs when [skip] is on. Playback starts at the chosen song,
 * or, if that one is skipped, at the next song that isn't (else the last one before it). Null when nothing is left.
 */
internal fun playableList(tracks: List<Track>, startIndex: Int, skip: Boolean): PlayableList? {
    if (tracks.isEmpty()) return null
    val start = startIndex.coerceIn(tracks.indices)
    if (!skip) return PlayableList(tracks, start)
    val kept = tracks.filterNot { it.explicit }
    if (kept.isEmpty()) return null
    // Kept songs before the chosen one: the chosen song (or the next kept one) lands at that index.
    val keptBefore = tracks.subList(0, start).count { !it.explicit }
    return PlayableList(kept, keptBefore.coerceAtMost(kept.lastIndex))
}

/** The queue indices to remove so no explicit song is left, last first (so removing them in order keeps the rest valid). */
internal fun explicitIndicesToRemove(explicit: List<Boolean>): List<Int> = explicit.indices.filter { explicit[it] }.reversed()
