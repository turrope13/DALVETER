package ru.dikora.app.data.weather

internal enum class WeatherPreviewGap {
    EMPTY, STALE, NO_TEMPERATURE, INVALID_CACHE
}

/** Home displays only a uniquely attributable current cached forecast or a dated observation. */
internal data class HomeWeatherPreview(
    val forecast: WeatherForecast? = null,
    val locationName: String? = null,
    val observation: WeatherObservation? = null,
    val forecastPoint: WeatherForecastPoint? = null,
    val isUpcoming: Boolean = false,
    val gap: WeatherPreviewGap? = null
)

internal fun selectHomeWeatherPreview(data: WeatherLoadResult.Success, now: Long): HomeWeatherPreview {
    val locations = data.locations.associateBy { it.id }
    val cache = inspectWeatherCache(data, now)
    val candidates = cache.forecasts.filter { it.status(now) == WeatherDataStatus.CURRENT }
    val order = compareByDescending<WeatherForecast> { it.fetchedAt }.thenBy { it.locationId }
    val choices = candidates.mapNotNull { forecast ->
        forecast.nearbySample(now, requireTemperature = true)?.let { sample -> forecast to sample }
    }
    val best = choices.minWithOrNull(compareBy<Pair<WeatherForecast, ForecastSample>> { it.second.upcoming }
        // The validity time of the displayed sample matters more than download time.
        .thenComparator { a, b ->
            if (a.second.upcoming) a.second.point.time.compareTo(b.second.point.time)
            else b.second.point.time.compareTo(a.second.point.time)
        }
        .thenComparator { a, b -> order.compare(a.first, b.first) })
    if (best != null) {
        val (forecast, sample) = best
        return HomeWeatherPreview(forecast, locations[forecast.locationId]?.name,
            forecastPoint = sample.point, isUpcoming = sample.upcoming)
    }
    val observation = data.observations.groupBy { it.id }.values
        .mapNotNull { it.singleOrNull() }
        .filter { it.id.isNotBlank() && it.observedAt in 1..now && validPreviewTemperature(it.temperatureC) }
        .minWithOrNull(compareByDescending<WeatherObservation> { it.observedAt }.thenBy { it.id })
    if (observation != null) return HomeWeatherPreview(observation = observation)
    return HomeWeatherPreview(gap = when {
        cache.excluded > 0 -> WeatherPreviewGap.INVALID_CACHE
        candidates.isNotEmpty() -> WeatherPreviewGap.NO_TEMPERATURE
        cache.forecasts.isNotEmpty() -> WeatherPreviewGap.STALE
        data.observations.isNotEmpty() -> WeatherPreviewGap.NO_TEMPERATURE
        else -> WeatherPreviewGap.EMPTY
    })
}

private fun validPreviewTemperature(value: Double?): Boolean = value != null && value.isFinite() && value in -100.0..70.0

/** Health of the same raw weather snapshot used by Home. Expiry alone is not corruption. */
internal fun homeWeatherHasIssues(data: WeatherLoadResult.Success, now: Long): Boolean =
    inspectWeatherCache(data, now).excluded > 0 ||
        data.locations.any { it.id.isBlank() || it.name.isBlank() } ||
        data.locations.map { it.id }.distinct().size != data.locations.size ||
        data.observations.map { it.id }.distinct().size != data.observations.size ||
        data.observations.any {
            it.id.isBlank() || it.observedAt !in 1..now ||
                (it.temperatureC != null && !validPreviewTemperature(it.temperatureC))
        }
