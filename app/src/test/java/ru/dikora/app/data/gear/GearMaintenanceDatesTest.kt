package ru.dikora.app.data.gear

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GearMaintenanceDatesTest {
    private val moscow = ZoneId.of("Europe/Moscow")
    private val anadyr = ZoneId.of("Asia/Anadyr")
    private val kaliningrad = ZoneId.of("Europe/Kaliningrad")
    private val beforeUtcMidnight = utc("2026-02-01T22:20:00Z")
    private val feb2 = utc("2026-02-02T00:00:00Z")

    @Test fun defaultKeepsTheLocalCalendarDayAfterSaveInMoscow() {
        val draft = initialGearMaintenanceDate(beforeUtcMidnight, moscow)
        assertEquals(LocalDate.parse("2026-02-02"), displayedGearMaintenanceDate(draft, moscow))
        assertEquals("What the form shows must be the date saved", feb2, gearMaintenanceUtcDay(draft))
    }

    @Test fun localTodayFromPickerIsAcceptedBeforeUtcMidnight() {
        assertTrue("Picker emits UTC midnight for local today", isGearMaintenanceDateAllowed(feb2, beforeUtcMidnight, moscow))
        assertTrue("At the same instant, today is also Feb 2 in Anadyr", isGearMaintenanceDateAllowed(feb2, beforeUtcMidnight, anadyr))
        assertTrue("At the same instant, today is also Feb 2 in Kaliningrad", isGearMaintenanceDateAllowed(feb2, beforeUtcMidnight, kaliningrad))
    }

    @Test fun canonicalHistoricalDateDoesNotChangeWhenZoneChanges() {
        val west = ZoneId.of("America/New_York")
        assertEquals(LocalDate.parse("2026-02-02"), displayedGearMaintenanceDate(feb2, west))
    }

    @Test fun noncanonicalLegacyInstantRemainsLocalAndTodayIsNotFutureTimestampPermission() {
        val prior = utc("2026-02-01T22:15:00Z")
        assertEquals(LocalDate.parse("2026-02-02"), displayedGearMaintenanceDate(prior, moscow))
        assertTrue(isGearMaintenanceDateAllowed(prior, beforeUtcMidnight, moscow))
        assertFalse(isGearMaintenanceDateAllowed(beforeUtcMidnight + 1, beforeUtcMidnight, moscow))
        assertFalse(isGearMaintenanceDateAllowed(utc("2026-02-03T00:00:00Z"), beforeUtcMidnight, moscow))
        assertFalse(isGearMaintenanceDateAllowed(feb2, beforeUtcMidnight, ZoneId.of("UTC")))
        assertFalse(isGearMaintenanceDateAllowed(0L, beforeUtcMidnight, moscow))
    }

    @Test fun tomorrowOnTheLocalCalendarIsRejectedEvenAfterItsUtcMidnight() {
        val west = ZoneId.of("America/New_York")
        val nextUtcDay = utc("2026-02-02T00:10:00Z")
        assertTrue(isGearMaintenanceDateAllowed(utc("2026-02-01T00:00:00Z"), nextUtcDay, west))
        assertFalse(isGearMaintenanceDateAllowed(feb2, nextUtcDay, west))
    }

    private fun utc(iso: String): Long = Instant.parse(iso).toEpochMilli()
}
