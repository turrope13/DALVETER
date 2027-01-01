package ru.dikora.app.data.weather

import java.io.IOException
import kotlin.math.abs
import kotlin.math.roundToInt

/** Strict distinct schema-3 public GFS receipt. No network, and never a MET response. */
internal object GfsGatewayDecoder {
    private const val DAY_MS = 24 * GFS_HOUR_MS
    private val envelopeFields = setOf(
        "schemaVersion", "providerId", "regionId", "reference", "grid",
        "sourceName", "attribution", "licenseUrl", "sourceUrl", "sourceTime",
        "receivedAt", "expiresAt", "expiryBasis", "freshness", "forecast",
    )
    private val pointFields = setOf(
        "time", "temperatureC", "pressureHpa", "humidityPercent", "windSpeedMps",
        "windDirectionDegrees", "cloudCoverPreviousIntervalPct", "precipitationMm",
        "precipitationNext6hMm", "feelsLikeC", "windGustMps", "precipitationProbabilityPercent", "visibilityKm",
    )

    @Suppress("UNCHECKED_CAST")
    private fun objectValue(value: Any?): Map<String, Any?> =
        value as? Map<String, Any?> ?: throw IllegalArgumentException("Некорректный объект GFS")

    private fun long(value: Any?): Long =
        value as? Long ?: throw IllegalArgumentException("Некорректное время GFS")

    private fun number(value: Any?, range: ClosedFloatingPointRange<Double>): Double {
        val n = (value as? Number)?.toDouble() ?: throw IllegalArgumentException("Некорректное число GFS")
        require(n.isFinite() && n in range) { "Значение GFS за пределами допустимого диапазона" }
        return if (n == 0.0) 0.0 else n
    }

    private fun numberOrNull(value: Any?, range: ClosedFloatingPointRange<Double>): Double? =
        value?.let { number(it, range) }

    fun decode(regionId: String, body: String, now: Long, check: () -> Unit = {}): WeatherForecast {
        check()
        require(now in 1..Long.MAX_VALUE - 16 * DAY_MS) { "Некорректное системное время" }
        val root = try {
            MetJsonDocument.parse(body, check)
        } catch (invalid: IOException) {
            throw IllegalArgumentException("Некорректный ответ шлюза GFS", invalid)
        }
        return decodeEnvelope(regionId, root, now, check)
    }

    /** The direct public point adapter constructs this same strict model envelope after source validation. */
    internal fun decodeEnvelope(
        regionId: String, root: Map<String, Any?>, now: Long, check: () -> Unit = {},
    ): WeatherForecast {
        val center = requireNotNull(MetRegionCenters.find(regionId)) { "Регион GFS не поддерживается" }
        return decodeTargetEnvelope(regionId, center.location(), false, root, now, check)
    }

    /** Internal typed GPS target: unlike region references, only its exact public model grid is valid. */
    internal fun decodeGpsEnvelope(
        cell: WeatherGpsCell, root: Map<String, Any?>, now: Long, check: () -> Unit = {},
    ): WeatherForecast {
        require(cell.kind == WeatherGpsCellKind.GFS)
        return decodeTargetEnvelope(cell.id, cell.location(now), true, root, now, check)
    }

