package ru.dikora.app.data.weather

import android.content.Context
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

internal sealed interface DynamicalAdmission {
    data object Allowed : DynamicalAdmission
    data class Wait(val retryAfterSeconds: Long) : DynamicalAdmission
    data object Unavailable : DynamicalAdmission
}

/**
 * Durable admission for a public-point request. Stores only a public region code and deadlines,
 * not GPS, identifiers, responses, or consent. Reserve before dispatch; failed requests still
 * consume the local interval. Valid forecasts are independently cached by the guarded repository.
 */
internal class DynamicalRequestGate(context: Context) {
    companion object {
        const val PREFERENCES_NAME = "dalveter_dynamical_request_gate"
        private const val GLOBAL_KEY = "globalNextAllowedAt"
        private const val GLOBAL_INTERVAL_MS = 15_000L
        private const val REGION_INTERVAL_MS = 300_000L
        private val LOCK = Any()
        private var uncertain = false
    }

    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    private fun regionKey(regionId: String) = "regionNextAllowedAt_$regionId"
    private fun valid(regionId: String, now: Long) =
        now in 1..Long.MAX_VALUE - REGION_INTERVAL_MS && WeatherGatewayDecoder.centerFor(regionId) != null

    private fun read(key: String): Long? =
        runCatching { preferences.getLong(key,0L) }.getOrNull()?.takeIf { it >= 0L }

    private fun commit(key: String, global: Long, regional: Long): Boolean {
        val ok = runCatching {
            preferences.edit().putLong(GLOBAL_KEY,global).putLong(key,regional).commit() &&
                preferences.getLong(GLOBAL_KEY,-1L) == global && preferences.getLong(key,-1L) == regional
        }.getOrDefault(false)
        if (!ok) uncertain = true // a failed durable write may have mutated process memory
        return ok
    }

    @Suppress("UNUSED_PARAMETER")
    fun reserveGps(now: Long, check: () -> Unit): DynamicalAdmission {
        check()
        return DynamicalAdmission.Unavailable
    }

    @Suppress("UNUSED_PARAMETER")
    fun deferGps(now: Long, retryAfterRaw: String?): Boolean = false

    fun reserve(regionId: String, now: Long, check: () -> Unit): DynamicalAdmission {
        check()
        if (!valid(regionId,now)) return DynamicalAdmission.Unavailable
        return synchronized(LOCK) {
            if (uncertain) return@synchronized DynamicalAdmission.Unavailable
            val key = regionKey(regionId)
            val global = read(GLOBAL_KEY) ?: return@synchronized DynamicalAdmission.Unavailable
            val regional = read(key) ?: return@synchronized DynamicalAdmission.Unavailable
            val deadline = maxOf(global,regional)
            if (deadline > now) {
                val remaining = deadline - now
                return@synchronized DynamicalAdmission.Wait(remaining / 1000L + if (remaining % 1000L == 0L) 0L else 1L)
            }
            check()
            if (commit(key,now + GLOBAL_INTERVAL_MS,now + REGION_INTERVAL_MS))
                DynamicalAdmission.Allowed else DynamicalAdmission.Unavailable
        }
    }

    /** Respect a provider backoff across all region requests; never shorten existing deadlines. */
    fun defer(regionId: String, now: Long, retryAfterRaw: String?): Boolean {
        if (!valid(regionId,now)) return false
        return synchronized(LOCK) {
            if (uncertain) return@synchronized false
            val key = regionKey(regionId)
            val global = read(GLOBAL_KEY) ?: return@synchronized false
            val regional = read(key) ?: return@synchronized false
            val raw = retryAfterRaw?.trim()?.takeIf { it.length in 1..80 }
            val deadline = if (raw != null && raw.all { it in '0'..'9' }) {
                raw.toLongOrNull()?.let { seconds ->
                    runCatching { Math.addExact(now,Math.multiplyExact(seconds,1000L)) }.getOrDefault(Long.MAX_VALUE)
                } ?: Long.MAX_VALUE
            } else {
                raw?.let { runCatching { ZonedDateTime.parse(it,DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() }.getOrNull() }
                    ?.takeIf { it >= now } ?: (now + REGION_INTERVAL_MS)
            }
            val until = maxOf(now + GLOBAL_INTERVAL_MS,deadline)
            commit(key,maxOf(global,until),maxOf(regional,until))
        }
    }
}
