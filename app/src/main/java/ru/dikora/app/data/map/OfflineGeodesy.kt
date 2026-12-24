package ru.dikora.app.data.map

import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.CoordinateValidator
import kotlin.math.*

data class DirectLeg(val meters: Double, val bearingDegrees: Double?)

object OfflineGeodesy {
    internal const val EARTH_RADIUS_METERS = 6_371_008.8
    private fun valid(p: PlaceCoordinates) = CoordinateValidator.isValid(p.latitude, p.longitude)

    fun leg(from: PlaceCoordinates, to: PlaceCoordinates): DirectLeg? {
        if (!valid(from) || !valid(to)) return null
        val a = Math.toRadians(from.latitude)
        val b = Math.toRadians(to.latitude)
        // Equal points at either pole have no distinct longitude or bearing.
        if (from.latitude == to.latitude && abs(from.latitude) == 90.0) return DirectLeg(0.0, null)
        // The destination pole is independent of its stored longitude.
        if (abs(to.latitude) == 90.0) {
            val angle = Math.toRadians(abs(to.latitude - from.latitude))
            val bearing = if (angle < 1e-10 || PI - angle < 1e-7 || abs(from.latitude) == 90.0) null
                else if (to.latitude > 0) 0.0 else 180.0
            return DirectLeg(angle * EARTH_RADIUS_METERS, bearing)
        }
        val delta = to.longitude - from.longitude
        // Subtract from the respective date-line endpoints first, preserving
        // tiny separations that would otherwise round to +/-360 degrees.
        val wrapped = when {
            delta > 180.0 -> (to.longitude - 180.0) - (from.longitude + 180.0)
            delta < -180.0 -> (to.longitude + 180.0) - (from.longitude - 180.0)
            else -> delta
        }
        val d = Math.toRadians(wrapped)
        // Compute both half-angle quantities directly. 1-h loses the small
        // separation from the antipode when h rounds to one.
        val deltaLat = Math.toRadians(to.latitude - from.latitude)
        val sumLat = Math.toRadians(to.latitude + from.latitude)
        val sinHalfLon = sin(d / 2)
        val cosProduct = cos(a) * cos(b)
        val h = sin(deltaLat / 2).pow(2) + cosProduct * sinHalfLon.pow(2)
        val antiH = sin(sumLat / 2).pow(2) + cosProduct *
            sin(Math.toRadians(180.0 - abs(wrapped)) / 2).pow(2)
        val angle = 2 * atan2(sqrt(h.coerceAtLeast(0.0)), sqrt(antiH.coerceAtLeast(0.0)))
        val y = sin(d)*cos(b)
        // Rewrite the north component to avoid subtracting nearly equal terms
        // for nearby locations, especially at high latitudes.
        val x = sin(deltaLat) + 2 * sin(a) * cos(b) * sinHalfLon.pow(2)
        val bearing = if (angle < 1e-10 || PI-angle < 1e-7 || abs(from.latitude) == 90.0) null
            else (Math.toDegrees(atan2(y,x))+360.0)%360.0
        return DirectLeg(angle*EARTH_RADIUS_METERS, bearing)
    }

    /** Spherical geometric projection, not a navigable path. */
    fun destination(from: PlaceCoordinates, bearingDegrees: Double, meters: Double): PlaceCoordinates? {
        if (!valid(from) || !bearingDegrees.isFinite() || bearingDegrees !in 0.0..360.0 ||
            !meters.isFinite() || meters !in 0.0..10_000_000.0) return null
        if (meters == 0.0) return from
        if (abs(from.latitude) == 90.0) return null
        val lat = Math.toRadians(from.latitude)
        val bearing = Math.toRadians(bearingDegrees % 360.0)
        val angle = meters / EARTH_RADIUS_METERS
        // Rotate in the local meridian frame, then recover latitude with atan2.
        // Unlike asin(z), this retains the distance from a nearby pole.
        val x = cos(lat) * cos(angle) - sin(lat) * sin(angle) * cos(bearing)
        val y = sin(angle) * sin(bearing)
        val z = sin(lat) * cos(angle) + cos(lat) * sin(angle) * cos(bearing)
        val horizontal = hypot(x, y)
        val targetLat = atan2(z, horizontal)
        val targetLon = if (horizontal < 1e-15) 0.0 else {
            val offset = atan2(y, x)
            val degrees = from.longitude + Math.toDegrees(offset)
            if (degrees > 180.0) degrees - 360.0 else if (degrees < -180.0) degrees + 360.0 else degrees
        }
        return PlaceCoordinates(Math.toDegrees(targetLat), targetLon).takeIf(::valid)
    }

    /** Spherical polygon area in m² (Chamberlain–Duquette spherical excess); null for <3 points. */
    fun polygonAreaMeters2(points: List<PlaceCoordinates>): Double? {
        if (points.size < 3) return null
        val earthRadius = 6_371_008.8
        var sum = 0.0
        for (i in points.indices) {
            val a = points[i]
            val b = points[(i + 1) % points.size]
            val lambda1 = Math.toRadians(a.longitude)
            val lambda2 = Math.toRadians(b.longitude)
            var deltaLambda = lambda2 - lambda1
            // Short-arc normalisation: crossing the antimeridian must measure2°, not 358°.
            while (deltaLambda > Math.PI) deltaLambda -= 2.0 * Math.PI
            while (deltaLambda < -Math.PI) deltaLambda += 2.0 * Math.PI
            val phi1 = Math.toRadians(a.latitude)
            val phi2 = Math.toRadians(b.latitude)
            sum += deltaLambda * (2.0 + kotlin.math.sin(phi1) + kotlin.math.sin(phi2))
        }
        return kotlin.math.abs(sum) * earthRadius * earthRadius / 2.0
    }

    /** Closed-contour perimeter: chain length plus the closing leg back to the first point. */
    fun closedPerimeterMeters(points: List<PlaceCoordinates>): Double? {
        if (points.size < 3) return null
        val chain = waypointDistance(points) ?: return null
        val closing = leg(points.last(), points.first())?.meters ?: return null
        return chain + closing
    }

    fun waypointDistance(points: List<PlaceCoordinates>): Double? {
        val iterator = points.iterator()
        if (!iterator.hasNext()) return null
        var previous = iterator.next()
        if (!iterator.hasNext()) return null
        var meters = 0.0
        while (iterator.hasNext()) {
            val next = iterator.next()
            meters += leg(previous, next)?.meters ?: return null
            previous = next
        }
        return meters
    }

    fun cardinalDirection(degrees: Double): String? {
        if (!degrees.isFinite() || degrees !in 0.0..360.0) return null
        return when {
            degrees < 22.5 -> "С"
            degrees < 67.5 -> "СВ"
            degrees < 112.5 -> "В"
            degrees < 157.5 -> "ЮВ"
            degrees < 202.5 -> "Ю"
            degrees < 247.5 -> "ЮЗ"
            degrees < 292.5 -> "З"
            degrees < 337.5 -> "СЗ"
            else -> "С"
        }
    }
}
