package com.thethinkers.naad.playback

/**
 * How the service tells the UI that a song couldn't be played. The service skips ahead within the
 * same player callback, so the controller never sees the error state itself; the message travels in
 * the session extras instead, with a sequence number so each failure is a change the controller can
 * tell apart from extras it already had (see [PlayerConnection]).
 */
internal object PlaybackErrors {
    const val EXTRA_MESSAGE = "naad.playbackError"
    const val EXTRA_SEQ = "naad.playbackErrorSeq"

    fun message(title: String?, hasNext: Boolean): String {
        val subject = if (title.isNullOrBlank()) "that song" else "“$title”"
        return "Couldn't play $subject" + if (hasNext) ", skipping to the next one." else "."
    }
}
