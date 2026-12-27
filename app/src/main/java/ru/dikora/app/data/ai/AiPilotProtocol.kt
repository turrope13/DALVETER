package ru.dikora.app.data.ai

import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull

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

/** In-process only. No concrete exchange, endpoint, credential source or repository wiring. */
internal class AiPilotProtocolClient(
    private val approval: PilotTargetApproval? = null,
    private val credentials: PilotCredentialSupplier? = null,
    private val exchangeFactory: PilotExchangeFactory? = null,
    private val clock: PilotMonotonicClock? = null,
) {
    suspend fun ask(question: String): PilotProtocolOutcome = askInternal(question, null)

    internal suspend fun askWithPermit(question: String, permit: AiPilotRequestPermit): PilotProtocolOutcome =
        askInternal(question, permit)

    private suspend fun askInternal(question: String, permit: AiPilotRequestPermit?): PilotProtocolOutcome {
        if (permit != null && !permit.begin()) return PilotProtocolOutcome.AuthDenied
        val target = approval ?: return PilotProtocolOutcome.Disabled
        val supplier = credentials ?: return PilotProtocolOutcome.Disabled
        val factory = exchangeFactory ?: return PilotProtocolOutcome.Disabled
        val timer = clock ?: return PilotProtocolOutcome.Disabled
        if (!approvedSyntheticTarget(target)) return PilotProtocolOutcome.InvalidRequest
        if (question.isBlank() || question.length > MAX_QUESTION || !wellFormed(question, multiline = false)) {
            return PilotProtocolOutcome.InvalidRequest
        }
        val safeQuestion = sanitizeAiText(question, MAX_QUESTION).trim()
        if (safeQuestion.isBlank() || !wellFormed(safeQuestion, multiline = false)) return PilotProtocolOutcome.InvalidRequest
        val body = ("{\"question\":" + quoteJsonString(safeQuestion) + "}").toByteArray(Charsets.UTF_8)
        if (body.size > MAX_REQUEST_BYTES) return PilotProtocolOutcome.InvalidRequest
        currentCoroutineContext().ensureActive()
        val start = timer.nowMillis()
        if (start < 0L || start > Long.MAX_VALUE - TOTAL_TIMEOUT) return PilotProtocolOutcome.InvalidRequest
        val deadline = start + TOTAL_TIMEOUT
        val lease = try {
            supplier.acquire()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        } ?: return PilotProtocolOutcome.AuthDenied
        val afterAcquire = timer.nowMillis()
        if (!leaseValid(lease, target, supplier, afterAcquire)) return PilotProtocolOutcome.AuthDenied
        // The input is never allowed to contain the current ephemeral credential even if unlabeled.
        if (safeQuestion.contains(lease.credential)) return PilotProtocolOutcome.InvalidRequest
        val request = PilotRequest(
            target = target.target,
            method = "POST",
            headers = mapOf("Content-Type" to "application/json; charset=utf-8", "Accept" to "application/json",
                "Authorization" to "Bearer ${lease.credential}", "Cache-Control" to "no-store"),
            body = body,
            connectTimeoutMillis = CONNECT_TIMEOUT,
            readTimeoutMillis = READ_TIMEOUT,
            totalDeadlineMillis = deadline,
            followRedirects = false,
            allowProxy = false,
        )
        currentCoroutineContext().ensureActive()
        val beforeFactory = timer.nowMillis()
        if (!leaseValid(lease, target, supplier, beforeFactory)) return PilotProtocolOutcome.AuthDenied
        // Re-read the actual app request permit after credential acquisition/validation and before open.
        if (permit != null && !permit.stillCurrent()) return PilotProtocolOutcome.AuthDenied
        // The supplier/permit may consume the total budget, or the clock may roll back, before open.
        val afterSupplier = timer.nowMillis()
        if (lease.expiresAtMillis <= afterSupplier) return PilotProtocolOutcome.AuthDenied
        if (afterAcquire < start || beforeFactory < afterAcquire || afterSupplier < beforeFactory || afterSupplier >= deadline) return PilotProtocolOutcome.TimedOut
        currentCoroutineContext().ensureActive()
        val exchange = try {
            factory.open()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return PilotProtocolOutcome.Unavailable
        }
        var closed = false
        val result = try {
            executeOnce(exchange, request, lease, target, supplier, timer, start, permit)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            PilotProtocolOutcome.Unavailable
        } finally {
            try {
                exchange.close()
                closed = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // No exception text or body is logged. A close failure is not an accepted answer.
            }
        }
        currentCoroutineContext().ensureActive()
        // Revalidate after the exchange has closed, including failed/timeout responses.
        if (permit != null && !permit.stillCurrent()) return PilotProtocolOutcome.AuthDenied
        if (!closed) return PilotProtocolOutcome.Unavailable
        val finished = timer.nowMillis()
        if (!leaseValid(lease, target, supplier, finished)) return PilotProtocolOutcome.AuthDenied
        if (finished < start || finished >= deadline) return PilotProtocolOutcome.TimedOut
        return result
    }

    private suspend fun executeOnce(
        exchange: PilotExchange,
        request: PilotRequest,
        lease: PilotCredentialLease,
        target: PilotTargetApproval,
        supplier: PilotCredentialSupplier,
        timer: PilotMonotonicClock,
        start: Long,
        permit: AiPilotRequestPermit?,
    ): PilotProtocolOutcome {
        currentCoroutineContext().ensureActive()
        val before = timer.nowMillis()
        if (!leaseValid(lease, target, supplier, before)) return PilotProtocolOutcome.AuthDenied
        // Opening an exchange can run code; validate the real app request again before execute.
        if (permit != null && !permit.stillCurrent()) return PilotProtocolOutcome.AuthDenied
        val beforeExecute = timer.nowMillis()
        if (lease.expiresAtMillis <= beforeExecute) return PilotProtocolOutcome.AuthDenied
        if (before < start || beforeExecute < before || beforeExecute >= request.totalDeadlineMillis) return PilotProtocolOutcome.TimedOut
        currentCoroutineContext().ensureActive()
        // Coroutine bound for a cooperative in-memory exchange; not proof of actual model/process exit.
        val result = withTimeoutOrNull(request.totalDeadlineMillis - beforeExecute) {
            // Recheck inside the cooperative deadline too, directly before the synthetic execute.
            if (permit != null && !permit.stillCurrent()) return@withTimeoutOrNull PilotExchangeResult.Unavailable
            val atExecute = timer.nowMillis()
            if (lease.expiresAtMillis <= atExecute || atExecute < beforeExecute || atExecute >= request.totalDeadlineMillis) {
                return@withTimeoutOrNull PilotExchangeResult.TimedOut
            }
            currentCoroutineContext().ensureActive()
            exchange.execute(request)
        }
        currentCoroutineContext().ensureActive()
        if (permit != null && !permit.stillCurrent()) return PilotProtocolOutcome.AuthDenied
        if (result == null) return PilotProtocolOutcome.TimedOut
        val after = timer.nowMillis()
        if (!leaseValid(lease, target, supplier, after)) return PilotProtocolOutcome.AuthDenied
        if (permit != null && !permit.stillCurrent()) return PilotProtocolOutcome.AuthDenied
        val afterPermit = timer.nowMillis()
        if (lease.expiresAtMillis <= afterPermit) return PilotProtocolOutcome.AuthDenied
        if (after < beforeExecute || afterPermit < after || afterPermit >= request.totalDeadlineMillis) return PilotProtocolOutcome.TimedOut
        return when (result) {
            PilotExchangeResult.TimedOut -> PilotProtocolOutcome.TimedOut
            PilotExchangeResult.Unavailable -> PilotProtocolOutcome.Unavailable
            is PilotExchangeResult.Response -> decodeResponse(result.response, lease)
        }
    }
}

