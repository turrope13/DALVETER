package ru.dikora.app.data.weather

import java.util.concurrent.CancellationException

/** Separate coarse-GPS state; must never be treated as a regional center or actual observed weather. */
internal sealed interface GpsWeatherResult {
    data class Available(val cell: WeatherGpsCell, val forecast: WeatherForecast, val savedOnly: Boolean, val sourceTimeMs: Long? = null) : GpsWeatherResult
    data class Unavailable(val message: String) : GpsWeatherResult
}

/** Region/weather observations remain in their original store. Pass gpsForecastCache only. */
internal class WeatherGpsGatewayBridge(
    private val storage: WeatherStorage,
    private val fetch: (WeatherGpsCell, () -> Unit) -> WeatherGatewayHttpResult,
    private val clock: () -> Long = System::currentTimeMillis,
) : GpsForecastBridge {
    override fun cellForCoordinates(latitude: Double, longitude: Double): WeatherGpsCell? =
        WeatherGpsCell.fromCoordinates(latitude, longitude)

    private data class Saved(val cell: WeatherGpsCell, val forecast: WeatherForecast)

    private fun verified(snapshot: WeatherSnapshot): Saved? {
        require(snapshot.observations.isEmpty()) { "GPS-кэш не должен содержать личных наблюдений" }
        if (snapshot.locations.isEmpty() && snapshot.forecasts.isEmpty()) return null
        val location = snapshot.locations.single()
        val forecast = snapshot.forecasts.single()
        val lat = requireNotNull(location.latitude)
        val lon = requireNotNull(location.longitude)
        val cell = requireNotNull(WeatherGpsCell.fromCoordinates(lat, lon))
        require(location.id == cell.id && location.name == "Приблизительная геопозиция" && location.mapPlaceId == null && !location.isFavorite)
        require(lat == cell.latitudeKey.toDouble() && lon == cell.longitudeKey.toDouble() && forecast.belongsTo(location))
        require(forecast.metCache != null && forecast.sourceName == MetForecastAdapter.SOURCE && forecast.attribution == MetForecastAdapter.CREDIT)
        return Saved(cell, forecast)
    }

    private fun read(): Result<Saved?> = runCatching {
        when (val loaded = storage.load()) {
            is WeatherLoadResult.Success -> verified(WeatherSnapshot(loaded.locations, loaded.observations, loaded.forecasts))
            is WeatherLoadResult.Failure -> error("GPS-кэш не прочитан")
        }
    }

    /** Explicitly last saved cell, never masquerades as a fresh device fix. Does not dispatch. */
    override fun lastSaved(): GpsWeatherResult {
        val saved = read().getOrElse { return GpsWeatherResult.Unavailable("Не удалось прочитать GPS-кэш") }
            ?: return GpsWeatherResult.Unavailable("Нет сохранённого прогноза по геопозиции")
        if (!forecastCacheUsable(saved.forecast, clock())) return GpsWeatherResult.Unavailable("Время или содержимое сохранённого прогноза не подтверждено")
        return GpsWeatherResult.Available(saved.cell, saved.forecast, savedOnly = true)
    }

    override fun refresh(cell: WeatherGpsCell, isConsentGranted: () -> Boolean, isSelectionStillCurrent: () -> Boolean,
                checkCancellation: () -> Unit): GpsWeatherResult {
        checkCancellation()
        if (cell.kind != WeatherGpsCellKind.MET) return GpsWeatherResult.Unavailable("MET GPS требует ячейку своего источника")
        val now = clock()
        if (now <= 0L) return GpsWeatherResult.Unavailable("Проверьте системное время")
        val saved = read().getOrElse { return GpsWeatherResult.Unavailable("GPS-кэш не прочитан; исходные данные не изменены") }
        val matching = saved?.takeIf { it.cell == cell && forecastCacheUsable(it.forecast, now) }
        fun permitted(): Boolean = isConsentGranted() && isSelectionStillCurrent()
        fun check() { checkCancellation(); require(permitted()) { "Передача геопозиции отключена или место изменено" } }
        if (!permitted()) return matching?.let { GpsWeatherResult.Available(cell, it.forecast, savedOnly = true) }
            ?: GpsWeatherResult.Unavailable("Нет согласия на запрос для выбранной геопозиции")
        if (matching != null && forecastMayServeWithoutRequest(matching.forecast, now))
            return GpsWeatherResult.Available(cell, matching.forecast, savedOnly = false)
        fun fallback(): GpsWeatherResult = matching?.takeIf { forecastCacheUsable(it.forecast, clock()) }?.let {
            GpsWeatherResult.Available(cell, it.forecast, savedOnly = true)
        } ?: GpsWeatherResult.Unavailable("Не удалось получить прогноз для выбранной геопозиции")
        return try {
            check()
            val response = fetch(cell, ::check)
            check()
            if (response !is WeatherGatewayHttpResult.Ok) return fallback()
            val decoded = WeatherGpsCellDecoder.decode(cell, response.body, clock(), ::check)
            val incoming = decoded.forecast
            val written = storage.updateGuarded(beforeCommit = { checkCancellation(); permitted() }) { snapshot ->
                check()
                val previous = verified(snapshot)?.takeIf { it.cell == cell }?.forecast
                val expiryOnlyRevalidation = previous != null && previous.metCache != null && incoming.metCache != null &&
                    previous.validUntil != null && incoming.validUntil != null && incoming.validUntil > previous.validUntil &&
                    incoming.copy(validUntil = previous.validUntil) == previous && forecastMayServeWithoutRequest(incoming, clock())
                if (!expiryOnlyRevalidation) forecastReplacementProblem(previous, incoming, clock())?.let { error(it) }
                // The dedicated store contains only a single immutable forecast+coarse cell, no user notes or favorite places.
                WeatherSnapshot(locations = listOf(cell.location(incoming.fetchedAt)), forecasts = listOf(incoming))
            }
            check()
            if (written !is WeatherWriteResult.Updated) return fallback()
            val confirmed = verified(written.snapshot) ?: return fallback()
            if (confirmed.cell != cell || confirmed.forecast != incoming) return fallback()
            GpsWeatherResult.Available(cell, confirmed.forecast, savedOnly = false, sourceTimeMs = decoded.sourceTimeMs)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            if (!permitted()) GpsWeatherResult.Unavailable("Запрос геопозиции отменён") else fallback()
        }
    }
}
