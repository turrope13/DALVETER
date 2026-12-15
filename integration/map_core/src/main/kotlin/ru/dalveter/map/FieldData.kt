package ru.dalveter.map

import java.io.*

data class ElevationSample(val distanceMeters: Double, val elevationMeters: Double)
data class ElevationProfile(val sections: List<List<ElevationSample>>, val distanceMeters: Double, val lossMeters: Double)
fun RoutePath.elevationProfile(): ElevationProfile {
    var distance = 0.0; var loss = 0.0
    val sections = mutableListOf<List<ElevationSample>>()
    for (segment in segments) {
        var previous: RoutePoint? = null
        var section = mutableListOf<ElevationSample>()
        for (point in segment) {
            previous?.let { a ->
                distance += Geodesy.distanceMeters(a.coordinate, point.coordinate)
                if (a.elevation != null && point.elevation != null) loss += maxOf(0.0, a.elevation - point.elevation)
            }
            if (point.elevation == null) {
                if (section.isNotEmpty()) sections.add(section.toList())
                section = mutableListOf()
            } else section.add(ElevationSample(distance, point.elevation))
            previous = point
        }
        if (section.isNotEmpty()) sections.add(section.toList())
    }
    return ElevationProfile(sections, distance, loss)
}

/** Bounded versioned binary format; preserves unknown elevation/time as null. */
object RouteCodec {
    private const val MAGIC = 0x44565231 // DVR1
    const val MAX_BYTES = 800_000
    fun encode(route: RoutePath): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeInt(MAGIC); out.writeInt(route.segments.size)
            for (s in route.segments) {
                out.writeInt(s.size)
                for (p in s) {
                    out.writeDouble(p.coordinate.latitude); out.writeDouble(p.coordinate.longitude)
                    out.writeBoolean(p.elevation != null); p.elevation?.let(out::writeDouble)
                    out.writeBoolean(p.timeMillis != null); p.timeMillis?.let(out::writeLong)
                }
            }
        }
        return bytes.toByteArray().also { require(it.size <= MAX_BYTES) }
    }
    fun decode(bytes: ByteArray): RoutePath {
        require(bytes.size in 8..MAX_BYTES)
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            require(input.readInt() == MAGIC)
            val count = input.readInt(); require(count in 1..20_000)
            var remaining = 20_000
            val segments = List(count) {
                val n = input.readInt(); require(n in 1..remaining); remaining -= n
                List(n) {
                    val coordinate = Coordinate(input.readDouble(), input.readDouble())
                    val elevation = if (input.readBoolean()) input.readDouble() else null
                    val time = if (input.readBoolean()) input.readLong() else null
                    RoutePoint(coordinate, elevation, time)
                }
            }
            require(input.read() == -1) { "Unexpected trailing bytes" }
            return RoutePath(segments)
        }
    }
}
