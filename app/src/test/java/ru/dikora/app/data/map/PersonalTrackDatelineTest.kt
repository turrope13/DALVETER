package ru.dikora.app.data.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.dikora.app.data.PlaceCoordinates

class PersonalTrackDatelineTest {
    @Test fun chukotkaHopUsesTheShortPacificArc() {
        val recorder = PersonalTrackRecorder()
        val east = PersonalTrackFix(PlaceCoordinates(66.0, 179.4), 10_000_000_000L, 5f)
        val west = PersonalTrackFix(PlaceCoordinates(66.0, -179.4), 16_000_000_000L, 5f)
        assertEquals(PersonalTrackDecision.RECORDED, recorder.observe(east, east.elapsedNanos))
        assertEquals(PersonalTrackDecision.RECORDED, recorder.observe(west, west.elapsedNanos))
        val meters = recorder.snapshot().estimatedMeters
        assertTrue(meters in 1_000.0..200_000.0)
        assertEquals(2, recorder.snapshot().pointCount)
    }
}
