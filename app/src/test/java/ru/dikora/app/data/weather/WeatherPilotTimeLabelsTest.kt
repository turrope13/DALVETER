package ru.dikora.app.data.weather

import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.zone.ZoneRulesException
import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherPilotTimeLabelsTest {
    private val moscow = ZoneId.of("Europe/Moscow")
    private val vladivostok = checkNotNull(MetRegionCenters.find("RU-PRI"))
    private val anadyr = checkNotNull(MetRegionCenters.find("RU-CHU"))

    @Test fun vladivostokReceiptPointAndExpiryUseCityMidnightOnAMoscowDevice() {
        val forecast = forecast(vladivostok, "13:55", "14:00", "14:05")
        val labels = WeatherPilotTimeLabels.forPilotCity(vladivostok, forecast, deviceZone = moscow)
        assertEquals(WeatherDisplayTimeBasis.VERIFIED_PILOT_CITY, labels.basis)
        assertEquals("20.12.2026 · 23:55 · время места", labels.format(forecast.fetchedAt))
        assertEquals("21.12.2026 · 00:00 · время места", labels.format(checkNotNull(forecast.current).time))
        assertEquals("21.12.2026 · 00:05 · время места", labels.format(checkNotNull(forecast.validUntil)))
    }

    @Test fun anadyrReceiptPointAndExpiryUseItsOwnMidnightOnAMoscowDevice() {
        val forecast = forecast(anadyr, "11:55", "12:00", "12:05")
        val labels = WeatherPilotTimeLabels.forPilotCity(anadyr, forecast, deviceZone = moscow)
        assertEquals(WeatherDisplayTimeBasis.VERIFIED_PILOT_CITY, labels.basis)
        assertEquals("20.12.2026 · 23:55 · время места", labels.format(forecast.fetchedAt))
        assertEquals("21.12.2026 · 00:00 · время места", labels.format(checkNotNull(forecast.current).time))
        assertEquals("21.12.2026 · 00:05 · время места", labels.format(checkNotNull(forecast.validUntil)))
    }

    @Test fun unknownAndNonAllowlistedCentersUseLabeledDeviceMidnight() {
        val sameOffsetNeighbor = checkNotNull(MetRegionCenters.find("RU-KAM"))
        val unknown = WeatherPilotTimeLabels.forPilotCity(null, null, deviceZone = moscow)
        val unlisted = WeatherPilotTimeLabels.forPilotCity(sameOffsetNeighbor, forecast(sameOffsetNeighbor), deviceZone = moscow)
        for (labels in listOf(unknown, unlisted)) {
            assertEquals(WeatherDisplayTimeBasis.DEVICE_TIME_STRICT_FALLBACK, labels.basis)
            assertEquals("20.12.2026 · 23:55 · время устройства", labels.format(instant("20:55")))
            assertEquals("21.12.2026 · 00:05 · время устройства", labels.format(instant("21:05")))
        }
    }

    @Test fun cityIdAloneCannotLabelAnotherForecastOrNonCanonicalPoint() {
        val candidate = forecast(vladivostok)
        val mismatches = listOf(
            vladivostok.copy(longitude = vladivostok.longitude + 0.0001) to candidate,
            vladivostok to forecast(anadyr),
            vladivostok to candidate.copy(metCache = checkNotNull(candidate.metCache).copy(longitudeKey = "131.9101")),
            vladivostok to candidate.copy(metCache = null),
            vladivostok to candidate.copy(sourceName = "other fixture source"),
        )
        for ((center, forecast) in mismatches) {
            val labels = WeatherPilotTimeLabels.forPilotCity(center, forecast, deviceZone = moscow) {
                error("An unmatched point must not reach the timezone resolver")
            }
            assertEquals(WeatherDisplayTimeBasis.DEVICE_TIME_STRICT_FALLBACK, labels.basis)
            assertEquals("20.12.2026 · 17:05 · время устройства", labels.format(instant("14:05")))
        }
    }

    @Test fun unavailableOrSubstitutedNamedRuleUsesStrictDeviceFallback() {
        val lookups: List<(String) -> ZoneId> = listOf(
            { id -> throw ZoneRulesException("fixture unavailable $id") },
            { ZoneOffset.ofHours(10) }, // Even a matching current offset is not a named timezone.
            { moscow },
        )
        for (lookup in lookups) {
            val labels = WeatherPilotTimeLabels.forPilotCity(vladivostok, forecast(vladivostok), deviceZone = moscow) {
                assertEquals("Asia/Vladivostok", it)
                lookup(it)
            }
            assertEquals(WeatherDisplayTimeBasis.DEVICE_TIME_STRICT_FALLBACK, labels.basis)
            assertEquals("20.12.2026 · 17:05 · время устройства", labels.format(instant("14:05")))
        }
    }

    @Test fun strictDeviceFallbackRetainsOffsetWhenTheDeviceHourRepeats() {
        val labels = WeatherPilotTimeLabels.forPilotCity(null, null, deviceZone = ZoneId.of("Europe/Berlin"))
        assertEquals("26.10.2025 · 02:30 UTC+02:00 · время устройства",
            labels.format(Instant.parse("2025-10-26T00:30:00Z").toEpochMilli()))
        assertEquals("26.10.2025 · 02:30 UTC+01:00 · время устройства",
            labels.format(Instant.parse("2025-10-26T01:30:00Z").toEpochMilli()))
    }

    @Test fun compactLabelKeepsMidnightAndFoldOffsetsWithoutRepeatingTheBasis() {
        val city = WeatherPilotTimeLabels.forPilotCity(vladivostok, forecast(vladivostok), deviceZone = moscow)
        assertEquals("21.12.2026 · 00:05", city.formatCompact(instant("14:05")))
        assertEquals("время места", city.basis.label)

        val device = WeatherPilotTimeLabels.forPilotCity(null, null, deviceZone = ZoneId.of("Europe/Berlin"))
        assertEquals("26.10.2025 · 02:30 UTC+01:00",
            device.formatCompact(Instant.parse("2025-10-26T01:30:00Z").toEpochMilli()))
        assertEquals("время устройства", device.basis.label)
    }

    private fun forecast(
        center: MetRegionCenters.Center,
        receipt: String = "13:55",
        point: String = "14:00",
        expiry: String = "14:05",
    ): WeatherForecast {
        val place = center.location()
        val (latitude, longitude) = checkNotNull(place.metCoordinates())
        return WeatherForecast(place.id, instant(receipt), instant(expiry), MET_SOURCE_NAME, "synthetic",
            current = WeatherForecastPoint(instant(point), temperatureC = 0.0),
            metCache = MetCacheMetadata(latitude, longitude, lastModified = null))
    }

    private fun instant(time: String) = Instant.parse("2026-12-20T$time:00Z").toEpochMilli()
}
