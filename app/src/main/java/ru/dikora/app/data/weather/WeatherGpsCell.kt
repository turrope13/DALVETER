package ru.dikora.app.data.weather

import java.io.IOException
import java.math.BigDecimal
import java.math.RoundingMode

internal enum class WeatherGpsCellKind { MET, GFS }

/** Weather model cell, not a stored precise GPS fix. Call only after separate permission and consent. */
internal data class WeatherGpsCell private constructor(
    val latitudeKey: String,
    val longitudeKey: String,
    val kind: WeatherGpsCellKind = WeatherGpsCellKind.MET,
) {
    init {
        fun canonical(key: String, min: Double, max: Double, inclusiveMax: Boolean): Boolean {
            if (!key.matches(Regex("-?(?:0|[1-9][0-9]{0,2})\\.[0-9]{2}")) || key == "-0.00") return false
            val value = key.toDouble()
            return value >= min && if (inclusiveMax) value <= max else value < max
        }
        require(canonical(latitudeKey, -90.0, 90.0, true) && canonical(longitudeKey, -180.0, 180.0, false))
        if (kind == WeatherGpsCellKind.GFS) {
            require(latitudeKey.toDouble()*4.0 % 1.0 == 0.0 && longitudeKey.toDouble()*4.0 % 1.0 == 0.0)
        }
    }
    val id: String get() = (if (kind == WeatherGpsCellKind.GFS) "gfs" else "met") + "_gps_cell_${latitudeKey}_${longitudeKey}"
    fun location(lastUsedAt: Long) = WeatherLocation(id = id, name = "Приблизительная геопозиция",
        latitude = latitudeKey.toDouble(), longitude = longitudeKey.toDouble(), lastUsedAt = lastUsedAt)

    companion object {
        /** Nearest public model grid, not a precise fix. No network or persistence here. */
        fun fromGfsCoordinates(latitude: Double, longitude: Double): WeatherGpsCell? {
            if (!latitude.isFinite() || !longitude.isFinite() || latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
            fun quarter(value: Double): Int = BigDecimal.valueOf(value).multiply(BigDecimal.valueOf(4L))
                .setScale(0, RoundingMode.HALF_UP).intValueExact()
            fun key(index: Int): String = BigDecimal.valueOf(index.toLong())
                .divide(BigDecimal.valueOf(4L)).setScale(2).toPlainString()
            val latQuarter = quarter(latitude)
            val lonQuarter = quarter(longitude).let { if (it == 720) -720 else it }
            return WeatherGpsCell(key(latQuarter), key(lonQuarter), WeatherGpsCellKind.GFS)
        }

        fun fromCoordinates(latitude: Double, longitude: Double): WeatherGpsCell? {
            if (!latitude.isFinite() || !longitude.isFinite() || latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
            fun key(value: Double): String {
                val rounded = BigDecimal.valueOf(value).setScale(2, RoundingMode.DOWN)
                return if (rounded.signum() == 0) "0.00" else rounded.toPlainString()
            }
            val lon = if (longitude == 180.0) -180.0 else longitude
            return WeatherGpsCell(key(latitude), key(lon))
        }
    }
}

/** No network. A v3 cell receipt is never a regional forecast and cannot enter that namespace. */
internal object WeatherGpsCellDecoder {
    private const val DAY_MS = 86_400_000L
    private val fields = setOf("schemaVersion", "targetKind", "locationId", "locationLabel", "timezone", "latitude", "longitude",
        "sourceName", "attribution", "sourceTime", "receivedAt", "expiresAt", "fetchedAt", "validUntil", "freshness", "forecast")
    data class Decoded(val cell: WeatherGpsCell, val forecast: WeatherForecast, val sourceTimeMs: Long?)

    fun decode(cell: WeatherGpsCell, body: String, now: Long, check: () -> Unit = {}): Decoded {
        check()
        require(cell.kind == WeatherGpsCellKind.MET) { "MET требует ячейку своего источника" }
        require(now in 1..Long.MAX_VALUE - 10 * DAY_MS)
        val root = try { MetJsonDocument.parse(body, check) } catch (e: IOException) { throw IllegalArgumentException("Некорректный конверт ячейки прогноза", e) }
        require(root.keys == fields && root["schemaVersion"] == 3L && root["targetKind"] == "GPS_CELL")
        require(root["locationId"] == cell.id && root["latitude"] == cell.latitudeKey && root["longitude"] == cell.longitudeKey)
        require(root["locationLabel"] == "Приблизительная геопозиция" && root["timezone"] == null)
        require(root["sourceName"] == MetForecastAdapter.SOURCE && root["attribution"] == MetForecastAdapter.CREDIT && root["freshness"] == "CURRENT")
        val received = root["receivedAt"] as? Long ?: error("Некорректное время получения")
        val expiry = root["expiresAt"] as? Long ?: error("Некорректный срок действия")
        require(root["fetchedAt"] == received && root["validUntil"] == expiry)
        require(received in 1..now && now - received <= DAY_MS && expiry in (now + 1)..(now + DAY_MS))
        val source = root["sourceTime"]?.let { it as? Long ?: error("Некорректное время источника") }
        require(source == null || source in 1..minOf(now, received + 5 * 60_000L))
        @Suppress("UNCHECKED_CAST")
        val doc = root["forecast"] as? Map<String, Any?> ?: error("Отсутствует прогноз")
        val location = cell.location(received)
        val key = requireNotNull(MetForecastAdapter.coordinateKey(location))
        val forecast = MetForecastAdapter.decode(location, received, expiry, doc).copy(metCache = MetCacheMetadata(key.latitude, key.longitude, null))
        require(forecast.belongsTo(location) && forecastMayServeWithoutRequest(forecast, now))
        require(forecast.hourly.all { it.time <= now + 10 * DAY_MS })
        check()
        return Decoded(cell, forecast, source)
    }
}

/** Selection policy returns a source decision only. No fallback silently changes provenance. */
internal sealed interface WeatherLocationChoice {
    data class Gps(val cell: WeatherGpsCell) : WeatherLocationChoice
    data class Region(val regionId: String) : WeatherLocationChoice
    data class SavedOnly(val locationId: String) : WeatherLocationChoice
    data class UnsupportedRegion(val regionId: String) : WeatherLocationChoice
    data object NoLocation : WeatherLocationChoice
}

internal fun chooseWeatherLocation(
    gpsEnabled: Boolean,
    gpsPermission: Boolean,
    gpsTransferConsent: Boolean,
    freshCell: WeatherGpsCell?,
    selectedRegion: String?,
    lastValidatedCacheLocationId: String?,
): WeatherLocationChoice {
    if (gpsEnabled && gpsPermission && gpsTransferConsent && freshCell != null) return WeatherLocationChoice.Gps(freshCell)
    if (selectedRegion != null) {
        return MetRegionCenters.find(selectedRegion)?.let { WeatherLocationChoice.Region(it.regionId) }
            ?: WeatherLocationChoice.UnsupportedRegion(selectedRegion)
    }
    return lastValidatedCacheLocationId?.takeIf { it.isNotBlank() }?.let { WeatherLocationChoice.SavedOnly(it) }
        ?: WeatherLocationChoice.NoLocation
}
