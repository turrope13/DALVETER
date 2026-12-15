package ru.dikora.app.data.map

import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.CoordinateValidator

data class SavedRoute(val id: String, val title: String, val stops: List<RouteStop>, val returnToStart: Boolean = false) {
    fun geometry() = calculateRouteGeometry(stops, returnToStart)
}

data class RouteStop(val id: String, val title: String, val coordinates: PlaceCoordinates?)
data class RouteSegment(val fromId: String, val toId: String, val geometry: DirectLeg?)
data class RouteGeometry(val segments: List<RouteSegment>, val invalidStopIds: List<String>) {
    val knownMeters: Double get() = segments.sumOf { it.geometry?.meters ?: 0.0 }
    val completeMeters: Double? get() = knownMeters.takeIf {
        segments.isNotEmpty() && invalidStopIds.isEmpty() && segments.all { it.geometry != null }
    }
}

fun calculateRouteGeometry(stops: List<RouteStop>, returnToStart: Boolean = false): RouteGeometry {
    // Reuse a single list snapshot for validation and segment construction.
    // The caller must still exclude concurrent mutation during the copy.
    val snapshot = stops.toList()
    val duplicateIds = snapshot.groupingBy { it.id }.eachCount().filterValues { it > 1 }.keys
    val invalidIds = LinkedHashSet<String>()
    for (stop in snapshot) {
        if (stop.id.isBlank() || stop.id in duplicateIds ||
            stop.coordinates?.let { CoordinateValidator.isValid(it.latitude, it.longitude) } != true)
            invalidIds.add(stop.id)
    }
    val close = returnToStart && snapshot.size > 1
    val segments = ArrayList<RouteSegment>((snapshot.size - 1).coerceAtLeast(0) + if (close) 1 else 0)
    fun append(from: RouteStop, to: RouteStop) {
        val a = from.coordinates
        val b = to.coordinates
        segments.add(RouteSegment(from.id, to.id,
            if (from.id in invalidIds || to.id in invalidIds || a == null || b == null) null
            else OfflineGeodesy.leg(a, b)))
    }
    for (index in 1 until snapshot.size) append(snapshot[index - 1], snapshot[index])
    if (close) append(snapshot.last(), snapshot.first())
    return RouteGeometry(segments, invalidIds.toList())
}
