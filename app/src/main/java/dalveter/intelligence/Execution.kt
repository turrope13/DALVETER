package dalveter.intelligence

/** Caller-owned job; do not log or persist the action. */
class ScreenJob internal constructor(internal val ticket: ScreenTicket, internal val action: AssistantAction)
enum class ExecutionStatus { DELIVERED, SUPERSEDED, FAILED }
/** Owns a dedicated worker and gate. UI methods never wait for the worker. Execute and cleanup
 * belong on a background executor. No task scheduling, timeout or transport is supplied here. */
class AssistantExecution(private val worker: AssistantScreenWorker) {
    private val gate = AssistantScreenGate()
    private val control = Any()
    private var active: ScreenJob? = null
    private var needsReset = false
    private var reviewEvaluatedAt: Long? = null
    private var reviewExpiresAt: Long? = null
    fun state(): ScreenState = synchronized(control) { gate.state() }
    /** Poll from UI using current epoch seconds. Expired review is discarded.
     * Host must request a new snapshot; per-metric refresh is separate. */
    fun stateAt(now: Long): ScreenState = synchronized(control) {
        require(now in 0..253402300799L)
        val evaluated = reviewEvaluatedAt
        val expires = reviewExpiresAt
        if (evaluated != null && expires != null && (now < evaluated || now > expires)) {
            gate.clear(); reviewEvaluatedAt = null; reviewExpiresAt = null
        }
        gate.state()
    }
    fun begin(action: AssistantAction): ScreenJob? = synchronized(control) {
        gate.begin(action)?.let { ScreenJob(it,action).also { active = it; reviewEvaluatedAt = null; reviewExpiresAt = null } }
    }
    fun clear() = synchronized(control) { active = null; needsReset = true; reviewEvaluatedAt = null; reviewExpiresAt = null; gate.clear() }
    fun close() = synchronized(control) { active = null; needsReset = true; reviewEvaluatedAt = null; reviewExpiresAt = null; gate.close() }
    @Synchronized fun execute(job: ScreenJob, now: Long, catalogMaxAge: Long, input: ReviewInput? = null,
                              modelPolicy: ModelPolicy = ModelPolicy(), maxSnapshotAge: Long = 60, limit: Int = 20,
                              profile: PlanningProfile = PlanningProfile(), geoPolicy: GeoPolicy = GeoPolicy(),
                              trackingPolicy: TrackingPolicy = TrackingPolicy()): ExecutionStatus {
        val valid = synchronized(control) {
            if (needsReset) { worker.reset(); needsReset = false }
            active === job
        }
        if (!valid) return ExecutionStatus.SUPERSEDED
        try {
            val result = worker.run(job.action,now,catalogMaxAge,input,modelPolicy,maxSnapshotAge,limit,profile,geoPolicy,trackingPolicy)
            if (Thread.currentThread().isInterrupted) throw InterruptedException()
            return synchronized(control) {
                if (active === job && gate.complete(job.ticket,result)) {
                    active = null
                    if (result is ScreenResult.Review && result.card.state == SnapshotState.CURRENT) {
                        reviewEvaluatedAt = now
                        reviewExpiresAt = minOf(requireNotNull(input?.observedAt) + maxSnapshotAge, now + 15)
                    }
                    ExecutionStatus.DELIVERED
                } else {
                    worker.reset(); needsReset = false; ExecutionStatus.SUPERSEDED
                }
            }
        } catch (e: Exception) {
            val status = synchronized(control) {
                worker.reset(); needsReset = false
                if (active === job) { active = null; gate.fail(job.ticket); ExecutionStatus.FAILED }
                else ExecutionStatus.SUPERSEDED
            }
            if (e is InterruptedException) { Thread.currentThread().interrupt(); throw e }
            if (e is java.util.concurrent.CancellationException) throw e
            return status
        }
    }
    /** Schedule on the serial worker after clear, including when there is no next request. */
    @Synchronized fun flushPendingReset() = synchronized(control) {
        if (needsReset) { worker.reset(); needsReset = false }
    }
    /** After close, schedule this on the worker executor even if there are no more jobs. */
    @Synchronized fun cleanup() = synchronized(control) {
        require(gate.state() == ScreenState.Closed)
        worker.reset(); needsReset = false
    }
}
