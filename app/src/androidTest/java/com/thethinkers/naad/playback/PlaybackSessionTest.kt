package com.thethinkers.naad.playback

import android.content.ComponentName
import android.os.SystemClock
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.util.concurrent.ListenableFuture
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

/**
 * Talks to the real [PlaybackService] through a [MediaController], the way the UI and system controllers do. Nothing
 * is prepared, so no network is used.
 */
@RunWith(AndroidJUnit4::class)
class PlaybackSessionTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private lateinit var controller: MediaController

    @Before
    fun connect() {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        lateinit var future: ListenableFuture<MediaController>
        instrumentation.runOnMainSync { future = MediaController.Builder(context, token).buildAsync() }
        controller = future.get(10, TimeUnit.SECONDS)
    }

    @After
    fun release() {
        instrumentation.runOnMainSync {
            controller.clearMediaItems()
            controller.release()
        }
    }

    @Test
    fun sessionDropsItemsThatAreNotSaavnTracks() {
        instrumentation.runOnMainSync {
            controller.setMediaItems(
                listOf(
                    MediaItem.Builder().setMediaId("saavn:abc").build(),
                    MediaItem.Builder().setMediaId("https://example.com/not-a-track.mp4").build(),
                    MediaItem.Builder().setMediaId("file:///sdcard/a.mp3").build(),
                ),
            )
        }

        // The controller first shows what it sent; the session's answer (the filtered list) replaces it.
        val ids = awaitQueue { it == listOf("saavn:abc") }
        assertEquals(listOf("saavn:abc"), ids)
    }

    @Test
    fun addingOnlyForeignItemsLeavesTheQueueAlone() {
        instrumentation.runOnMainSync {
            controller.setMediaItems(listOf(MediaItem.Builder().setMediaId("saavn:keep").build()))
        }
        awaitQueue { it == listOf("saavn:keep") }

        instrumentation.runOnMainSync {
            controller.addMediaItem(MediaItem.Builder().setMediaId("https://example.com/x.mp4").build())
        }

        assertEquals(listOf("saavn:keep"), awaitQueue { it == listOf("saavn:keep") })
    }

    /** Polls the controller's queue until [done] holds or 5 s pass, and returns the last queue seen. */
    private fun awaitQueue(done: (List<String>) -> Boolean): List<String> {
        val deadline = SystemClock.uptimeMillis() + 5_000
        var ids = emptyList<String>()
        while (SystemClock.uptimeMillis() < deadline) {
            SystemClock.sleep(200)
            instrumentation.runOnMainSync { ids = List(controller.mediaItemCount) { controller.getMediaItemAt(it).mediaId } }
            if (done(ids)) break
        }
        return ids
    }
}
