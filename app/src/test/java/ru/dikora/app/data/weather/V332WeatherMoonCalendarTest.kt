package ru.dikora.app.data.weather

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset

class V332WeatherMoonCalendarTest {
    @Test fun mondayFirstJanuaryGridContainsEveryRealDateOnce() {
        val month=YearMonth.of(2027,1)
        val now=Instant.parse("2027-01-15T08:00:00Z")
        val item=weatherMoonCalendar(month,ZoneId.of("Europe/Kirov"),now)
        assertNotNull("Monthly moon calendar must exist",item)
        val weeks=item!!.weeks
        assertEquals(5,weeks.size)
        assertTrue(weeks.all { it.size==7 })
        assertEquals(listOf(null,null,null,null,LocalDate.of(2027,1,1),LocalDate.of(2027,1,2),LocalDate.of(2027,1,3)),weeks.first().map { it?.date })
        val days=weeks.flatten().filterNotNull()
        assertEquals((1..31).map { month.atDay(it) },days.map { it.date })
        assertEquals(listOf(LocalDate.of(2027,1,15)),days.filter { it.today }.map { it.date })
    }

    @Test fun leapMonthAndCivilTimezoneAtUtcMidnightRemainCorrect() {
        val now=Instant.parse("2026-12-31T21:30:00Z")
        val k=weatherMoonCalendar(YearMonth.of(2027,1),ZoneId.of("Europe/Kirov"),now)
        val utc=weatherMoonCalendar(YearMonth.of(2026,12),ZoneOffset.UTC,now)
        assertNotNull(k)
        assertNotNull(utc)
        assertEquals(LocalDate.of(2027,1,1),k!!.civilToday)
        assertEquals(LocalDate.of(2026,12,31),utc!!.civilToday)
        assertEquals(k.civilToday,k.weeks.flatten().filterNotNull().single { it.today }.date)
        assertEquals(utc.civilToday,utc.weeks.flatten().filterNotNull().single { it.today }.date)
        val leap=weatherMoonCalendar(YearMonth.of(2028,2),ZoneOffset.UTC,Instant.parse("2028-02-13T10:00:00Z"))
        assertNotNull(leap)
        val dates=leap!!.weeks.flatten().filterNotNull().map { it.date }
        assertEquals(29,dates.size)
        assertEquals(LocalDate.of(2028,2,29),dates.last())
        assertNull(leap.weeks.first().first())
    }

    @Test fun phasesUseSameApproximationAtLocalNoonAndActualInstantToday() {
        val zone=ZoneId.of("Europe/Kirov")
        val now=Instant.parse("2027-01-01T04:21:30Z")
        val cal=weatherMoonCalendar(YearMonth.of(2027,1),zone,now)
        assertNotNull(cal)
        val days=cal!!.weeks.flatten().filterNotNull()
        val today=days.single { it.today }
        assertEquals(estimateMoonPhase(now),today.phase)
        assertEquals(estimateMoonIlluminatedFraction(now)?.let { (it*100.0).toInt() },today.illuminatedPercent)
        val another=days.single { it.date.dayOfMonth==15 }
        val noon=another.date.atTime(12,0).atZone(zone).toInstant()
        assertEquals(estimateMoonPhase(noon),another.phase)
        assertEquals(estimateMoonIlluminatedFraction(noon)?.let { (it*100.0).toInt() },another.illuminatedPercent)
        assertTrue(days.all { it.illuminatedPercent==null || it.illuminatedPercent in 0..100 })
    }

    @Test fun unsupportedCalendarRangeNeverInventsDates() {
        val now=Instant.parse("2027-01-01T00:00:00Z")
        assertNull(weatherMoonCalendar(YearMonth.of(2028,2),ZoneOffset.UTC,now))
        assertNull(weatherMoonCalendar(YearMonth.of(2025,12),ZoneOffset.UTC,now))
        assertNull(weatherMoonCalendar(YearMonth.of(2027,1),ZoneOffset.UTC,Instant.MAX))
    }
}
