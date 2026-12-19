package com.naad.music.playback

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The app's connection to [PlaybackService] across the activity starting and stopping quickly, as happens when the
 * screen goes off and on. Found on a phone: stopping before the connection finished cancelled it, and the cancelled
 * future then crashed the app from its listener.
 */
@RunWith(AndroidJUnit4::class)
class PlayerConnectionTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Test
    fun disconnectingBeforeTheConnectionFinishesDoesNotCrash_andConnectingAgainWorks() {
        val connection = PlayerConnection(context)
        repeat(5) {
            instrumentation.runOnMainSync {
                connection.connect()
                connection.disconnect()
            }
        }
        // The cancelled connections' listeners run on the main thread; an exception there would crash this process.
        instrumentation.waitForIdleSync()

        instrumentation.runOnMainSync { connection.connect() }
        val deadline = SystemClock.elapsedRealtime() + 10_000
        while (connection.player.value == null && SystemClock.elapsedRealtime() < deadline) SystemClock.sleep(50)
        assertNotNull("connects again after the cancelled attempts", connection.player.value)
        instrumentation.runOnMainSync { connection.disconnect() }
    }
}
