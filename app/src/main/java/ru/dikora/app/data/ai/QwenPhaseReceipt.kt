package ru.dikora.app.data.ai

internal enum class QwenPhase { WAIT, LOAD, CONTEXT, TOKENIZE, PREFILL, SAVE }

internal enum class QwenStop { CANCELLED, ERROR, TOKEN_CAP, EOG }

/** One in-memory result. All "At" values are elapsed since the attempt began, never wall time. */
internal data class QwenPhaseReceipt(
    val waitNanos: Long?,
    val loadNanos: Long?,
    val contextNanos: Long?,
    val tokenizeNanos: Long?,
    val prefillNanos: Long?,
    val saveNanos: Long?,
    val inputTokens: Int?,
    val generatedTokens: Int,
    val firstTokenAtNanos: Long?,
    val firstVisibleAtNanos: Long?,
    val lastTokenAtNanos: Long?,
    val finishedAtNanos: Long,
    val stop: QwenStop
) {
    val decodeTokensPerSecond: Double?
        get() {
            if (generatedTokens < 2) return null
            val span = (lastTokenAtNanos ?: return null) - (firstTokenAtNanos ?: return null)
            return if (span > 0) (generatedTokens - 1) * 1_000_000_000.0 / span else null
        }
}

/**
 * Unwired candidate for an opt-in measurement. Construct once at request entry, before waiting
 * for inference. Supply monotonic nanoseconds. No model content, native token values, identifiers
 * or per-token history are accepted. Nothing here logs, stores to disk, or sends a receipt.
 */
internal class QwenPhaseAccumulator(private val nanoTime: () -> Long) {
    private val origin = nanoTime()
    private val starts = mutableMapOf<QwenPhase, Long>()
    private val durations = mutableMapOf<QwenPhase, Long>()
    private var inputTokens: Int? = null
    private var generatedTokens = 0
    private var firstToken: Long? = null
    private var lastToken: Long? = null
    private var firstVisible: Long? = null
    private var sawEog = false
    private var result: QwenPhaseReceipt? = null

    private fun elapsed() = nanoTime() - origin

    @Synchronized
    fun begin(phase: QwenPhase) {
        if (result == null && phase !in starts && phase !in durations) starts[phase] = elapsed()
    }

    @Synchronized
    fun end(phase: QwenPhase) {
        if (result != null) return
        val start = starts.remove(phase) ?: return
        durations[phase] = elapsed() - start
    }

    @Synchronized
    fun onInputTokenCount(count: Int) {
        if (result == null && inputTokens == null && count >= 0) inputTokens = count
    }

    /** At sampling, after the native EOG check, before detokenization or UI delivery. */
    @Synchronized
    fun onSampledToken(isEog: Boolean) {
        if (result != null || sawEog) return
        if (isEog) {
            sawEog = true
            return
        }
        val at = elapsed()
        generatedTokens++
        if (firstToken == null) firstToken = at
        lastToken = at
    }

    @Synchronized
    internal fun firstSampleNanos(): Long? = firstToken

    /** Caller checks the rendered answer for this attempt; receiving a decoded chunk is not a render. */
    @Synchronized
    fun onRendered(hasNonblankAnswer: Boolean) {
        if (result == null && firstToken != null && firstVisible == null && hasNonblankAnswer) {
            firstVisible = elapsed()
        }
    }

    /** Seal after the observed UI/save boundary (or on abort); missing phases stay unknown. */
    @Synchronized
    fun finish(stop: QwenStop): QwenPhaseReceipt {
        result?.let { return it }
        return QwenPhaseReceipt(
            waitNanos = durations[QwenPhase.WAIT],
            loadNanos = durations[QwenPhase.LOAD],
            contextNanos = durations[QwenPhase.CONTEXT],
            tokenizeNanos = durations[QwenPhase.TOKENIZE],
            prefillNanos = durations[QwenPhase.PREFILL],
            saveNanos = durations[QwenPhase.SAVE],
            inputTokens = inputTokens,
            generatedTokens = generatedTokens,
            firstTokenAtNanos = firstToken,
            firstVisibleAtNanos = firstVisible,
            lastTokenAtNanos = lastToken,
            finishedAtNanos = elapsed(),
            stop = stop
        ).also { result = it }
    }
}

/** One opt-in streaming attempt. Construction sets the monotonic origin.
 * Only elapsed sampling time is exposed: not a finished receipt, token count, rate, or UI timing.
 */
internal class QwenFirstSampleProbe(nanoTime: () -> Long = System::nanoTime) {
    private val accumulator = QwenPhaseAccumulator(nanoTime)

    val firstSampleNanos: Long? get() = accumulator.firstSampleNanos()

    @Synchronized
    fun recordValidNonEogSample() {
        if (accumulator.firstSampleNanos() == null) accumulator.onSampledToken(isEog = false)
    }
}
