package ru.dikora.app.data.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.dikora.app.data.PlaceCoordinates

class MapViewportRecordTest {
    @Test fun outOfRangeAndUnderflowDoNotRestoreAsValidCameraPositions() {
        val camera = MapViewport(PlaceCoordinates(55.0, 37.0), 12, 0f)
        val record = requireNotNull(MapViewportRecord.encode("test", camera))
        assertNull(MapViewportRecord.decode("test", record + ("viewport.test.lat" to "90.00000000000000001")))
        assertNull(MapViewportRecord.decode("test", record + ("viewport.test.lon" to "-180.00000000000000001")))
        assertNull(MapViewportRecord.decode("test", record + ("viewport.test.lat" to "1e-400")))
    }

    @Test fun storedScientificNotationAndSignedZeroRemainCompatible() {
        val camera = MapViewport(PlaceCoordinates(Double.MIN_VALUE, -0.0), 12, 0f)
        val record = requireNotNull(MapViewportRecord.encode("test", camera))
        val restored = requireNotNull(MapViewportRecord.decode("test", record))
        assertEquals(camera, restored)
        assertEquals(camera.center.longitude.toRawBits(), restored.center.longitude.toRawBits())
    }
}
