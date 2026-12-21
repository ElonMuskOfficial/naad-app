package com.naad.music.ui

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
    fun `collection pages have two columns only at expanded width with room for both`() {
        // Tablet: 1280 dp window, page between the rail and the pane.
        assertTrue(collectionHasTwoColumns(windowIsExpanded = true, pageWidth = 764.dp))
        // The lowest expanded window (840 dp) leaves the page too narrow beside the rail and the pane.
        assertFalse(collectionHasTwoColumns(windowIsExpanded = true, pageWidth = 364.dp))
        // Medium width (foldable, landscape phone) keeps one column whatever the page's width.
        assertFalse(collectionHasTwoColumns(windowIsExpanded = false, pageWidth = 704.dp))
        // The 320 dp header column plus a 360 dp list.
        assertTrue(collectionHasTwoColumns(windowIsExpanded = true, pageWidth = 680.dp))
        assertFalse(collectionHasTwoColumns(windowIsExpanded = true, pageWidth = 679.dp))
    }
}
