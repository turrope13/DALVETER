package dalveter.ai.engine

import java.util.concurrent.atomic.AtomicBoolean

/** Evidence supplied by host after offline, language, license and artifact checks; not self-attestation by a model. */
data class VoiceEvidence(val offlineVerified: Boolean, val russianVerified: Boolean, val licenseVerified: Boolean, val artifactVerified: Boolean) {
    val ready get() = offlineVerified && russianVerified && licenseVerified && artifactVerified
}
interface LocalSpeechRecognizer {
    /** Synchronous worker only; no retention, network or implicit microphone access. */
    fun recognize(audio: VoiceAudio, budget: RunBudget): String
}
interface LocalSpeechSynthesizer {
    /** Returns private mono PCM16 at 16 kHz. No playback here; ownership transfers to caller. */
    fun synthesize(text: String, budget: RunBudget): VoiceAudio
}
sealed interface VoiceResult<out T> {
    data class Success<T>(val value: T): VoiceResult<T>
    data class Failure(val code: ErrorCode): VoiceResult<Nothing>
}
data class VoiceTranscript(val text: String, val quality: AudioQuality)
class VoiceEngine(private val recognizer: LocalSpeechRecognizer?, private val synthesizer: LocalSpeechSynthesizer?,
    private val recognitionEvidence: () -> VoiceEvidence, private val synthesisEvidence: () -> VoiceEvidence,
    private val resourcesAllowed: () -> Boolean, private val timeoutMs: Long = 30_000,
    private val nanoTime: () -> Long = System::nanoTime) {
    private val busy=AtomicBoolean(false)
    init { require(timeoutMs in 1..120_000) }
    private fun <T> run(cancel: Cancellation, block: (RunBudget)->T): VoiceResult<T> {
        if(cancel.isCancelled) return VoiceResult.Failure(ErrorCode.CANCELLED)
        if(!busy.compareAndSet(false,true)) return VoiceResult.Failure(ErrorCode.BUSY)
        return try {
            val budget=RunBudget(cancel,timeoutMs,nanoTime); budget.check()
            if(!resourcesAllowed()) throw BackendFailure(ErrorCode.RESOURCE_LIMIT)
            val result=block(budget)
            try { budget.check(); VoiceResult.Success(result) }
            catch(e: Exception) { if(result is VoiceAudio) result.close(); throw e }
        } catch(e: BackendFailure) { VoiceResult.Failure(if(cancel.isCancelled) ErrorCode.CANCELLED else e.code) }
        catch(_: Exception) { VoiceResult.Failure(if(cancel.isCancelled) ErrorCode.CANCELLED else ErrorCode.ENGINE_FAILURE) }
        finally { busy.set(false) }
    }
    fun transcribe(audio: VoiceAudio, cancel: Cancellation): VoiceResult<VoiceTranscript> = run(cancel) { budget ->
        val adapter=recognizer ?: throw BackendFailure(ErrorCode.BACKEND_UNAVAILABLE)
        if(!recognitionEvidence().ready) throw BackendFailure(ErrorCode.BACKEND_UNAVAILABLE)
        val quality=VoiceQuality.inspect(audio)
        if(quality.warnings.any { it in setOf(AudioWarning.TOO_SHORT,AudioWarning.QUIET,AudioWarning.LITTLE_ACTIVITY) }) throw BackendFailure(ErrorCode.INVALID_INPUT)
        budget.check()
        val text=adapter.recognize(audio,budget).trim()
        budget.check()
        if(text.isBlank() || text.length>4096 || text.any { it.isISOControl() && it !in "\n\t" }) throw BackendFailure(ErrorCode.INVALID_INPUT)
        VoiceTranscript(text,quality)
    }
    fun speak(text: String, explicitPlaybackRequest: Boolean, cancel: Cancellation): VoiceResult<VoiceAudio> {
        if(!explicitPlaybackRequest || text.isBlank() || text.length>1500 || text.any { it.isISOControl() && it !in "\n\t" }) return VoiceResult.Failure(ErrorCode.INVALID_INPUT)
        return run(cancel) { budget ->
            val adapter=synthesizer ?: throw BackendFailure(ErrorCode.BACKEND_UNAVAILABLE)
            if(!synthesisEvidence().ready) throw BackendFailure(ErrorCode.BACKEND_UNAVAILABLE)
            budget.check(); adapter.synthesize(text,budget)
        }
    }
}
