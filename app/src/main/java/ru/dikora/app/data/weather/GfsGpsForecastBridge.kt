package ru.dikora.app.data.weather

/** Test-first seam. Fail closed without any GPS network or cache mutation. */
@Suppress("UNUSED_PARAMETER")
internal class GfsGpsForecastBridge(
    coverage: GfsRussiaCoverage?,
    storage: WeatherStorage,
    fetch: (WeatherGpsCell, () -> Unit) -> WeatherGatewayHttpResult,
    clock: () -> Long = System::currentTimeMillis,
) {
    fun cellForCoordinates(latitude: Double, longitude: Double): WeatherGpsCell? = null
    fun lastSaved(): GpsWeatherResult = GpsWeatherResult.Unavailable("GPS GFS ещё не подключён")
    fun refresh(cell: WeatherGpsCell, isConsentGranted: () -> Boolean, isSelectionStillCurrent: () -> Boolean,
                checkCancellation: () -> Unit = {}): GpsWeatherResult {
        checkCancellation()
        return GpsWeatherResult.Unavailable("GPS GFS ещё не подключён")
    }
}
