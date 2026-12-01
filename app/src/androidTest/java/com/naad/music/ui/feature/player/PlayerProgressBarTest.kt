package com.naad.music.ui.feature.player

import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.percentOffset
import androidx.compose.ui.test.performTouchInput
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/** The full player's seek bar against a fake 100-second song that records the seeks it is asked for. */
@RunWith(AndroidJUnit4::class)
class PlayerProgressBarTest {
    @get:Rule
    val compose = createComposeRule()

    private class FakePlayer : SimpleBasePlayer(Looper.getMainLooper()) {
        val seeks = mutableListOf<Long>()

        override fun getState(): State = State.Builder()
            .setAvailableCommands(
                Player.Commands.Builder()
                    .addAll(COMMAND_GET_CURRENT_MEDIA_ITEM, COMMAND_GET_TIMELINE, COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
                    .build(),
            )
            .setPlaylist(listOf(MediaItemData.Builder("song").setDurationUs(100_000_000L).build()))
            .setPlaybackState(STATE_READY)
            .setContentPositionMs(0)
            .build()

        override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> {
            seeks += positionMs
            return Futures.immediateVoidFuture()
        }
    }

    private fun newPlayer(): FakePlayer {
        lateinit var player: FakePlayer
        compose.runOnUiThread { player = FakePlayer() }
        return player
    }

    /** True when [actualMs] is within a second of [expectedMs] (pixel rounding). */
    private fun near(expectedMs: Long, actualMs: Long?) = actualMs != null && abs(actualMs - expectedMs) <= 1_000

    @Test
    fun tapSeeksToWhereItWasTapped() {
        val player = newPlayer()
        compose.setContent { PlayerProgressBar(player, Modifier.testTag(BAR)) }

        compose.onNodeWithTag(BAR).performTouchInput { click(percentOffset(0.75f, 0.5f)) }

        compose.runOnIdle { assertTrue("seeks: ${player.seeks}", near(75_000, player.seeks.singleOrNull())) }
    }

    @Test
    fun dragSeeksOnlyWhenTheFingerLifts() {
        val player = newPlayer()
        compose.setContent { PlayerProgressBar(player, Modifier.testTag(BAR)) }

        compose.onNodeWithTag(BAR).performTouchInput {
            down(percentOffset(0.2f, 0.5f))
            moveTo(percentOffset(0.6f, 0.5f))
        }
        compose.runOnIdle { assertEquals(emptyList<Long>(), player.seeks) }

        compose.onNodeWithTag(BAR).performTouchInput { up() }
        compose.runOnIdle { assertTrue("seeks: ${player.seeks}", near(60_000, player.seeks.singleOrNull())) }
    }

    /**
     * What happens after the app comes back from the background: it reconnects, which is a new player. The bar has to
     * be used once before the swap, as it would be in real use: Compose only starts the touch handler on the first
     * touch, so a handler that was never started can't hold on to the old player (that version of this test passed
     * even with the bug in place).
     */
    @Test
    fun aSeekAfterThePlayerIsReplacedGoesToTheNewPlayer() {
        val oldPlayer = newPlayer()
        val newPlayer = newPlayer()
        var current: Player? by mutableStateOf(oldPlayer)
        compose.setContent { PlayerProgressBar(current, Modifier.testTag(BAR)) }
        compose.onNodeWithTag(BAR).performTouchInput { click(percentOffset(0.25f, 0.5f)) }
        compose.runOnIdle { assertTrue("seeks: ${oldPlayer.seeks}", near(25_000, oldPlayer.seeks.singleOrNull())) }

        compose.runOnIdle { current = newPlayer }
        compose.onNodeWithTag(BAR).performTouchInput { click(percentOffset(0.5f, 0.5f)) }

        compose.runOnIdle {
            assertEquals("the released player must not be asked to seek again", 1, oldPlayer.seeks.size)
            assertTrue("seeks: ${newPlayer.seeks}", near(50_000, newPlayer.seeks.singleOrNull()))
        }
    }

    private companion object {
        const val BAR = "seek-bar"
    }
}
