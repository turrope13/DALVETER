package dalveter.ai.engine

import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

enum class VisionDomain { ANIMAL, PLANT, FUNGI, TRACK, OTHER }
data class SpeciesCandidate(val id: String, val score: Double) {
    init { require(id.matches(Regex("[A-Za-z0-9._-]{1,100}")) && score.isFinite() && score in 0.0..1.0) }
}
data class VisionLabel(val id: String, val name: String, val domain: VisionDomain) {
    init { require(id.matches(Regex("[A-Za-z0-9._-]{1,100}")) && name.isNotBlank() && name.length<=120 && name.none { it.isISOControl() || Character.getType(it)==Character.FORMAT.toInt() }) }
}
/** Host-approved vocabulary only; generated prose cannot become a trusted species identifier. */
class VisionVocabulary(labels: List<VisionLabel>) {
    private val entries=labels.associateBy { it.id }
    init { require(labels.size<=20_000 && entries.size==labels.size) }
    fun lookup(id: String): VisionLabel? = entries[id]
}
data class VisionPolicy(val minScore: Double=0.70, val minMargin: Double=0.15) {
    init { require(minScore.isFinite() && minScore in 0.0..1.0 && minMargin.isFinite() && minMargin in 0.0..1.0) }
}
/** Scores are uncalibrated model scores, never probabilities of correctness. */
data class VisionHypothesis(val label: VisionLabel, val rawScore: Double)
enum class VisionStatus { HYPOTHESIS, AMBIGUOUS, UNKNOWN }
data class VisionAssessment(val status: VisionStatus, val candidates: List<VisionHypothesis>, val notice: String)
fun interface LocalVisionClassifier {
    /** Worker-only, local, no storage/network; bounded output and cooperative cancellation required. */
    fun classify(pixels: VisionPixels, domain: VisionDomain, budget: RunBudget): List<SpeciesCandidate>
}
class VisionInterpreter(private val vocabulary: VisionVocabulary, private val policy: VisionPolicy=VisionPolicy()) {
    fun assess(domain: VisionDomain, raw: List<SpeciesCandidate>): VisionAssessment {
        val notice=when(domain) {
            VisionDomain.FUNGI -> "Фото не подтверждает вид или съедобность гриба. Не употребляйте гриб на основании результата."
            VisionDomain.PLANT -> "Возможны опасные двойники. Не употребляйте и не используйте растение на основании фото."
            VisionDomain.ANIMAL -> "Возможна ошибка определения. Не приближайтесь к животному на основании результата."
            else -> "Результат по фотографии — справочная гипотеза, а не подтверждение."
        }
        fun unknown()=VisionAssessment(VisionStatus.UNKNOWN,emptyList(),notice)
        // Do not silently drop unrecognized labels or mismatched domains and promote a lower-scoring class.
        if(raw.isEmpty() || raw.size>100 || raw.map{it.id}.toSet().size!=raw.size) return unknown()
        val mapped=raw.map { c ->
            val label=vocabulary.lookup(c.id) ?: return unknown()
            if(label.domain!=domain) return unknown()
            VisionHypothesis(label,c.score)
        }.sortedWith(compareByDescending<VisionHypothesis>{it.rawScore}.thenBy{it.label.id})
        val top=mapped.first().rawScore
        if(top<policy.minScore) return unknown()
        // At least two scored classes required; incomplete rankings cannot support a margin.
        val status=if(mapped.size<2 || top-mapped[1].rawScore<policy.minMargin) VisionStatus.AMBIGUOUS else VisionStatus.HYPOTHESIS
        return VisionAssessment(status,mapped.take(3),notice)
    }
}
class VisionService(private val preparation: VisionPreparation, private val classifier: LocalVisionClassifier,
    private val interpreter: VisionInterpreter, private val timeoutMs: Long=30_000) {
    private val busy=AtomicBoolean(false)
    init { require(timeoutMs in 1..600_000) }
    fun analyze(approval: PhotoApproval, domain: VisionDomain, cancellation: Cancellation): VisionAssessment {
        if(!busy.compareAndSet(false,true)) throw BackendFailure(ErrorCode.BUSY)
        try {
            val budget=RunBudget(cancellation,timeoutMs)
            return preparation.prepare(approval,budget).use { pixels ->
                budget.check()
                val raw=classifier.classify(pixels,domain,budget)
                budget.check()
                interpreter.assess(domain,raw).also { budget.check() }
            }
        } catch(e:BackendFailure) { throw e }
        catch(_:Exception) { throw BackendFailure(if(cancellation.isCancelled) ErrorCode.CANCELLED else ErrorCode.ENGINE_FAILURE) }
        finally { busy.set(false) }
    }
}
/** Worker-thread-scoped media reference for existing RuntimeSession.prepare(). No file/URI or persistence.
 * The host native binding must resolve the ref synchronously, copy/consume pixels and discard its copy. */
class VisionMediaScope {
    private data class Slot(val ref: MediaRef,val owner: Thread,val pixels: VisionPixels)
    private var slot: Slot?=null
    fun <T> withMedia(pixels: VisionPixels, block:(MediaRef)->T): T {
        val next=Slot(MediaRef(UUID.randomUUID().toString(),Capability.IMAGE),Thread.currentThread(),pixels)
        synchronized(this) { check(slot==null); slot=next }
        return try { block(next.ref) } finally { synchronized(this) { slot=null } }
    }
    @Synchronized fun resolve(ref: MediaRef): ByteArray? {
        val current=slot ?: return null
        return if(current.owner===Thread.currentThread() && ref==current.ref) current.pixels.copyRgb() else null
    }
    @Synchronized fun dimensions(ref: MediaRef): Pair<Int,Int>? {
        val current=slot ?: return null
        return if(current.owner===Thread.currentThread() && ref==current.ref) current.pixels.width to current.pixels.height else null
    }
}
