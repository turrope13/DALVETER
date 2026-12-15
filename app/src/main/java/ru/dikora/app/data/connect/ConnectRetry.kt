package ru.dikora.app.data.connect

import java.io.IOException
import java.net.ProtocolException
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import javax.net.ssl.SSLException

/** Never include remote content, credentials, addresses or exception messages in diagnostics. */
enum class ConnectFailure(val label: String) {
    NETWORK("Сетевая ошибка"), SERVER("Сервер временно недоступен"), RATE_LIMIT("Сервер ограничил частоту запросов"),
    AUTH("Сервер отклонил доступ"), TLS("Ошибка защищённого соединения"), HTTP("Несовместимый HTTP-ответ"),
    FORMAT("Некорректный формат ответа"), LONG_WAIT("Сервер просит слишком долгую паузу")
}
class ConnectHttpFailure(val status: Int, val retryAfter: String? = null): IOException("HTTP failure")
class ConnectFormatFailure: IOException("Invalid response format")
data class RetryDecision(val failure: ConnectFailure?, val delaySeconds: Long?, val consecutiveFailures: Int) {
    val stopped get() = delaySeconds == null
    fun safeText(): String = failure?.label?.let { label ->
        if(stopped) "$label. Автоопрос остановлен; проверьте настройки." else "$label. Повтор не ранее чем через $delaySeconds с."
    } ?: "Ответ получен; следующий запрос через $delaySeconds с."
}

/** Single-owner policy, reset only by success or an explicit new session. No persisted secrets. */
class ConnectRetry(private val cadence: ConnectCadence = ConnectCadence.STANDARD, private val jitter: (Long) -> Long = { kotlin.random.Random.nextLong(0, it + 1) }) {
    var decision = RetryDecision(null,cadence.seconds,0); private set
    fun success(): RetryDecision {
        if (!decision.stopped) decision=RetryDecision(null,cadence.seconds,0)
        return decision
    }
    fun fail(error: Exception, now: Instant): RetryDecision {
        if(decision.stopped) return decision
        val count=(decision.consecutiveFailures+1).coerceAtMost(1000)
        val kind=when(error) {
            is ConnectHttpFailure -> when(error.status) {
                401,403 -> ConnectFailure.AUTH
                429 -> ConnectFailure.RATE_LIMIT
                408,425,500,502,503,504 -> ConnectFailure.SERVER
                else -> ConnectFailure.HTTP
            }
            is SSLException -> ConnectFailure.TLS
            is ConnectFormatFailure, is ProtocolException -> ConnectFailure.FORMAT
            is IOException -> ConnectFailure.NETWORK
            else -> ConnectFailure.FORMAT
        }
        val base=(cadence.seconds shl count.coerceAtMost(3)).coerceAtMost(60)
        val retryAfter=if(error is ConnectHttpFailure && error.status in setOf(429,503)) retryAfterSeconds(error.retryAfter,now) else null
        val reason=if(retryAfter!=null && retryAfter>300) ConnectFailure.LONG_WAIT else kind
        val delay=when(reason) {
            ConnectFailure.NETWORK,ConnectFailure.SERVER,ConnectFailure.RATE_LIMIT -> maxOf(base + jitter(5).coerceIn(0,5),retryAfter?:0)
            else -> null
        }
        decision=RetryDecision(reason,delay,count); return decision
    }
}
internal fun retryAfterSeconds(raw: String?, now: Instant): Long? {
    val value=raw?.trim()?.takeIf{it.length in 1..128} ?: return null
    if(value.all{it in '0'..'9'}) return value.toLongOrNull() ?: Long.MAX_VALUE
    return runCatching {
        val seconds=Duration.between(now,ZonedDateTime.parse(value,DateTimeFormatter.RFC_1123_DATE_TIME).toInstant())
        if(seconds.isNegative) 0 else seconds.seconds + if(seconds.nano>0) 1 else 0
    }.getOrNull()
}
