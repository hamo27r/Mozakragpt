package com.mozakra.app.ui.glass

import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiquidDropletTest {
    @Test
    fun dropletCornerIsAtLeastOnePixel() {
        assertEquals(1f, dropletCorner(0f, Size(40f, 20f)), 0f)
    }

    @Test
    fun dropletCornerNeverExceedsHalfTheShortSide() {
        assertEquals(10f, dropletCorner(30f, Size(40f, 20f)), 0f)
    }

    @Test
    fun dropletCornerPreservesSmallerRequestedRadius() {
        assertEquals(6f, dropletCorner(6f, Size(40f, 20f)), 0f)
    }

    @Test
    fun presenceCanRepresentAnimationEndpoints() {
        assertTrue(DropletGeometry(
            panelCenter = androidx.compose.ui.geometry.Offset.Zero,
            panelSize = Size(40f, 20f),
            cornerRadius = 6f,
            dropCenter = androidx.compose.ui.geometry.Offset.Zero,
            dropRadius = 0f,
            neck = 1f,
            presence = 0f,
        ).presence == 0f)
        assertTrue(DropletGeometry(
            panelCenter = androidx.compose.ui.geometry.Offset.Zero,
            panelSize = Size(40f, 20f),
            cornerRadius = 6f,
            dropCenter = androidx.compose.ui.geometry.Offset.Zero,
            dropRadius = 0f,
            neck = 1f,
            presence = 1f,
        ).presence == 1f)
    }
}
