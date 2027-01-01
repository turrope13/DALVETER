package ru.dikora.app.data.weather

import java.util.concurrent.CancellationException

/** Dedicated coarse public GFS model cache. Geographic admission is local and fail-closed. */
internal class GfsGpsForecastBridge(
    private val coverage: GfsRussiaCoverage?,
    private val storage: WeatherStorage,
    private val fetch: (WeatherGpsCell, () -> Unit) -> WeatherGatewayHttpResult,
    private val clock: () -> Long = System::currentTimeMillis,
) : GpsForecastBridge {
    private data class Saved(val cell: WeatherGpsCell, val forecast: WeatherForecast)

    /** Raw coordinates are evaluated in memory only, without persistence or dispatch. */
    override fun cellForCoordinates(latitude: Double, longitude: Double): WeatherGpsCell? {
        if (coverage?.contains(latitude, longitude) != true) return null
        return WeatherGpsCell.fromGfsCoordinates(latitude, longitude)?.takeIf(::covered)
    }

    private fun covered(cell: WeatherGpsCell): Boolean =
        cell.kind == WeatherGpsCellKind.GFS &&
            coverage?.contains(cell.latitudeKey.toDouble(), cell.longitudeKey.toDouble()) == true

    private fun verified(snapshot: WeatherSnapshot): Saved? {
        require(snapshot.observations.isEmpty()) { "GPS-кэш не должен содержать личные наблюдения" }
        if (snapshot.locations.isEmpty() && snapshot.forecasts.isEmpty()) return null
        val location = snapshot.locations.single()
        val forecast = snapshot.forecasts.single()
        val lat = requireNotNull(location.latitude)
        val lon = requireNotNull(location.longitude)
        val cell = requireNotNull(cellForCoordinates(lat, lon))
        require(location.id == cell.id && location.name == "Приблизительная геопозиция" &&
            location.mapPlaceId == null && !location.isFavorite && location.lastUsedAt == forecast.fetchedAt)
        require(lat == cell.latitudeKey.toDouble() && lon == cell.longitudeKey.toDouble() &&
            forecast.belongsTo(location) && forecastPayloadUsable(forecast))
        val meta = requireNotNull(forecast.gfsCache)
        require(forecast.metCache == null && forecast.sourceName == GFS_SOURCE_NAME &&
            forecast.attribution == GFS_ATTRIBUTION && meta.gridLatitude == lat && meta.gridLongitude == lon)
        return Saved(cell, forecast)
    }

    private fun read(): Result<Saved?> = runCatching {
        when (val loaded = storage.load()) {
            is WeatherLoadResult.Success -> verified(WeatherSnapshot(loaded.locations, loaded.observations, loaded.forecasts))
            is WeatherLoadResult.Failure -> error("GPS-кэш не прочитан")
        }
    }

    private fun available(saved: Saved, savedOnly: Boolean): GpsWeatherResult.Available =
        GpsWeatherResult.Available(saved.cell, saved.forecast, savedOnly, saved.forecast.gfsCache?.modelRunAt)

    override fun lastSaved(): GpsWeatherResult {
        val saved = read().getOrElse { return GpsWeatherResult.Unavailable("Не удалось прочитать GPS-кэш") }
            ?: return GpsWeatherResult.Unavailable("Нет сохранённого прогноза по геопозиции")
        if (!forecastCacheUsable(saved.forecast, clock()))
            return GpsWeatherResult.Unavailable("Время или содержимое сохранённого прогноза не подтверждено")
        return available(saved, true)
    }

    override fun refresh(cell: WeatherGpsCell, isConsentGranted: () -> Boolean, isSelectionStillCurrent: () -> Boolean,
                checkCancellation: () -> Unit): GpsWeatherResult {
        checkCancellation()
        if (!covered(cell)) return GpsWeatherResult.Unavailable("Геопозиция вне зоны покрытия")
        val now = clock()
        if (now <= 0L) return GpsWeatherResult.Unavailable("Проверьте системное время")
        fun permitted(): Boolean = isConsentGranted() && isSelectionStillCurrent()
        fun check() { checkCancellation(); require(permitted()) { "Передача геопозиции отключена или место изменено" } }
        if (!permitted()) return GpsWeatherResult.Unavailable("Нет согласия на запрос для выбранной геопозиции")
        val saved = read().getOrElse { return GpsWeatherResult.Unavailable("GPS-кэш не прочитан; исходные данные сохранены") }
        val matching = saved?.takeIf { it.cell == cell && forecastCacheUsable(it.forecast, now) }
        fun fallback(): GpsWeatherResult {
            if (!permitted()) return GpsWeatherResult.Unavailable("Запрос геопозиции отменён")
            return matching?.takeIf { forecastCacheUsable(it.forecast, clock()) }?.let { available(it, true) }
                ?: GpsWeatherResult.Unavailable("Не удалось получить прогноз для выбранной геопозиции")
        }
        return try {
            check()
            if (matching != null && forecastMayServeWithoutRequest(matching.forecast, now))
                return available(matching, false)
            val response = fetch(cell, ::check)
            check()
            if (response !is WeatherGatewayHttpResult.Ok) return fallback()
            val incoming = DynamicalPointDecoder.decodeGps(cell, response.body, clock(), ::check)
            val written = storage.updateGuarded(beforeCommit = { checkCancellation(); permitted() }) { snapshot ->
                check()
                val previous = verified(snapshot)?.takeIf { it.cell == cell }?.forecast
                forecastReplacementProblem(previous, incoming, clock())?.let { error(it) }
                WeatherSnapshot(locations = listOf(cell.location(incoming.fetchedAt)), forecasts = listOf(incoming))
            }
            check()
            if (written !is WeatherWriteResult.Updated) return fallback()
            val confirmed = verified(written.snapshot) ?: return fallback()
            if (confirmed.cell != cell || confirmed.forecast != incoming) return fallback()
            available(confirmed, false)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            fallback()
        }
    }
}
