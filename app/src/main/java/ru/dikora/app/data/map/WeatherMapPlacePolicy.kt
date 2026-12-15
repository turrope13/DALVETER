package ru.dikora.app.data.map

import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.CoordinateValidator

/** WEATHER must not choose one of several different MAP records for the same ID. */
internal fun weatherMapPlaces(rows: List<PlaceEntry>): List<PlaceEntry> =
    rows.groupBy { it.id }.values.mapNotNull { it.distinct().singleOrNull() }.filter {
        it.id.isNotBlank() && it.name.isNotBlank() &&
            (it.latitude == null && it.longitude == null ||
                it.latitude != null && it.longitude != null && CoordinateValidator.isValid(it.latitude, it.longitude))
    }

/** A MAP link alone does not establish that the saved weather coordinates are still current. */
internal fun matchesWeatherPlace(location: ru.dikora.app.data.weather.WeatherLocation, place: PlaceEntry): Boolean {
    if (location.id.isBlank() || location.name.isBlank() || place.id.isBlank() || place.name.isBlank() ||
        location.mapPlaceId != place.id) return false
    val lat = place.latitude
    val lon = place.longitude
    if (lat == null && lon == null) return location.latitude == null && location.longitude == null && location.name == place.name.trim()
    return lat != null && lon != null && CoordinateValidator.isValid(lat, lon) &&
        location.latitude == lat && location.longitude == lon
}

internal fun fieldForecast(data: ru.dikora.app.data.weather.WeatherLoadResult.Success, place: PlaceEntry, now: Long):
    ru.dikora.app.data.weather.WeatherForecast? {
    val owner = data.locations.singleOrNull { it.mapPlaceId == place.id } ?: return null
    if (!matchesWeatherPlace(owner, place)) return null
    return ru.dikora.app.data.weather.confirmedWeatherForecasts(data, now).singleOrNull { it.locationId == owner.id }
}

/** An explicit destination never falls back to the first saved town. */
internal fun weatherStartId(locations: List<ru.dikora.app.data.weather.WeatherLocation>,
    forecastId: String?, mapId: String?, previousId: String?): String? {
    fun unique(id: String) = id.takeIf { key -> key.isNotBlank() &&
        locations.singleOrNull { it.id == key }?.name?.isNotBlank() == true }
    return when {
        forecastId != null -> unique(forecastId)
        mapId != null -> mapId.takeIf { it.isNotBlank() }?.let { key ->
            locations.singleOrNull { it.mapPlaceId == key }?.id?.let(::unique)
        }
        previousId != null -> unique(previousId)
        else -> locations.firstOrNull()?.id?.let(::unique)
    }
}
