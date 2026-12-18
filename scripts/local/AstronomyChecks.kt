import ru.dikora.app.data.weather.*
import java.time.*
import kotlin.math.abs

fun main() {
    var passed = 0
    fun test(label: String, block: () -> Unit) { block(); passed++; println("PASS $label") }
    val equinox = LocalDate.of(2026,3,20)
    fun day(date: LocalDate=equinox,lat:Double=0.0,lon:Double=0.0) = checkNotNull(estimateSolarDay(date,lat,lon))
    fun hour(t: Instant?) = checkNotNull(t).atOffset(ZoneOffset.UTC).let { it.hour+it.minute/60.0 }
    fun duration(d:SolarDayEstimate)=Duration.between(d.sunrise!!,d.sunset!!).toMinutes()
    test("equinox Greenwich sunrise roughly 06 UTC") { check(abs(hour(day().sunrise)-6)<0.3) }
    test("equinox Greenwich sunset roughly 18 UTC") { check(abs(hour(day().sunset)-18)<0.3) }
    test("equator daylight around 12h") { check(duration(day()) in 710..745) }
    test("Moscow summer day longer than 16h") { check(duration(day(LocalDate.of(2026,6,21),55.75,37.62)) in 960..1100) }
    test("Moscow winter day shorter than 8h") { check(duration(day(LocalDate.of(2026,12,21),55.75,37.62)) in 380..480) }
    test("Murmansk June continuous day") { check(day(LocalDate.of(2026,6,21),68.97,33.08).kind==DaylightKind.CONTINUOUS_DAY) }
    test("Murmansk December continuous night") { check(day(LocalDate.of(2026,12,21),68.97,33.08).kind==DaylightKind.CONTINUOUS_NIGHT) }
    test("south seasons reverse") { check(day(LocalDate.of(2026,6,21),-75.0,0.0).kind==DaylightKind.CONTINUOUS_NIGHT) }
    test("east longitude earlier UTC events") { check(Duration.between(day(lon=30.0).sunrise,day().sunrise).toMinutes() in 119..121) }
    test("east dateline UTC sunrise on previous date") { check(day(lon=179.0).sunrise!!.atOffset(ZoneOffset.UTC).toLocalDate()==equinox.minusDays(1)) }
    test("west dateline UTC sunset on next date") { check(day(lon=-179.0).sunset!!.atOffset(ZoneOffset.UTC).toLocalDate()==equinox.plusDays(1)) }
    test("local solar date east dateline advances") { check(localMeanSolarDate(Instant.parse("2026-03-20T23:00:00Z"),179.0)==equinox.plusDays(1)) }
    test("local solar date west dateline retreats") { check(localMeanSolarDate(Instant.parse("2026-03-20T01:00:00Z"),-179.0)==equinox.minusDays(1)) }
    test("latitude and longitude invalid") { check(estimateSolarDay(equinox,Double.NaN,0.0)==null); check(estimateSolarDay(equinox,90.0,0.0)==null); check(estimateSolarDay(equinox,0.0,181.0)==null) }
    test("invalid solar date longitude") { check(localMeanSolarDate(Instant.EPOCH,Double.POSITIVE_INFINITY)==null) }
    test("leap day") { check(day(LocalDate.of(2024,2,29)).kind==DaylightKind.NORMAL) }
    test("far future rejected") { check(estimateSolarDay(LocalDate.of(2101,1,1),0.0,0.0)==null) }
    test("new moon anchor") { check(estimateMoonPhase(Instant.parse("2000-01-06T18:14:00Z"))==ApproxMoonPhase.NEW) }
    test("historical full moon approximation") { check(estimateMoonPhase(Instant.parse("2000-01-21T04:40:00Z"))==ApproxMoonPhase.FULL) }
    test("negative cycle wraps") { check(estimateMoonPhase(Instant.parse("1999-12-07T22:32:00Z"))==ApproxMoonPhase.NEW) }
    test("moon range limit") { check(estimateMoonPhase(Instant.parse("2101-01-01T00:00:00Z"))==null) }
    test("new moon illumination near zero") { check(estimateMoonIlluminatedFraction(Instant.parse("2000-01-06T18:14:00Z"))==0.0) }
    test("full moon illumination near one") { check(estimateMoonIlluminatedFraction(Instant.parse("2000-01-21T04:40:00Z"))!! >= 0.95) }
    test("illumination rejected with phase") { check(estimateMoonIlluminatedFraction(Instant.parse("2101-01-01T00:00:00Z"))==null) }
    test("civil twilight brackets sunrise and sunset") {
        val twilight = checkNotNull(estimateCivilTwilight(equinox,0.0,0.0))
        check(twilight.sunrise!! < day().sunrise && twilight.sunset!! > day().sunset)
        check(Duration.between(twilight.sunrise,day().sunrise).toMinutes() in 19..22)
    }
    test("normal duration uses actual events") { check(day().daylightMinutes()==duration(day())) }
    test("polar day duration") { check(day(LocalDate.of(2026,6,21),68.97,33.08).daylightMinutes()==1440L) }
    test("polar night can still have civil twilight") {
        val date=LocalDate.of(2026,12,21)
        check(day(date,68.97,33.08).daylightMinutes()==0L)
        check(estimateCivilTwilight(date,68.97,33.08)?.kind==DaylightKind.NORMAL)
    }
    test("civil twilight rejects invalid coordinates") { check(estimateCivilTwilight(equinox,91.0,0.0)==null) }
    test("Chukotka civil date west of dateline") {
        val zone=ZoneId.of("Asia/Anadyr")
        val d=checkNotNull(solarDateForCivilDay(equinox,-171.0,zone))
        check(d==equinox.minusDays(1))
        check(day(d,65.0,-171.0).sunrise!!.atZone(zone).toLocalDate()==equinox)
    }
    test("Moscow civil date") { check(solarDateForCivilDay(equinox,37.62,ZoneId.of("Europe/Moscow"))==equinox) }
    println("Offline astronomy: $passed scenarios passed")
}
