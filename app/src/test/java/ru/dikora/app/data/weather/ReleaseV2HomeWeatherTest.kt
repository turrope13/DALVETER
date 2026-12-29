package ru.dikora.app.data.weather

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class ReleaseV2HomeWeatherTest {
    private val now = Instant.parse("2026-12-29T10:00:00Z").toEpochMilli()
    private fun body(region: String = "RU-MOW", lon: String = "37.6135", temperature: String = "-5.0",
                     fetched: Long = now - 60_000, expiry: Long = now + 3_600_000): String = """
      {"schemaVersion":1,"regionId":"$region","fetchedAt":$fetched,"validUntil":$expiry,
       "forecast":{"type":"Feature","geometry":{"type":"Point","coordinates":[$lon,55.7541]},
        "properties":{"meta":{"units":{"air_temperature":"celsius","wind_speed":"m/s"}},
         "timeseries":[{"time":"2026-12-29T11:00:00Z","data":{"instant":{"details":{"air_temperature":$temperature,"wind_speed":3.0}}}}]}}}
    """.trimIndent()

    @Test fun exactPublicCenterProducesUpcomingInformationalMetrics() {
        val f = ReleaseV2HomeWeatherDecoder.decode("RU-MOW", body(), now)
        val result = ReleaseV2HomeWeatherDecoder.display("RU-MOW", f, now) as ReleaseV2HomeWeatherState.Fresh
        assertEquals("Москва", result.city)
        assertTrue(result.upcoming)
        assertEquals(-5.0, result.sample.temperatureC!!, 0.001)
        assertEquals(3.0, result.sample.windSpeedMps!!, 0.001)
        assertNull(result.sample.pressureHpa)
        assertEquals(now - 60_000, result.fetchedAt)
    }

    @Test fun staleCacheNeverDisplaysCurrentMetrics() {
        val f = ReleaseV2HomeWeatherDecoder.decode("RU-MOW", body(fetched=now-120_000, expiry=now-60_000), now)
        val result = ReleaseV2HomeWeatherDecoder.display("RU-MOW", f, now)
        assertEquals(ReleaseV2HomeWeatherState.Stale("Москва", now-120_000), result)
        assertTrue(ReleaseV2HomeWeatherDecoder.display("RU-TA", f, now) is ReleaseV2HomeWeatherState.NoData)
    }

    @Test fun mismatchedFutureMalformedAndUnknownPayloadsAreRejected() {
        assertTrue(runCatching { ReleaseV2HomeWeatherDecoder.decode("RU-TA", body(), now) }.isFailure)
        assertTrue(runCatching { ReleaseV2HomeWeatherDecoder.decode("RU-MOW", body(lon="49.1243"), now) }.isFailure)
        assertTrue(runCatching { ReleaseV2HomeWeatherDecoder.decode("RU-MOW", body(temperature="1000"), now) }.isFailure)
        assertTrue(runCatching { ReleaseV2HomeWeatherDecoder.decode("RU-MOW", body(fetched=now+1), now) }.isFailure)
        assertTrue(runCatching { ReleaseV2HomeWeatherDecoder.decode("RU-MOW", body().replace("\"schemaVersion\":1", "\"schemaVersion\":1,\"schemaVersion\":1"), now) }.isFailure)
        assertNull(ReleaseV2HomeWeatherDecoder.city("APP-CRIMEA"))
        assertNull(ReleaseV2HomeWeatherDecoder.city("RU-UNKNOWN"))
    }

    @Test fun liveConsentPreventsDispatchAndPostResponseDisclosure() {
        var calls = 0
        var allowed = false
        val c = ReleaseV2HomeWeatherClient({ _, check -> calls++; check(); allowed = false; body() }, { now })
        assertEquals(ReleaseV2HomeWeatherState.Disabled, c.fetch("RU-MOW", { allowed }))
        assertEquals(0, calls)
        allowed = true
        assertEquals(ReleaseV2HomeWeatherState.Disabled, c.fetch("RU-MOW", { allowed }))
        assertEquals(1, calls)
    }

    @Test fun directMetOrUntrustedRedirectBaseIsNeverAccepted() {
        assertTrue(runCatching { ReleaseV2HomeWeatherTransport("https://api.met.no/v1/weather", "api.met.no") }.isFailure)
        assertTrue(runCatching { ReleaseV2HomeWeatherTransport("http://owner.example/v1/weather", "owner.example") }.isFailure)
        assertTrue(runCatching { ReleaseV2HomeWeatherTransport("https://other.example/v1/weather", "owner.example") }.isFailure)
        assertTrue(runCatching { ReleaseV2HomeWeatherTransport("https://owner.example/v1/weather?x=1", "owner.example") }.isFailure)
    }
}
