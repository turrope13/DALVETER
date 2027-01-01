package ru.dikora.app.data.weather

/** Distinct GFS provider entry point; no production call site until verification. */
internal class GfsRegionGatewayBridge(
    private val storage: WeatherStorage,
    private val fetch: (String, () -> Unit) -> WeatherGatewayHttpResult,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    fun refreshRegion(regionId: String, isConsentGranted: () -> Boolean,
        isSelectionStillCurrent: () -> Boolean, checkCancellation: () -> Unit = {}): WeatherUiState =
        WeatherUiState.ProviderUnavailable(MetRegionCenters.find(regionId), "Источник GFS не подключён")
}
