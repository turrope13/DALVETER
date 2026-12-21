package com.example.newapp.core

/**
 * Pure Kotlin business logic of the template app.
 *
 * This file must stay free of Android/androidx imports so that it can be
 * compiled and tested LOCALLY with plain kotlinc (see local-check.sh) even in
 * sandboxes where the Android SDK is unavailable. UI code lives in MainActivity.kt.
 */
data class TripDraft(val name: String, val distanceKm: Double, val durationMin: Int) {
    init {
        require(name.isNotBlank()) { "trip name must not be blank" }
        require(distanceKm >= 0.0) { "distance must be >= 0" }
        require(durationMin > 0) { "duration must be > 0" }
    }
}

object AppLogic {
    /** Average speed in km/h, or null when duration is zero. */
    fun averageSpeedKmh(draft: TripDraft): Double? =
        if (draft.durationMin <= 0) null else draft.distanceKm * 60.0 / draft.durationMin

    /** Human readable summary, e.g. "Trip (12.5 km, 90 min, 8.3 km/h)". */
    fun summary(draft: TripDraft): String {
        val speed = averageSpeedKmh(draft)?.let { ", %.1f km/h".format(it) } ?: ""
        return "Trip (${draft.distanceKm} km, ${draft.durationMin} min$speed)"
    }

    /** Validates a user-entered distance string; returns parsed value or null. */
    fun parseDistanceKm(raw: String): Double? =
        raw.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it >= 0.0 }
}
