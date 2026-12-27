package ru.dikora.app.data.ai

/** In-process protocol descriptions only. No network implementation or app wiring. */
internal class PilotTargetApproval(val target: String, val approvedAuthority: String) {
    override fun toString(): String = "PilotTargetApproval(redacted)"
}

/** Ephemeral test lease. Deliberately not a data class, serializable, or persistable. */
internal class PilotCredentialLease(
    val audience: String,
    val expiresAtMillis: Long,
    val generation: Long,
    internal val credential: String,
) {
    override fun toString(): String = "PilotCredentialLease(redacted)"
}

internal interface PilotCredentialSupplier {
    fun acquire(): PilotCredentialLease?
    fun isCurrent(lease: PilotCredentialLease): Boolean
}

internal fun interface PilotMonotonicClock { fun nowMillis(): Long }

internal class PilotRequest(
    val target: String,
    val method: String,
    val headers: Map<String, String>,
    val body: ByteArray,
    val connectTimeoutMillis: Long,
    val readTimeoutMillis: Long,
    val totalDeadlineMillis: Long,
    val followRedirects: Boolean,
    val allowProxy: Boolean,
) {
    override fun toString(): String = "PilotRequest(redacted)"
}

internal class PilotResponse(
    val status: Int,
    val contentType: String?,
    val body: ByteArray,
    val location: String? = null,
) {
    override fun toString(): String = "PilotResponse(redacted)"
}

internal sealed interface PilotExchangeResult {
    class Response(val response: PilotResponse) : PilotExchangeResult {
        override fun toString(): String = "Response(redacted)"
    }
    data object TimedOut : PilotExchangeResult
    data object Unavailable : PilotExchangeResult
}

/** Only an in-memory adapter is planned for this stage; no concrete HTTP transport exists. */
internal interface PilotExchange {
    suspend fun execute(request: PilotRequest): PilotExchangeResult
    fun close()
}
internal fun interface PilotExchangeFactory { fun open(): PilotExchange }

internal sealed interface PilotProtocolOutcome {
    sealed interface Denied : PilotProtocolOutcome
    data object Disabled : Denied
    data object AuthDenied : Denied
    data object InvalidRequest : Denied
    data object RateLimited : PilotProtocolOutcome
    data object TimedOut : PilotProtocolOutcome
    data object Unavailable : PilotProtocolOutcome
    data object EvidenceUnconfirmed : PilotProtocolOutcome
    data object InvalidResponse : PilotProtocolOutcome
    data object RedirectRejected : PilotProtocolOutcome
    class Answer(val text: String) : PilotProtocolOutcome {
        override fun toString(): String = "Answer(unverified, redacted)"
    }
}

/** Compile-safe deny-default RED scaffold. Deliberately unused by AiRepository. */
internal class AiPilotProtocolClient(
    private val approval: PilotTargetApproval? = null,
    private val credentials: PilotCredentialSupplier? = null,
    private val exchangeFactory: PilotExchangeFactory? = null,
    private val clock: PilotMonotonicClock = PilotMonotonicClock { 0L },
) {
    @Suppress("UNUSED_PARAMETER")
    suspend fun ask(question: String): PilotProtocolOutcome = PilotProtocolOutcome.Disabled
}
