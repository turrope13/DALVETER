package ru.dikora.app.data.weather

/** Distinct provider adapters; the foreground GPS lifecycle never receives or persists raw fixes. */
internal interface GpsForecastBridge {
    fun cellForCoordinates(latitude: Double, longitude: Double): WeatherGpsCell?
    fun lastSaved(): GpsWeatherResult
    fun refresh(cell: WeatherGpsCell, isConsentGranted: () -> Boolean, isSelectionStillCurrent: () -> Boolean,
                checkCancellation: () -> Unit = {}): GpsWeatherResult
}