private const val MAX_QUESTION = 500
private const val MAX_REQUEST_BYTES = 4096
private const val MAX_RESPONSE_BYTES = 16384
private const val MAX_ANSWER = 1500
private const val CONNECT_TIMEOUT = 5000L
private const val READ_TIMEOUT = 30000L
private const val TOTAL_TIMEOUT = 35000L

// No real host can be accepted by this in-memory-only stage; canonical spelling and path only.
private val syntheticAuthority = Regex("(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+invalid")
private fun approvedSyntheticTarget(approval: PilotTargetApproval): Boolean =
    approval.approvedAuthority.length <= 253 && syntheticAuthority.matches(approval.approvedAuthority) &&
        approval.target == "https://${approval.approvedAuthority}/v1/ask"

private val syntheticCredential = Regex("[a-f0-9]{64}")
private fun leaseValid(lease: PilotCredentialLease, target: PilotTargetApproval, supplier: PilotCredentialSupplier, now: Long): Boolean {
    if (now < 0 || lease.expiresAtMillis <= now || lease.generation < 0 || lease.audience != target.approvedAuthority ||
        !syntheticCredential.matches(lease.credential)) return false
    return try {
        supplier.isCurrent(lease)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        false
    }
}

private fun wellFormed(text: String, multiline: Boolean): Boolean {
    var i = 0
    while (i < text.length) {
        val c = text[i]
        val codePoint = when {
            c.isHighSurrogate() -> {
                if (i + 1 >= text.length || !text[i + 1].isLowSurrogate()) return false
                Character.toCodePoint(c, text[i + 1])
            }
            c.isLowSurrogate() -> return false
            else -> c.code
        }
        if (Character.getType(codePoint) == Character.FORMAT.toInt()) return false
        if (Character.isISOControl(codePoint) && !(multiline && (codePoint == '\n'.code || codePoint == '\r'.code || codePoint == '\t'.code))) return false
        i += Character.charCount(codePoint)
    }
    return true
}

