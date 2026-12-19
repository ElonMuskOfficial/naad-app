package com.naad.music.playback

import android.os.Bundle
import androidx.media3.session.SessionCommand

/**
 * The session command the app's own controller sends when the user likes a song autoplay added (the heart) or removes
 * one from Up next, so the service can tell the station (`webradio.likeSong` / `dislikeSong`), which steers what it
 * picks next. Only the app's controller is given it.
 */
internal object RadioFeedback {
    const val ACTION = "com.naad.music.RADIO_FEEDBACK"
    const val EXTRA_TRACK_ID = "trackId"
    const val EXTRA_LIKE = "like"

    val COMMAND = SessionCommand(ACTION, Bundle.EMPTY)

    fun args(trackId: String, like: Boolean) = Bundle().apply {
        putString(EXTRA_TRACK_ID, trackId)
        putBoolean(EXTRA_LIKE, like)
    }
}
