package ru.dikora.app.data.weather

import java.util.UUID

/** Coordinates and MAP identity are optional; plain place names are not geocoded. */
data class WeatherLocation(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val mapPlaceId: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isFavorite: Boolean = false,
    val lastUsedAt: Long = System.currentTimeMillis()
)

enum class WeatherObservationKind(val label: String) {
    MANUAL("Ручное наблюдение"),
    OUTING_ACTUAL("Фактические данные выезда · внесены пользователем")
}

/** User-entered weather row; forecast values are stored separately as WeatherForecast. */
data class WeatherObservation(
    val id: String = UUID.randomUUID().toString(),
    val observedAt: Long = System.currentTimeMillis(),
    val locationName: String = "",
    val mapPlaceId: String? = null,
    val outingId: String? = null,
    val kind: WeatherObservationKind = WeatherObservationKind.MANUAL,
    val temperatureC: Double? = null,
    val feelsLikeC: Double? = null,
    val windSpeedMps: Double? = null,
    val windDirectionDegrees: Int? = null,
    val precipitationMm: Double? = null,
    val cloudCoverPercent: Int? = null,
    val pressureHpa: Double? = null,
    val humidityPercent: Int? = null,
    val visibilityKm: Double? = null,
    val comment: String = "",
    val photoFileName: String? = null,
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

enum class WeatherDataStatus(val label: String) {
    CURRENT("Актуальные данные"),
    STALE("Данные устарели"),
    UNAVAILABLE("Прогноз недоступен"),
    NOT_CONFIGURED("Источник не подключён"),
    ERROR("Ошибка получения данных")
}

data class WeatherForecastPoint(
    val time: Long,
    val temperatureC: Double? = null,
    val feelsLikeC: Double? = null,
    val precipitationProbabilityPercent: Int? = null,
    val precipitationMm: Double? = null,
    val windSpeedMps: Double? = null,
    val windDirectionDegrees: Int? = null,
    val windGustMps: Double? = null,
    val humidityPercent: Int? = null,
    val pressureHpa: Double? = null,
    val cloudCoverPercent: Int? = null,
    val visibilityKm: Double? = null,
    val sunriseAt: Long? = null,
    val sunsetAt: Long? = null
)

/** Optional transport metadata, stored in the same record as the forecast. */
data class MetCacheMetadata(val latitudeKey: String, val longitudeKey: String, val lastModified: String?)

data class WeatherForecast(
    val locationId: String,
    val fetchedAt: Long,
    val validUntil: Long?,
    val sourceName: String,
    val attribution: String,
    val current: WeatherForecastPoint? = null,
    val hourly: List<WeatherForecastPoint> = emptyList(),
    val daily: List<WeatherForecastPoint> = emptyList(),
    val metCache: MetCacheMetadata? = null
) {
    fun status(now: Long = System.currentTimeMillis()): WeatherDataStatus =
        if (fetchedAt <= 0L || fetchedAt > now || validUntil == null || validUntil <= fetchedAt || validUntil <= now || (metCache != null && hourly.none { it.time >= now && forecastPointHasData(it) })) WeatherDataStatus.STALE else WeatherDataStatus.CURRENT
}

/** Why a refresh could not supply new data. This does not change cache freshness. */
enum class WeatherForecastFallback(val label: String) {
    NOT_CONFIGURED("Источник прогноза не подключён. Показаны сохранённые данные."),
    UNAVAILABLE("Источник прогноза недоступен. Показаны сохранённые данные."),
    ERROR("Не удалось обновить прогноз. Показаны сохранённые данные.")
}

sealed interface WeatherForecastResult {
    data object NotConfigured : WeatherForecastResult
    data class Available(
        val forecast: WeatherForecast,
        val fromCache: Boolean = false,
        val fallback: WeatherForecastFallback? = null
    ) : WeatherForecastResult
    data class Unavailable(val message: String) : WeatherForecastResult
    data class Failure(val message: String) : WeatherForecastResult
}

/** Provider implementations must preserve missing fields as null; no synthetic values are allowed. */
interface WeatherForecastProvider {
    suspend fun fetch(location: WeatherLocation): WeatherForecastResult
}

class NotConfiguredWeatherProvider : WeatherForecastProvider {
    override suspend fun fetch(location: WeatherLocation): WeatherForecastResult = WeatherForecastResult.NotConfigured
}

sealed interface WeatherLoadResult {
    data class Success(
        val locations: List<WeatherLocation>,
        val observations: List<WeatherObservation>,
        val forecasts: List<WeatherForecast> = emptyList()
    ) : WeatherLoadResult
    data class Failure(val message: String) : WeatherLoadResult
}

sealed interface WeatherWriteResult {
    data class Updated(val snapshot: WeatherSnapshot) : WeatherWriteResult
    data class Failure(val message: String, val uncertain: Boolean = false) : WeatherWriteResult
}

data class WeatherSnapshot(
    val locations: List<WeatherLocation> = emptyList(),
    val observations: List<WeatherObservation> = emptyList(),
    val forecasts: List<WeatherForecast> = emptyList()
)

enum class WeatherHistoryFilter(val label: String) {
    ALL("Все записи"), FISHING("Рыбалка"), HUNTING("Охота"), FAVORITES("Избранное")
}

internal fun forecastPointHasData(p: WeatherForecastPoint): Boolean =
    p.temperatureC != null || p.feelsLikeC != null || p.precipitationProbabilityPercent != null ||
    p.precipitationMm != null || p.windSpeedMps != null || p.windDirectionDegrees != null ||
    p.windGustMps != null || p.humidityPercent != null || p.pressureHpa != null ||
    p.cloudCoverPercent != null || p.visibilityKm != null || p.sunriseAt != null || p.sunsetAt != null


/** Request and local read paths must use the same provider coordinate precision. */
internal fun WeatherLocation.metCoordinates(): Pair<String, String>? {
    val lat = latitude ?: return null
    val lon = longitude ?: return null
    if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
    fun key(value: Double) = java.math.BigDecimal.valueOf(value)
        .setScale(4, java.math.RoundingMode.DOWN).stripTrailingZeros().toPlainString()
    return key(lat) to key(lon)
}

internal const val MET_SOURCE_NAME = "MET Norway Locationforecast 2.0"

internal fun WeatherForecast.belongsTo(owner: WeatherLocation): Boolean {
    if (locationId.isBlank() || owner.id != locationId || owner.name.isBlank()) return false
    val meta = metCache ?: return sourceName != MET_SOURCE_NAME
    return sourceName == MET_SOURCE_NAME && owner.metCoordinates() == (meta.latitudeKey to meta.longitudeKey)
}
