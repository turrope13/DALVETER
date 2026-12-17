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
    val location = locationId?.let { id ->
        if (id.isBlank()) return emptyList()
        locations.singleOrNull { it.id == id }?.takeUnless { it.mapPlaceId?.isBlank() == true } ?: return emptyList()
    }
    // An observation without a map ID only carries a display name, not a location identity.
    // Preserve it in unfiltered history, but never assign it to one of several same-name places.
    val manualName = location?.takeIf { it.mapPlaceId == null }?.let { place ->
        val name = place.name.trim()
        if (name.isEmpty() || place.latitude != null || place.longitude != null ||
            locations.count { it.name.trim().equals(name, ignoreCase = true) } != 1
        ) return emptyList()
        name
    }
    return rows.groupBy { it.id }.values.mapNotNull { it.distinct().singleOrNull() }
        .filter { row ->
            if (row.id.isBlank() || row.observedAt <= 0L || (favoritesOnly && !row.isFavorite)) return@filter false
            val date = Instant.ofEpochMilli(row.observedAt).atZone(zone).toLocalDate()
            if (from != null && date < from || to != null && date > to) return@filter false
            if (location != null) {
                val linked = location.mapPlaceId
                if (linked != null) { if (row.mapPlaceId != linked) return@filter false }
                else if (row.mapPlaceId != null ||
                    !row.locationName.trim().equals(manualName, ignoreCase = true)) return@filter false
            }
            text.matchesAll || text.matches(sequenceOf(row.locationName, row.comment))
        }.sortedWith(compareByDescending<WeatherObservation> { it.observedAt }.thenBy { it.id })
}

internal fun weatherDiaryLocationCounts(rows: List<WeatherObservation>, locations: List<WeatherLocation>): Map<String, Int> =
    locations.associate { location ->
        location.id to rows.count { it.mapPlaceId == location.mapPlaceId && location.mapPlaceId != null }
    }
