import io.github.cosinekitty.astronomy.*
import ru.dikora.app.data.weather.*
import java.time.*
import kotlin.math.abs
import kotlin.math.floor

data class Site(val name: String, val lat: Double, val lon: Double)
fun main() {
    val sites = listOf(Site("Moscow",55.75,37.62),Site("Murmansk",68.97,33.08),
        Site("Kazan",55.79,49.12),Site("Yakutsk",62.03,129.73),Site("Vladivostok",43.12,131.89),
        Site("Anadyr",64.73,177.52),Site("Chukotka-west",65.0,-171.0),Site("Sochi",43.59,39.72))
    val dates = (1..12).flatMap { month -> listOf(LocalDate.of(2026,month,1),LocalDate.of(2026,month,15)) }
    fun time(instant: Instant) = Time(instant.toEpochMilli()/86400000.0 - 10957.5)
    var compared=0; var missing=0; var skipped=0; var maxError=0.0; var sum=0.0
    var over15=0; var maxLabel=""
    for (site in sites) for (date in dates) {
        val estimate = checkNotNull(estimateSolarDay(date,site.lat,site.lon))
        if (estimate.kind != DaylightKind.NORMAL) { skipped++; continue }
        val observer = Observer(site.lat,site.lon,0.0)
        for ((event,direction) in listOf(estimate.sunrise!! to Direction.Rise,estimate.sunset!! to Direction.Set)) {
            val expected = searchRiseSet(Body.Sun,observer,direction,time(event.minusSeconds(21600)),0.5)
            if (expected==null) { missing++; continue }
            val diff=abs(expected.toMillisecondsSince1970()-event.toEpochMilli())/60000.0
            compared++;sum+=diff
            if(diff>15) over15++
            if(diff>maxError) {maxError=diff;maxLabel="${site.name} $date $direction"}
        }
    }
    var moonMatch=0
    val moonDates=(0..364).map {LocalDate.of(2026,1,1).plusDays(it.toLong()).atTime(12,0).toInstant(ZoneOffset.UTC)}
    for (instant in moonDates) {
        val phase=moonPhase(time(instant))
        val reference=ApproxMoonPhase.entries[(floor(phase/45+0.5).toInt())%8]
        if (estimateMoonPhase(instant)==reference) moonMatch++
    }
    check(compared>200 && maxError.isFinite())
    println("SOLAR compared=$compared missing=$missing non_normal_days=$skipped over_15_minutes=$over15 mean_error_minutes=${sum/compared} max_error_minutes=$maxError max_case=$maxLabel")
    println("MOON matched=$moonMatch total=${moonDates.size}")
    println("Reference comparison only; non-normal polar days excluded, no field accuracy guarantee.")
}
