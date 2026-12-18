package ru.dikora.app.data.map

import ru.dikora.app.data.CoordinateInputResult
import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.PlaceCoordinates

internal const val FIELD_PLUS_CODE_LIMIT = 32

// Keep one overflow character so an overlong paste cannot become a valid code.
internal fun boundedFieldPlusCode(text: String): String = text.take(FIELD_PLUS_CODE_LIMIT + 1)

internal enum class PlusCoordinateIssue {
    LATITUDE_REQUIRED, LONGITUDE_REQUIRED, LATITUDE_INVALID, LONGITUDE_INVALID
}

internal data class FieldPlusCoordinates(
    val coordinates: PlaceCoordinates? = null,
    val latitudeIssue: PlusCoordinateIssue? = null,
    val longitudeIssue: PlusCoordinateIssue? = null,
)

internal fun fieldPlusCoordinates(latitude: String, longitude: String): FieldPlusCoordinates {
    if (latitude.isEmpty() && longitude.isEmpty()) return FieldPlusCoordinates()
    val lat = (CoordinateValidator.parse(latitude, "0") as? CoordinateInputResult.Valid)
        ?.coordinates?.latitude
    val lon = (CoordinateValidator.parse("0", longitude) as? CoordinateInputResult.Valid)
        ?.coordinates?.longitude
    return FieldPlusCoordinates(
        coordinates = if (lat != null && lon != null) PlaceCoordinates(lat, lon) else null,
        latitudeIssue = if (lat != null) null else if (latitude.isBlank()) {
            PlusCoordinateIssue.LATITUDE_REQUIRED
        } else PlusCoordinateIssue.LATITUDE_INVALID,
        longitudeIssue = if (lon != null) null else if (longitude.isBlank()) {
            PlusCoordinateIssue.LONGITUDE_REQUIRED
        } else PlusCoordinateIssue.LONGITUDE_INVALID,
    )
}
