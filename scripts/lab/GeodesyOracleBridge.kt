import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.OfflineGeodesy

fun main() {
    generateSequence(::readLine).forEach { line ->
        val v = line.split(',').map(String::toDouble)
        require(v.size == 4)
        val result = requireNotNull(OfflineGeodesy.leg(PlaceCoordinates(v[0], v[1]), PlaceCoordinates(v[2], v[3])))
        println("${result.meters},${result.bearingDegrees ?: "null"}")
    }
}
