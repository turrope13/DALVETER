package dalveter.ai.engine

import java.io.ByteArrayOutputStream
import java.io.InputStream

/** Provisional resource bounds; host must still enforce OS memory limits and cancellation. */
data class VisionLimits(val maxEncodedBytes: Int = 12 * 1024 * 1024,
    val maxSourcePixels: Long = 24_000_000, val maxSourceSide: Int = 8192,
    val maxOutputSide: Int = 768) {
    init { require(maxEncodedBytes in 16..32*1024*1024 && maxSourcePixels in 1..40_000_000 &&
        maxSourceSide in 1..16384 && maxOutputSide in 1..1024) }
}
enum class PhotoFormat { JPEG, PNG }
data class PhotoInfo(val width: Int, val height: Int, val format: PhotoFormat)
/** RGB only: no location, name, EXIF, URI, timestamps or encoded payload. Caller must not retain pixels. */
class VisionPixels(val width: Int, val height: Int, rgb: ByteArray) : AutoCloseable {
    private var pixels: ByteArray? = null
    init {
        require(width in 1..1024 && height in 1..1024 && rgb.size.toLong()==width.toLong()*height*3)
        pixels=rgb.copyOf()
    }
    @Synchronized fun copyRgb(): ByteArray = checkNotNull(pixels).copyOf()
    @Synchronized override fun close() { pixels?.fill(0); pixels=null }
}
/** Local trusted decoder: probe dimensions before allocating pixels; decode sampled, never emit metadata.
 * Host handles orientation explicitly, and must reject unsupported or malformed containers. */
interface PhotoDecoder {
    fun probe(bytes: ByteArray, format: PhotoFormat): PhotoInfo
    fun decode(bytes: ByteArray, info: PhotoInfo, width: Int, height: Int, budget: RunBudget): VisionPixels
}
fun interface PhotoSource { fun open(localId: String): InputStream }
class PhotoApproval internal constructor(internal val id: String)
/** One-use approval; UI must issue it only after explicit user action selecting this particular photo. */
class PhotoConsent {
    private var current: PhotoApproval? = null
    @Synchronized fun approve(localId: String, explicit: Boolean): PhotoApproval? {
        current=null
        if (!explicit || !localId.matches(Regex("[A-Za-z0-9_-]{1,128}"))) return null
        return PhotoApproval(localId).also { current=it }
    }
    @Synchronized fun revoke() { current=null }
    @Synchronized internal fun consume(approval: PhotoApproval): Boolean {
        if (current!==approval) return false
        current=null; return true
    }
}
class VisionPreparation(private val source: PhotoSource, private val decoder: PhotoDecoder,
    private val consent: PhotoConsent, private val limits: VisionLimits = VisionLimits()) {
    /** Synchronous worker only. Source is opened only after approval and cancellation checks. */
    fun prepare(approval: PhotoApproval, budget: RunBudget): VisionPixels {
        if (!consent.consume(approval)) throw BackendFailure(ErrorCode.INVALID_INPUT)
        budget.check()
        var encoded: ByteArray? = null
        try {
            encoded=source.open(approval.id).use { input ->
                val out=ByteArrayOutputStream(); val buf=ByteArray(8192)
                try {
                    while(true) {
                        budget.check()
                        val n=input.read(buf)
                        if(n<0) break
                        if(n==0) throw BackendFailure(ErrorCode.INVALID_INPUT)
                        if(n>limits.maxEncodedBytes-out.size()) throw BackendFailure(ErrorCode.RESOURCE_LIMIT)
                        out.write(buf,0,n)
                    }
                    out.toByteArray()
                } finally { buf.fill(0) }
            }
            val format=detect(encoded) ?: throw BackendFailure(ErrorCode.INVALID_INPUT)
            budget.check()
            val info=decoder.probe(encoded,format)
            if(info.format!=format || info.width<=0 || info.height<=0) throw BackendFailure(ErrorCode.INVALID_INPUT)
            if(info.width>limits.maxSourceSide || info.height>limits.maxSourceSide ||
                info.width.toLong()*info.height>limits.maxSourcePixels) throw BackendFailure(ErrorCode.RESOURCE_LIMIT)
            val longest=maxOf(info.width,info.height)
            val w=if(longest<=limits.maxOutputSide) info.width else maxOf(1,(info.width.toLong()*limits.maxOutputSide/longest).toInt())
            val h=if(longest<=limits.maxOutputSide) info.height else maxOf(1,(info.height.toLong()*limits.maxOutputSide/longest).toInt())
            budget.check()
            val result=decoder.decode(encoded,info,w,h,budget)
            try {
                budget.check()
                if(result.width!=w || result.height!=h) throw BackendFailure(ErrorCode.INVALID_INPUT)
                return result
            } catch(e:Exception) { result.close(); throw e }
        } catch(e:BackendFailure) { throw e }
        catch(_:Exception) { budget.check(); throw BackendFailure(ErrorCode.INVALID_INPUT) }
        finally { encoded?.fill(0) }
    }
    private fun detect(b: ByteArray): PhotoFormat? {
        val jpeg = b.size>=3 && b[0].toInt() and 255==255 && b[1].toInt() and 255==216 && b[2].toInt() and 255==255
        val png=intArrayOf(137,80,78,71,13,10,26,10)
        val pngMatch=b.size>=8 && png.indices.all { (b[it].toInt() and 255)==png[it] }
        return if (jpeg) PhotoFormat.JPEG else if (pngMatch) PhotoFormat.PNG else null
    }
}
