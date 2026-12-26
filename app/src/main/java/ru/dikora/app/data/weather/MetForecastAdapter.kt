package ru.dikora.app.data.weather

import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/** Offline candidate adapter. No HTTP call or user location transmission is performed here. */
internal object MetForecastAdapter {
    private const val ENDPOINT = "https://api.met.no/weatherapi/locationforecast/2.0/compact"
    const val SOURCE = MET_SOURCE_NAME
    const val CREDIT = "MET Norway / CC BY 4.0 · https://api.met.no/ · https://creativecommons.org/licenses/by/4.0/ · преобразованные данные прогноза"
    data class CoordinateKey(val latitude: String, val longitude: String)
    data class CacheHeaders(val key: CoordinateKey, val expiresAt: Long, val lastModified: String?)
    sealed interface RequestPlan {
        data class Blocked(val reason: String) : RequestPlan
        data object ReuseCache : RequestPlan
        data class Request(val url: String, val headers: Map<String, String>, val key: CoordinateKey) : RequestPlan
    }

    fun coordinateKey(location: WeatherLocation): CoordinateKey? =
        location.metCoordinates()?.let { (lat, lon) -> CoordinateKey(lat, lon) }

    /** Credentials are configuration, not user contact data. Accept terms outside the app developer tooling.
     * Consent and cache header persistence must be wired before any real network use. */
    fun plan(location: WeatherLocation, now: Long, developerTermsAccepted: Boolean, locationConsent: Boolean,
             developerContact: String?, cache: CacheHeaders? = null): RequestPlan {
        if (!developerTermsAccepted || !locationConsent) return RequestPlan.Blocked("Нет принятия условий или согласия на передачу координат")
        val contact = developerContact?.trim()?.takeIf { it.length in 5..200 && it.all { c -> c.code in 33..126 } &&
            (Regex("[^@/]+@[^@/]+\\.[^@/]+").matches(it) || it.startsWith("https://") && it.length > 12) }
            ?: return RequestPlan.Blocked("Нет контактных данных разработчика")
        if (now <= 0L) return RequestPlan.Blocked("Некорректное время")
        val key = coordinateKey(location) ?: return RequestPlan.Blocked("Нужны корректные координаты")
        val matched = cache?.takeIf { it.key == key }
        if (matched != null && matched.expiresAt > now) return RequestPlan.ReuseCache
        val agent = if (MetPilotCity.contains(location)) "${MetPilotCity.USER_AGENT_PREFIX}$contact)" else "DALVETER ($contact)"
        val headers = linkedMapOf("User-Agent" to agent, "Accept" to "application/json")
        matched?.lastModified?.takeIf { parseHttpDate(it)?.let { time -> time in 1..now } == true }
            ?.let { headers["If-Modified-Since"] = it }
        return RequestPlan.Request("$ENDPOINT?lat=${key.latitude}&lon=${key.longitude}", headers, key)
    }

    fun parseHttpDate(value: String): Long? = if (value.length > 80 || value.any { it.code < 32 || it.code > 126 }) null else
        runCatching { ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() }.getOrNull()

    /** Decode already parsed GeoJSON document. Missing metrics stay null. Only instantaneous samples
     * and separate one/six-hour amounts are mapped; no invented daily totals/current observations. */
    fun decode(location: WeatherLocation, receivedAt: Long, expiresAt: Long?, document: Map<String, Any?>): WeatherForecast {
        require(receivedAt > 0 && location.id.isNotBlank() && coordinateKey(location) != null)
        require(expiresAt == null || expiresAt > 0)
        fun obj(value: Any?): Map<*, *> = value as? Map<*, *> ?: error("Неверная структура MET Norway")
        require(document["type"] == "Feature")
        val geometry = obj(document["geometry"])
        require(geometry["type"] == "Point")
        val coords = geometry["coordinates"] as? List<*> ?: error("Нет координат ответа")
        require(coords.size in 2..3)
        fun coord(value: Any?): Double = (value as? Number)?.toDouble()?.takeIf { it.isFinite() } ?: error("Некорректные координаты ответа")
        val responseLon = coord(coords[0]); val responseLat = coord(coords[1]); val key = requireNotNull(coordinateKey(location))
        val lonDelta = kotlin.math.abs(responseLon - key.longitude.toDouble())
        require(responseLat in -90.0..90.0 && responseLon in -180.0..180.0 && kotlin.math.abs(responseLat-key.latitude.toDouble()) <= 0.00011 && minOf(lonDelta, 360.0-lonDelta) <= 0.00011) { "Ответ относится к другим координатам" }
        val properties = obj(document["properties"])
        val units = obj(obj(properties["meta"])["units"])
        val series = properties["timeseries"] as? List<*> ?: error("Нет временного ряда")
        require(series.size in 1..500)
        fun metric(values: Map<*, *>, name: String, unit: String, bounds: ClosedFloatingPointRange<Double>): Double? {
            val raw = values[name] ?: return null
            require(units[name] == unit) { "Неверная единица измерения $name" }
            val n = (raw as? Number)?.toDouble() ?: error("Неверное число $name")
            require(n.isFinite() && n in bounds) { "Значение вне диапазона $name" }
            return n
        }
        val points = series.map { entry ->
            val row = obj(entry)
            val stamp = (row["time"] as? String)?.takeIf { it.length <= 40 } ?: error("Нет времени прогноза")
            val time = Instant.parse(stamp).toEpochMilli()
            require(time > 0L)
            val data = obj(row["data"])
            val instant = obj(obj(data["instant"])["details"])
            val hour = data["next_1_hours"]?.let { obj(obj(it)["details"]) }.orEmpty()
            val sixHours = data["next_6_hours"]?.let { obj(obj(it)["details"]) }.orEmpty()
            WeatherForecastPoint(time = time,
                precipitationNext6hMm = metric(sixHours, "precipitation_amount", "mm", 0.0..1000.0),
                temperatureC = metric(instant,"air_temperature","celsius",-100.0..70.0),
                feelsLikeC = metric(instant,"apparent_air_temperature","celsius",-100.0..70.0),
                precipitationProbabilityPercent = metric(hour,"probability_of_precipitation","%",0.0..100.0)?.roundToInt(),
                precipitationMm = metric(hour,"precipitation_amount","mm",0.0..1000.0),
                windSpeedMps = metric(instant,"wind_speed","m/s",0.0..150.0),
                windDirectionDegrees = metric(instant,"wind_from_direction","degrees",0.0..360.0)?.roundToInt()?.rem(360),
                windGustMps = metric(instant,"wind_speed_of_gust","m/s",0.0..150.0),
                humidityPercent = metric(instant,"relative_humidity","%",0.0..100.0)?.roundToInt(),
                pressureHpa = metric(instant,"air_pressure_at_sea_level","hPa",100.0..1200.0),
                cloudCoverPercent = metric(instant,"cloud_area_fraction","%",0.0..100.0)?.roundToInt())
        }
        require(points.zipWithNext().all { (a,b) -> a.time < b.time }) { "Неупорядоченные или повторные точки" }
        val result = WeatherForecast(location.id, receivedAt, expiresAt, SOURCE, CREDIT,
            hourly = points.filter(::forecastPointHasData))
        require(forecastPayloadUsable(result)) { "Прогноз не содержит пригодных значений" }
        return result
    }
}
