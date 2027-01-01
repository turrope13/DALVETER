package ru.dikora.app.data.weather

/** An atomic display model: label, source, times and values all belong to one coarse cell. */
internal data class GpsWeatherPresentation(
    val cell: WeatherGpsCell,
    val forecast: WeatherForecast,
    val label: String,
    val savedOnly: Boolean,
    val stale: Boolean,
    val sample: WeatherForecastPoint?,
    val zone: WeatherRegionTimezones.ResolvedZone,
)

internal fun gpsWeatherPresentation(
    result: GpsWeatherResult?, currentCell: WeatherGpsCell?, allowLastSaved: Boolean, now: Long,
): GpsWeatherPresentation? {
    val available = result as? GpsWeatherResult.Available ?: return null
    if (currentCell != null && available.cell != currentCell) return null
    if (currentCell == null && (!allowLastSaved || !available.savedOnly)) return null
    val forecast = available.forecast
    if (!forecast.belongsTo(available.cell.location(forecast.fetchedAt)) ||
        !forecastCacheUsable(forecast, now)) return null
    val correctProvider = when (available.cell.kind) {
        WeatherGpsCellKind.MET -> forecast.metCache != null && forecast.gfsCache == null &&
            forecast.sourceName == MetForecastAdapter.SOURCE && forecast.attribution == MetForecastAdapter.CREDIT
        WeatherGpsCellKind.GFS -> forecast.gfsCache?.let { meta ->
            forecast.metCache == null && forecast.sourceName == GFS_SOURCE_NAME &&
                forecast.attribution == GFS_ATTRIBUTION && forecast.gfsProvenanceValid() &&
                meta.gridLatitude == available.cell.latitudeKey.toDouble() &&
                meta.gridLongitude == available.cell.longitudeKey.toDouble()
        } == true
    }
    if (!correctProvider) return null
    val stale = !forecastMayServeWithoutRequest(forecast, now)
    val sample = if (stale) forecast.hourly.lastOrNull { it.time <= now && forecastPointHasData(it) }
        else forecast.nearbySample(now)?.point
    return GpsWeatherPresentation(available.cell, forecast,
        if (currentCell == null) "Последняя сохранённая геопозиция"
        else if (available.savedOnly) "Сохранённый прогноз по геопозиции" else "Приблизительная геопозиция",
        available.savedOnly, stale, sample, WeatherRegionTimezones.resolve(null))
}
