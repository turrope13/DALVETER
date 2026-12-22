package ru.dikora.app.data.weather

import java.time.DateTimeException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal enum class WeatherDisplayTimeBasis(val label: String) {
    VERIFIED_PILOT_CITY("время места"),
    DEVICE_TIME_STRICT_FALLBACK("время устройства"),
}

/** Display only: use one policy for receipt, validity, and forecast points; never change the stored instants. */
internal class WeatherPilotTimeLabels private constructor(
    private val zone: ZoneId,
    val basis: WeatherDisplayTimeBasis,
) {
    fun format(timestamp: Long): String = "${formatCompact(timestamp)} · ${basis.label}"

    /** When the card already names the time basis, don't repeat it after each timestamp. */
    fun formatCompact(timestamp: Long): String {
        val time = Instant.ofEpochMilli(timestamp).atZone(zone)
        val stamp = timeLabel.format(time)
        return if (zone.rules.getValidOffsets(time.toLocalDateTime()).size > 1) {
            "$stamp UTC${offsetLabel.format(time)}"
        } else stamp
    }

    companion object {
        private val timeLabel = DateTimeFormatter.ofPattern("dd.MM.yyyy · HH:mm", Locale("ru"))
        private val offsetLabel = DateTimeFormatter.ofPattern("xxx", Locale.ROOT)

        // Verified city entries in IANA tzdb 2026f, not a zone map for all places in either region.
        // https://data.iana.org/time-zones/tzdb-2026f/zone1970.tab
        // https://data.iana.org/time-zones/tzdb-2026f/europe
        private val verifiedCityZones = mapOf(
            "met_region_RU-PRI" to "Asia/Vladivostok",
            "met_region_RU-CHU" to "Asia/Anadyr",
        )

        fun forPilotCity(
            center: MetRegionCenters.Center?,
            forecast: WeatherForecast?,
            deviceZone: ZoneId = ZoneId.systemDefault(),
            resolveNamedZone: (String) -> ZoneId = { ZoneId.of(it) },
        ): WeatherPilotTimeLabels {
            val location = center?.takeIf { it == MetRegionCenters.find(it.regionId) }?.location()
            val expectedZone = if (location != null && forecast != null &&
                forecast.metCache != null && forecast.belongsTo(location)
            ) verifiedCityZones[location.id] else null

            val verifiedZone = expectedZone?.let { id ->
                try {
                    resolveNamedZone(id).takeIf { it.id == id }
                } catch (_: DateTimeException) {
                    null
                }
            }
            return if (verifiedZone != null) {
                WeatherPilotTimeLabels(verifiedZone, WeatherDisplayTimeBasis.VERIFIED_PILOT_CITY)
            } else {
                WeatherPilotTimeLabels(deviceZone, WeatherDisplayTimeBasis.DEVICE_TIME_STRICT_FALLBACK)
            }
        }
    }
}
