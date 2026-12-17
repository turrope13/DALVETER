package ru.dikora.app.data.safety

import java.time.Instant
import java.time.ZoneId

fun main() {
    val berlin = ZoneId.of("Europe/Berlin")
    val moscow = ZoneId.of("Europe/Moscow")
    fun utc(s: String) = Instant.parse(s).toEpochMilli()
    val ordinary = utc("2026-02-04T07:12:00Z")
    val historicalFirst = utc("2014-10-25T21:30:41.123Z")
    val scenarios = listOf<Pair<String, () -> Boolean>>(
        "reject missing spring minute" to {
            resolveSafetyDeadlineSelection(ordinary, 2026, 2, 29, 2, 30, berlin) == null
        },
        "reject newly chosen repeated autumn minute" to {
            resolveSafetyDeadlineSelection(ordinary, 2026, 9, 25, 2, 30, berlin) == null
        },
        "preserve exact saved first occurrence in historical Moscow overlap" to {
            resolveSafetyDeadlineSelection(historicalFirst, 2014, 9, 26, 1, 30, moscow) == historicalFirst
        },
        "preserve exact saved ordinary minute" to {
            val seconds = utc("2026-02-04T07:12:41.123Z")
            resolveSafetyDeadlineSelection(seconds, 2026, 1, 4, 10, 12, moscow) == seconds
        },
        "changed ordinary minute uses selected local time" to {
            resolveSafetyDeadlineSelection(ordinary, 2026, 1, 4, 10, 13, moscow) ==
                utc("2026-02-04T07:13:00Z")
        }
    )
    var failures = 0
    for ((name, expectation) in scenarios) {
        if (expectation()) println("PASS: $name") else {
            println("FAIL: $name")
            failures++
        }
    }
    check(failures == 0) { "Unexpected Safety deadline selections: $failures/${scenarios.size}" }
    println("${scenarios.size} Safety deadline selection scenarios passed")
}
