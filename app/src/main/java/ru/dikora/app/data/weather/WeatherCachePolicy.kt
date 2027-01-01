package ru.dikora.app.data.weather

/** Reject structurally empty and malformed payloads without deleting legacy storage. */
internal fun forecastPayloadUsable(f: WeatherForecast): Boolean {
    if ((f.gfsCache != null || f.sourceName == GFS_SOURCE_NAME) && !f.gfsProvenanceValid()) return false
    if (f.hourly.size > 500 || f.daily.size > 500) return false
    val total = f.hourly.size + f.daily.size + if (f.current == null) 0 else 1
    if (total !in 1..500) return false
    var hasData = false
    fun valid(value: Double?, range: ClosedFloatingPointRange<Double>) = value == null || value.isFinite() && value in range
    fun percent(value: Int?) = value == null || value in 0..100
    fun accept(p: WeatherForecastPoint): Boolean {
        if (!(p.time > 0L &&
            valid(p.temperatureC, -100.0..70.0) && valid(p.feelsLikeC, -100.0..70.0) &&
            valid(p.windSpeedMps, 0.0..150.0) && valid(p.windGustMps, 0.0..150.0) &&
            valid(p.precipitationNext6hMm, 0.0..1000.0) &&
            valid(p.precipitationMm, 0.0..1000.0) && valid(p.pressureHpa, 100.0..1200.0) &&
            valid(p.visibilityKm, 0.0..1000.0) &&
            percent(p.precipitationProbabilityPercent) && percent(p.humidityPercent) && percent(p.cloudCoverPercent) &&
            valid(p.cloudCoverPreviousIntervalPercent, 0.0..100.0) &&
            (p.windDirectionDegrees == null || p.windDirectionDegrees in 0..359) &&
            (p.sunriseAt == null || p.sunriseAt > 0L) && (p.sunsetAt == null || p.sunsetAt > 0L))) return false
        if (!hasData && forecastPointHasData(p)) hasData = true
        return true
    }
    fun acceptOrdered(points: List<WeatherForecastPoint>): Boolean {
        var previous = 0L
        for (point in points) {
            if (point.time <= previous || !accept(point)) return false
            previous = point.time
        }
        return true
    }
    if (f.current?.let { !accept(it) } == true) return false
    return acceptOrdered(f.hourly) && acceptOrdered(f.daily) && hasData
}

/** An expired cache may still be read as stale, but a future fetch time is untrustworthy. */
internal fun forecastCacheUsable(forecast: WeatherForecast, now: Long): Boolean =
    forecast.locationId.isNotBlank() && forecast.sourceName.isNotBlank() && forecast.fetchedAt in 1..now && forecastPayloadUsable(forecast)

/** Called inside the storage transaction; null permits replacement or an identical retry. */
internal fun forecastReplacementProblem(previous: WeatherForecast?, incoming: WeatherForecast, now: Long): String? {
    if (!forecastCacheUsable(incoming, now)) return "Неверное время, источник или содержимое прогноза."
    if (previous == null) return null
    if (previous.locationId != incoming.locationId) return "Прогноз относится к другому месту."
    // Recover from a previously saved future timestamp after a clock correction.
    if (!forecastCacheUsable(previous, now)) return null
    // Keep readable history when a replacement claims an expiry at/before its own receipt.
    // Such payloads remain readable as stale when no usable prior forecast exists.
    if (incoming != previous && incoming.validUntil?.let { it <= incoming.fetchedAt } == true)
        return "Некорректный срок прогноза. Последние сохранённые данные не заменены."
    if (incoming.fetchedAt < previous.fetchedAt) return "Более свежий прогноз уже сохранён."
    if (incoming.fetchedAt == previous.fetchedAt && incoming != previous) return "Получены разные прогнозы с одинаковым временем обновления."
    if (previous.status(now) == WeatherDataStatus.CURRENT && incoming.status(now) != WeatherDataStatus.CURRENT)
        return "Устаревший прогноз не заменяет действующий кэш."
    return null
}

/** Fresh cached forecasts must be reused until expiry, including manual refresh. */
internal fun forecastMayServeWithoutRequest(forecast: WeatherForecast?, now: Long): Boolean =
    forecast != null && forecastCacheUsable(forecast, now) && forecast.status(now) == WeatherDataStatus.CURRENT


internal data class ForecastSample(val point: WeatherForecastPoint, val upcoming: Boolean)
private const val SAMPLE_WINDOW_MS = 2 * 60 * 60 * 1000L

/** Independent clocks: a fresh cache may still lack any recent observation or near-term forecast. */
internal fun WeatherForecast.nearbySample(now: Long, requireTemperature: Boolean = false): ForecastSample? {
    if (!forecastCacheUsable(this, now) || status(now) != WeatherDataStatus.CURRENT) return null
    fun useful(p: WeatherForecastPoint) = if (requireTemperature) p.temperatureC != null else forecastPointHasData(p)
    current?.takeIf { it.time <= now && now - it.time <= SAMPLE_WINDOW_MS && useful(it) }
        ?.let { return ForecastSample(it, false) }
    return hourly.firstOrNull { it.time >= now && it.time - now <= SAMPLE_WINDOW_MS && useful(it) }
        ?.let { ForecastSample(it, true) }
}

/** Limits the number of heavy Compose cards even for a full 500-point local response. */
internal data class ForecastPage(val points: List<WeatherForecastPoint>, val number: Int, val pages: Int, val total: Int)
internal fun forecastPage(points: List<WeatherForecastPoint>, requested: Int): ForecastPage {
    val size = 12
    val total = points.count(::forecastPointHasData)
    if (total == 0) return ForecastPage(emptyList(), 0, 0, 0)
    val pages = (total - 1) / size + 1
    val index = requested.coerceIn(0, pages - 1)
    val selected = points.asSequence().filter(::forecastPointHasData).drop(index * size).take(size).toList()
    return ForecastPage(selected, index + 1, pages, total)
}
