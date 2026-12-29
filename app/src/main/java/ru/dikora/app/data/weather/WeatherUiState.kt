package ru.dikora.app.data.weather

/**
 * Exhaustive 16-state model required by Weather Lab Specification §10.
 * Every state has distinct UI copy, visual semantics, and explicit allowed actions.
 */
internal sealed interface WeatherUiState {
    /** 1. First launch, no region/forecast configured yet. */
    data object FirstEmpty : WeatherUiState

    /** 2. Active request without synthetic numbers. */
    data class Loading(val center: MetRegionCenters.Center?) : WeatherUiState

    /** 3. Fresh forecast loaded online in current session. */
    data class FreshOnline(
        val center: MetRegionCenters.Center,
        val forecast: WeatherForecast,
        val sample: ForecastSample,
        val sourceTimeMs: Long? = null,
    ) : WeatherUiState

    /** 4. Valid cached forecast served within TTL (no network request). */
    data class ValidCache(
        val center: MetRegionCenters.Center,
        val forecast: WeatherForecast,
        val sample: ForecastSample,
    ) : WeatherUiState

    /** 5. Expired cache shown honestly as historical/last-known data, never as "now". */
    data class StaleOffline(
        val center: MetRegionCenters.Center,
        val forecast: WeatherForecast,
        val reason: String,
    ) : WeatherUiState

    /** 6. Offline and no usable cache exists. */
    data class OfflineWithoutData(val center: MetRegionCenters.Center?) : WeatherUiState

    /** 7. End-user has not granted transfer consent or revoked it. */
    data class NoConsent(val center: MetRegionCenters.Center?) : WeatherUiState

    /** 8. User denied Android GPS permission (reference city still usable). */
    data class DeniedGps(val center: MetRegionCenters.Center?) : WeatherUiState

    /** 9. Region or custom place is unknown / has no reference center. */
    data class UnknownLocation(val message: String) : WeatherUiState

    /** 10. Region changed mid-flight; previous response invalidated. */
    data class ChangedLocationPending(val center: MetRegionCenters.Center) : WeatherUiState

    /** 11. Gateway or upstream MET unavailable. */
    data class ProviderUnavailable(val center: MetRegionCenters.Center?, val detail: String) : WeatherUiState

    /** 12. HTTP 429 or 503 with optional Retry-After. */
    data class RateLimited(val center: MetRegionCenters.Center?, val retryAfterRaw: String?) : WeatherUiState

    /** 13. Gateway returned invalid JSON, mismatched coordinates, or unknown schemaVersion. */
    data class InvalidSchema(val center: MetRegionCenters.Center?) : WeatherUiState

    /** 14. Device clock is behind forecast fetchedAt or invalid. */
    data class ClockError(val detail: String) : WeatherUiState

    /** 15. User cancelled refresh; not an error. */
    data class Cancelled(val center: MetRegionCenters.Center?) : WeatherUiState

    /** 16. Forecast is structurally valid, but near-term or specific metrics are missing. */
    data class PartialForecast(
        val center: MetRegionCenters.Center,
        val forecast: WeatherForecast,
        val detail: String,
    ) : WeatherUiState
}

/** Reads only local data. This pilot never enables a weather gateway or sends GPS/region information. */
internal fun readOfflineWeatherRegion(storage: WeatherStorage, regionId: String?, now: Long): WeatherUiState {
    if (regionId == null) return WeatherUiState.FirstEmpty
    val center = MetRegionCenters.find(regionId)
        ?: return WeatherUiState.UnknownLocation("Для выбранного региона нет опорного города.")
    if (now <= 0L) return WeatherUiState.ClockError("Проверьте системное время.")
    val result = storage.load()
    if (result !is WeatherLoadResult.Success)
        return WeatherUiState.ProviderUnavailable(center, "Локальное хранилище не прочитано. Исходные данные не изменены.")
    val location = center.location()
    val cache = result.forecasts.singleOrNull { it.belongsTo(location) }
        ?: return WeatherUiState.ProviderUnavailable(center, "Источник прогноза не подключён. Сохранённых данных для этого города нет.")
    if (!forecastCacheUsable(cache, now))
        return WeatherUiState.ClockError("Время или содержимое сохранённого прогноза не подтверждено.")
    if (!forecastMayServeWithoutRequest(cache, now))
        return WeatherUiState.StaleOffline(center, cache, "Источник не подключён. Показаны последние сохранённые данные.")
    return cache.nearbySample(now)?.let { WeatherUiState.ValidCache(center, cache, it) }
        ?: WeatherUiState.PartialForecast(center, cache, "Сохранённый прогноз не содержит ближайшей точки.")
}

/**
 * A mounted screen must not keep presenting yesterday's or future-receipt data as current.
 * Reclassify the already validated local snapshot without another read, write or request.
 * Keep the original state outside this function so correcting the clock can recover its data.
 */
internal fun revalidateMountedWeatherState(
    state: WeatherUiState,
    selectedRegionId: String?,
    now: Long,
): WeatherUiState {
    val (center, forecast) = when (state) {
        is WeatherUiState.FreshOnline -> state.center to state.forecast
        is WeatherUiState.ValidCache -> state.center to state.forecast
        is WeatherUiState.StaleOffline -> state.center to state.forecast
        is WeatherUiState.PartialForecast -> state.center to state.forecast
        else -> return state
    }
    if (selectedRegionId == null) return WeatherUiState.FirstEmpty
    val selected = MetRegionCenters.find(selectedRegionId)
        ?: return WeatherUiState.UnknownLocation("Для выбранного региона нет опорного города.")
    if (selected != center || forecast.locationId != selected.location().id)
        return WeatherUiState.ChangedLocationPending(selected)
    if (!forecastCacheUsable(forecast, now))
        return WeatherUiState.ClockError("Время или содержимое сохранённого прогноза не подтверждено.")
    if (!forecastMayServeWithoutRequest(forecast, now))
        return if (state is WeatherUiState.StaleOffline) state else WeatherUiState.StaleOffline(
            selected, forecast, "Срок действия прогноза истёк. Показаны последние сохранённые данные.",
        )
    val sample = forecast.nearbySample(now)
        ?: return WeatherUiState.PartialForecast(selected, forecast, "Сохранённый прогноз не содержит ближайшей точки.")
    return if (state is WeatherUiState.FreshOnline) state.copy(sample = sample)
        else WeatherUiState.ValidCache(selected, forecast, sample)
}
