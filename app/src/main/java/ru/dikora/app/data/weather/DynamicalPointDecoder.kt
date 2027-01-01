package ru.dikora.app.data.weather

import java.io.IOException
import java.time.Instant
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Validates one public dynamical.org NOAA GFS point response. No network here.
 * The output uses the same canonical model envelope and cache validation as the owner's gateway.
 * Cloud cover is the preceding model interval's average; precipitation is attributed to interval start.
 */
internal object DynamicalPointDecoder {
    private const val HOUR = GFS_HOUR_MS
    private val units = linkedMapOf(
        "temperature_2m" to "degree_Celsius",
        "pressure_reduced_to_mean_sea_level" to "Pa",
        "relative_humidity_2m" to "percent",
        "wind_u_10m" to "m s-1",
        "wind_v_10m" to "m s-1",
        "precipitation_surface" to "kg m-2 s-1",
        "total_cloud_cover_atmosphere" to "percent",
    )
    private val resultFields = setOf("dataProduct", "point", "forecasts", "variables", "snapshotId", "queryId")
    private val forecastFields = setOf("initTime", "validTimes", "leadTimeHours", "data")

    @Suppress("UNCHECKED_CAST")
    private fun obj(value: Any?): Map<String, Any?> =
        value as? Map<String, Any?> ?: throw IllegalArgumentException("Некорректный объект модели")

    private fun list(value: Any?): List<*> =
        value as? List<*> ?: throw IllegalArgumentException("Некорректный массив модели")

    private fun number(value: Any?, low: Double, high: Double): Double {
        val n = (value as? Number)?.toDouble() ?: throw IllegalArgumentException("Некорректное значение модели")
        require(n.isFinite() && n in low..high)
        return if (n == 0.0) 0.0 else n
    }

    private fun integer(value: Any?, low: Int, high: Int): Int {
        val n = number(value, low.toDouble(), high.toDouble())
        val i = n.toInt()
        require(i.toDouble() == n)
        return i
    }

    private fun timestamp(value: Any?): Long {
        val s = value as? String ?: throw IllegalArgumentException("Некорректное время модели")
        require(s.length in 20..40 && s.endsWith("Z"))
        return try {
            Instant.parse(s).toEpochMilli()
        } catch (e: RuntimeException) {
            throw IllegalArgumentException("Некорректное UTC-время модели", e)
        }
    }

    fun decode(
        regionId: String, expectedQueryId: String, body: String, receivedAt: Long,
        check: () -> Unit = {},
    ): WeatherForecast {
        val center = requireNotNull(WeatherGatewayDecoder.centerFor(regionId))
        return decodeTarget(regionId, center.location(), null, expectedQueryId, body, receivedAt, check)
    }

    /** Accept only an explicitly typed coarse GFS model cell; not a precise location or region. */
    fun decodeGps(cell: WeatherGpsCell, body: String, receivedAt: Long, check: () -> Unit = {}): WeatherForecast {
        check()
        require(cell.kind == WeatherGpsCellKind.GFS)
        return decodeTarget(cell.id, cell.location(receivedAt), cell, "DALVETER_GPS_GRID", body, receivedAt, check)
    }

