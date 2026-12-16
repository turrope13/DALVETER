import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.*
import kotlin.math.abs
import kotlin.random.Random

fun main() {
    var passed=0
    fun test(name:String, block:()->Unit) { block(); passed++; println("PASS $name") }
    fun fix(t:Long, lon:Double=37.0, acc:Float=5f, lat:Double=55.0)=PersonalTrackFix(PlaceCoordinates(lat,lon),t*1_000_000_000L,acc)
    fun PersonalTrackRecorder.add(t:Long,lon:Double=37.0,acc:Float=5f,lat:Double=55.0,now:Long=t)=observe(fix(t,lon,acc,lat),now*1_000_000_000L)
    test("empty") { val r=PersonalTrackRecorder().snapshot(); check(r.pointCount==0 && r.segments.isEmpty() && r.estimatedMeters==0.0 && !r.full) }
    test("first and interval") { val r=PersonalTrackRecorder(); check(r.add(0)==PersonalTrackDecision.RECORDED);check(r.add(4,37.01)==PersonalTrackDecision.TOO_SOON);check(r.add(5,37.01)==PersonalTrackDecision.RECORDED);check(r.snapshot().pointCount==2) }
    test("distance equals accepted leg") { val r=PersonalTrackRecorder();r.add(0);r.add(5,37.01);check(abs(r.snapshot().estimatedMeters-OfflineGeodesy.leg(fix(0).coordinates,fix(5,37.01).coordinates)!!.meters)<1e-8) }
    test("stationary jitter suppressed") { val r=PersonalTrackRecorder();r.add(0);repeat(100){check(r.add((it+1)*5L,37.000001)==PersonalTrackDecision.TOO_CLOSE)};check(r.snapshot().pointCount==1 && r.snapshot().estimatedMeters==0.0);check(r.add(505,37.01)==PersonalTrackDecision.RECORDED);check(r.snapshot().segments.size==1) }
    test("accuracy threshold inclusive") { val r=PersonalTrackRecorder();check(r.add(0,acc=50f)==PersonalTrackDecision.RECORDED);check(r.add(5,37.01,50.01f)==PersonalTrackDecision.REJECTED);check(r.add(6,37.02)==PersonalTrackDecision.RECORDED);check(r.snapshot().segments.size==2 && r.snapshot().estimatedMeters==0.0) }
    test("age boundary") { val r=PersonalTrackRecorder();check(r.add(0,now=10)==PersonalTrackDecision.RECORDED);check(r.add(5,now=16)==PersonalTrackDecision.REJECTED) }
    test("signal timeout splits") { val r=PersonalTrackRecorder();r.add(0);r.add(60,37.01);r.add(121,37.02);check(r.snapshot().segments.map{it.size}==listOf(2,1)) }
    test("bad fix splits even when next arrives soon") { val r=PersonalTrackRecorder();r.add(0);r.add(1,lat=91.0);r.add(2,37.02);check(r.snapshot().segments.size==2 && r.snapshot().estimatedMeters==0.0) }
    test("pause resume and explicit gap") { val r=PersonalTrackRecorder();r.add(0);r.pause();check(r.add(5)==PersonalTrackDecision.PAUSED);r.resume();r.add(6);r.markGap();r.add(7);check(r.snapshot().segments.size==3 && !r.snapshot().paused) }
    test("duplicate and reordered fixes") { val r=PersonalTrackRecorder();r.add(5);check(r.add(5,now=6)==PersonalTrackDecision.OUT_OF_ORDER);check(r.add(4,now=7)==PersonalTrackDecision.OUT_OF_ORDER);check(r.add(10,37.01)==PersonalTrackDecision.RECORDED);check(r.snapshot().segments.size==1) }
    test("future and invalid clock rejected") { val r=PersonalTrackRecorder();r.add(5);check(r.add(10,now=9)==PersonalTrackDecision.REJECTED);check(r.add(6,now=4)==PersonalTrackDecision.REJECTED);check(r.add(8,now=8)==PersonalTrackDecision.RECORDED);check(r.snapshot().segments.size==2) }
    test("nonfinite accuracy or coordinates") { for(a in listOf(Float.NaN,Float.POSITIVE_INFINITY,-1f)){val r=PersonalTrackRecorder();check(r.add(0,acc=a)==PersonalTrackDecision.REJECTED)};val r=PersonalTrackRecorder();check(r.add(0,lon=Double.NaN)==PersonalTrackDecision.REJECTED) }
    test("cap and detached snapshot") { val r=PersonalTrackRecorder(2);r.add(0);val before=r.snapshot();r.add(5,37.01);check(r.add(10,37.02)==PersonalTrackDecision.FULL);check(before.pointCount==1 && before.segments.single().size==1 && r.snapshot().full && r.snapshot().pointCount==2);check(runCatching{PersonalTrackRecorder(0)}.isFailure) }
    test("antimeridian short distance") { val r=PersonalTrackRecorder();r.add(0,179.999);r.add(5,-179.999);check(r.snapshot().estimatedMeters in 100.0..150.0) }
    test("extreme monotonic times") { val r=PersonalTrackRecorder();check(r.observe(PersonalTrackFix(PlaceCoordinates(55.0,37.0),Long.MAX_VALUE,5f),Long.MAX_VALUE)==PersonalTrackDecision.RECORDED);check(r.observe(PersonalTrackFix(PlaceCoordinates(55.0,37.0),-1,5f),Long.MAX_VALUE)==PersonalTrackDecision.REJECTED) }
    test("seeded invariants 10000 observations") { val rng=Random(57); val r=PersonalTrackRecorder(1000);var t=0L;repeat(10000){t+=rng.nextLong(1,15);if(rng.nextInt(50)==0)r.markGap();r.add(t,37.0+rng.nextDouble(-0.02,0.02),rng.nextInt(1,80).toFloat())};val s=r.snapshot();check(s.pointCount==s.segments.sumOf{it.size} && s.pointCount<=1000 && s.estimatedMeters.isFinite());var meters=0.0;for(seg in s.segments){check(seg.isNotEmpty());for((a,b) in seg.zipWithNext()){check(b.elapsedNanos>a.elapsedNanos);meters+=OfflineGeodesy.leg(a.coordinates,b.coordinates)!!.meters}};check(abs(meters-s.estimatedMeters)<1e-6) }
    test("preflight rejects cached and invalid first fixes before creating files") {
        val start = 20_000_000_000L
        check(fix(20).isUsableAt(start, start))
        check(!fix(19).isUsableAt(start, start))
        check(!fix(21).isUsableAt(start, start))
        check(!fix(20).isUsableAt(start + 10_000_000_001L, start))
        check(!fix(20, acc = Float.NaN).isUsableAt(start, start))
        check(!fix(20, lat = 91.0).isUsableAt(start, start))
        check(!fix(20).isUsableAt(start, -1))
    }
    test("invalid continuation snapshot rejected before mutation") {
        val r = PersonalTrackRecorder()
        val invalid = PersonalTrackSnapshot(emptyList(), 1, 0.0, true, false)
        check(runCatching { r.seedPaused(invalid, 0) }.exceptionOrNull() is IllegalArgumentException)
        check(r.snapshot().pointCount == 0)
        val badDistance = invalid.copy(segments=listOf(listOf(fix(0))), estimatedMeters=Double.NaN)
        check(runCatching { r.seedPaused(badDistance, 0) }.exceptionOrNull() is IllegalArgumentException)
        check(r.snapshot().segments.isEmpty())
    }
    test("continuation preserves geometry and opens a new segment") {
        val original = PersonalTrackRecorder()
        original.add(0); original.add(5,37.01)
        val saved = original.snapshot()
        val resumed = PersonalTrackRecorder()
        resumed.seedPaused(saved, 10_000_000_000L)
        resumed.resume()
        check(resumed.add(11,37.02)==PersonalTrackDecision.RECORDED)
        check(resumed.snapshot().segments.map { it.size } == listOf(2,1))
        check(resumed.snapshot().estimatedMeters == saved.estimatedMeters)
    }
    println("Personal track: $passed scenarios passed")
}
