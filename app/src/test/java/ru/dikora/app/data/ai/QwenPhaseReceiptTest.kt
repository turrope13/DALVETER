package ru.dikora.app.data.ai

import java.lang.reflect.Modifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class QwenPhaseReceiptTest {
    private var now = 90_000_000_000L
    private val attempt = QwenPhaseAccumulator { now }

    @Test fun firstNonEogSampleIsNotTheFirstNonblankRender() {
        now += 10L
        attempt.onRendered(hasNonblankAnswer = true) // No output token yet.
        now += 20L
        attempt.onSampledToken(isEog = false)
        attempt.onRendered(hasNonblankAnswer = false) // Empty or whitespace-only UI.
        now += 70L
        attempt.onRendered(hasNonblankAnswer = true)
        now += 5L
        attempt.onRendered(hasNonblankAnswer = true)
        val receipt = attempt.finish(QwenStop.EOG)

        assertEquals(30L, receipt.firstTokenAtNanos)
        assertEquals(100L, receipt.firstVisibleAtNanos)
        assertEquals(105L, receipt.finishedAtNanos)
    }

    @Test fun eogAndBlankOutputDoNotProduceTtftOrRate() {
        now += 100L
        attempt.onSampledToken(isEog = true)
        attempt.onRendered(hasNonblankAnswer = false)
        val receipt = attempt.finish(QwenStop.EOG)

        assertEquals(0, receipt.generatedTokens)
        assertNull(receipt.firstTokenAtNanos)
        assertNull(receipt.lastTokenAtNanos)
        assertNull(receipt.firstVisibleAtNanos)
        assertNull(receipt.decodeTokensPerSecond)
    }

    @Test fun oneNonEogTokenHasNoRateEvenAfterLongSave() {
        attempt.onSampledToken(isEog = false)
        now += 7_000_000_000L
        val receipt = attempt.finish(QwenStop.TOKEN_CAP)

        assertEquals(1, receipt.generatedTokens)
        assertEquals(0L, receipt.firstTokenAtNanos)
        assertEquals(0L, receipt.lastTokenAtNanos)
        assertNull(receipt.firstVisibleAtNanos)
        assertNull(receipt.decodeTokensPerSecond)
    }

    @Test fun rateUsesOnlyIntervalsBetweenNonEogSamples() {
        now += 4_000_000_000L
        attempt.onSampledToken(isEog = false)
        now += 500_000_000L
        attempt.onSampledToken(isEog = false)
        now += 500_000_000L
        attempt.onSampledToken(isEog = false)
        now += 2_000_000_000L
        attempt.onSampledToken(isEog = true)
        now += 5_000_000_000L
        attempt.onSampledToken(isEog = false) // Generation had already stopped.
        val receipt = attempt.finish(QwenStop.EOG)

        assertEquals(3, receipt.generatedTokens)
        assertEquals(4_000_000_000L, receipt.firstTokenAtNanos)
        assertEquals(5_000_000_000L, receipt.lastTokenAtNanos)
        assertEquals(2.0, requireNotNull(receipt.decodeTokensPerSecond), 0.000001)
    }

    @Test fun equalClockTicksDoNotInventAnInfiniteRate() {
        repeat(2) { attempt.onSampledToken(isEog = false) }
        assertNull(attempt.finish(QwenStop.TOKEN_CAP).decodeTokensPerSecond)
    }

    @Test fun measuredDurationsExcludeUninstrumentedGaps() {
        val phases = listOf(QwenPhase.WAIT, QwenPhase.LOAD, QwenPhase.CONTEXT,
            QwenPhase.TOKENIZE, QwenPhase.PREFILL, QwenPhase.SAVE)
        phases.forEachIndexed { index, phase ->
            now += 100L // Uninstrumented work is not part of this phase.
            attempt.begin(phase)
            now += index + 1L
            attempt.end(phase)
        }
        attempt.onInputTokenCount(12)
        val receipt = attempt.finish(QwenStop.EOG)

        assertEquals(listOf(1L, 2L, 3L, 4L, 5L, 6L), listOf(receipt.waitNanos,
            receipt.loadNanos, receipt.contextNanos, receipt.tokenizeNanos,
            receipt.prefillNanos, receipt.saveNanos))
        assertEquals(12, receipt.inputTokens)
        assertEquals(621L, receipt.finishedAtNanos)
    }

    @Test fun unfinishedAndUnobservedPhasesAreUnknownNotZero() {
        attempt.end(QwenPhase.LOAD) // Unpaired end cannot fabricate a start.
        attempt.begin(QwenPhase.CONTEXT)
        attempt.begin(QwenPhase.WAIT)
        attempt.end(QwenPhase.WAIT)
        val receipt = attempt.finish(QwenStop.ERROR)

        assertNull(receipt.loadNanos)
        assertNull(receipt.contextNanos)
        assertNull(receipt.saveNanos)
        assertNull(receipt.inputTokens)
        assertEquals(0L, receipt.waitNanos)
    }

    @Test fun terminalReasonIsExplicitAndLateCallbacksCannotRewriteIt() {
        for (reason in listOf(QwenStop.CANCELLED, QwenStop.ERROR, QwenStop.TOKEN_CAP, QwenStop.EOG)) {
            val current = QwenPhaseAccumulator { now }
            val receipt = current.finish(reason)
            now += 1_000L
            current.onSampledToken(isEog = false)
            current.onRendered(hasNonblankAnswer = true)
            current.onInputTokenCount(99)
            current.begin(QwenPhase.SAVE)
            current.end(QwenPhase.SAVE)
            assertSame(receipt, current.finish(QwenStop.ERROR))
            assertEquals(reason, receipt.stop)
            assertEquals(0, receipt.generatedTokens)
            assertNull(receipt.firstVisibleAtNanos)
            assertNull(receipt.inputTokens)
            assertNull(receipt.saveNanos)
        }
    }

    @Test fun storedReceiptSchemaAllowsOnlyTimingCountsAndFixedStopType() {
        val nanos = Long::class.javaObjectType
        val fields = QwenPhaseReceipt::class.java.declaredFields
            .filterNot { Modifier.isStatic(it.modifiers) }.associate { it.name to it.type }
        assertEquals(mapOf(
            "waitNanos" to nanos, "loadNanos" to nanos, "contextNanos" to nanos,
            "tokenizeNanos" to nanos, "prefillNanos" to nanos, "saveNanos" to nanos,
            "inputTokens" to Int::class.javaObjectType, "generatedTokens" to Int::class.java,
            "firstTokenAtNanos" to nanos, "lastTokenAtNanos" to nanos, "firstVisibleAtNanos" to nanos,
            "finishedAtNanos" to Long::class.java, "stop" to QwenStop::class.java
        ), fields)
    }
}
