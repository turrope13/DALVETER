package ru.dikora.app.data.journal

import java.time.*
import kotlin.random.Random

fun main() {
    var passed = 0
    fun test(name: String, checkCase: () -> Boolean) {
        check(checkCase()) { name }; println("PASS $name"); passed++
    }
    val utc = ZoneOffset.UTC
    val today = LocalDate.of(2026, 12, 14)
    fun entry(date: LocalDate, hour: Int = 0, minute: Int = 0, completed: Boolean = true, zone: ZoneId = utc) =
        JournalCalendarEntry(date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli(), completed)
    fun calc(vararg e: JournalCalendarEntry, zone: ZoneId = utc) = journalCalendarAnalytics(e.toList(), today, zone)
    val monday = entry(today)
    test("empty keeps every bucket") { calc().let { it.totalOutings == 0 && it.activeDates == 0 && it.byWeekday.size == 7 && it.byStartPeriod.size == 4 && it.byWeekday.values.all { b -> b == JournalCalendarBucket(0,0) } } }
    test("Monday first and Sunday last") { calc().byWeekday.keys.toList() == DayOfWeek.entries }
    test("four ordered time blocks") { calc().byStartPeriod.keys.toList() == JournalStartPeriod.entries }
    test("same day multiple outings and completion") { calc(monday, monday.copy(completed = false)).let { it.totalOutings == 2 && it.activeDates == 1 && it.byWeekday[DayOfWeek.MONDAY] == JournalCalendarBucket(2,1) } }
    test("all seven weekdays") { journalCalendarAnalytics((0L..6L).map { entry(today.minusDays(it)) }, today, utc).byWeekday.values.all { it == JournalCalendarBucket(1,1) } }
    test("hour boundaries") { calc(*listOf(0,5,6,11,12,17,18,23).map { entry(today,it,59) }.toTypedArray()).byStartPeriod.values.all { it == JournalCalendarBucket(2,2) } }
    test("future date excluded not future hour today") { calc(entry(today,23,59), entry(today.plusDays(1))).let { it.totalOutings == 1 && it.excludedFutureDates == 1 } }
    test("zone changes date and weekday") { val e = entry(today.minusDays(1),22); calc(e,zone=ZoneId.of("Europe/Moscow")).byWeekday[DayOfWeek.MONDAY] == JournalCalendarBucket(1,1) && calc(e).byWeekday[DayOfWeek.SUNDAY] == JournalCalendarBucket(1,1) }
    test("zone changes time block") { val e = entry(today,3); calc(e,zone=ZoneId.of("Europe/Moscow")).byStartPeriod[JournalStartPeriod.MORNING] == JournalCalendarBucket(1,1) }
    test("zone future boundary") { val e = entry(today,22); calc(e,zone=ZoneId.of("Europe/Moscow")).excludedFutureDates == 1 && calc(e).totalOutings == 1 }
    test("leap day") { calc(entry(LocalDate.of(2024,2,29))).byWeekday[DayOfWeek.THURSDAY] == JournalCalendarBucket(1,1) }
    test("DST repeated hour counted as two outings but one date") {
        val zone = ZoneId.of("Europe/Berlin")
        val local = LocalDateTime.of(2025,10,26,2,30)
        val a = JournalCalendarEntry(local.atZone(zone).withEarlierOffsetAtOverlap().toInstant().toEpochMilli(),true)
        val b = JournalCalendarEntry(local.atZone(zone).withLaterOffsetAtOverlap().toInstant().toEpochMilli(),false)
        calc(a,b,zone=zone).let { it.activeDates == 1 && it.byStartPeriod[JournalStartPeriod.NIGHT] == JournalCalendarBucket(2,1) }
    }
    test("extreme timestamps do not overflow") { calc(JournalCalendarEntry(Long.MIN_VALUE,true),JournalCalendarEntry(Long.MAX_VALUE,false)).let { it.totalOutings == 1 && it.excludedFutureDates == 1 } }
    test("independent reference 5000 generated records across zones") {
        val random = Random(46)
        val entries = List(5000) { entry(today.plusDays(random.nextLong(-730, 31)), random.nextInt(24), random.nextInt(60), random.nextBoolean()) }
        listOf("Europe/Moscow","Asia/Kamchatka","Europe/Berlin","UTC").all { name ->
            val zone = ZoneId.of(name)
            val rows = entries.map { Instant.ofEpochMilli(it.startedAt).atZone(zone) to it.completed }.filter { it.first.toLocalDate() <= today }
            val actual = journalCalendarAnalytics(entries,today,zone)
            actual.totalOutings == rows.size && actual.excludedFutureDates == entries.size - rows.size && actual.activeDates == rows.map { it.first.toLocalDate() }.distinct().size &&
                DayOfWeek.entries.all { d -> val group = rows.filter { it.first.dayOfWeek == d }; actual.byWeekday[d] == JournalCalendarBucket(group.size,group.count { it.second }) } &&
                JournalStartPeriod.entries.all { p -> val group = rows.filter { it.first.hour in p.ordinal*6..p.ordinal*6+5 }; actual.byStartPeriod[p] == JournalCalendarBucket(group.size,group.count { it.second }) }
        }
    }
    println("JOURNAL_CALENDAR_PASS=$passed; GENERATED_RECORDS=5000; ZONES=4")
}
