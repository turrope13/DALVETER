package ru.dikora.app.ui.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverviewCameraTest {
    @Test fun homeCannotPanIntoABlankEdge() {
        val moved = overviewPanned(OverviewCamera.Home, 0.4f, -0.4f)
        assertTrue(moved.isHome())
        assertCovered(moved)
    }

    @Test fun zoomKeepsTheAnchorAndPanStaysCovered() {
        val zoomed = overviewZoomed(OverviewCamera.Home, 2f)
        assertEquals(2f, zoomed.scale, 0.001f)
        assertEquals(0.5f, zoomed.focusX, 0.001f)
        val west = overviewPanned(zoomed, 0.2f, 0f)
        assertEquals(0.4f, west.focusX, 0.001f)
        assertCovered(west)
        val pinned = overviewPanned(west, 5f, 5f)
        assertEquals(0.25f, pinned.focusX, 0.001f)
        assertEquals(0.25f, pinned.focusY, 0.001f)
        assertCovered(pinned)
    }

    @Test fun zoomAroundACornerKeepsThatImagePoint() {
        val zoomed = overviewZoomed(OverviewCamera.Home, 2f, anchorX = 0f, anchorY = 1f)
        val (imageX, imageY) = overviewImageFraction(zoomed, 0f, 1f)
        assertEquals(0f, imageX, 0.02f)
        assertEquals(1f, imageY, 0.02f)
        assertCovered(zoomed)
    }

    @Test fun rejectedInputDoesNotMoveTheFrame() {
        assertEquals(OverviewCamera.Home, overviewZoomed(OverviewCamera.Home, 0f))
        assertEquals(OverviewCamera.Home, overviewZoomed(OverviewCamera.Home, Float.NaN))
        val moved = overviewPanned(overviewZoomed(OverviewCamera.Home, 2f), 0.2f, 0.2f)
        assertEquals(moved, overviewZoomed(moved, 2f, anchorX = Float.NaN))
        assertEquals(moved, overviewZoomed(moved, 2f, anchorY = Float.POSITIVE_INFINITY))
        assertTrue(overviewCamera(Float.NaN, Float.NaN, Float.POSITIVE_INFINITY).isHome())
        assertEquals("1", overviewFrameLabel(1f))
        assertEquals("2", overviewFrameLabel(2.01f))
        assertEquals("1.5", overviewFrameLabel(1.5f))
    }

    @Test fun westernPointLeavesTheFrameWhenTheCenterIsEnlarged() {
        val imageX = (39.0 - 15.0) / 186.0
        val imageY = (86.0 - 56.0) / 47.0
        val home = overviewViewportFraction(OverviewCamera.Home, imageX.toFloat(), imageY.toFloat())
        assertTrue(home.first in 0f..1f && home.second in 0f..1f)
        val zoomed = overviewViewportFraction(overviewZoomed(OverviewCamera.Home, 2f), imageX.toFloat(), imageY.toFloat())
        assertFalse(zoomed.first in 0f..1f && zoomed.second in 0f..1f)
    }

    private fun assertCovered(camera: OverviewCamera) {
        listOf(0f, 1f).forEach { x ->
            listOf(0f, 1f).forEach { y ->
                val (imageX, imageY) = overviewImageFraction(camera, x, y)
                assertTrue("blank edge $x,$y -> $imageX,$imageY", imageX in 0f..1f && imageY in 0f..1f)
            }
        }
    }
}
