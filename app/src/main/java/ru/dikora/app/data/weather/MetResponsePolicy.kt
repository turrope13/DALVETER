package ru.dikora.app.data.weather

/** Pure response handling. No network, persistence or implicit location consent. */
internal object MetResponsePolicy {
    private const val MAX_CACHE_MILLIS = 24 * 60 * 60 * 1000L
    data class Cached(val forecast: WeatherForecast, val headers: MetForecastAdapter.CacheHeaders)
    sealed interface Outcome {
        data class Updated(val cache: Cached) : Outcome
        data class Unavailable(val reason: String, val retryAt: Long? = null) : Outcome
    }

    /** The caller must commit forecast + validators atomically, and enforce retryAt before transport.
     * A 304 is accepted only for the exact forecast that supplied the request validator. */
    fun handle(location: WeatherLocation, request: MetForecastAdapter.RequestPlan.Request,
               now: Long, status: Int, expires: String?, lastModified: String?, retryAfter: String?,
               document: Map<String, Any?>?, previous: Cached?, termsAccepted: Boolean,
               consentStillGranted: Boolean): Outcome {
        fun unavailable(reason: String, retryAt: Long? = null) = Outcome.Unavailable(reason, retryAt)
        if (!termsAccepted || !consentStillGranted) return unavailable("Согласие или разрешение отсутствует")
        if (now <= 0L || now > Long.MAX_VALUE - MAX_CACHE_MILLIS) return unavailable("Некорректное время")
        val key = MetForecastAdapter.coordinateKey(location)
        if (key == null || key != request.key || location.id.isBlank()) return unavailable("Место запроса изменилось")
        if (status == 429 || status == 503) {
            val earliest = now + 60_000L
            val deadline = retryAfter?.takeIf { it.length <= 80 }?.trim()?.let { value ->
                // Do not shorten a valid server delay. Saturate overflowing seconds conservatively.
                if (value.matches(Regex("[0-9]+"))) {
                    val seconds = value.toLongOrNull() ?: Long.MAX_VALUE
                    if (seconds > (Long.MAX_VALUE - now) / 1000L) Long.MAX_VALUE else now + seconds * 1000L
                } else MetForecastAdapter.parseHttpDate(value)
            } ?: (now + if (status == 429) 15 * 60 * 1000L else 5 * 60 * 1000L)
            return unavailable("Источник временно недоступен", maxOf(earliest, deadline))
        }
        if (status != 200 && status != 304) return unavailable("Источник вернул неподдерживаемый HTTP-статус")
        val expiry = expires?.let(MetForecastAdapter::parseHttpDate)
            ?.takeIf { it > now }
            ?: return unavailable("Нет действующего срока кэша")
        val modified = lastModified?.takeIf { MetForecastAdapter.parseHttpDate(it)?.let { t -> t in 1..now } == true }
        if (status == 304) {
            val old = previous ?: return unavailable("Нет сохранённого прогноза для 304")
            val validator = request.headers["If-Modified-Since"]
            if (document != null || validator == null || old.headers.key != key || old.headers.lastModified != validator ||
                old.forecast.locationId != location.id || old.forecast.sourceName != MetForecastAdapter.SOURCE ||
                !forecastCacheUsable(old.forecast, now) || old.forecast.fetchedAt >= now ||
                old.forecast.hourly.none { it.time >= now && forecastPointHasData(it) } ||
                (lastModified != null && modified != validator)) return unavailable("304 не соответствует сохранённому прогнозу")
            // fetchedAt is the original receipt time, not the revalidation time.
            return Outcome.Updated(Cached(old.forecast.copy(validUntil = expiry), old.headers.copy(expiresAt = expiry)))
        }
        if (document == null) return unavailable("Ответ не содержит прогноза")
        val forecast = try { MetForecastAdapter.decode(location, now, expiry, document) }
            catch (_: Exception) { return unavailable("Некорректное содержимое прогноза") }
        if (forecast.hourly.none { it.time >= now && forecastPointHasData(it) }) return unavailable("В прогнозе нет будущих данных")
        return Outcome.Updated(Cached(forecast, MetForecastAdapter.CacheHeaders(key, expiry, modified)))
    }
}
