package ru.dikora.app.data.map

import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.PlaceEntry

/** A rectangular header is only a preflight check. Do not copy private place names into diagnostics. */
internal data class SavedPlaceCoverage(val inside: Int, val outside: Int, val unknown: Int, val favoritesOutside: Int)

internal fun savedPlaceCoverage(places: List<PlaceEntry>, bounds: OfflineMapCoverage?): SavedPlaceCoverage {
    if (bounds?.valid != true) return SavedPlaceCoverage(0, 0, places.size, 0)
    val ids = places.groupingBy { it.id }.eachCount()
    var inside = 0
    var outside = 0
    var favoritesOutside = 0
    for (place in places) {
        val lat = place.latitude ?: continue
        val lon = place.longitude ?: continue
        if (place.id.isBlank() || ids[place.id] != 1 || !CoordinateValidator.isValid(lat, lon)) continue
        if (bounds.contains(lat, lon)) inside++ else {
            outside++
            if (place.isFavorite) favoritesOutside++
        }
    }
    return SavedPlaceCoverage(inside, outside, places.size - inside - outside, favoritesOutside)
}
