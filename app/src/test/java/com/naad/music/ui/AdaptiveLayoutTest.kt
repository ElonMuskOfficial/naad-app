package com.naad.music.ui

import org.junit.Assert.assertNull
import com.naad.music.ui.designsystem.sideHeaderWidth
import androidx.compose.ui.unit.dp
import com.naad.music.ui.designsystem.collectionHasTwoColumns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveLayoutTest {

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
