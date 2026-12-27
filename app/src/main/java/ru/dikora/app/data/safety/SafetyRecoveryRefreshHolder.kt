package ru.dikora.app.data.safety

import java.util.UUID

/**
 * Read-only presentation correlation, not authority or delivery proof. No raw UUID getter,
 * logging payload, path, plan data or mutation capability. Actual coherent producer is deferred.
 */
internal class SafetyRecoveryCorrelation private constructor(private val generation: UUID) {
    override fun equals(other: Any?): Boolean =
        other is SafetyRecoveryCorrelation && generation == other.generation
    override fun hashCode(): Int = generation.hashCode()
    override fun toString(): String = "SafetyRecoveryCorrelation"
    companion object {
        // Currently used only by synthetic reducer tests. Actual coherent producer is separate.
        internal fun fromProjectionGeneration(generation: UUID) = SafetyRecoveryCorrelation(generation)
    }
}

/** Internal reducer input; UI will receive coarse state only. Synthetic state-machine fixtures
 * may construct inputs, but they do not prove an actual persisted observation or authorize work. */
internal class SafetyRecoveryRefreshObservation private constructor(
    val state: SafetyRecoveryProjectionState,
    internal val correlation: SafetyRecoveryCorrelation?
) {
    override fun toString(): String = "SafetyRecoveryRefreshObservation"
    companion object {
        // Synthetic model inputs only until the separate actual producer integration.
        internal fun fromProjection(state: SafetyRecoveryProjectionState,
                                    correlation: SafetyRecoveryCorrelation? = null): SafetyRecoveryRefreshObservation {
            require(state != SafetyRecoveryProjectionState.RESOLVED_RECORD || correlation != null)
            require(correlation == null || state == SafetyRecoveryProjectionState.PENDING ||
                state == SafetyRecoveryProjectionState.RESOLVED_RECORD)
            return SafetyRecoveryRefreshObservation(state, correlation)
        }
    }
}

/** Identity-only refresh ticket, never a persisted state, receipt or operation permit. */
internal class SafetyRecoveryRefreshTicket internal constructor() {
    override fun toString(): String = "SafetyRecoveryRefreshTicket"
}

/**
 * Unused Phase4E1 deny-default presentation seam. Only warning inputs can change display.
 * No optimistic result, correlation resolution, refresh ordering or coalescing implemented.
 * No Context, storage, worker, OS or UI side effects.
 */
internal class SafetyRecoveryRefreshHolder {
    private var displayed = SafetyRecoveryProjectionState.CHECKING
    @Synchronized fun state(): SafetyRecoveryProjectionState = displayed
    @Synchronized fun requestRefresh(): SafetyRecoveryRefreshTicket? = SafetyRecoveryRefreshTicket()
    @Synchronized fun complete(
        ticket: SafetyRecoveryRefreshTicket,
        observation: SafetyRecoveryRefreshObservation
    ): SafetyRecoveryRefreshTicket? {
        if (observation.state == SafetyRecoveryProjectionState.PENDING ||
            observation.state == SafetyRecoveryProjectionState.AMBIGUOUS) displayed = observation.state
        return null
    }
}
