package ru.dikora.app.data.weather

import java.util.concurrent.CancellationException

/** Candidate end-to-end refresh on an IO worker. No live provider registration.
 * Storage callbacks must be the same transactional store. Consent must be live, not a captured Boolean.
 * This does not synchronize revocation with disk commits; the Android consent owner must provide that gate. */
internal class MetRefreshPipeline(
    private val session: MetRequestSession,
    private val load: () -> WeatherLoadResult,
    private val update: (() -> Boolean, (WeatherSnapshot) -> WeatherSnapshot) -> WeatherWriteResult
) {
    fun refresh(requested: WeatherLocation, clock: () -> Long, terms: () -> Boolean,
                consent: () -> Boolean, contact: String?, checkCancellation: () -> Unit = {},
                access: () -> MetForegroundAccess = { MetForegroundAccess() }): WeatherForecastResult {
        fun authorized() = terms() && consent() && access().allowsDispatch(requested)
        fun failure(message: String) = WeatherForecastResult.Failure(message)
        fun unavailable(message: String) = WeatherForecastResult.Unavailable(message)
        fun sameLocation(a: WeatherLocation, b: WeatherLocation) = a.id == b.id &&
            a.mapPlaceId == b.mapPlaceId && a.latitude == b.latitude && a.longitude == b.longitude
        try {
            checkCancellation()
            val initial = load() as? WeatherLoadResult.Success ?: return failure("Не удалось прочитать погодный кэш")
            val location = initial.locations.singleOrNull { it.id == requested.id }
                ?.takeIf { sameLocation(it, requested) } ?: return unavailable("Место запроса изменилось")
            val matches = initial.forecasts.filter { it.locationId == location.id }
            if (matches.size > 1) return failure("Неоднозначный погодный кэш")
            val previous = matches.singleOrNull()
            val now = clock()
            if (now <= 0L) return failure("Некорректное время")
            val cached = previous?.let { MetCacheTransaction.cached(location, it) }
            fun withCacheWarning(message: String): String {
                val warning = cached?.forecast?.let { MetCacheWarning.describe(it.fetchedAt, it.validUntil, clock()) }
                return if (warning == null) message else "$message\n$warning"
            }
            if (cached != null && forecastMayServeWithoutRequest(previous, now)) {
                checkCancellation()
                return WeatherForecastResult.Available(cached.forecast, fromCache = true)
            }
            // A 304 cannot recover a cache without future usable points or with a future receipt time.
            val headers = cached?.takeIf { forecastCacheUsable(it.forecast, now) &&
                it.forecast.hourly.any { p -> p.time >= now && forecastPointHasData(p) } }?.headers
            val dispatched = session.dispatch(location, clock, terms, consent, contact, headers, checkCancellation, access)
            when (dispatched) {
                is MetRequestSession.Result.Blocked -> return unavailable(withCacheWarning(dispatched.reason))
                MetRequestSession.Result.ReuseCache -> return unavailable(withCacheWarning("Кэш требует повторной проверки"))
                is MetRequestSession.Result.Received -> {
                    val response = dispatched.response
                    if (response.status !in setOf(200, 304)) return unavailable(withCacheWarning("Источник временно недоступен (HTTP ${response.status})"))
                    checkCancellation()
                    if (!authorized()) return unavailable("Нет разрешения на обновление MET")
                    val document = response.document(checkCancellation)
                    val saved = update({ checkCancellation(); authorized() }) { snapshot ->
                        checkCancellation()
                        require(authorized()) { "Нет разрешения на обновление MET" }
                        require(initial.sameSelection(snapshot.locations, location.id)) { "Выбор места изменился" }
                        val commitAt = clock()
                        require(dispatched.receivedAt in now..commitAt) { "Время изменилось во время запроса" }
                        val updated = MetCacheTransaction.apply(snapshot, location, previous, dispatched.request,
                            dispatched.receivedAt, response.status, response.expires, response.lastModified,
                            response.retryAfter, document, terms(), consent())
                        val forecast = updated.forecasts.single { it.locationId == location.id }
                        require(forecastMayServeWithoutRequest(forecast, commitAt)) { "Прогноз устарел до сохранения" }
                        checkCancellation()
                        require(authorized()) { "Нет разрешения на обновление MET" }
                        updated
                    }
                    checkCancellation()
                    if (!authorized()) return unavailable("Нет разрешения на обновление MET")
                    if (saved !is WeatherWriteResult.Updated) return failure("Сохранение прогноза не подтверждено")
                    val storedLocation = saved.snapshot.locations.singleOrNull { it.id == location.id }
                    val forecast = saved.snapshot.forecasts.singleOrNull { it.locationId == location.id }
                    if (storedLocation == null || !sameLocation(location, storedLocation) || forecast == null ||
                        MetCacheTransaction.cached(storedLocation, forecast) == null ||
                        !forecastMayServeWithoutRequest(forecast, clock())) return failure("Сохранённый прогноз не подтверждён")
                    return WeatherForecastResult.Available(forecast, fromCache = response.status == 304)
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return failure("Не удалось безопасно обновить прогноз MET")
        }
    }
}
