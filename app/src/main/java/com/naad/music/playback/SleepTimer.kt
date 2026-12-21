package com.naad.music.playback

import android.os.Bundle
import androidx.media3.session.SessionCommand

/** The Sleep Timer's choices in minutes, as in JioSaavn's sheet: 15, 30, 45 and 60 minutes, and 2 hours. */
val SLEEP_TIMER_CHOICES = listOf(15, 30, 45, 60, 120)

/** A running sleep timer as the UI sees it: what was chosen and when it ends, on the `elapsedRealtime` clock. */
data class SleepTimerState(val minutes: Int, val endsAtElapsedMs: Long) {
    fun remainingMs(nowElapsedMs: Long): Long = (endsAtElapsedMs - nowElapsedMs).coerceAtLeast(0)
}

/**
 * The countdown, without any clock or thread of its own: the caller passes the time in (`SystemClock.elapsedRealtime`,
 * which keeps counting while the phone sleeps), so it is plain to test. Owned by [PlaybackService], which pauses the
 * player when it is due.
 */
internal class SleepTimer {
    var state: SleepTimerState? = null
        private set

    fun start(minutes: Int, nowElapsedMs: Long) {
        require(minutes > 0) { "minutes must be positive" }
        state = SleepTimerState(minutes, nowElapsedMs + minutes * 60_000L)
    }

    fun cancel() {
        state = null
    }

    /** How long until it is due; null when no timer is set. */
    fun remainingMs(nowElapsedMs: Long): Long? = state?.remainingMs(nowElapsedMs)

    /** True once a set timer has run out. */
    fun isDue(nowElapsedMs: Long): Boolean = remainingMs(nowElapsedMs) == 0L
}

/**
 * The session command the app's controller sends to set the timer ([EXTRA_MINUTES], 0 turns it off), and the session
 * extras the service publishes it back in, so every screen shows the same countdown and it survives the UI closing.
 */
internal object SleepTimerCommand {
    const val ACTION = "com.naad.music.SLEEP_TIMER"
    const val EXTRA_MINUTES = "minutes"

    /** Session extras: the chosen minutes and the end time; absent when no timer is set. */
    const val EXTRA_STATE_MINUTES = "sleepTimerMinutes"
    const val EXTRA_STATE_ENDS_AT = "sleepTimerEndsAt"

    val COMMAND = SessionCommand(ACTION, Bundle.EMPTY)

    fun args(minutes: Int) = Bundle().apply { putInt(EXTRA_MINUTES, minutes) }

    fun write(extras: Bundle, state: SleepTimerState?) {
        if (state == null) {
            extras.remove(EXTRA_STATE_MINUTES)
            extras.remove(EXTRA_STATE_ENDS_AT)
        } else {
            extras.putInt(EXTRA_STATE_MINUTES, state.minutes)
            extras.putLong(EXTRA_STATE_ENDS_AT, state.endsAtElapsedMs)
        }
    }

    fun read(extras: Bundle): SleepTimerState? {
        if (!extras.containsKey(EXTRA_STATE_ENDS_AT)) return null
        return SleepTimerState(extras.getInt(EXTRA_STATE_MINUTES), extras.getLong(EXTRA_STATE_ENDS_AT))
    }
}

/** `15` -> `15 minutes`, `120` -> `2 hours` (JioSaavn's "%1$d minutes" / "%1$d hours"). */
fun sleepTimerLabel(minutes: Int): String = when {
    minutes % 60 == 0 && minutes > 60 -> "${minutes / 60} hours"
    else -> "$minutes minutes"
}

/** The time left, rounded up to the second: `1:05:09 left`, `29:59 left`, `0:01 left`. */
fun sleepTimerRemainingText(remainingMs: Long): String {
    val totalSec = (remainingMs.coerceAtLeast(0) + 999) / 1000
    val h = totalSec / 3600
    val m = totalSec % 3600 / 60
    val s = totalSec % 60
    val time = if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    return "$time left"
}
