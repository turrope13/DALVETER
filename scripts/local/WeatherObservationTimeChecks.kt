package ru.dikora.app.data.weather

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

fun main() {
    val berlin = ZoneId.of("Europe/Berlin")
    fun utc(s: String) = Instant.parse(s).toEpochMilli()
    fun at(s: String) = LocalDateTime.parse(s)
    val late = utc("2026-10-25T01:30:45.123Z")
    val early = utc("2026-10-25T00:30:45.123Z")
    val now = utc("2026-02-04T07:12:19.010Z")
    val cases = listOf(
        "repeatSecondOccurrence" to (resolveWeatherObservationTime(late, at("2026-10-25T02:30"), berlin) == late),
        "repeatFirstOccurrence" to (resolveWeatherObservationTime(early, at("2026-10-25T02:30"), berlin) == early),
        "ordinarySameMinutePreservesExactTime" to (resolveWeatherObservationTime(now, at("2026-02-04T08:12"), berlin) == now),
        "newAmbiguousMinuteRejected" to (resolveWeatherObservationTime(now, at("2026-10-25T02:30"), berlin) == null),
        "newSkippedMinuteRejected" to (resolveWeatherObservationTime(now, at("2026-03-29T02:30"), berlin) == null),
        "ordinaryNewMinuteAccepted" to (resolveWeatherObservationTime(now, at("2026-02-04T08:13"), berlin) == utc("2026-02-04T07:13:00Z"))
    )
    cases.forEach { (name, pass) -> println("$name: " + if (pass) "PASS" else "FAIL") }
    check(cases.all { it.second })
}
