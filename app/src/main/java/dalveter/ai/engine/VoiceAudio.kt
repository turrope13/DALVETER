package dalveter.ai.engine

import kotlin.math.sqrt

/** Private mono PCM16 at 16 kHz. No files or automatic upload. Caller owns capture buffers. */
class VoiceAudio private constructor(private val data: ShortArray) : AutoCloseable {
    val samples: Int get() = data.size
    private var closed = false
    @Synchronized fun copySamples(): ShortArray { check(!closed); return data.copyOf() }
    @Synchronized override fun close() { data.fill(0); closed = true }
    companion object {
        const val RATE = 16000
        const val MAX_SAMPLES = RATE * 30
        fun from(samples: ShortArray): VoiceAudio {
            require(samples.size in 1..MAX_SAMPLES)
            return VoiceAudio(samples.copyOf())
        }
    }
}

data class AudioQuality(val durationMs: Long, val rms: Double, val clippingFraction: Double,
    val activeFraction: Double, val warnings: Set<AudioWarning>)
enum class AudioWarning { TOO_SHORT, QUIET, CLIPPING, LITTLE_ACTIVITY }
/** Diagnostic heuristics only: amplitude is not speech recognition or a calibrated noise estimate. */
object VoiceQuality {
    fun inspect(audio: VoiceAudio): AudioQuality {
        val data = audio.copySamples()
        try {
            var sum = 0.0; var clipped = 0; var active = 0
            for (s in data) { val v = s.toInt(); sum += v.toDouble()*v; if (v >= 32760 || v <= -32760) clipped++; if (kotlin.math.abs(v) >= 500) active++ }
            val duration = data.size.toLong()*1000/VoiceAudio.RATE
            val rms = sqrt(sum/data.size)/32768.0
            val clip = clipped.toDouble()/data.size; val act = active.toDouble()/data.size
            val warnings = mutableSetOf<AudioWarning>()
            if(duration < 300) warnings += AudioWarning.TOO_SHORT
            if(rms < .008) warnings += AudioWarning.QUIET
            if(clip >= .01) warnings += AudioWarning.CLIPPING
            if(act < .03) warnings += AudioWarning.LITTLE_ACTIVITY
            return AudioQuality(duration,rms,clip,act,warnings.toSet())
        } finally { data.fill(0) }
    }
}
/** Per push-to-talk session; host must stop microphone and wipe its own buffers on every exit. */
class VoiceCapture : AutoCloseable {
    private var buffer: ShortArray? = null
    private var size = 0
    @Synchronized fun start(explicitPress: Boolean, permissionGranted: Boolean, foreground: Boolean): Boolean {
        if(buffer != null || !explicitPress || !permissionGranted || !foreground) return false
        buffer = ShortArray(VoiceAudio.MAX_SAMPLES); size = 0; return true
    }
    @Synchronized fun append(chunk: ShortArray, permissionGranted: Boolean, foreground: Boolean): Boolean {
        val b = buffer ?: return false
        val accepted = permissionGranted && foreground && chunk.size <= b.size - size
        if (accepted) { chunk.copyInto(b, size); size += chunk.size } else close()
        return accepted
    }
    @Synchronized fun finish(permissionGranted: Boolean, foreground: Boolean): VoiceAudio? {
        val b = buffer ?: return null
        var audio: VoiceAudio? = null
        try {
            if (permissionGranted && foreground && size != 0) {
                val copy = b.copyOf(size)
                try { audio = VoiceAudio.from(copy) } finally { copy.fill(0) }
            }
        } finally { close() }
        return audio
    }
    @Synchronized override fun close() { buffer?.fill(0); buffer=null; size=0 }
}
