import net.sf.geographiclib.Geodesic
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.OfflineGeodesy
import kotlin.math.abs
import kotlin.random.Random

fun main() {
    val random = Random(20261215)
    val sphere = Geodesic(6371008.8, 0.0)
    var maxSphere = 0.0
    var maxEllipsoidPercent = 0.0
    var maxRoundtrip = 0.0
    val cases = mutableListOf(
        PlaceCoordinates(65.0,179.99) to PlaceCoordinates(65.0,-179.99),
        PlaceCoordinates(90.0,0.0) to PlaceCoordinates(90.0,179.0),
        PlaceCoordinates(89.999,179.0) to PlaceCoordinates(89.999,-179.0),
        PlaceCoordinates(55.75,37.62) to PlaceCoordinates(55.75,37.62),
        PlaceCoordinates(0.0,0.0) to PlaceCoordinates(0.0,180.0),
        PlaceCoordinates(55.75,37.62) to PlaceCoordinates(55.750001,37.620001)
    )
    repeat(3000) {
        val lat = random.nextDouble(41.0,82.0)
        val lon = random.nextDouble(-180.0,180.0)
        val nextLat = random.nextDouble(41.0,82.0)
        val nextLon = random.nextDouble(-180.0,180.0)
        cases.add(PlaceCoordinates(lat,lon) to PlaceCoordinates(nextLat,nextLon))
    }
    for ((a,b) in cases) {
        val actual = checkNotNull(OfflineGeodesy.leg(a,b)).meters
        val reference = sphere.Inverse(a.latitude,a.longitude,b.latitude,b.longitude).s12
        val wgs = Geodesic.WGS84.Inverse(a.latitude,a.longitude,b.latitude,b.longitude).s12
        check(actual.isFinite() && actual >= 0)
        maxSphere = maxOf(maxSphere,abs(actual-reference))
        if(wgs > 1.0) maxEllipsoidPercent = maxOf(maxEllipsoidPercent,abs(actual-wgs)/wgs*100)
        check(abs(actual-reference) < 0.05) { "Spherical reference mismatch: $a $b $actual $reference" }
    }
    repeat(2000) {
        val a=PlaceCoordinates(random.nextDouble(41.0,82.0),random.nextDouble(-180.0,180.0))
        val heading=random.nextDouble(0.0,360.0)
        val meters=random.nextDouble(1.0,100000.0)
        val dest=checkNotNull(OfflineGeodesy.destination(a,heading,meters))
        val ref=sphere.Direct(a.latitude,a.longitude,heading,meters)
        val deviation=sphere.Inverse(dest.latitude,dest.longitude,ref.lat2,ref.lon2).s12
        maxRoundtrip=maxOf(maxRoundtrip,deviation)
        check(deviation<0.05)
    }
    println("GEODESY inverse=${cases.size} direct=2000 max_spherical_error_m=$maxSphere max_wgs84_relative_error_percent=$maxEllipsoidPercent max_direct_error_m=$maxRoundtrip")
    println("Spherical model comparison, not road routing or field GPS validation.")
}
