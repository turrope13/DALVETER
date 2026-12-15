package dalveter.ai.engine

/** Host constructs these only from an explicit UI action. No text-to-tool parser, no model access. */
sealed interface ReadAction {
    data class FindArticle(val query: String): ReadAction { init { require(query.isNotBlank() && query.length<=512) } }
    object CheckEquipment: ReadAction
    object ReviewRoute: ReadAction
}
data class ReadResult(val text: String, val source: String, val observedAtEpochSeconds: Long?) {
    init { require(text.isNotBlank() && text.length<=8192 && source.isNotBlank() && source.length<=256 && (observedAtEpochSeconds==null || observedAtEpochSeconds>0)) }
}
fun interface ReadAdapter { fun read(action: ReadAction): ReadResult? }
/** One-use approval object is scoped to the issuing gate; no dispatch from generated strings. */
class ReadApproval internal constructor(internal val action: ReadAction)
/** One read at a time. Revocation or replacement suppresses an in-flight result,
 * but cannot undo the adapter's already-started work. Never hold the gate lock during I/O. */
class ReadGate(private val adapter: ReadAdapter) {
    private var approved: ReadApproval? = null
    private var running: ReadApproval? = null
    private var deliverable = false

    @Synchronized fun approve(action: ReadAction, explicitUserConsent: Boolean): ReadApproval? {
        approved = null
        deliverable = false
        if (!explicitUserConsent) return null
        return ReadApproval(action).also { approved = it }
    }

    @Synchronized fun revoke() {
        approved = null
        deliverable = false
    }

    fun execute(approval: ReadApproval): ReadResult? {
        synchronized(this) {
            // A busy gate does not consume a newer, still-pending approval.
            if (approved !== approval || running != null) return null
            approved = null
            running = approval
            deliverable = true
        }
        try {
            val result = try { adapter.read(approval.action) }
                catch (cancelled: java.util.concurrent.CancellationException) { throw cancelled }
                catch (_: Exception) { null }
            // The delivery decision is linearized against revoke/approve here.
            return synchronized(this) { result.takeIf { running === approval && deliverable } }
        } finally {
            synchronized(this) {
                running = null
                deliverable = false
            }
        }
    }
}
