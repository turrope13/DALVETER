import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.*

/** Host-only bridge; exercises the production Kotlin algorithms, no Android build. */
fun main() {
    generateSequence(::readLine).forEach { line ->
        val fields = line.split(',')
        val v = fields.drop(1).map(String::toDouble)
        fun point(i: Int) = PlaceCoordinates(v[i], v[i+1])
        fun stops(points: List<PlaceCoordinates>) = points.mapIndexed { i, p -> RouteStop(i.toString(), "P$i", p) }
        when (fields[0]) {
            "inverse" -> {
                val result = requireNotNull(OfflineGeodesy.leg(point(0), point(2)))
                println("${result.meters},${result.bearingDegrees ?: "null"}")
            }
            "direct" -> {
                val result = requireNotNull(OfflineGeodesy.destination(point(0), v[2], v[3]))
                println("${result.latitude},${result.longitude}")
            }
            "area" -> {
                val points = v.chunked(2).map { PlaceCoordinates(it[0], it[1]) }
                val result = measureRouteArea(stops(points), true)
                when (result) {
                    is RouteAreaResult.Measured -> println("${result.squareMeters},${result.perimeterMeters}")
                    is RouteAreaResult.Unavailable -> println("unavailable,${result.reason}")
                }
            }
            "coverage" -> {
                val result = assessRouteLegCoverage(stops(listOf(point(0), point(2))), false,
                    OfflineMapCoverage(v[4], v[5], v[6], v[7]))
                println("${result.sampledInside},${result.sampledOutside},${result.unknown}")
            }
            else -> error("Unknown test command")
        }
    }
}
