package ru.dikora.app.data.safety

import java.util.UUID

/**
 * Read-only presentation correlation, not authority or delivery proof. No raw UUID getter,
 * logging payload, path, plan data or mutation capability. Actual producer uses one coherent read pair.
 */
internal class SafetyRecoveryCorrelation private constructor(private val generation: UUID) {
    override fun equals(other: Any?): Boolean =
        other is SafetyRecoveryCorrelation && generation == other.generation
    override fun hashCode(): Int = generation.hashCode()
    override fun toString(): String = "SafetyRecoveryCorrelation"
    companion object {
        // Internal coherent producer and synthetic reducer tests only, never a UI input.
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
        // Internal coherent producer and synthetic model tests only, never a UI input.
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
 * Unused, process-local presentation reducer. Exactly one active refresh and at most one
 * coalesced follow-up. Only the identity of the current ticket may publish an observation.
 * No persisted state, authority, Context, storage, worker, OS or UI side effects.
 */
internal class SafetyRecoveryRefreshHolder {
    private var displayed = SafetyRecoveryProjectionState.CHECKING
    private var active: SafetyRecoveryRefreshTicket? = null
    private var queued = false
    private var activeExpired = false
    // A presentation deadline is not a recorded incident and has no correlation.
    private var deadlineWarning = false
    private var unresolved = false
    private var pendingCorrelation: SafetyRecoveryCorrelation? = null
    private var previouslyResolved = false

    @Synchronized fun state(): SafetyRecoveryProjectionState = displayed

    @Synchronized fun requestRefresh(): SafetyRecoveryRefreshTicket? {
        if (active != null) {
            queued = true
            return null
        }
        // Never hide an existing warning during IO or cache a prior optimistic state.
        if (!unresolved && !deadlineWarning) displayed = SafetyRecoveryProjectionState.CHECKING
        return SafetyRecoveryRefreshTicket().also { active = it }
    }

    /** Presentation deadline only; never completes IO or starts a queued refresh. */
    @Synchronized fun expirePresentation(ticket: SafetyRecoveryRefreshTicket) {
        if (active !== ticket || activeExpired) return
        activeExpired = true
        // Do not turn a missed deadline into an observed incident or erase a known one.
        if (!unresolved) {
            deadlineWarning = true
            displayed = SafetyRecoveryProjectionState.AMBIGUOUS
        }
    }

    @Synchronized fun complete(
        ticket: SafetyRecoveryRefreshTicket,
        observation: SafetyRecoveryRefreshObservation
    ): SafetyRecoveryRefreshTicket? {
        if (active !== ticket) return null // Stale, duplicate or another holder's ticket.
        val expired = activeExpired
        activeExpired = false
        // Timeout is presentation-only. Only actual completion advances the active ticket.
        // Late optimistic observations cannot dismiss any warning, even without queued IO.
        val warning = observation.state == SafetyRecoveryProjectionState.PENDING ||
            observation.state == SafetyRecoveryProjectionState.AMBIGUOUS ||
            observation.state == SafetyRecoveryProjectionState.CHECKING
        if (queued) {
            queued = false
            // A newer refresh is already owed. An older warning can remain visible, but
            // an optimistic outcome is not published while that newer observation is pending.
            if (warning && (expired || observation.state != SafetyRecoveryProjectionState.CHECKING)) {
                deadlineWarning = false
                applyObservation(observation)
            }
            return SafetyRecoveryRefreshTicket().also { active = it }
        }
        active = null
        if (!expired || warning) {
            deadlineWarning = false
            applyObservation(observation)
        }
        return null
    }

    private fun applyObservation(observation: SafetyRecoveryRefreshObservation) {
        when (observation.state) {
            SafetyRecoveryProjectionState.PENDING -> {
                unresolved = true
                // A fresh unknown incident (no coherent marker correlation) cannot be resolved
                // by an older known generation. Known newer current correlation supersedes older.
                pendingCorrelation = observation.correlation
                previouslyResolved = false
                displayed = SafetyRecoveryProjectionState.PENDING
            }
            SafetyRecoveryProjectionState.AMBIGUOUS, SafetyRecoveryProjectionState.CHECKING -> {
                // Preserve correlation only from a prior unresolved, coherent pending observation.
                // Unknown evidence cannot manufacture a new correlation or a resolution.
                if (!unresolved) pendingCorrelation = null
                unresolved = true
                previouslyResolved = false
                displayed = SafetyRecoveryProjectionState.AMBIGUOUS
            }
            SafetyRecoveryProjectionState.NO_RECORDED_INCIDENT -> {
                // Absence is an ordinary neutral observation only without a known prior incident
                // or a previously observed resolution whose evidence has now disappeared.
                if (unresolved || previouslyResolved) {
                    if (!unresolved) pendingCorrelation = null
                    unresolved = true
                    previouslyResolved = false
                    displayed = SafetyRecoveryProjectionState.AMBIGUOUS
                } else displayed = SafetyRecoveryProjectionState.NO_RECORDED_INCIDENT
            }
            SafetyRecoveryProjectionState.RESOLVED_RECORD -> {
                val correlation = observation.correlation ?: return
                if (unresolved && pendingCorrelation != correlation) return
                unresolved = false
                pendingCorrelation = null
                previouslyResolved = true
                displayed = SafetyRecoveryProjectionState.RESOLVED_RECORD
            }
        }
    }
}
