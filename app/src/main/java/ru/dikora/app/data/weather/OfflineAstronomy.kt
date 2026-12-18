package ru.dikora.app.data.weather

import java.time.Duration
import java.time.ZoneId
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.*

/** Approximate clear, level-horizon solar events; UTC instants for the local mean solar date.
 * No terrain, elevation, weather or official civil timezone is inferred from longitude. */
enum class DaylightKind { NORMAL, CONTINUOUS_DAY, CONTINUOUS_NIGHT, NEAR_POLAR_TRANSITION }
data class SolarDayEstimate(val date: LocalDate, val kind: DaylightKind, val sunrise: Instant? = null, val sunset: Instant? = null)

fun localMeanSolarDate(now: Instant, longitude: Double): LocalDate? {
    if (!longitude.isFinite() || longitude !in -180.0..180.0) return null
    // +180 and -180 are opposite civil sides of the date line; do not infer a timezone.
    return now.atOffset(ZoneOffset.UTC).plusSeconds((longitude * 240.0).roundToLong()).toLocalDate()
}

/** Low-order NOAA equation of time / declination approximation (not an ephemeris). */
fun estimateSolarDay(date: LocalDate, latitude: Double, longitude: Double): SolarDayEstimate? =
    solarCrossings(date, latitude, longitude, 90.833)

/** Civil twilight starts/ends at a geometric solar centre elevation of -6 degrees. */
fun estimateCivilTwilight(date: LocalDate, latitude: Double, longitude: Double): SolarDayEstimate? =
    solarCrossings(date, latitude, longitude, 96.0)

fun SolarDayEstimate.daylightMinutes(): Long? = when (kind) {
    DaylightKind.CONTINUOUS_DAY -> 1440L
    DaylightKind.CONTINUOUS_NIGHT -> 0L
    DaylightKind.NEAR_POLAR_TRANSITION -> null
    DaylightKind.NORMAL -> if (sunrise == null || sunset == null) null else
        Duration.between(sunrise, sunset).toMinutes().takeIf { it in 0..1440 }
}

/** Select the solar day containing local civil noon. Handles Chukotka west of 180°. */
fun solarDateForCivilDay(date: LocalDate, longitude: Double, zone: ZoneId): LocalDate? {
    if (date.year !in 1900..2100) return null
    return localMeanSolarDate(date.atTime(12, 0).atZone(zone).toInstant(), longitude)
}

private fun solarCrossings(date: LocalDate, latitude: Double, longitude: Double, zenith: Double): SolarDayEstimate? {
    if (date.year !in 1900..2100 || !latitude.isFinite() || latitude !in -89.0..89.0 ||
        !longitude.isFinite() || longitude !in -180.0..180.0) return null
    val gamma = 2 * PI / date.lengthOfYear() * (date.dayOfYear - 1)
    val equation = 229.18 * (0.000075 + 0.001868*cos(gamma) - 0.032077*sin(gamma) - 0.014615*cos(2*gamma) - 0.040849*sin(2*gamma))
    val declination = 0.006918 - 0.399912*cos(gamma) + 0.070257*sin(gamma) - 0.006758*cos(2*gamma) + 0.000907*sin(2*gamma) - 0.002697*cos(3*gamma) + 0.00148*sin(3*gamma)
    val lat = Math.toRadians(latitude)
    val threshold = (cos(Math.toRadians(zenith)) - sin(lat)*sin(declination)) / (cos(lat)*cos(declination))
    // Avoid overconfident event estimates at grazing horizon near polar transitions.
    if (abs(abs(threshold)-1.0) < 0.02) return SolarDayEstimate(date, DaylightKind.NEAR_POLAR_TRANSITION)
    if (threshold < -1.0) return SolarDayEstimate(date, DaylightKind.CONTINUOUS_DAY)
    if (threshold > 1.0) return SolarDayEstimate(date, DaylightKind.CONTINUOUS_NIGHT)
    val noon = 720 - 4*longitude - equation
    val halfDay = 4*Math.toDegrees(acos(threshold))
    val midnight = date.atStartOfDay().toInstant(ZoneOffset.UTC)
    fun event(minutes: Double) = midnight.plusSeconds((minutes*60).roundToLong())
    return SolarDayEstimate(date, DaylightKind.NORMAL, event(noon-halfDay), event(noon+halfDay))
}

enum class ApproxMoonPhase(val label: String) {
    NEW("Около новолуния"), WAXING_CRESCENT("Растущий серп"), FIRST_QUARTER("Около первой четверти"),
    WAXING_GIBBOUS("Растущая Луна"), FULL("Около полнолуния"), WANING_GIBBOUS("Убывающая Луна"),
    LAST_QUARTER("Около последней четверти"), WANING_CRESCENT("Убывающий серп")
}

/** Average synodic period, anchored to the 2000-01-06 new moon. Not exact phase times. */
private fun synodicMoonFraction(now: Instant): Double? {
    val year = now.atOffset(ZoneOffset.UTC).year
    if (year !in 1900..2100) return null
    val reference = Instant.parse("2000-01-06T18:14:00Z")
    val cycles = (now.epochSecond - reference.epochSecond) / (86400.0 * 29.530588)
    return cycles - floor(cycles)
}

fun estimateMoonPhase(now: Instant): ApproxMoonPhase? {
    val fraction = synodicMoonFraction(now) ?: return null
    return ApproxMoonPhase.entries[(floor(fraction * 8 + 0.5).toInt()) % 8]
}

/** Geometric illuminated fraction of a spherical moon; not libration, altitude or weather. */
fun estimateMoonIlluminatedFraction(now: Instant): Double? {
    val fraction = synodicMoonFraction(now) ?: return null
    return ((1.0 - cos(2 * PI * fraction)) / 2.0).let { round(it * 1000.0) / 1000.0 }
}
