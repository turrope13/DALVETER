package ru.dikora.app.data.ai

/** In-memory observation of decoding, not proof of UTF-8 validity, display, or factual quality. */
internal data class QwenStreamObservationReceipt(
    val phases: QwenPhaseReceipt,
    val firstNonemptyDecodedChunkAtNanos: Long?,
)

/** Unwired. Callers must pass only whether the decoder returned a nonempty string, never its text. */
internal class QwenStreamObservation(private val nanoTime: () -> Long) {
    private val origin = nanoTime()
    private val phaseAccumulator = run {
        // The accumulator takes its origin on construction. Reuse this exact reading.
        var needsOrigin = true
        QwenPhaseAccumulator {
            if (needsOrigin) {
                needsOrigin = false
                origin
            } else {
                nanoTime()
            }
        }
    }

    private var sawSample = false
    private var sawEog = false
    private var firstDecoded: Long? = null
    private var receipt: QwenStreamObservationReceipt? = null

    @Synchronized
    fun begin(phase: QwenPhase) = phaseAccumulator.begin(phase)

    @Synchronized
    fun end(phase: QwenPhase) = phaseAccumulator.end(phase)

    @Synchronized
    fun onInputTokenCount(count: Int) = phaseAccumulator.onInputTokenCount(count)

    @Synchronized
    fun onSampledToken(isEog: Boolean) {
        if (receipt != null || sawEog) return
        phaseAccumulator.onSampledToken(isEog)
        if (isEog) sawEog = true else sawSample = true
    }

    @Synchronized
    fun onDecodedChunk(hasNonemptyOutput: Boolean) {
        if (receipt == null && sawSample && firstDecoded == null && hasNonemptyOutput) {
            firstDecoded = nanoTime() - origin
        }
    }

    @Synchronized
    fun finish(stop: QwenStop): QwenStreamObservationReceipt {
        receipt?.let { return it }
        return QwenStreamObservationReceipt(
            phases = phaseAccumulator.finish(stop),
            firstNonemptyDecodedChunkAtNanos = firstDecoded,
        ).also { receipt = it }
    }
}
