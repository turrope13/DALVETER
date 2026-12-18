package ru.dikora.app.data.weather

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import ru.dikora.app.data.core.LocalTextQuery

internal fun filterWeatherDiary(rows: List<WeatherObservation>, locations: List<WeatherLocation>,
    query: String, locationId: String?, from: LocalDate?, to: LocalDate?, favoritesOnly: Boolean,
    zone: ZoneId): List<WeatherObservation> {
    if (from != null && to != null && from > to) return emptyList()
    val text = LocalTextQuery(query)
    if (!text.valid) return emptyList()
    val matchLocation = locationId?.let { weatherDiaryLocationMatcher(locations, it) ?: return emptyList() }
    return confirmedWeatherDiaryRows(rows)
        .filter { row ->
            if (favoritesOnly && !row.isFavorite) return@filter false
            val date = Instant.ofEpochMilli(row.observedAt).atZone(zone).toLocalDate()
            if (from != null && date < from || to != null && date > to) return@filter false
            if (matchLocation != null && !matchLocation(row)) return@filter false
            text.matchesAll || text.matches(sequenceOf(row.locationName, row.comment))
        }.sortedWith(compareByDescending<WeatherObservation> { it.observedAt }.thenBy { it.id })
}

/** Use the same confirmed place identity for card totals and the Diary place filter. */
internal fun weatherDiaryLocationCounts(rows: List<WeatherObservation>, locations: List<WeatherLocation>): Map<String, Int> {
    val confirmed = confirmedWeatherDiaryRows(rows)
    return locations.associate { location ->
        val match = weatherDiaryLocationMatcher(locations, location.id)
        location.id to (match?.let { confirmed.count(it) } ?: 0)
    }
}

private fun confirmedWeatherDiaryRows(rows: List<WeatherObservation>): List<WeatherObservation> =
    rows.groupBy { it.id }.values.mapNotNull { it.distinct().singleOrNull() }
        .filter { it.id.isNotBlank() && it.observedAt > 0L }

private fun weatherDiaryLocationMatcher(locations: List<WeatherLocation>, id: String): ((WeatherObservation) -> Boolean)? {
    if (id.isBlank()) return null
    val location = locations.singleOrNull { it.id == id } ?: return null
    location.mapPlaceId?.let { linked ->
        if (linked.isBlank()) return null
        return { row -> row.mapPlaceId == linked }
    }
    // An observation without a map ID only carries a display name, not a location identity.
    // Preserve it in unfiltered history, but never assign it to one of several same-name places.
    val name = location.name.trim()
    if (name.isEmpty() || location.latitude != null || location.longitude != null ||
        locations.count {
            !isGpsOnly(it) && it.name.trim().equals(name, ignoreCase = true)
        } != 1
    ) return null
    return { row -> row.mapPlaceId == null && row.locationName.trim().equals(name, ignoreCase = true) }
}

/** A valid unlinked GPS place cannot own a row that has no MAP identity. */
private fun isGpsOnly(location: WeatherLocation): Boolean {
    val latitude = location.latitude
    val longitude = location.longitude
    return location.mapPlaceId == null && latitude != null && longitude != null &&
        latitude.isFinite() && longitude.isFinite() &&
        latitude in -90.0..90.0 && longitude in -180.0..180.0
}
