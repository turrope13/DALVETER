package ru.dikora.app.data.weather

import java.util.concurrent.CancellationException

internal sealed interface ReleaseV2HomeWeatherState {
    data object Disabled : ReleaseV2HomeWeatherState
    data object Loading : ReleaseV2HomeWeatherState
    data class NoData(val message: String) : ReleaseV2HomeWeatherState
    data class Stale(val city: String, val fetchedAt: Long) : ReleaseV2HomeWeatherState
    data class Fresh(
        val city: String, val fetchedAt: Long, val validUntil: Long,
        val sample: WeatherForecastPoint, val upcoming: Boolean,
    ) : ReleaseV2HomeWeatherState
}

/** A public named reference center, neither GPS nor weather for an entire region. */
internal object ReleaseV2HomeWeatherDecoder {
    private const val DAY_MS = 86_400_000L
    private val fields = setOf("schemaVersion", "regionId", "fetchedAt", "validUntil", "forecast")
    fun city(regionId: String): MetRegionCenters.Center? =
        regionId.takeIf { it in MetRegionCenters.regionIds() }?.let(MetRegionCenters::find)
    fun decode(regionId: String, body: String, now: Long, check: () -> Unit = {}): WeatherForecast {
        check()
        require(now in 1..Long.MAX_VALUE - 10 * DAY_MS)
        val center = requireNotNull(city(regionId))
        val root = MetJsonDocument.parse(body, check)
        require(root.keys == fields && root["schemaVersion"] == 1L && root["regionId"] == regionId)
        val fetched = root["fetchedAt"] as? Long ?: error("Некорректное время получения")
        val expiry = root["validUntil"] as? Long ?: error("Некорректный срок")
        require(fetched in 1..now && expiry > fetched && expiry <= now + DAY_MS)
        require(now - fetched <= DAY_MS) { "Кэш слишком старый" }
        @Suppress("UNCHECKED_CAST")
        val document = root["forecast"] as? Map<String, Any?> ?: error("Нет прогноза")
        val location = center.location()
        val key = requireNotNull(MetForecastAdapter.coordinateKey(location))
        val result = MetForecastAdapter.decode(location, fetched, expiry, document).copy(
            metCache = MetCacheMetadata(key.latitude, key.longitude, null))
        require(result.belongsTo(location) && forecastCacheUsable(result, now))
        require(result.hourly.all { it.time <= now + 10 * DAY_MS })
        check()
        return result
    }
    fun display(regionId: String, forecast: WeatherForecast?, now: Long): ReleaseV2HomeWeatherState {
        val center = city(regionId) ?: return ReleaseV2HomeWeatherState.NoData("Для региона нет опорного города")
        val missing = ReleaseV2HomeWeatherState.NoData("Прогноз недоступен")
        val f = forecast?.takeIf { it.belongsTo(center.location()) && forecastCacheUsable(it, now) } ?: return missing
        val sample = f.nearbySample(now) ?: return ReleaseV2HomeWeatherState.Stale(center.label, f.fetchedAt)
        val expiry = f.validUntil ?: return missing
        return ReleaseV2HomeWeatherState.Fresh(center.label, f.fetchedAt, expiry, sample.point, sample.upcoming)
    }
}

/** No application state may supply automatic GPS or background access. A live guard
 * must bind explicit current screen/selection, per-end-user transfer consent, and network.
 * Call on Dispatchers.IO; all failure paths are truthful and never produce synthetic values. */
internal class ReleaseV2HomeWeatherClient(
    private val request: (regionId: String, check: () -> Unit) -> String,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    fun fetch(regionId: String, authorized: () -> Boolean, checkCancellation: () -> Unit = {}): ReleaseV2HomeWeatherState {
        fun permitted() { checkCancellation(); check(authorized()) { "Передача запроса не разрешена" } }
        if (!authorized()) return ReleaseV2HomeWeatherState.Disabled
        if (ReleaseV2HomeWeatherDecoder.city(regionId) == null) return ReleaseV2HomeWeatherState.NoData("Для региона нет опорного города")
        return try {
            permitted()
            val raw = request(regionId, ::permitted)
            permitted()
            val now = clock()
            val forecast = ReleaseV2HomeWeatherDecoder.decode(regionId, raw, now, ::permitted)
            val state = ReleaseV2HomeWeatherDecoder.display(regionId, forecast, now)
            permitted()
            state
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (!authorized()) ReleaseV2HomeWeatherState.Disabled
            else ReleaseV2HomeWeatherState.NoData("Не удалось подтвердить прогноз")
        }
    }
}
