package ru.dikora.app.data.weather

/** Distinct GFS provider entry point; no production call site until verification. */
internal class GfsRegionGatewayBridge(
    storage: WeatherStorage,
    fetch: (String, () -> Unit) -> WeatherGatewayHttpResult,
    clock: () -> Long = System::currentTimeMillis,
) {
    private val delegate = WeatherGatewayRepositoryBridge.forGfs(storage, fetch, clock)

    fun refreshRegion(
        regionId: String,
        isConsentGranted: () -> Boolean,
        isSelectionStillCurrent: () -> Boolean,
        checkCancellation: () -> Unit = {},
    ): WeatherUiState = delegate.refreshRegion(regionId, isConsentGranted, isSelectionStillCurrent, checkCancellation)
}