private fun quoteJsonString(text: String): String = buildString {
    append('"')
    for (c in text) {
        if (c == '"' || c == '\\') append('\\')
        append(c)
    }
    append('"')
}

private fun decodeResponse(response: PilotResponse, lease: PilotCredentialLease): PilotProtocolOutcome {
    // Non-success bodies and redirect locations are deliberately ignored, with no retry or follow.
    when (response.status) {
        in 300..399 -> return PilotProtocolOutcome.RedirectRejected
        401, 403 -> return PilotProtocolOutcome.AuthDenied
        429 -> return PilotProtocolOutcome.RateLimited
        408, 504 -> return PilotProtocolOutcome.TimedOut
        503 -> return PilotProtocolOutcome.Unavailable
        422 -> return PilotProtocolOutcome.EvidenceUnconfirmed
        200 -> Unit
        else -> return PilotProtocolOutcome.InvalidResponse
    }
    val type = response.contentType?.trim()?.lowercase(java.util.Locale.ROOT)
    if (type != "application/json" && type != "application/json; charset=utf-8") return PilotProtocolOutcome.InvalidResponse
    if (response.body.isEmpty() || response.body.size > MAX_RESPONSE_BYTES) return PilotProtocolOutcome.InvalidResponse
    val document = try {
        Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(response.body)).toString()
    } catch (_: Exception) {
        return PilotProtocolOutcome.InvalidResponse
    }
    val parsed = try {
        PilotResponseReader(document).read()
    } catch (_: IllegalArgumentException) {
        return PilotProtocolOutcome.InvalidResponse
    }
    val raw = parsed.answer
    if (raw.isBlank() || raw.length > MAX_ANSWER || !wellFormed(raw, multiline = true) || raw.contains(lease.credential)) {
        return PilotProtocolOutcome.InvalidResponse
    }
    if (parsed.confirmed != true) return PilotProtocolOutcome.EvidenceUnconfirmed
    val answer = sanitizeAiText(raw, MAX_ANSWER).trim()
    if (answer.isBlank() || !wellFormed(answer, multiline = true) || answer.contains(lease.credential)) return PilotProtocolOutcome.InvalidResponse
    // Confirmed is a protocol bit, NOT independent evidence or a trusted citation.
    return PilotProtocolOutcome.Answer(answer)
}

private class PilotResponseFields(val answer: String, val confirmed: Boolean?) {
    override fun toString(): String = "PilotResponseFields(redacted)"
}

/** Tiny strict reader for this single bounded flat response schema; no general JSON dependency. */
private class PilotResponseReader(private val document: String) {
    private var at = 0
    private fun whitespace() { while (at < document.length && document[at] in " \t\n\r") at++ }
    private fun consume(c: Char): Boolean { whitespace(); return if (at < document.length && document[at] == c) { at++; true } else false }
    private fun required(c: Char) { require(consume(c)) }
    private fun literal(s: String): Boolean {
        whitespace()
        if (!document.startsWith(s, at)) return false
        at += s.length
        return true
    }
    private fun string(): String {
        required('"')
        val result = StringBuilder()
        while (at < document.length) {
            val c = document[at++]
            when {
                c == '"' -> return result.toString().also { require(wellFormed(it, multiline = true)) }
                c == '\\' -> {
                    require(at < document.length)
                    when (val escaped = document[at++]) {
                        '"', '\\', '/' -> result.append(escaped)
                        'b' -> result.append('\b')
                        'f' -> result.append('\u000c')
                        'n' -> result.append('\n')
                        'r' -> result.append('\r')
                        't' -> result.append('\t')
                        'u' -> {
                            require(at + 4 <= document.length)
                            val hex = document.substring(at, at + 4)
                            require(hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' })
                            result.append(hex.toInt(16).toChar())
                            at += 4
                        }
                        else -> throw IllegalArgumentException("Invalid response")
                    }
                }
                c.code < 32 -> throw IllegalArgumentException("Invalid response")
                else -> result.append(c)
            }
        }
        throw IllegalArgumentException("Invalid response")
    }
    fun read(): PilotResponseFields {
        required('{')
        val seen = mutableSetOf<String>()
        var answer: String? = null
        var confirmed: Boolean? = null
        do {
            val key = string()
            require(seen.add(key))
            required(':')
            when (key) {
                "answer" -> answer = string()
                "confirmed" -> confirmed = when { literal("true") -> true; literal("false") -> false; else -> throw IllegalArgumentException("Invalid response") }
                "ref" -> { val ignored = string(); require(ignored.length <= 150) }
                else -> throw IllegalArgumentException("Invalid response")
            }
        } while (consume(','))
        required('}')
        whitespace()
        require(at == document.length)
        return PilotResponseFields(requireNotNull(answer), confirmed)
    }
}