    private fun decodeTarget(
        regionId: String, location: WeatherLocation, gpsCell: WeatherGpsCell?, expectedQueryId: String,
        body: String, receivedAt: Long, check: () -> Unit,
    ): WeatherForecast {
        check()
        require(receivedAt in 1..Long.MAX_VALUE - 16 * 24 * HOUR)
        require(expectedQueryId.matches(Regex("[A-Za-z0-9_-]{1,128}")))
        val lat = requireNotNull(location.latitude)
        val lon = requireNotNull(location.longitude)
        val root = try {
            MetJsonDocument.parse(body, check)
        } catch (e: IOException) {
            throw IllegalArgumentException("Некорректный ответ модели", e)
        }
        require(root.keys == setOf("results"))
        val results = list(root["results"])
        require(results.size == 1)
        val result = obj(results.first())
        require(result.keys.containsAll(resultFields) && result.keys.all { it in resultFields || it == "links" })
        require(result["queryId"] == expectedQueryId)
        require((result["snapshotId"] as? String)?.matches(Regex("[A-Z0-9]{20,64}")) == true)
        val product = obj(result["dataProduct"])
        require(product["id"] == "noaa-gfs-forecast" && product["version"] == "0.2.7")
        val point = obj(result["point"])
        require(point.keys == setOf("method", "requested", "selected") && point["method"] == "nearest")
        val requested = obj(point["requested"])
        require(requested.keys == setOf("latitude", "longitude"))
        require(abs(number(requested["latitude"], -90.0, 90.0) - lat) <= 1e-6 &&
            abs(number(requested["longitude"], -180.0, 180.0) - lon) <= 1e-6)
        if (gpsCell != null) require(number(requested["latitude"], -90.0, 90.0) == lat &&
            number(requested["longitude"], -180.0, 180.0) == lon)
        val selected = obj(point["selected"])
        require(selected.keys == setOf("latitude", "longitude", "grid"))
        val gridLat = number(selected["latitude"], -90.0, 90.0)
        val gridLon = number(selected["longitude"], -180.0, 179.75)
        require(abs(gridLat - lat) <= 0.126 && abs((gridLon - lon + 540.0) % 360.0 - 180.0) <= 0.126)
        require(abs(gridLat * 4 - (gridLat * 4).roundToInt()) < 1e-6 &&
            abs(gridLon * 4 - (gridLon * 4).roundToInt()) < 1e-6)
        if (gpsCell != null) require(gridLat == lat && gridLon == lon)
        val indices = obj(selected["grid"])
        require(indices.keys == setOf("latitudeIndex", "longitudeIndex"))
        require(integer(indices["latitudeIndex"], 0, 720) == ((90.0 - gridLat) * 4).roundToInt() &&
            integer(indices["longitudeIndex"], 0, 1439) == ((gridLon + 180.0) * 4).roundToInt())
        val variableMeta = obj(result["variables"])
        require(variableMeta.keys == units.keys)
        units.forEach { (key, unit) -> require(obj(variableMeta[key])["unit"] == unit) }

        val forecasts = list(result["forecasts"])
        require(forecasts.size == 1)
        val series = obj(forecasts.first())
        require(series.keys.containsAll(forecastFields) && series.keys.all { it in forecastFields || it == "links" })
        val modelRun = timestamp(series["initTime"])
        require(modelRun in 1..receivedAt && receivedAt - modelRun < 18 * HOUR && modelRun % (6 * HOUR) == 0L)
        val times = list(series["validTimes"]).map(::timestamp)
        val leads = list(series["leadTimeHours"]).map { integer(it, 0, 384) }
        require(times.size in 2..200 && times.size == leads.size)
        val data = obj(series["data"])
        require(data.keys == units.keys)
        val arrays = data.mapValues { list(it.value) }
        require(arrays.values.all { it.size == times.size })
        val intervals = leads.map { lead ->
            require(lead <= 120 || lead % 3 == 0)
            if (lead == 0) 0 else if (lead <= 120) 1 else 3
        }
        times.indices.forEach { i ->
            require(times[i] == modelRun + leads[i] * HOUR)
            if (i > 0) require(times[i] - times[i-1] == intervals[i] * HOUR && intervals[i] > 0)
        }
        fun read(key: String, i: Int): Any? = arrays.getValue(key)[i]
        val amounts = times.indices.map { i ->
            val rate = read("precipitation_surface", i)?.let { number(it, 0.0, 1000.0) }
            if (intervals[i] == 0 || rate == null) null else
                (rate * intervals[i] * 3600.0).also { require(it in 0.0..1000.0) }
        }
        fun sum(i: Int, hours: Int): Double? {
            val end = times[i] + hours * HOUR
            var previous = times[i]
            var total = 0.0
            for (j in i+1 until times.size) {
                if (times[j] - previous != intervals[j] * HOUR || times[j] > end) return null
                total += amounts[j] ?: return null
                previous = times[j]
                if (previous == end) return total
            }
            return null
        }
        val points = times.indices.map { i ->
            check()
            val u = number(read("wind_u_10m", i), -150.0, 150.0)
            val v = number(read("wind_v_10m", i), -150.0, 150.0)
            val speed = hypot(u, v)
            require(speed <= 150.0)
            val direction = if (speed == 0.0) null else (Math.toDegrees(atan2(-u, -v)) + 360.0) % 360.0
            mapOf(
                "time" to times[i],
                "temperatureC" to number(read("temperature_2m", i), -100.0, 70.0),
                "pressureHpa" to number(read("pressure_reduced_to_mean_sea_level", i), 80000.0, 110000.0) / 100.0,
                "humidityPercent" to number(read("relative_humidity_2m", i), 0.0, 100.0),
                "windSpeedMps" to speed, "windDirectionDegrees" to direction,
                "cloudCoverPreviousIntervalPct" to number(read("total_cloud_cover_atmosphere", i), 0.0, 100.0),
                "precipitationMm" to sum(i, 1), "precipitationNext6hMm" to sum(i, 6),
                "feelsLikeC" to null, "windGustMps" to null, "precipitationProbabilityPercent" to null,
                "visibilityKm" to null,
            )
        }
        val envelope = mapOf(
            "schemaVersion" to 3L, "providerId" to GFS_PROVIDER_ID, "regionId" to regionId,
            "reference" to mapOf("latitude" to lat, "longitude" to lon),
            "grid" to mapOf("latitude" to gridLat, "longitude" to gridLon, "resolutionDegrees" to 0.25),
            "sourceName" to GFS_SOURCE_NAME, "attribution" to GFS_ATTRIBUTION,
            "licenseUrl" to GFS_LICENSE_URL, "sourceUrl" to GFS_SOURCE_URL,
            "sourceTime" to modelRun, "receivedAt" to receivedAt,
            "expiresAt" to minOf(receivedAt + 3 * HOUR, modelRun + 18 * HOUR),
            "expiryBasis" to "LOCAL_MODEL_CACHE_POLICY", "freshness" to "CURRENT",
            "forecast" to mapOf("kind" to "MODEL_FORECAST", "cloudCoverBasis" to "PREVIOUS_INTERVAL_AVERAGE",
                "precipitationBasis" to "EXACT_INTERVAL_START", "points" to points),
        )
        return if (gpsCell == null) GfsGatewayDecoder.decodeEnvelope(regionId, envelope, receivedAt, check)
        else GfsGatewayDecoder.decodeGpsEnvelope(gpsCell, envelope, receivedAt, check)
    }
}
