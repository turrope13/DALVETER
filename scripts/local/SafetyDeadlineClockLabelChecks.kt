package ru.dikora.app.data.safety

import java.time.Instant
import java.time.ZoneId

fun main() {
    fun checkLabel(name: String, instant: String, zone: String, expected: String): Boolean {
        val label = formatSafetyDate(Instant.parse(instant).toEpochMilli(), ZoneId.of(zone))
        println("$name: " + if (label == expected) "PASS" else "FAIL expected $expected got $label")
        return label == expected
    }
    val results = listOf(
        checkLabel("moscowFirst", "2014-10-25T21:30:18Z", "Europe/Moscow", "26.10.2014 01:30 UTC+04:00"),
        checkLabel("moscowSecond", "2014-10-25T22:30:19Z", "Europe/Moscow", "26.10.2014 01:30 UTC+03:00"),
        checkLabel("ordinaryMoscow", "2026-12-18T12:15:00Z", "Europe/Moscow", "18.12.2026 15:15"),
        checkLabel("ordinaryUtc", "2026-12-18T12:15:00Z", "UTC", "18.12.2026 12:15")
    )
    check(results.all { it })
}
