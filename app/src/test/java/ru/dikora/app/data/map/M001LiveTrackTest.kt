package ru.dikora.app.data.map

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.PlaceCoordinates

class M001LiveTrackTest {
    private fun fix(lon: Double, seconds: Long) =
        PersonalTrackFix(PlaceCoordinates(66.0, lon), seconds * 1_000_000_000L, 5f)

    @Test fun liveFixChecksSpeedWithLongitudeWrapAndGaps() {
        val first = fix(179.999, 1)
        assertFalse(implausibleLiveLeg(first, fix(-179.999, 11)))
        assertTrue(implausibleLiveLeg(first, fix(160.0, 11)))
        assertFalse(implausibleLiveLeg(first, fix(160.0, 62)))
        assertFalse(implausibleLiveLeg(null, first))
    }

    @Test fun pauseDoesNotJoinSegments() {
        val recorder = PersonalTrackRecorder()
        recorder.observe(fix(10.0, 1), 1_000_000_000L)
        recorder.pause()
        assertEquals(PersonalTrackDecision.PAUSED, recorder.observe(fix(11.0, 9), 9_000_000_000L))
        recorder.resume()
        recorder.observe(fix(15.0, 21), 21_000_000_000L)
        assertEquals(listOf(1, 1), recorder.snapshot().segments.map { it.size })
        assertEquals(0.0, recorder.snapshot().estimatedMeters, 0.0)
    }
}
