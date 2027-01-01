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
    val sunsetAt: Long? = null,
    /** Accumulation over [time, time + 6h). May overlap hourly amounts. */
    val precipitationNext6hMm: Double? = null,
    /** GFS reports a preceding model interval average, not instantaneous cloud cover. */
    val cloudCoverPreviousIntervalPercent: Double? = null
)

/** Optional transport metadata, stored in the same record as the forecast. */
data class MetCacheMetadata(val latitudeKey: String, val longitudeKey: String, val lastModified: String?)

/** A distinct public GFS grid forecast, bound to the same selected reference city. */
data class GfsCacheMetadata(
    val latitudeKey: String,
    val longitudeKey: String,
    val gridLatitude: Double,
    val gridLongitude: Double,
    val modelRunAt: Long,
)

data class WeatherForecast(
    val locationId: String,
    val fetchedAt: Long,
    val validUntil: Long?,
    val sourceName: String,
    val attribution: String,
    val current: WeatherForecastPoint? = null,
    val hourly: List<WeatherForecastPoint> = emptyList(),
    val daily: List<WeatherForecastPoint> = emptyList(),
    val metCache: MetCacheMetadata? = null,
    val gfsCache: GfsCacheMetadata? = null
) {
    fun status(now: Long = System.currentTimeMillis()): WeatherDataStatus =
        if (fetchedAt <= 0L || fetchedAt > now || validUntil == null || validUntil <= fetchedAt || validUntil <= now ||
            ((gfsCache != null || sourceName == GFS_SOURCE_NAME) && !gfsProvenanceValid()) ||
            ((metCache != null || gfsCache != null) && hourly.none { it.time >= now && forecastPointHasData(it) })
        ) WeatherDataStatus.STALE else WeatherDataStatus.CURRENT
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
    p.cloudCoverPercent != null || p.cloudCoverPreviousIntervalPercent != null || p.visibilityKm != null || p.sunriseAt != null || p.sunsetAt != null || p.precipitationNext6hMm != null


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
internal const val GFS_SOURCE_NAME = "NOAA GFS · dynamical.org"
internal const val GFS_ATTRIBUTION = "NOAA NWS NCEP GFS data processed by dynamical.org from NOAA Open Data Dissemination archives."
internal const val GFS_PROVIDER_ID = "noaa_gfs_dynamical"
internal const val GFS_LICENSE_URL = "https://creativecommons.org/licenses/by/4.0/"
internal const val GFS_SOURCE_URL = "https://dynamical.org/catalog/noaa-gfs-forecast/"
internal const val GFS_HOUR_MS = 3_600_000L

internal fun WeatherForecast.gfsProvenanceValid(): Boolean {
    val meta = gfsCache ?: return false
    val expiry = validUntil ?: return false
    val lat = meta.latitudeKey.toDoubleOrNull() ?: return false
    val lon = meta.longitudeKey.toDoubleOrNull() ?: return false
    if (sourceName != GFS_SOURCE_NAME || attribution != GFS_ATTRIBUTION || metCache != null ||
        locationId.isBlank() || current != null || daily.isNotEmpty() || hourly.size !in 2..200 ||
        fetchedAt !in 1..Long.MAX_VALUE - 18 * GFS_HOUR_MS ||
        meta.modelRunAt !in 1..fetchedAt || fetchedAt - meta.modelRunAt >= 18 * GFS_HOUR_MS ||
        expiry != minOf(fetchedAt + 3 * GFS_HOUR_MS, meta.modelRunAt + 18 * GFS_HOUR_MS) ||
        lat !in -90.0..90.0 || lon !in -180.0..180.0 ||
        meta.gridLatitude !in -90.0..90.0 || meta.gridLongitude !in -180.0..179.75 ||
        kotlin.math.abs(meta.gridLatitude - lat) > 0.126 ||
        kotlin.math.abs((meta.gridLongitude - lon + 540.0) % 360.0 - 180.0) > 0.126 ||
        kotlin.math.abs(meta.gridLatitude * 4 - kotlin.math.round(meta.gridLatitude * 4)) > 1e-8 ||
        kotlin.math.abs(meta.gridLongitude * 4 - kotlin.math.round(meta.gridLongitude * 4)) > 1e-8
    ) return false
    return hourly.all {
        it.temperatureC != null && it.pressureHpa != null && it.humidityPercent != null && it.windSpeedMps != null &&
            it.cloudCoverPreviousIntervalPercent?.let { v -> v.isFinite() && v in 0.0..100.0 } == true &&
            it.cloudCoverPercent == null && it.windGustMps == null && it.feelsLikeC == null &&
            it.precipitationProbabilityPercent == null && it.visibilityKm == null && it.sunriseAt == null && it.sunsetAt == null
    }
}

internal fun WeatherForecast.belongsTo(owner: WeatherLocation): Boolean {
    if (locationId.isBlank() || owner.id != locationId || owner.name.isBlank()) return false
    if (gfsCache != null || sourceName == GFS_SOURCE_NAME) {
        val meta = gfsCache ?: return false
        return gfsProvenanceValid() && owner.metCoordinates() == (meta.latitudeKey to meta.longitudeKey)
    }
    val meta = metCache ?: return sourceName != MET_SOURCE_NAME
    return sourceName == MET_SOURCE_NAME && owner.metCoordinates() == (meta.latitudeKey to meta.longitudeKey)
}
/** Fixed public city centers only; accepts neither GPS nor arbitrary saved places. */
internal enum class MetPilotCity(val label: String, private val lat: Double, private val lon: Double) {
    MOSCOW("Москва", 55.75, 37.62),
    KAZAN("Казань", 55.79, 49.12);

    fun location() = WeatherLocation("met_city_${name.lowercase(java.util.Locale.ROOT)}", label,
        latitude = lat, longitude = lon, lastUsedAt = 1L)

    companion object {
        const val TERMS_REVISION = "2026-11-05"
        const val USER_AGENT_PREFIX = "DALVETER/1.1.0 ("
        fun contains(location: WeatherLocation): Boolean = entries.any { city ->
            location == city.location()
        } || MetRegionCenters.contains(location)
    }
}


/** Offline reference settlements, not forecasts for a whole area or a device's location.
 * Natural Earth 1:10m Populated Places (public domain); see research/MET_PUBLIC_REGION_CENTERS.md. */
internal object MetRegionCenters {
    data class Center(val regionId: String, val label: String, val latitude: Double, val longitude: Double) {
        fun location() = WeatherLocation("met_region_$regionId", label,
            latitude = latitude, longitude = longitude, lastUsedAt = 1L)
    }

    private val byRegion = mapOf(
        "RU-AD" to Center("RU-AD", "Майкоп", 44.6099, 40.1200), // NE 1159128473
        "RU-AL" to Center("RU-AL", "Горно-Алтайск", 51.9613, 85.9576), // NE 1159146581
        "RU-ALT" to Center("RU-ALT", "Барнаул", 53.3549, 83.7450), // NE 1159150711
        "RU-AMU" to Center("RU-AMU", "Благовещенск", 50.2666, 127.5333), // NE 1159149625
        "RU-ARK" to Center("RU-ARK", "Архангельск", 64.5749, 40.5450), // NE 1159150693
        "RU-AST" to Center("RU-AST", "Астрахань", 46.3486, 48.0549), // NE 1159149569
        "RU-BA" to Center("RU-BA", "Уфа", 54.7919, 56.0380), // NE 1159150699
        "RU-BEL" to Center("RU-BEL", "Белгород", 50.6299, 36.5999), // NE 1159148117
        "RU-BRY" to Center("RU-BRY", "Брянск", 53.2599, 34.4299), // NE 1159149531
        "RU-BU" to Center("RU-BU", "Улан-Удэ", 51.8249, 107.6249), // NE 1159149623
        "RU-CE" to Center("RU-CE", "Грозный", 43.3186, 45.6986), // NE 1159149587
        "RU-CHE" to Center("RU-CHE", "Челябинск", 55.1569, 61.4367), // NE 1159149561
        "RU-CHU" to Center("RU-CHU", "Анадырь", 64.7369, 177.4749), // NE 1159150687
        "RU-CU" to Center("RU-CU", "Чебоксары", 56.1299, 47.2500), // NE 1159146557
        "RU-DA" to Center("RU-DA", "Махачкала", 42.9800, 47.4999), // NE 1159146589
        "RU-IN" to Center("RU-IN", "Назрань", 43.2330, 44.7830), // NE 1159122297
        "RU-IRK" to Center("RU-IRK", "Иркутск", 52.2846, 104.2838), // NE 1159150731
        "RU-IVA" to Center("RU-IVA", "Иваново", 57.0100, 41.0099), // NE 1159148103
        "RU-KAM" to Center("RU-KAM", "Петропавловск-Камчатский", 53.0619, 158.6230), // NE 1159150795
        "RU-KB" to Center("RU-KB", "Нальчик", 43.4981, 43.6179), // NE 1159149521
        "RU-KC" to Center("RU-KC", "Черкесск", 44.2904, 42.0600), // NE 1159137059
        "RU-KDA" to Center("RU-KDA", "Краснодар", 45.0199, 39.0000), // NE 1159149549
        "RU-KEM" to Center("RU-KEM", "Кемерово", 55.3399, 86.0899), // NE 1159149585
        "RU-KGD" to Center("RU-KGD", "Калининград", 54.7000, 20.4973), // NE 1159149527
        "RU-KGN" to Center("RU-KGN", "Курган", 55.4599, 65.3449), // NE 1159146527
        "RU-KHA" to Center("RU-KHA", "Хабаровск", 48.4549, 135.1200), // NE 1159149653
        "RU-KHM" to Center("RU-KHM", "Ханты-Мансийск", 61.0015, 69.0015), // NE 1159146569
        "RU-KIR" to Center("RU-KIR", "Киров", 58.5900, 49.6699), // NE 1159149565
        "RU-KK" to Center("RU-KK", "Абакан", 53.7036, 91.4450), // NE 1159149615
        "RU-KL" to Center("RU-KL", "Элиста", 46.3286, 44.2087), // NE 1159148145
        "RU-KLU" to Center("RU-KLU", "Калуга", 54.5203, 36.2700), // NE 1159137249
        "RU-KO" to Center("RU-KO", "Сыктывкар", 61.6599, 50.8199), // NE 1159146551
        "RU-KOS" to Center("RU-KOS", "Кострома", 57.7700, 40.9400), // NE 1159148105
        "RU-KR" to Center("RU-KR", "Петрозаводск", 61.7813, 34.3612), // NE 1159149535
        "RU-KRS" to Center("RU-KRS", "Курск", 51.7399, 36.1900), // NE 1159146519
        "RU-KYA" to Center("RU-KYA", "Красноярск", 56.0159, 92.8640), // NE 1159150733
        "RU-LEN" to Center("RU-LEN", "Гатчина", 59.5706, 30.1333), // NE 1159137151
        "RU-LIP" to Center("RU-LIP", "Липецк", 52.6200, 39.6399), // NE 1159148109
        "RU-MAG" to Center("RU-MAG", "Магадан", 59.5749, 150.8100), // NE 1159150749
        "RU-ME" to Center("RU-ME", "Йошкар-Ола", 56.6353, 47.8749), // NE 1159137563
        "RU-MO" to Center("RU-MO", "Саранск", 54.1703, 45.1800), // NE 1159137403
        "RU-MOS" to Center("RU-MOS", "Коломна", 55.0799, 38.7849), // NE 1159128643
        "RU-MOW" to Center("RU-MOW", "Москва", 55.7541, 37.6135), // NE 1159151585
        "RU-MUR" to Center("RU-MUR", "Мурманск", 68.9699, 33.1000), // NE 1159150691
        "RU-NEN" to Center("RU-NEN", "Нарьян-Мар", 67.6474, 53.0574), // NE 1159148129
        "RU-NGR" to Center("RU-NGR", "Великий Новгород", 58.4999, 31.3300), // NE 1159146503
        "RU-NIZ" to Center("RU-NIZ", "Нижний Новгород", 56.3349, 43.9981), // NE 1159150695
        "RU-NVS" to Center("RU-NVS", "Новосибирск", 55.0319, 82.9580), // NE 1159150713
        "RU-OMS" to Center("RU-OMS", "Омск", 54.9919, 73.3980), // NE 1159149579
        "RU-ORE" to Center("RU-ORE", "Оренбург", 51.7799, 55.1100), // NE 1159149571
        "RU-ORL" to Center("RU-ORL", "Орёл", 52.9699, 36.0699), // NE 1159148111
        "RU-PER" to Center("RU-PER", "Пермь", 58.0019, 56.2480), // NE 1159150775
        "RU-PNZ" to Center("RU-PNZ", "Пенза", 53.1800, 44.9999), // NE 1159149551
        "RU-PRI" to Center("RU-PRI", "Владивосток", 43.1300, 131.9100), // NE 1159150739
        "RU-PSK" to Center("RU-PSK", "Псков", 57.8299, 28.3299), // NE 1159149529
        "RU-ROS" to Center("RU-ROS", "Ростов-на-Дону", 47.2365, 39.7107), // NE 1159149545
        "RU-RYA" to Center("RU-RYA", "Рязань", 54.6199, 39.7199), // NE 1159149553
        "RU-SA" to Center("RU-SA", "Якутск", 62.0349, 129.7350), // NE 1159150745
        "RU-SAK" to Center("RU-SAK", "Южно-Сахалинск", 46.9649, 142.7400), // NE 1159149657
        "RU-SAM" to Center("RU-SAM", "Самара", 53.1969, 50.1493), // NE 1159150703
        "RU-SAR" to Center("RU-SAR", "Саратов", 51.5819, 46.0280), // NE 1159149575
        "RU-SE" to Center("RU-SE", "Владикавказ", 43.0503, 44.6699), // NE 1159137065
        "RU-SMO" to Center("RU-SMO", "Смоленск", 54.7826, 32.0473), // NE 1159149533
        "RU-SPE" to Center("RU-SPE", "Санкт-Петербург", 59.9409, 30.3140), // NE 1159151291
        "RU-STA" to Center("RU-STA", "Ставрополь", 45.0500, 41.9800), // NE 1159149523
        "RU-SVE" to Center("RU-SVE", "Екатеринбург", 56.8519, 60.5980), // NE 1159150701
        "RU-TA" to Center("RU-TA", "Казань", 55.7518, 49.1243), // NE 1159150705
        "RU-TAM" to Center("RU-TAM", "Тамбов", 52.7300, 41.4300), // NE 1159146523
        "RU-TOM" to Center("RU-TOM", "Томск", 56.4949, 84.9750), // NE 1159150685
        "RU-TUL" to Center("RU-TUL", "Тула", 54.1999, 37.6299), // NE 1159146521
        "RU-TVE" to Center("RU-TVE", "Тверь", 56.8599, 35.8899), // NE 1159149539
        "RU-TY" to Center("RU-TY", "Кызыл", 51.7067, 94.3830), // NE 1159149621
        "RU-TYU" to Center("RU-TYU", "Тюмень", 57.1400, 65.5299), // NE 1159149581
        "RU-UD" to Center("RU-UD", "Ижевск", 56.8500, 53.2300), // NE 1159148141
        "RU-ULY" to Center("RU-ULY", "Ульяновск", 54.3299, 48.4100), // NE 1159149577
        "RU-VGG" to Center("RU-VGG", "Волгоград", 48.7119, 44.4980), // NE 1159150697
        "RU-VLA" to Center("RU-VLA", "Владимир", 56.1299, 40.4099), // NE 1159148121
        "RU-VLG" to Center("RU-VLG", "Вологда", 59.2099, 39.9199), // NE 1159149541
        "RU-VOR" to Center("RU-VOR", "Воронеж", 51.6653, 39.1868), // NE 1159149557
        "RU-YAN" to Center("RU-YAN", "Салехард", 66.5350, 66.6099), // NE 1159146537
        "RU-YAR" to Center("RU-YAR", "Ярославль", 57.6199, 39.8700), // NE 1159149543
        "RU-YEV" to Center("RU-YEV", "Биробиджан", 48.7974, 132.9507), // NE 1159146751
        "RU-ZAB" to Center("RU-ZAB", "Чита", 52.0550, 113.4650), // NE 1159150737
    )

    // Existing app-only keys: named reference locations only, not geographic assignments.
    private val byAppKey = mapOf(
        "APP-CRIMEA" to Center("APP-CRIMEA", "Симферополь", 44.9491, 34.0987), // NE 1159134155
        "APP-DONETSK" to Center("APP-DONETSK", "Донецк", 48.0019, 37.8280), // NE 1159149331
        "APP-KHERSON" to Center("APP-KHERSON", "Херсон", 46.6325, 32.6006), // NE 1159134159
        "APP-LUHANSK" to Center("APP-LUHANSK", "Луганск", 48.5697, 39.3343), // NE 1159134241
        "APP-SEVASTOPOL" to Center("APP-SEVASTOPOL", "Севастополь", 44.6039, 33.5243), // NE 1159150561
        "APP-ZAPORIZHZHIA" to Center("APP-ZAPORIZHZHIA", "Запорожье", 47.8592, 35.1748), // NE 1159146313
    )

    fun find(regionId: String?): Center? = regionId?.let { byRegion[it] ?: byAppKey[it] }
    fun regionIds(): Set<String> = byRegion.keys.toSet()

    fun contains(location: WeatherLocation): Boolean {
        if (!location.id.startsWith("met_region_")) return false
        return find(location.id.removePrefix("met_region_"))?.location() == location
    }
}

// A → B → A must invalidate A's first request. Favourite changes do not advance recency.
internal fun WeatherLoadResult.Success.sameSelection(after: List<WeatherLocation>, id: String): Boolean {
    fun List<WeatherLocation>.head() = maxByOrNull { it.lastUsedAt }?.let { it.id to it.lastUsedAt }
    val start = locations.singleOrNull { it.id == id } ?: return false
    val current = after.singleOrNull { it.id == id } ?: return false
    return locations.head() == after.head() && start.lastUsedAt == current.lastUsedAt
}
