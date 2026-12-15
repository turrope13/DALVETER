package dalveter.intelligence

/** Stable host entry point for the 1.0 source distribution. No network, UI or scheduler. */
object IntelligenceRelease {
    const val VERSION = "1.0.0"
    const val CONTRACT_VERSION = 1
    fun open(catalog: EncyclopediaCatalog, ranker: LocalRanker? = null,
             settings: IntegrationSettings = IntegrationSettings()): IntelligenceRuntime =
        IntelligenceRuntime(AssistantExecution(AssistantScreenWorker(Dialogue(catalog, ranker, settings.dialogue))), settings)
}

data class IntegrationSettings(
    val dialogue: DialoguePolicy = DialoguePolicy(),
    val model: ModelPolicy = ModelPolicy(),
    val catalogMaxAge: Long = 0,
    val maxSnapshotAge: Long = 60,
    val noticeLimit: Int = 20,
    val profile: PlanningProfile = PlanningProfile(),
    val geo: GeoPolicy = GeoPolicy(),
    val tracking: TrackingPolicy = TrackingPolicy()
) {
    init {
        require(catalogMaxAge in 0..253402300799L)
        require(maxSnapshotAge in 0..3600 && noticeLimit in 1..100)
    }
}

/** A new instance per account/catalog/screen. Host owns serial worker, cancellation, timer and
 * actual sources. The default configuration does not enable memory or a model. */
class IntelligenceRuntime internal constructor(private val execution: AssistantExecution,
                                               private val settings: IntegrationSettings) {
    fun state(now: Long): ScreenState = execution.stateAt(now)
    fun begin(action: AssistantAction): ScreenJob? = execution.begin(action)
    fun begin(action: QuickAction): ScreenJob? = begin(AssistantAction.from(action))
    fun clear() = execution.clear()
    fun close() = execution.close()
    // Host must run these methods on its dedicated serial executor, never the main thread.
    fun execute(job: ScreenJob, now: Long, input: ReviewInput? = null): ExecutionStatus =
        execution.execute(job, now, settings.catalogMaxAge, input, settings.model, settings.maxSnapshotAge,
            settings.noticeLimit, settings.profile, settings.geo, settings.tracking)
    fun flushPendingReset() = execution.flushPendingReset()
    fun cleanup() = execution.cleanup()
}
