package com.naad.music.ui

import org.junit.Assert.assertNull
import com.naad.music.ui.designsystem.sideHeaderWidth
import androidx.compose.ui.unit.dp
import com.naad.music.ui.designsystem.collectionHasTwoColumns
import com.naad.music.ui.designsystem.heroPreferredItemWidth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveLayoutTest {

    private val spacing = 8f
    private val minSmall = 40f

    /** Material's balanced one-large/one-medium/one-small arrangement for a large item [large] dp wide. */
    private fun arrangementWidth(large: Float): Float {
        val medium = (large + minSmall) / 2f
        return large + medium + minSmall + 2 * spacing
    }

    @Test
    fun `hero keeps the phone's 236 dp large item on phones`() {
        assertEquals(236f, heroPreferredItemWidth(412.dp).value, 0.01f)
        assertEquals(236f, heroPreferredItemWidth(360.dp).value, 0.01f)
        // Up to the width where the balanced size reaches 236 dp.
        assertEquals(236f, heroPreferredItemWidth(430.dp).value, 0.01f)
    }

    @Test
    fun `hero large item on a foldable fills the width with one medium and one small item`() {
        // 700 dp window minus the 96 dp rail.
        val large = heroPreferredItemWidth(604.dp).value
        assertEquals(352f, large, 0.01f)
        assertEquals(604f, arrangementWidth(large), 0.01f)
    }

    @Test
    fun `hero large item on a tablet fills the width with one medium and one small item`() {
        // 1280 dp window minus the 96 dp rail and the Now Playing pane with its margins.
        val large = heroPreferredItemWidth(764.dp).value
        assertEquals(458.67f, large, 0.01f)
        assertEquals(764f, arrangementWidth(large), 0.01f)
    }

    @Test
    fun `hero arrangement adds up to the width at any width past the phone`() {
        for (width in listOf(431, 500, 640, 732, 900, 1200)) {
            val large = heroPreferredItemWidth(width.dp).value
            assertEquals("width $width", width.toFloat(), arrangementWidth(large), 0.01f)
        }
    }

    @Test
    fun `collection pages have two columns from a 600 dp page, the list keeping a phone width`() {
        // Tablet page between the rail and the pane: the design's 320 dp column.
        assertEquals(320f, sideHeaderWidth(764.dp)!!.value, 0.01f)
        // A phone in landscape (about 673 dp beside the rail and the camera inset): the list keeps 360 dp.
        assertEquals(313f, sideHeaderWidth(673.dp)!!.value, 0.01f)
        // At the breakpoint the column never goes below 240 dp, leaving the list 360 dp.
        assertEquals(240f, sideHeaderWidth(600.dp)!!.value, 0.01f)
        // Narrower pages (a phone in portrait, the lowest expanded window beside its pane) keep one column.
        assertNull(sideHeaderWidth(599.dp))
        assertFalse(collectionHasTwoColumns(364.dp))
        assertTrue(collectionHasTwoColumns(604.dp))
    }
}