    private fun decodeTargetEnvelope(
        regionId: String, location: WeatherLocation, exactGrid: Boolean,
        root: Map<String, Any?>, now: Long, check: () -> Unit,
    ): WeatherForecast {
        check()
        require(now in 1..Long.MAX_VALUE - 16 * DAY_MS) { "Некорректное системное время" }
        val key = requireNotNull(location.metCoordinates())
        require(root.keys == envelopeFields && root["schemaVersion"] == 3L &&
            root["providerId"] == GFS_PROVIDER_ID && root["regionId"] == regionId &&
            root["sourceName"] == GFS_SOURCE_NAME && root["attribution"] == GFS_ATTRIBUTION &&
            root["licenseUrl"] == GFS_LICENSE_URL && root["sourceUrl"] == GFS_SOURCE_URL &&
            root["expiryBasis"] == "LOCAL_MODEL_CACHE_POLICY") { "Неизвестный или неполный конверт GFS" }

        val reference = objectValue(root["reference"])
        val grid = objectValue(root["grid"])
        require(reference.keys == setOf("latitude", "longitude") &&
            grid.keys == setOf("latitude", "longitude", "resolutionDegrees")) { "Неизвестная сетка GFS" }
        val lat = number(reference["latitude"], -90.0..90.0)
        val lon = number(reference["longitude"], -180.0..180.0)
        require(abs(lat - requireNotNull(location.latitude)) <= 1e-6 &&
            abs(lon - requireNotNull(location.longitude)) <= 1e-6) { "Несовпадение опорного города GFS" }
        if (exactGrid) require(lat == location.latitude && lon == location.longitude)
        val gridLat = number(grid["latitude"], -90.0..90.0)
        val gridLon = number(grid["longitude"], -180.0..179.75)
        require(number(grid["resolutionDegrees"], 0.25..0.25) == 0.25 &&
            abs(gridLat - lat) <= 0.126 &&
            abs((gridLon - lon + 540.0) % 360.0 - 180.0) <= 0.126 &&
            abs(gridLat * 4 - kotlin.math.round(gridLat * 4)) <= 1e-8 &&
            abs(gridLon * 4 - kotlin.math.round(gridLon * 4)) <= 1e-8) { "Несовпадение ближайшей ячейки GFS" }

        if (exactGrid) require(gridLat == lat && gridLon == lon) { "Несовпадение точной ячейки GFS" }

        val modelRun = long(root["sourceTime"])
        val received = long(root["receivedAt"])
        val expiry = long(root["expiresAt"])
        val stale = when (root["freshness"]) {
            "CURRENT" -> false
            "STALE" -> true
            else -> throw IllegalArgumentException("Неизвестная свежесть GFS")
        }
        require(received in 1..now && now - received <= DAY_MS &&
            modelRun in 1..received && received - modelRun < 18 * GFS_HOUR_MS &&
            expiry == minOf(received + 3 * GFS_HOUR_MS, modelRun + 18 * GFS_HOUR_MS) &&
            (if (stale) expiry <= now else expiry > now)) { "Некорректные временные границы GFS" }

        val forecast = objectValue(root["forecast"])
        require(forecast.keys == setOf("kind", "cloudCoverBasis", "precipitationBasis", "points") &&
            forecast["kind"] == "MODEL_FORECAST" &&
            forecast["cloudCoverBasis"] == "PREVIOUS_INTERVAL_AVERAGE" &&
            forecast["precipitationBasis"] == "EXACT_INTERVAL_START") { "Неизвестная модель GFS" }
        val raw = forecast["points"] as? List<*> ?: throw IllegalArgumentException("Нет точек GFS")
        require(raw.size in 2..200)
        var previous = 0L
        val points = raw.map { value ->
            check()
            val p = objectValue(value)
            require(p.keys == pointFields && p["feelsLikeC"] == null &&
                p["windGustMps"] == null && p["precipitationProbabilityPercent"] == null &&
                p["visibilityKm"] == null) { "Неизвестные или неподтверждённые поля GFS" }
            val time = long(p["time"])
            require(time > previous && time in modelRun..modelRun + 384 * GFS_HOUR_MS) { "Нарушена последовательность точек GFS" }
            previous = time
            val direction = numberOrNull(p["windDirectionDegrees"], 0.0..360.0)
            require(direction == null || direction < 360.0)
            WeatherForecastPoint(
                time = time,
                temperatureC = number(p["temperatureC"], -100.0..70.0),
                pressureHpa = number(p["pressureHpa"], 800.0..1100.0),
                humidityPercent = number(p["humidityPercent"], 0.0..100.0).roundToInt(),
                windSpeedMps = number(p["windSpeedMps"], 0.0..150.0),
                windDirectionDegrees = direction?.roundToInt()?.rem(360),
                precipitationMm = numberOrNull(p["precipitationMm"], 0.0..1000.0),
                precipitationNext6hMm = numberOrNull(p["precipitationNext6hMm"], 0.0..1000.0),
                cloudCoverPreviousIntervalPercent = number(p["cloudCoverPreviousIntervalPct"], 0.0..100.0),
            )
        }
        require(points.first().time in received - 3 * GFS_HOUR_MS..received + GFS_HOUR_MS &&
            points.last().time > received) { "Нет ближайших точек прогноза GFS" }
        fun completePeriod(index: Int, hours: Int): Boolean {
            val end = points[index].time + hours * GFS_HOUR_MS
            var last = points[index].time
            for (p in points.drop(index + 1)) {
                if (p.time - last !in setOf(GFS_HOUR_MS, 3 * GFS_HOUR_MS) || p.time > end) return false
                last = p.time
                if (last == end) return true
            }
            return false
        }
        points.forEachIndexed { index, p ->
            require(p.precipitationMm == null || points.getOrNull(index + 1)?.let { it.time - p.time == GFS_HOUR_MS } == true)
            require(p.precipitationNext6hMm == null || completePeriod(index, 6))
        }
        val decoded = WeatherForecast(
            locationId = location.id, fetchedAt = received, validUntil = expiry,
            sourceName = GFS_SOURCE_NAME, attribution = GFS_ATTRIBUTION, hourly = points,
            gfsCache = GfsCacheMetadata(key.first, key.second, gridLat, gridLon, modelRun),
        )
        require(decoded.belongsTo(location) && forecastCacheUsable(decoded, now) &&
            (if (stale) decoded.status(now) == WeatherDataStatus.STALE else forecastMayServeWithoutRequest(decoded, now))) {
            "Прогноз GFS не прошёл проверку целостности"
        }
        check()
        return decoded
    }
}
