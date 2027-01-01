package ru.dikora.app.ui.map

import org.junit.Assert.assertEquals
import org.junit.Test

class M001CameraTest {
    @Test fun simultaneousPanZoomAndRotationKeepTheTouchedPoint() {
        var camera = OverviewCamera.Home
        for ((w, h) in listOf(320 to 160, 800 to 400, 321 to 161)) {
            val x = w * 0.6f
            val y = h * 0.45f
            val image = overviewImageFraction(camera, x / w, y / h)
            camera = overviewGesture(camera, w, h, x, y, 9f, -5f, 2f)
            val actual = overviewViewportFraction(camera, image.first, image.second)
            assertEquals(x + 9f, w * actual.first, 0.001f)
            assertEquals(y - 5f, h * actual.second, 0.001f)
        }
        assertEquals(4f, camera.scale, 0f)
        assertEquals(camera, overviewGesture(camera, 0, 100, 0f, 0f, 1f, 0f, 2f))
        assertEquals(camera, overviewGesture(camera, 100, 100, 0f, 0f, 1f, 0f, Float.NaN))
    }
}
