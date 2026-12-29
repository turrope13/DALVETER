package ru.dikora.app.data.weather

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class WeatherGatewayContractTest {
    private val now = Instant.parse("2026-12-29T10:00:00Z").toEpochMilli()

    private fun v2Body(
        region: String = "RU-TA",
        lon: String = "49.1243",
        lat: String = "55.7518",
        temp: String = "-0.0",
        precip6h: String = "0.0005",
        received: Long = now - 60_000,
        expires: Long = now + 3_600_000,
    ): String = """
    {
      "schemaVersion": 2,
      "regionId": "$region",
      "locationId": "met_region_$region",
      "locationLabel": "Казань",
      "timezone": "Europe/Moscow",
      "sourceName": "MET Norway Locationforecast 2.0",
      "attribution": "MET Norway / CC BY 4.0 · https://api.met.no/ · https://creativecommons.org/licenses/by/4.0/ · преобразованные данные прогноза",
      "sourceTime": ${now - 600_000},
      "receivedAt": $received,
      "expiresAt": $expires,
      "fetchedAt": $received,
      "validUntil": $expires,
      "freshness": "CURRENT",
      "forecast": {
        "type": "Feature",
        "geometry": {"type": "Point", "coordinates": [$lon, $lat]},
        "properties": {
          "meta": {"units": {"air_temperature": "celsius", "wind_speed": "m/s", "precipitation_amount": "mm"}},
          "timeseries": [
            {
              "time": "2026-12-29T11:00:00Z",
              "data": {
                "instant": {"details": {"air_temperature": $temp, "wind_speed": 4.0}},
                "next_6_hours": {"details": {"precipitation_amount": $precip6h}}
              }
            }
          ]
        }
      }
    }
    """.trimIndent()

    @Test fun decodesValidV2EnvelopeAndPreservesSixHourPrecipWithoutInventingHourly() {
        val decoded = WeatherGatewayDecoder.decode("RU-TA", v2Body(), now)
        assertEquals("RU-TA", decoded.regionId)
        assertEquals("Казань", decoded.locationLabel)
        assertEquals("Europe/Moscow", decoded.timezoneId)
        val pt = decoded.forecast.hourly.single()
        assertEquals(0.0, pt.temperatureC!!, 0.0001)
        assertNull(pt.precipitationMm)
        assertEquals(0.0005, pt.precipitationNext6hMm!!, 0.00001)
        assertEquals("< 0,001", ru.dikora.app.ui.screens.weatherSixHourPrecipitationAmount(pt.precipitationNext6hMm!!))
    }

    @Test fun rejectsUnknownSchemaTruncatedJsonFutureReceiptAndCoordinateMismatch() {
        assertTrue(runCatching { WeatherGatewayDecoder.decode("RU-TA", v2Body().replace("\"schemaVersion\": 2", "\"schemaVersion\": 99"), now) }.isFailure)
        assertTrue(runCatching { WeatherGatewayDecoder.decode("RU-TA", v2Body().dropLast(10), now) }.isFailure)
        assertTrue(runCatching { WeatherGatewayDecoder.decode("RU-TA", v2Body(received = now + 1), now) }.isFailure)
        assertTrue(runCatching { WeatherGatewayDecoder.decode("RU-TA", v2Body(lon = "37.6135"), now) }.isFailure)
        assertNull(WeatherGatewayDecoder.centerFor("APP-CRIMEA"))
    }

    @Test fun all83RegionsHaveValidIanaTimezones() {
        val ids = MetRegionCenters.regionIds()
        assertEquals(83, ids.size)
        for (id in ids) {
            val tz = WeatherRegionTimezones.ianaIdFor(id)
            assertNotNull("Missing timezone for $id", tz)
            assertEquals(tz, ZoneId.of(tz!!).id)
        }
    }

    @Test fun transportRejectsDirectMetPlainHttpAndQueryStrings() {
        assertTrue(runCatching { WeatherGatewayTransport("https://api.met.no/v1/weather", "api.met.no") }.isFailure)
        assertTrue(runCatching { WeatherGatewayTransport("http://gw.example/v1/weather", "gw.example") }.isFailure)
        assertTrue(runCatching { WeatherGatewayTransport("https://gw.example/v1/weather?a=1", "gw.example") }.isFailure)
    }

    @Test fun classifierNeverInventsSunOrRainWhenMetricsAbsent() {
        val empty = WeatherForecastPoint(time = now)
        val summary = WeatherConditionClassifier.classify(empty)
        assertEquals(WeatherConditionIcon.UNKNOWN, summary.icon)
        assertFalse(summary.confirmedByMetrics)
    }

    @Test fun v2RejectsForeignMetadataConflictingAliasesAndExpiredCurrentFlag() {
        val valid = v2Body()
        for (invalid in listOf(
            valid.replace("Europe/Moscow", "Asia/Tokyo"),
            valid.replace("Казань", "Другой город"),
            valid.replace("MET Norway Locationforecast 2.0", "Other"),
            valid.replace("\"validUntil\": ${now + 3_600_000}", "\"validUntil\": ${now + 1}"),
            v2Body(expires = now - 1),
        )) {
            assertTrue(runCatching { WeatherGatewayDecoder.decode("RU-TA", invalid, now) }.isFailure)
        }
    }

    @Test fun precipitationAmountDoesNotEstablishSnowOrRainType() {
        val point = WeatherForecastPoint(time = now, temperatureC = -3.0, precipitationMm = 1.0)
        val result = WeatherConditionClassifier.classify(point)
        assertEquals(WeatherConditionIcon.PRECIPITATION, result.icon)
        assertTrue(result.label.contains("тип не указан"))
    }
}
