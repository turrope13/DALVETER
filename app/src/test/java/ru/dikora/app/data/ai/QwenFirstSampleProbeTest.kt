package ru.dikora.app.data.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QwenFirstSampleProbeTest {
    @Test fun optInCapturesOnlyTheFirstValidatedSampleBeforeAnyTextDelivery() {
        var now = 90_000_000_000L
        val probe = QwenFirstSampleProbe { now }
        var deliveries = 0
        val stream = AiResponseStream(probe) { deliveries++ }
        assertNull(probe.firstSampleNanos)

        now += 30L
        stream.recordFirstQwenSample()
        now += 70L
        stream.recordFirstQwenSample()

        assertEquals(30L, probe.firstSampleNanos)
        assertEquals(0, deliveries)
    }

    @Test fun absentSampleRemainsUnknownEvenAsTheClockAdvances() {
        var now = 90_000_000_000L
        val probe = QwenFirstSampleProbe { now }
        AiResponseStream(probe)

        now += 250L
        assertNull(probe.firstSampleNanos)
    }

    @Test fun observedSampleAtOriginIsZeroAndNotUnknown() {
        val probe = QwenFirstSampleProbe { 90_000_000_000L }
        val stream = AiResponseStream(probe)
        stream.recordFirstQwenSample()
        assertEquals(0L, probe.firstSampleNanos)
    }
}
