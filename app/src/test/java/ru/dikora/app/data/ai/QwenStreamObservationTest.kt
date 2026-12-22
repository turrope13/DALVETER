package ru.dikora.app.data.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class QwenStreamObservationTest {
    private var now = 90_000_000_000L
    private val observation = QwenStreamObservation { now }

    @Test fun fragmentedCyrillicRecordsOnlyTheFirstNonemptyDecoderOutput() {
        val decoder = Utf8TokenDecoder()
        val bytes = "Щ".encodeToByteArray()
        assertEquals(2, bytes.size)

        now += 10L
        observation.onSampledToken(isEog = false)
        val firstPiece = decoder.append(bytes.copyOfRange(0, 1))
        assertEquals("", firstPiece)
        now += 5L
        observation.onDecodedChunk(firstPiece.isNotEmpty())

        now += 5L
        observation.onSampledToken(isEog = false)
        val secondPiece = decoder.append(bytes.copyOfRange(1, 2))
        assertEquals("Щ", secondPiece)
        now += 10L
        observation.onDecodedChunk(secondPiece.isNotEmpty())
        now += 10L
        observation.onSampledToken(isEog = false)
        observation.onDecodedChunk(decoder.append("а".encodeToByteArray()).isNotEmpty())

        val receipt = observation.finish(QwenStop.TOKEN_CAP)
        assertEquals(10L, receipt.phases.firstTokenAtNanos)
        assertEquals(30L, receipt.firstNonemptyDecodedChunkAtNanos)
        assertEquals(3, receipt.phases.generatedTokens)
        assertNull(receipt.phases.firstVisibleAtNanos)
    }

    @Test fun aSampleWithoutDecodedOutputCreatesNoDecodedOrRenderStamp() {
        val decoder = Utf8TokenDecoder()
        observation.onSampledToken(isEog = false)
        observation.onDecodedChunk(decoder.append(byteArrayOf(0xD0.toByte())).isNotEmpty())
        val receipt = observation.finish(QwenStop.CANCELLED)
        assertEquals(1, receipt.phases.generatedTokens)
        assertNull(receipt.firstNonemptyDecodedChunkAtNanos)
        assertNull(receipt.phases.firstVisibleAtNanos)
    }

    @Test fun eogAndUnbackedDecodeNotificationsInventNeitherSamplesNorOutput() {
        observation.onDecodedChunk(hasNonemptyOutput = true)
        observation.onSampledToken(isEog = true)
        observation.onSampledToken(isEog = false)
        observation.onDecodedChunk(hasNonemptyOutput = true)
        val receipt = observation.finish(QwenStop.EOG)
        assertEquals(0, receipt.phases.generatedTokens)
        assertNull(receipt.phases.firstTokenAtNanos)
        assertNull(receipt.firstNonemptyDecodedChunkAtNanos)
        assertNull(receipt.phases.firstVisibleAtNanos)
    }

    @Test fun replacementOnDecoderDrainIsOutputButNotProofOfValidUtf8OrRender() {
        val decoder = Utf8TokenDecoder()
        observation.onSampledToken(isEog = false)
        observation.onDecodedChunk(decoder.append(byteArrayOf(0xD0.toByte())).isNotEmpty())
        now += 5L
        observation.onSampledToken(isEog = true)
        now += 10L
        val drain = decoder.finish()
        assertEquals("\uFFFD", drain)
        observation.onDecodedChunk(drain.isNotEmpty())
        val receipt = observation.finish(QwenStop.EOG)
        assertEquals(1, receipt.phases.generatedTokens)
        assertEquals(15L, receipt.firstNonemptyDecodedChunkAtNanos)
        assertNull(receipt.phases.firstVisibleAtNanos)
    }

    @Test fun phaseAndDecodedStampsShareOneMonotonicOrigin() {
        var clock = 7_000L
        val attempt = QwenStreamObservation { clock++ }
        attempt.onSampledToken(isEog = false)
        attempt.onDecodedChunk(hasNonemptyOutput = true)
        val receipt = attempt.finish(QwenStop.TOKEN_CAP)
        assertEquals(1L, receipt.phases.firstTokenAtNanos)
        assertEquals(2L, receipt.firstNonemptyDecodedChunkAtNanos)
        assertEquals(3L, receipt.phases.finishedAtNanos)
    }

    @Test fun lateSignalsCannotRetroactivelyChangeACancelledReceipt() {
        val receipt = observation.finish(QwenStop.CANCELLED)
        now += 1_000L
        observation.onSampledToken(isEog = false)
        observation.onDecodedChunk(hasNonemptyOutput = true)
        assertSame(receipt, observation.finish(QwenStop.TOKEN_CAP))
        assertEquals(QwenStop.CANCELLED, receipt.phases.stop)
        assertEquals(0, receipt.phases.generatedTokens)
        assertNull(receipt.firstNonemptyDecodedChunkAtNanos)
    }
}
