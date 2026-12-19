import ru.dikora.app.data.connect.*
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import java.time.Instant
import java.nio.file.Files
import java.io.ByteArrayInputStream

private var passed=0
private fun test(name: String, run: () -> Unit) { run(); passed++; println("PASS $name") }
private fun reject(run: () -> Unit) { check(runCatching(run).isFailure) }
private fun gpx(body: String, version: String="1.1")="<gpx xmlns=\"http://www.topografix.com/GPX/${version.replace('.','/')}\" version=\"$version\">$body</gpx>".toByteArray()
private val fixture=gpx("""<trk><name>Гром &amp; Тайга</name><trkseg><trkpt lat="55.0" lon="37.0"><time>2026-01-01T10:00:00Z</time></trkpt><trkpt lat="55.01" lon="37.0"/></trkseg><trkseg><trkpt lat="60" lon="40"/></trkseg></trk><trk><trkseg><trkpt lat="0" lon="0"/></trkseg></trk>""")
private fun isolatedBackgroundLease(durationMs: Long = 7_200_000, launchMs: Long = 30_000): ConnectBackgroundLease {
    val barrier = ru.dikora.app.data.backup.RestoreWriteBarrier()
    return ConnectBackgroundLease(durationMs, launchMs, barrier::tryWriter)
}

fun main() {
    test("multiple tracks, segments, XML escape, optional time") { val t=parseDogGpx(fixture); check(t.size==2 && t[0].name=="Гром & Тайга" && t[0].segments.size==2 && t[0].pointCount==3); check(t[0].segments[0][0].time==Instant.parse("2026-01-01T10:00:00Z")); check(t[0].lastPoint.time==null) }
    test("segment gaps excluded from distance") { check(parseDogGpx(fixture)[0].distanceMeters in 1110.0..1113.0) }
    test("GPX 1.0") { check(parseDogGpx(gpx("<trk><trkseg><trkpt lat='0' lon='0'/></trkseg></trk>","1.0")).size==1) }
    test("antimeridian distance and bearing") { val a=ConnectPoint(0.0,179.9); val b=ConnectPoint(0.0,-179.9); check(distanceMeters(a,b) in 22200.0..22300.0); check(bearingDegrees(a,b)!! in 89.99..90.01); check(bearingDegrees(a,a)==null) }
    test("historical never live; demo never live") { val now=Instant.now(); val p=ConnectPoint(0.0,0.0,now); check(DogFix("a",p,FeedKind.IMPORTED).status(now)==FixStatus.HISTORICAL); check(DogFix("a",p,FeedKind.DEMO).status(now)==FixStatus.DEMO) }
    test("live stale, fresh, future, unknown") { val now=Instant.now(); val fix = { t: Instant? -> DogFix("a",ConnectPoint(0.0,0.0,t),FeedKind.LIVE) }; check(fix(now).status(now)==FixStatus.FRESH); check(fix(now.minusSeconds(31)).status(now)==FixStatus.STALE); check(fix(now.plusSeconds(1)).status(now)==FixStatus.UNKNOWN); check(fix(null).status(now)==FixStatus.UNKNOWN) }
    test("invalid coordinates and battery") { reject { ConnectPoint(Double.NaN,0.0) }; reject { ConnectPoint(0.0,181.0) }; reject { DogFix("a",ConnectPoint(0.0,0.0),FeedKind.LIVE,101) }; reject { parseDogGpx(gpx("<trk><trkseg><trkpt lat='91' lon='0'/></trkseg></trk>")) } }
    test("reject DTD/XXE") { reject { parseDogGpx(("<!DOCTYPE gpx [<!ENTITY x SYSTEM 'file:///etc/passwd'>]>"+fixture.toString(Charsets.UTF_8)).toByteArray()) } }
    test("reject wrong namespace, malformed XML, invalid time and route-only") { reject { parseDogGpx("<gpx/>".toByteArray()) }; reject { parseDogGpx(fixture.copyOf(fixture.size-5)) }; reject { parseDogGpx(gpx("<trk><trkseg><trkpt lat='0' lon='0'><time>bad</time></trkpt></trkseg></trk>")) }; reject { parseDogGpx(gpx("<rte><rtept lat='0' lon='0'/></rte>")) } }
    test("ambiguous duplicate GPX timestamps and names are rejected") {
        for (version in listOf("1.0", "1.1")) {
            val point = "<trkpt lat='55' lon='37'/>"
            val duplicateTimes = "<trk><trkseg><trkpt lat='55' lon='37'>" +
                "<time>2026-01-01T10:00:00Z</time><time>2026-01-01T11:00:00Z</time>" +
                "</trkpt></trkseg></trk>"
            reject { parseDogGpx(gpx(duplicateTimes, version)) }
            reject { parseDogGpx(gpx("<trk><name/><name>Second</name><trkseg>$point</trkseg></trk>", version)) }
            val namesAcrossTracks = "<trk><name>First</name><trkseg>$point</trkseg></trk>"
            check(parseDogGpx(gpx(namesAcrossTracks + namesAcrossTracks, version)).size == 2)
        }
    }
    test("bounded bytes, points and cancellation") { reject { readConnectBytes(ByteArrayInputStream(ByteArray(CONNECT_MAX_BYTES+1))) }; reject { parseDogGpx(gpx("<trk><trkseg>"+"<trkpt lat='0' lon='0'/>".repeat(50001)+"</trkseg></trk>")) }; reject { parseDogGpx(fixture) { error("cancelled") } } }
    fun emptyRead()=object:java.io.InputStream(){override fun read()=-1; override fun read(b:ByteArray,off:Int,len:Int)=0}
    test("GPX zero-byte read fails without spinning") { reject { readConnectBytes(emptyRead()) } }
    test("Traccar zero-byte read fails without spinning") { reject { readTraccarResponse(emptyRead()) } }
    test("GPX cancellation after read prevents return of incomplete data") { var calls=0; reject { readConnectBytes(ByteArrayInputStream(byteArrayOf(1))) { if(++calls==2) throw java.util.concurrent.CancellationException() } }; check(calls==2) }
    test("GPX empty tracks count toward global bound") { reject { parseDogGpx(gpx("<trk/>".repeat(100)+"<trk><trkseg><trkpt lat='0' lon='0'/></trkseg></trk>")) }; check(parseDogGpx(gpx("<trk/>".repeat(99)+"<trk><trkseg><trkpt lat='0' lon='0'/></trkseg></trk>")).size==1) }
    test("bounded small file accepts exact limit and partial reads") {
        val data=ByteArray(2048){(it % 127).toByte()}
        val short=object:ByteArrayInputStream(data){override fun read(b:ByteArray,off:Int,len:Int)=super.read(b,off,minOf(len,7))}
        check(readBoundedConnect(short,4,2048).contentEquals(data))
    }
    test("bounded small file rejects excess, truncated and zero reads") {
        reject { readBoundedConnect(ByteArrayInputStream(ByteArray(2049)),4,2048) }
        reject { readBoundedConnect(ByteArrayInputStream(ByteArray(3)),4,2048) }
        reject { readBoundedConnect(emptyRead(),4,2048) }
    }
    val root=Files.createTempDirectory("connect-test").toFile()
    try {
        val store=ConnectStore(root); val dog=store.add("Гром",DeviceFamily.GARMIN,"TT25")
        test("new ambiguous GPX leaves previously accepted sessions intact and readable") {
            val legacyRoot = Files.createTempDirectory("connect-legacy-gpx-test").toFile()
            try {
                val legacy = ConnectStore(legacyRoot)
                val profile = legacy.add("Legacy", DeviceFamily.GARMIN, "TT25")
                val ambiguous = gpx("<trk><name>First</name><name>Second</name><trkseg>" +
                    "<trkpt lat='55' lon='37'><time>2026-01-01T10:00:00Z</time>" +
                    "<time>2026-01-01T11:00:00Z</time></trkpt></trkseg></trk>")
                val directory = java.io.File(legacyRoot, profile.id)
                val file = java.io.File(directory, "history.gpx")
                file.writeBytes(ambiguous)
                check(legacy.entries(profile.id).single().tracks.single().lastPoint.time == Instant.parse("2026-01-01T11:00:00Z"))
                val before = directory.list()!!.sorted()
                reject { legacy.importTrack(profile.id, ambiguous) }
                check(directory.list()!!.sorted() == before && file.readBytes().contentEquals(ambiguous))
                check(legacy.importTrack(profile.id, fixture).size == 3)
                check(file.readBytes().contentEquals(ambiguous))
            } finally { legacyRoot.deleteRecursively() }
        }
        test("profile persistent across instances") { check(ConnectStore(root).profiles().single()==dog) }
        test("profile rejects trailing bytes and oversized content without altering file") {
            val file=java.io.File(root,dog.id+"/profile.bin"); val original=file.readBytes()
            try {
                for(bad in listOf(original+byteArrayOf(1),ByteArray(1025))) {
                    file.writeBytes(bad); reject { store.profiles() }; check(file.readBytes().contentEquals(bad))
                }
            } finally { file.writeBytes(original) }
            check(store.profiles().single()==dog)
        }
        test("bounded private file refuses a symbolic link") {
            val original=java.io.File(root,dog.id+"/profile.bin"); val link=java.io.File(root,"link.bin")
            Files.createSymbolicLink(link.toPath(),original.toPath())
            try { reject { readBoundedConnectFile(link,1,1024) } } finally { link.delete() }
        }
        test("atomic import, original byte export, persistent history") { store.importTrack(dog.id,fixture); check(store.export(dog.id)!!.contentEquals(fixture)); check(ConnectStore(root).history(dog.id).size==2) }
        test("failed replacement leaves history untouched") { reject { store.importTrack(dog.id,byteArrayOf(1)) }; check(store.export(dog.id)!!.contentEquals(fixture)); reject { store.importTrack("../bad",fixture) } }
        test("multiple dogs isolated") { val second=store.add("Тайга",DeviceFamily.OTHER,""); check(store.history(second.id).isEmpty()); check(store.history(dog.id).size==2) }
        test("append, duplicate rejection and exact per-file export") {
            val second=gpx("<trk><trkseg><trkpt lat='10' lon='20'/></trkseg></trk>")
            store.importTrack(dog.id,second); store.importTrack(dog.id,fixture)
            val entries=store.entries(dog.id); check(entries.size==2 && store.history(dog.id).size==3)
            check(store.export(dog.id,entries.first().key)!!.contentEquals(fixture)); check(store.export(dog.id)!!.contentEquals(second))
            check(store.export(dog.id,"../profile.bin")==null)
        }
        test("legacy file retained after upgrade") {
            val legacy=store.add("Legacy",DeviceFamily.GARMIN,""); java.io.File(root,legacy.id+"/history.gpx").writeBytes(fixture)
            store.importTrack(legacy.id,gpx("<trk><trkseg><trkpt lat='1' lon='1'/></trkseg></trk>")); check(store.entries(legacy.id).size==2); check(store.export(legacy.id,"history.gpx")!!.contentEquals(fixture))
        }
        test("session cap preserves existing files") {
            val d=store.add("Cap",DeviceFamily.OTHER,""); repeat(CONNECT_MAX_SESSIONS){i->store.importTrack(d.id,gpx("<trk><trkseg><trkpt lat='$i' lon='1'/></trkseg></trk>"))}; reject { store.importTrack(d.id,fixture) }; check(store.entries(d.id).size==CONNECT_MAX_SESSIONS)
        }
        test("edit profile keeps history") { val edited=store.edit(dog.id,"New",DeviceFamily.OTHER,"Model"); check(edited.id==dog.id && store.entries(dog.id).size==2 && store.profiles().contains(edited)) }
        test("individual removal preserves other sessions") { val entries=store.entries(dog.id); check(!store.deleteEntry(dog.id,"../profile.bin")); check(store.deleteEntry(dog.id,entries.first().key)); check(store.entries(dog.id).size==1 && store.profiles().any{it.id==dog.id}) }
        test("explicit deletion") { store.delete(dog.id); check(store.profiles().none{it.id==dog.id}); check(store.export(dog.id)==null) }
    } finally {root.deleteRecursively()}
    val now=Instant.parse("2026-01-01T10:00:00Z")
    fun fix(sec:Long,lat:Double=0.0,kind:FeedKind=FeedKind.LIVE,id:String="dog")=DogFix(id,ConnectPoint(lat,0.0,now.plusSeconds(sec)),kind,80)
    test("telemetry rejects wrong token, dog, kind, expired and future fixes") {
        val t=ConnectTelemetry(); val token=t.open("source",FeedKind.LIVE,setOf("dog")); check(!t.ingest("source","wrong",fix(0),now)); check(!t.ingest("source",token,fix(0,id="other"),now)); check(!t.ingest("source",token,fix(0,kind=FeedKind.DEMO),now)); check(!t.ingest("source",token,fix(-31),now)); check(!t.ingest("source",token,fix(1),now)); check(t.ingest("source",token,fix(0),now))
    }
    test("telemetry rejects replay and old packets after reconnect") {
        val t=ConnectTelemetry(); val a=t.open("source",FeedKind.LIVE,setOf("dog")); check(t.ingest("source",a,fix(0),now)); check(!t.ingest("source",a,fix(0),now)); check(t.close("source",a)); check(t.snapshot("dog",now)!!.status==FixStatus.STALE); val b=t.open("source",FeedKind.LIVE,setOf("dog")); check(!t.ingest("source",a,fix(1),now.plusSeconds(1))); check(!t.ingest("source",b,fix(0),now)); check(t.ingest("source",b,fix(1),now.plusSeconds(1)))
    }
    test("bounded history and freshness") { val t=ConnectTelemetry(maxHistory=2); val a=t.open("a",FeedKind.LIVE,setOf("dog")); repeat(4){i->check(t.ingest("a",a,fix(i.toLong()),now.plusSeconds(i.toLong())))}; check(t.history("dog").size==2); check(t.snapshot("dog",now.plusSeconds(34))!!.status==FixStatus.STALE); reject { t.open("b",FeedKind.LIVE,setOf("dog")) }; check(t.close("a",a)); t.forget("dog"); check(t.history("dog").isEmpty()) }
    test("demo cannot masquerade as live") { val t=ConnectTelemetry(); val a=t.open("demo",FeedKind.DEMO,setOf("dog")); check(!t.ingest("demo",a,fix(0),now)); check(t.ingest("demo",a,fix(0,kind=FeedKind.DEMO),now)); check(t.snapshot("dog",now)!!.status==FixStatus.DEMO) }
    fun snapshot(sec:Long,lat:Double,kind:FeedKind=FeedKind.LIVE,open:Boolean=true)=TelemetrySnapshot(fix(sec,lat,kind),FixStatus.FRESH,open)
    test("zone requires two distinct samples, ignores uncertainty and demo") {
        val z=ZoneMonitor(ConnectZone("zone",ConnectPoint(0.0,0.0),100.0),"dog")
        fun observe(sec:Long,lat:Double,accuracy:Double?=3.0,kind:FeedKind=FeedKind.LIVE)=z.observe(snapshot(sec,lat,kind),now.plusSeconds(sec),accuracy)
        check(observe(0,0.0)==null); check(observe(1,0.0)==null); check(observe(2,.002)==null); check(observe(2,.002)==null); check(observe(3,.002,200.0)==null); check(observe(4,.002)==null); check(observe(5,.002,kind=FeedKind.DEMO)==null); check(observe(6,.002)?.side==ZoneSide.OUTSIDE); check(observe(7,.002)==null); check(observe(8,0.0)==null); check(observe(9,0.0)?.side==ZoneSide.INSIDE)
    }
    test("zone resets after lost connection and long gap") { val z=ZoneMonitor(ConnectZone("zone",ConnectPoint(0.0,0.0),100.0),"dog"); fun o(sec:Long,lat:Double,open:Boolean=true)=z.observe(snapshot(sec,lat,open=open),now.plusSeconds(sec),3.0)
        check(o(0,0.0)==null); check(o(1,0.0)==null); check(o(2,.002,false)==null); check(o(3,.002)==null); check(o(4,.002)==null); check(o(50,0.0)==null); check(o(51,0.0)==null) }
    fun p(lat:Double,lon:Double,sec:Long?=null)=ConnectPoint(lat,lon,sec?.let{now.plusSeconds(it)})
    val dog=DogProfile("dog","Гром",DeviceFamily.GARMIN,"TT25")
    fun entry(key:String,vararg points:ConnectPoint)=ConnectHistoryEntry(key,listOf(DogTrack("track",listOf(points.toList()))))
    test("historical marker uses latest timestamp rather than import order or last point") {
        val first=entry("a",p(1.0,2.0,10),p(2.0,3.0,3),p(4.0,5.0))
        val second=entry("b",p(9.0,9.0,5))
        val latest=latestHistoricalPosition(dog,listOf(first,second))!!
        check(latest.sessionKey=="a" && latest.point.latitude==1.0 && latest.dog==dog)
    }
    test("untimed fallback is last file point and no history is null") {
        check(latestHistoricalPosition(dog,emptyList())==null)
        check(latestHistoricalPosition(dog,listOf(entry("a",p(1.0,1.0)),entry("b",p(2.0,2.0))))!!.point.time==null)
        check(latestHistoricalPosition(dog,listOf(entry("a",p(1.0,1.0)),entry("b",p(2.0,2.0))))!!.point.latitude==2.0)
    }
    test("statistics exclude segment gaps, duplicates and backwards time from speed") {
        val track=DogTrack("s",listOf(listOf(p(0.0,0.0,0),p(0.0,.001,100),p(0.0,.002,100),p(0.0,.003,99)),listOf(p(40.0,40.0),p(40.0,40.0))))
        val stat=historyStatistics(listOf(track)); check(stat.points==6 && stat.segments==2 && stat.totalEdges==4 && stat.timedEdges==1)
        check(stat.distanceMeters in 333.0..334.0 && stat.timedSeconds==100.0 && stat.meanTimedSpeedKmh!! in 4.0..4.01)
    }
    test("no timestamp or isolated point means no speed") {
        val stat=historyStatistics(listOf(DogTrack("x",listOf(listOf(p(0.0,0.0)))))); check(stat.meanTimedSpeedKmh==null && stat.distanceMeters==0.0)
        check(historyStatistics(emptyList()).points==0)
    }
    test("subsecond intervals keep their duration") {
        val track=DogTrack("x",listOf(listOf(p(0.0,0.0,0),ConnectPoint(0.0,.001,now.plusMillis(500)))))
        val stat=historyStatistics(listOf(track)); check(stat.timedSeconds==.5 && stat.timedEdges==1)
    }
    test("playback preserves segment and point indices without interpolation") {
        val play=ConnectPlayback(DogTrack("x",listOf(listOf(p(0.0,0.0),p(1.0,1.0)),listOf(p(50.0,50.0)))))
        check(play.size==3 && play.frame(1).segmentIndex==0 && play.frame(1).pointIndex==1 && play.frame(2).segmentIndex==1 && play.frame(2).point.latitude==50.0)
        check(play.frame(-2).point.latitude==0.0 && play.next(1,Int.MAX_VALUE)==2 && play.next(2)==2); reject { play.next(0,0) }
    }
    test("search vector uses true bearing, timestamps, zero distance") {
        val a=p(0.0,0.0,1); val b=p(0.0,1.0,2); val v=historicalSearchVector(a,b)
        check(v.meters in 111190.0..111200.0 && v.trueBearing==90.0 && v.originTime==a.time && v.targetTime==b.time)
        check(historicalSearchVector(a,a).trueBearing==null)
    }
    test("store summary reads across sessions, respects delete, no implicit live status") {
        val root=Files.createTempDirectory("connect-summary").toFile()
        try {
            val store=ConnectStore(root); val d=store.add("Гром",DeviceFamily.GARMIN,"")
            fun sample(lat:Int,time:String)=gpx("<trk><trkseg><trkpt lat='$lat' lon='1'><time>$time</time></trkpt></trkseg></trk>")
            store.importTrack(d.id,sample(2,"2026-01-02T00:00:00Z")); store.importTrack(d.id,sample(1,"2026-01-01T00:00:00Z"))
            val position=store.latestPosition(d)!!; check(position.point.latitude==2.0); check(store.deleteEntry(d.id,position.sessionKey)); check(store.latestPosition(d)!!.point.latitude==1.0)
            reject { store.latestPosition(d){error("cancelled")} }
        } finally { root.deleteRecursively() }
    }
    test("session rejects late callbacks after stop and restart") {
        val m=ConnectSessions(); val a=m.start("test",FeedKind.LIVE,setOf("dog")); check(m.accept(a,fix(0),now)); check(m.stop(a)); check(m.snapshot("dog",now)!!.status==FixStatus.STALE)
        val b=m.start("test",FeedKind.LIVE,setOf("dog")); check(!m.accept(a,fix(1),now.plusSeconds(1))); check(!m.stop(a)); check(m.accept(b,fix(1),now.plusSeconds(1))); m.stopAll(); check(!m.accept(b,fix(2),now.plusSeconds(2)))
    }
    test("session binds dog and rejects overlapping sources") { val m=ConnectSessions(); val a=m.start("a",FeedKind.LIVE,setOf("dog")); reject { m.start("b",FeedKind.LIVE,setOf("dog")) }; check(!m.accept(a,fix(0).copy(dogId="other"),now)); m.stopAll() }
    val tr=TraccarDecoder(mapOf(7L to "dog"))
    val row=mapOf("deviceId" to 7, "valid" to true,"outdated" to false,"latitude" to 55.0,"longitude" to 37.0,"fixTime" to now.toString(),"accuracy" to 8.0,"attributes" to mapOf("batteryLevel" to 75.0))
    test("Traccar maps valid fix, timestamp, accuracy and battery") { val f=tr.decode(row)!!; check(f.fix.dogId=="dog" && f.fix.point.time==now && f.fix.batteryPercent==75 && f.accuracyMeters==8.0 && f.fix.kind==FeedKind.LIVE) }
    test("Traccar rejects foreign IDs and invalid or outdated GPS") { for (r in listOf(row+ ("deviceId" to 8),row+("deviceId" to 7.5),row+("valid" to false),row+("outdated" to true),row+("latitude" to 91.0),row+("fixTime" to "bad"))) check(tr.decode(r)==null) }
    test("Traccar unknown optional values stay unknown") { val f=tr.decode(row+("accuracy" to 0.0)+("attributes" to mapOf("batteryLevel" to 900)))!!; check(f.accuracyMeters==null && f.fix.batteryPercent==null) }
    test("Traccar freshness guarded by session") { val m=ConnectSessions(); val a=m.start("traccar",FeedKind.LIVE,setOf("dog")); check(!m.accept(a,tr.decode(row)!!.fix,now.plusSeconds(31))); check(m.accept(a,tr.decode(row)!!.fix,now)); check(!m.accept(a,tr.decode(row)!!.fix,now)); m.stopAll() }
    test("Traccar HTTPS origin and no embedded credentials") { check(TraccarEndpoint("https://tracker.example:8443/","abc").positionsUri.toString()=="https://tracker.example:8443/api/positions"); for (u in listOf("http://tracker.example","https://user@tracker.example","https://tracker.example?a=b","https://tracker.example/path","https://tracker.example#x")) reject { TraccarEndpoint(u,"abc") }; reject {TraccarEndpoint("https://tracker.example","a\nb")} }
    test("Traccar response byte limit") { check(readTraccarResponse(ByteArrayInputStream(byteArrayOf(1,2))).contentEquals(byteArrayOf(1,2))); reject { readTraccarResponse(ByteArrayInputStream(ByteArray(MAX_TRACCAR_BYTES+1))) } }
    val iq=ConnectIqPrototype(mapOf("collar1" to "dog"))
    val iqMessage=mapOf("version" to 1,"device" to "collar1","epochSeconds" to now.epochSecond,"latitude" to 55.0,"longitude" to 37.0,"batteryPercent" to 50)
    test("Connect IQ prototype never reports live, validates binding") { check(iq.decode(iqMessage)!!.kind==FeedKind.DEMO); check(iq.decode(iqMessage+("device" to "other"))==null); check(iq.decode(iqMessage+("version" to 2))==null); check(iq.decode(iqMessage+("latitude" to Double.NaN))==null) }
    test("Connect IQ demonstration cannot enter live session") { val m=ConnectSessions(); val a=m.start("watch",FeedKind.LIVE,setOf("dog")); check(!m.accept(a,iq.decode(iqMessage)!!,now)); m.stopAll(); val b=m.start("demo",FeedKind.DEMO,setOf("dog")); check(m.accept(b,iq.decode(iqMessage)!!,now)); check(m.snapshot("dog",now)!!.status==FixStatus.DEMO) }
    fun trfix(sec:Long,lat:Double=0.0,accuracy:Double?=3.0)=TraccarFix(fix(sec,lat),accuracy)
    test("monitor loss once, recovery requires newer fix") {
        val m=ConnectMonitor("dog"); check(m.tick(now).events.isEmpty()); check(m.received(listOf(trfix(0)),now).events.isEmpty());
        check(m.tick(now.plusSeconds(31)).events==listOf(ConnectMonitor.Event.FIX_LOST)); check(m.tick(now.plusSeconds(32)).events.isEmpty());
        check(m.received(listOf(trfix(0)),now.plusSeconds(32)).events.isEmpty()); check(m.received(listOf(trfix(33)),now.plusSeconds(33)).events==listOf(ConnectMonitor.Event.FIX_RESTORED))
    }
    test("monitor network failure closes session and backoff bounded") {
        val m=ConnectMonitor("dog"); check(m.nextDelaySeconds()==10L); m.received(listOf(trfix(0)),now)
        check(m.failed(now.plusSeconds(1)).events==listOf(ConnectMonitor.Event.FIX_LOST)); check(m.snapshot(now.plusSeconds(1))!!.status==FixStatus.STALE); check(m.nextDelaySeconds()==20L)
        repeat(10){check(m.failed(now.plusSeconds(2)).events.isEmpty())}; check(m.nextDelaySeconds()==60L)
        check(m.received(listOf(trfix(0)),now.plusSeconds(3)).events.isEmpty()); check(m.snapshot(now.plusSeconds(3))!!.status==FixStatus.STALE)
        check(m.received(listOf(trfix(4)),now.plusSeconds(4)).events==listOf(ConnectMonitor.Event.FIX_RESTORED)); check(m.nextDelaySeconds()==10L)
    }
    test("monitor stop rejects late callbacks without loss alarm") {
        val m=ConnectMonitor("dog"); m.received(listOf(trfix(0)),now); m.stop(); check(m.received(listOf(trfix(1)),now.plusSeconds(1)).events.isEmpty()); check(m.tick(now.plusSeconds(2)).events.isEmpty()); check(m.snapshot(now.plusSeconds(2))!!.fix.point.time==now && m.snapshot(now.plusSeconds(2))!!.status==FixStatus.STALE)
    }
    test("monitor picks newest valid dog sample not demo or future") {
        val m=ConnectMonitor("dog"); val r=m.received(listOf(trfix(-2),trfix(-1),trfix(1),TraccarFix(fix(0,kind=FeedKind.DEMO),3.0),TraccarFix(fix(0,id="other"),3.0)),now); check(r.snapshot!!.fix.point.time==now.minusSeconds(1))
    }
    test("monitor geofence uses distinct accurate samples") {
        val m=ConnectMonitor("dog",ConnectZone("z",ConnectPoint(0.0,0.0),100.0))
        fun send(sec:Long,lat:Double,acc:Double?=3.0)=m.received(listOf(trfix(sec,lat,acc)),now.plusSeconds(sec)).events
        check(send(0,0.0).isEmpty()); check(send(1,0.0).isEmpty()); check(send(2,.002).isEmpty()); check(send(2,.002).isEmpty()); check(send(3,.002,null).isEmpty()); check(send(4,.002).isEmpty()); check(send(5,.002)==listOf(ConnectMonitor.Event.ZONE_EXIT)); check(send(6,0.0).isEmpty()); check(send(7,0.0)==listOf(ConnectMonitor.Event.ZONE_ENTER))
    }
    test("monitor resets geofence across server failure") {
        val m=ConnectMonitor("dog",ConnectZone("z",ConnectPoint(0.0,0.0),100.0)); m.received(listOf(trfix(0)),now); m.received(listOf(trfix(1)),now.plusSeconds(1)); m.failed(now.plusSeconds(2));
        check(ConnectMonitor.Event.ZONE_EXIT !in m.received(listOf(trfix(3,.002)),now.plusSeconds(3)).events); check(m.received(listOf(trfix(4,.002)),now.plusSeconds(4)).events.isEmpty())
    }
    val backupRoot=Files.createTempDirectory("connect-backup").toFile()
    try {
        val source=ConnectStore(java.io.File(backupRoot,"source")); val a=source.add("Гром",DeviceFamily.GARMIN,"TT25"); val b=source.add("Тайга",DeviceFamily.OTHER,""); source.importTrack(a.id,fixture)
        val bytes=java.io.ByteArrayOutputStream().also{source.backup(it)}.toByteArray()
        test("backup restores exact profile IDs and GPX into empty store") {
            val target=ConnectStore(java.io.File(backupRoot,"target")); check(target.restore(ByteArrayInputStream(bytes)).toSet()==setOf(a,b)); check(target.export(a.id)!!.contentEquals(fixture)); check(target.history(b.id).isEmpty()); reject { target.restore(ByteArrayInputStream(bytes)) }; check(target.export(a.id)!!.contentEquals(fixture))
        }
        test("backup restores into existing empty directory") { val dir=java.io.File(backupRoot,"empty"); check(dir.mkdir()); check(ConnectStore(dir).restore(ByteArrayInputStream(bytes)).size==2) }
        test("backup rejects checksum corruption, truncation and trailing bytes atomically") {
            val dir=java.io.File(backupRoot,"corrupt"); val target=ConnectStore(dir); for (bad in listOf(bytes.copyOf().apply { this[lastIndex]=(this[lastIndex].toInt() xor 1).toByte() },bytes.copyOf(bytes.size-1),bytes+byteArrayOf(1))) { reject { target.restore(ByteArrayInputStream(bad)) }; check(!dir.exists()) }
        }
        test("backup rejects path traversal and oversized entry count") {
            fun malformed(name:String,count:Int)=java.io.ByteArrayOutputStream().also { out -> java.io.DataOutputStream(out).apply { writeInt(0x44564331); writeInt(count); writeUTF(name); writeInt(1); write(ByteArray(33)) } }.toByteArray()
            val dir=java.io.File(backupRoot,"unsafe"); val target=ConnectStore(dir); reject { target.restore(ByteArrayInputStream(malformed("../profile.bin",1))) }; reject { target.restore(ByteArrayInputStream(malformed("x/profile.bin",451))) }; check(!dir.exists())
        }
        test("backup cancellation leaves no partial restored store") { val dir=java.io.File(backupRoot,"cancel"); var n=0; reject { ConnectStore(dir).restore(ByteArrayInputStream(bytes)){if(++n==2) error("cancelled")} }; check(!dir.exists() && backupRoot.listFiles()!!.none{it.name.startsWith("connect-restore-")}) }
    } finally { backupRoot.deleteRecursively() }
    test("background lease single owner and claim exactly once") {
        val g=isolatedBackgroundLease(); val a=g.reserve("dog",100)!!; check(g.reserve("other",101)==null); check(!g.active(a.id,101)); check(!g.claim("wrong",101)); check(g.claim(a.id,101)); check(!g.claim(a.id,102)); check(g.active(a.id,102))
    }
    test("background lease rejects late or backwards launch") {
        val g=isolatedBackgroundLease(); val a=g.reserve("dog",100)!!; check(!g.claim(a.id,99)); check(!g.claim(a.id,30_100)); check(g.release(a.id)); check(g.current()==null)
    }
    test("background lease expiry uses monotonic elapsed time") {
        val g=isolatedBackgroundLease(1000,100); val a=g.reserve("dog",10)!!; check(g.claim(a.id,11)); check(g.active(a.id,1009)); check(!g.active(a.id,1010)); check(!g.active(a.id,9))
    }
    test("background lease stop before claim rejects pending secret") {
        val g=isolatedBackgroundLease(); val a=g.reserve("dog",0)!!; check(g.stop(a.id)); check(!g.claim(a.id,1)); check(!g.active(a.id,1)); check(g.reserve("other",1)==null); check(g.release(a.id)); check(g.reserve("other",2)!=null)
    }
    test("background lease stopped callbacks cannot affect new session") {
        val g=isolatedBackgroundLease(); val a=g.reserve("dog",0)!!; check(g.claim(a.id,1)); check(g.stop(a.id)); check(!g.active(a.id,2)); check(g.release(a.id)); val b=g.reserve("dog",3)!!; check(g.claim(b.id,4)); check(!g.stop(a.id)); check(!g.release(a.id)); check(g.active(b.id,5))
    }
    test("background lease validates limits and dog id") {
        reject { isolatedBackgroundLease(0) }; reject { isolatedBackgroundLease(7_200_001) }; reject { isolatedBackgroundLease(100,30_001) }; reject { isolatedBackgroundLease().reserve("../dog",0) }
    }
    val group=ConnectGroup(linkedMapOf(7L to "dog",8L to "other"))
    fun other(sec:Long,lat:Double=0.0)=TraccarFix(fix(sec,lat,id="other"),3.0)
    test("group rejects duplicate profiles, invalid IDs and foreign zones") {
        reject { ConnectGroup(mapOf(7L to "dog",8L to "dog")) }; reject { ConnectGroup(mapOf(0L to "dog")) }; reject { ConnectGroup(emptyMap()) }
        reject { ConnectGroup(mapOf(7L to "dog"),mapOf("other" to ConnectZone("z",ConnectPoint(0.0,0.0),100.0))) }
    }
    test("group copies caller bindings") { val b=linkedMapOf(7L to "dog"); val g=ConnectGroup(b); b[8L]="other"; check(g.dogs==listOf("dog")); check(g.bindings.size==1) }
    test("group 50 profile limit") { check(ConnectGroup((1L..50L).associateWith { "dog-$it" }).dogs.size==50); reject { ConnectGroup((1L..51L).associateWith { "dog-$it" }) } }
    test("group isolates fixes and unknown dogs") {
        val g=ConnectGroupMonitor(group); val r=g.received(listOf(trfix(0),other(0,.01),TraccarFix(fix(0,id="stranger"),3.0)),now)
        check(r.freshCount==2 && r.snapshots.keys==setOf("dog","other")); check(r.snapshots["dog"]!!.fix.point.latitude==0.0); check(r.snapshots["other"]!!.fix.point.latitude==.01)
    }
    test("group independently ages and recovers missing dog") {
        val g=ConnectGroupMonitor(group); g.received(listOf(trfix(0),other(0)),now); g.received(listOf(trfix(20)),now.plusSeconds(20)); val r=g.tick(now.plusSeconds(31))
        check(r.freshCount==1 && r.alerts==listOf(ConnectGroupMonitor.Alert("other",ConnectMonitor.Event.FIX_LOST)))
        check(g.tick(now.plusSeconds(32)).alerts.isEmpty()); val q=g.received(listOf(other(33)),now.plusSeconds(33)); check(q.freshCount==2 && q.alerts==listOf(ConnectGroupMonitor.Alert("other",ConnectMonitor.Event.FIX_RESTORED)))
    }
    test("group independent zones and distinct event ownership") {
        val zones=mapOf("dog" to ConnectZone("a",ConnectPoint(0.0,0.0),100.0),"other" to ConnectZone("b",ConnectPoint(0.0,0.0),500.0))
        val g=ConnectGroupMonitor(ConnectGroup(group.bindings,zones)); fun send(sec:Long,lat:Double)=g.received(listOf(trfix(sec,lat),other(sec,lat)),now.plusSeconds(sec)).alerts
        check(send(0,0.0).isEmpty()); check(send(1,0.0).isEmpty()); check(send(2,.002).isEmpty()); check(send(3,.002)==listOf(ConnectGroupMonitor.Alert("dog",ConnectMonitor.Event.ZONE_EXIT)))
        check(send(4,.007).isEmpty()); check(send(5,.007)==listOf(ConnectGroupMonitor.Alert("other",ConnectMonitor.Event.ZONE_EXIT)))
    }
    test("group network failure alerts each dog once and backoff resets") {
        val g=ConnectGroupMonitor(group); g.received(listOf(trfix(0),other(0)),now); val r=g.failed(now.plusSeconds(1)); check(r.freshCount==0 && r.alerts.map { it.dogId }.toSet()==setOf("dog","other")); check(g.nextDelaySeconds()==20L)
        repeat(5) { check(g.failed(now.plusSeconds(2)).alerts.isEmpty()) }; check(g.nextDelaySeconds()==60L); check(g.received(listOf(trfix(3)),now.plusSeconds(3)).freshCount==1); check(g.nextDelaySeconds()==10L)
    }
    test("group stop rejects all late fixes") { val g=ConnectGroupMonitor(group); g.received(listOf(trfix(0),other(0)),now); g.stop(); val r=g.received(listOf(trfix(1),other(1)),now.plusSeconds(1)); check(r.freshCount==0 && r.alerts.isEmpty()); check(r.snapshots.values.all { it!!.fix.point.time==now }) }
    test("group decoder assigns multiple device IDs without coercion") {
        val d=TraccarDecoder(group.bindings); check(d.decode(row)!!.fix.dogId=="dog"); check(d.decode(row+("deviceId" to 8L))!!.fix.dogId=="other"); check(d.decode(row+("deviceId" to 8.0))==null); check(d.decode(row+("deviceId" to 9L))==null)
    }
    test("group handles 50 simultaneous fixes and independent histories") {
        val g=ConnectGroupMonitor(ConnectGroup((1L..50L).associateWith { "dog-$it" })); val rows=(1..50).map { TraccarFix(fix(0,it/100.0,id="dog-$it"),3.0) }
        val r=g.received(rows,now); check(r.freshCount==50); check(r.snapshots.all { (id,sample) -> sample!!.fix.dogId==id }); check(g.tick(now.plusSeconds(31)).alerts.size==50)
    }
    val recordingRoot=Files.createTempDirectory("connect-recording").toFile()
    try {
        fun store(name:String)=ConnectStore(java.io.File(recordingRoot,name))
        fun rec(s:ConnectStore,vararg dogs:DogProfile)=ConnectLiveRecorder(s,java.util.UUID.randomUUID().toString(),dogs.map{it.id}.toSet())
        fun snap(d:DogProfile,sec:Long,lat:Double=0.0,kind:FeedKind=FeedKind.LIVE,status:FixStatus=FixStatus.FRESH,open:Boolean=true)=TelemetrySnapshot(fix(sec,lat,kind,d.id),status,open)
        test("recording persists each committed sample, duplicate ignored, reopen reads GPX") {
            val s=store("commit"); val d=s.add("Dog",DeviceFamily.OTHER,""); val r=rec(s,d)
            r.observe(mapOf(d.id to snap(d,0)),now); r.observe(mapOf(d.id to snap(d,0)),now.plusSeconds(1)); r.observe(mapOf(d.id to snap(d,5,.001)),now.plusSeconds(5))
            val t=store("commit").history(d.id).single(); check(t.pointCount==2 && t.segments.size==1 && t.lastPoint.time==now.plusSeconds(5)); check(s.entries(d.id).single().key.startsWith("live-"))
        }
        test("recording splits failure, long gap, antimeridian and ignores late fixes") {
            val s=store("gap"); val d=s.add("Dog",DeviceFamily.OTHER,""); val r=rec(s,d)
            r.observe(mapOf(d.id to snap(d,0)),now); r.observe(emptyMap(),now.plusSeconds(1)); r.observe(mapOf(d.id to snap(d,2)),now.plusSeconds(2)); r.observe(mapOf(d.id to snap(d,1)),now.plusSeconds(2)); r.observe(mapOf(d.id to snap(d,40)),now.plusSeconds(40))
            fun at(sec:Long,lon:Double)=TelemetrySnapshot(DogFix(d.id,ConnectPoint(0.0,lon,now.plusSeconds(sec)),FeedKind.LIVE),FixStatus.FRESH,true)
            r.observe(mapOf(d.id to at(41,179.9)),now.plusSeconds(41)); r.observe(mapOf(d.id to at(42,-179.9)),now.plusSeconds(42))
            check(s.history(d.id).single().segments.map{it.size}==listOf(1,1,2,1))
        }
        test("recording ignores demonstration, imported, stale, future, disconnected and foreign fixes") {
            val s=store("reject"); val d=s.add("Dog",DeviceFamily.OTHER,""); val other=s.add("Other",DeviceFamily.OTHER,""); val r=rec(s,d)
            val bad=listOf(snap(d,0,kind=FeedKind.DEMO),snap(d,0,kind=FeedKind.IMPORTED),snap(d,-31),snap(d,1),snap(d,0,open=false),snap(d,0,status=FixStatus.STALE),snap(other,0))
            bad.forEach { r.observe(mapOf(d.id to it,other.id to snap(other,0)),now) }; check(s.history(d.id).isEmpty() && s.history(other.id).isEmpty())
        }
        test("recording isolates dogs and a full history cannot overwrite an existing GPX") {
            val s=store("full"); val a=s.add("A",DeviceFamily.OTHER,""); val b=s.add("B",DeviceFamily.OTHER,""); repeat(CONNECT_MAX_SESSIONS){i->s.importTrack(a.id,gpx("<trk><trkseg><trkpt lat='$i' lon='1'/></trkseg></trk>"))}; val r=rec(s,a,b)
            val result=r.observe(mapOf(a.id to snap(a,0),b.id to snap(b,0)),now); check(result.failedDogs==setOf(a.id) && result.trails.keys==setOf(b.id)); check(s.entries(a.id).size==8 && s.history(b.id).single().pointCount==1)
        }
        test("recording cancellation leaves earlier GPX valid and no new fix") {
            val s=store("cancel"); val d=s.add("Dog",DeviceFamily.OTHER,""); val r=rec(s,d); r.observe(mapOf(d.id to snap(d,0)),now)
            reject { r.observe(mapOf(d.id to snap(d,1)),now.plusSeconds(1)){error("cancel")} }; check(s.history(d.id).single().pointCount==1)
        }
        test("recording cannot recreate deleted file; next session has a different file") {
            val s=store("delete"); val d=s.add("Dog",DeviceFamily.OTHER,""); val r=rec(s,d); r.observe(mapOf(d.id to snap(d,0)),now); val key=s.entries(d.id).single().key; check(s.deleteEntry(d.id,key)); check(r.observe(mapOf(d.id to snap(d,1)),now.plusSeconds(1)).failedDogs==setOf(d.id)); check(s.entries(d.id).isEmpty()); rec(s,d).observe(mapOf(d.id to snap(d,2)),now.plusSeconds(2)); check(s.entries(d.id).single().key!=key)
        }
        test("recording included in backup and restored exactly as historical GPX") {
            val s=store("backup"); val d=s.add("Dog",DeviceFamily.OTHER,""); rec(s,d).observe(mapOf(d.id to snap(d,0)),now); val entry=s.entries(d.id).single(); val out=java.io.ByteArrayOutputStream(); s.backup(out); val target=store("restore"); target.restore(ByteArrayInputStream(out.toByteArray())); check(target.entries(d.id)==listOf(entry)); check(target.export(d.id,entry.key)!!.contentEquals(s.export(d.id,entry.key)!!))
        }
        test("recording preview bounded to 120 latest points without deleting full history") {
            val s=store("preview"); val d=s.add("Dog",DeviceFamily.OTHER,""); val r=rec(s,d); var result:ConnectLiveRecorder.Result?=null
            repeat(125){i->result=r.observe(mapOf(d.id to snap(d,i.toLong())),now.plusSeconds(i.toLong()))}; check(result!!.trails[d.id]!!.flatten().size==120 && s.history(d.id).single().pointCount==125)
        }
        test("recording separate sessions remain independent after simulated restart") {
            val s=store("restart"); val d=s.add("Dog",DeviceFamily.OTHER,""); rec(s,d).observe(mapOf(d.id to snap(d,0)),now); rec(store("restart"),d).observe(mapOf(d.id to snap(d,1)),now.plusSeconds(1)); check(s.entries(d.id).size==2 && s.history(d.id).all{it.pointCount==1})
        }
    } finally { recordingRoot.deleteRecursively() }
    val pageA = listOf(1, 7, 0, 0, 0, 0, 0, 0)
    val pageB = listOf(2, 7, 0, 32, 0, 0, 0, 192)
    fun probe() = GarminProbe { "test-nonce-1234567890" }
    fun reply(request: Map<String, Any>) = request + mapOf("kind" to "assetPages", "first" to pageA, "second" to pageB)
    test("Garmin signed semicircle coordinates") {
        val o=GarminAssetPages.decode(123,pageA,pageB,now)!!; check(o.latitude==45.0 && o.longitude == -90.0 && o.assetIndex==7 && o.observedAt==now && o.usableForInspection)
        check(GarminAssetPages.decode(123,pageA,listOf(2,7,0,224,0,0,0,64),now)!!.latitude == -45.0)
    }
    test("Garmin loss flags never invented as percentage or fix age") {
        val o=GarminAssetPages.decode(123,pageA.toMutableList().apply { set(5,56) },pageB,now)!!
        check(o.lowBattery && o.gpsLost && o.communicationLost && !o.usableForInspection)
    }
    test("Garmin mismatched assets and remove flag rejected") {
        check(GarminAssetPages.decode(123,pageA,pageB.toMutableList().apply { set(1,8) },now)==null)
        check(GarminAssetPages.decode(123,pageA.toMutableList().apply { set(5,64) },pageB,now)==null)
        check(GarminAssetPages.decode(123,pageB,pageA,now)==null)
    }
    test("Garmin invalid data bounds and fractional bytes rejected") {
        check(GarminAssetPages.decode(0,pageA,pageB,now)==null)
        check(GarminAssetPages.decode(123,pageA.dropLast(1),pageB,now)==null)
        check(GarminAssetPages.decode(123,pageA.map { it.toDouble() },pageB,now)==null)
        check(GarminAssetPages.decode(123,pageA.toMutableList().apply { set(6,256) },pageB,now)==null)
        check(GarminAssetPages.decode(123,pageA,pageB.toMutableList().apply { set(3,127) },now)==null)
    }
    test("Garmin watch and transmitter bound to one challenge") {
        val p=probe(); val r=reply(p.begin(5,123,100)); check(p.state==GarminProbe.State.WAITING)
        check(p.accept(6,GarminProbe.APP_ID,r,101,now)==null)
        check(p.accept(5,"wrong",r,101,now)==null)
        check(p.accept(5,GarminProbe.APP_ID,r+("transmitter" to 124),101,now)==null)
        check(p.accept(5,GarminProbe.APP_ID,r,101,now)!!.transmitter==123 && p.state==GarminProbe.State.RECEIVED)
        check(p.accept(5,GarminProbe.APP_ID,r,102,now)==null)
    }
    test("Garmin wrong nonce or unsupported contract cannot consume challenge") {
        val p=probe(); val r=reply(p.begin(5,123,100)); for (bad in listOf(r+("nonce" to "old"),r+("version" to 2),r+("extra" to 1),r+("first" to emptyList<Int>()))) check(p.accept(5,GarminProbe.APP_ID,bad,101,now)==null)
        check(p.state==GarminProbe.State.WAITING && p.accept(5,GarminProbe.APP_ID,r,101,now)!=null)
    }
    test("Garmin timeout and stop invalidate callbacks") {
        val p=probe(); val r=reply(p.begin(5,123,100)); check(p.accept(5,GarminProbe.APP_ID,r,30100,now)==null && p.state==GarminProbe.State.TIMEOUT)
        val r2=reply(p.begin(5,123,40000)); p.stop(); check(p.accept(5,GarminProbe.APP_ID,r2,40001,now)==null && p.state==GarminProbe.State.STOPPED)
    }
    test("Garmin overlapping probe and monotonic clock rollback rejected") {
        val p=probe(); val r=reply(p.begin(5,123,100)); reject { p.begin(5,123,101) }; check(p.accept(5,GarminProbe.APP_ID,r,99,now)==null && p.state==GarminProbe.State.TIMEOUT)
        reject { p.begin(0,123,1) }; reject { p.begin(5,65536,1) }
    }
    test("Garmin new nonce invalidates queued reply from prior session") {
        val p=GarminProbe(); val r=reply(p.begin(5,123,100)); p.stop(); val r2=reply(p.begin(5,123,200)); check(r["nonce"] != r2["nonce"]); check(p.accept(5,GarminProbe.APP_ID,r,201,now)==null); check(p.accept(5,GarminProbe.APP_ID,r2,202,now)!=null)
    }
    test("telemetry caps reserved dogs before first fix") {
        val t=ConnectTelemetry(); val ids=(1..50).map { "dog-$it" }.toSet(); val token=t.open("all",FeedKind.LIVE,ids)
        reject { t.open("extra",FeedKind.LIVE,setOf("other")) }; check(t.close("all",token)); t.open("extra",FeedKind.LIVE,setOf("other"))
    }
    test("telemetry cap includes active and recorded dogs across sources") {
        val t=ConnectTelemetry(); val token=t.open("a",FeedKind.LIVE,setOf("dog")); check(t.ingest("a",token,fix(0),now)); t.close("a",token)
        t.open("b",FeedKind.LIVE,(1..49).map{"dog-$it"}.toSet()); reject { t.open("c",FeedKind.DEMO,setOf("extra")) }; t.forget("dog"); t.open("c",FeedKind.DEMO,setOf("extra"))
    }
    test("conflicting latest Traccar coordinates do not create arbitrary fix") {
        val m=ConnectMonitor("dog"); val a=TraccarFix(fix(0),3.0); val b=TraccarFix(fix(0,.01),3.0)
        check(m.received(listOf(a,b),now).snapshot==null); check(m.received(listOf(a,a),now).snapshot!!.fix==a.fix)
    }
    test("Traccar read checks cancellation before and after blocking read") {
        var calls=0; reject { readTraccarResponse(ByteArrayInputStream(byteArrayOf(1,2))) { if(++calls==2) throw java.util.concurrent.CancellationException() } }; check(calls==2)
        reject { TraccarEndpoint("https://example.test","token").fetch { throw java.util.concurrent.CancellationException() } }
    }
    val hardenedRoot=Files.createTempDirectory("connect-hardened").toFile()
    try {
        fun hs(name:String)=ConnectStore(java.io.File(hardenedRoot,name))
        fun hr(s:ConnectStore,d:DogProfile)=ConnectLiveRecorder(s,java.util.UUID.randomUUID().toString(),setOf(d.id))
        fun sample(d:DogProfile,sec:Long)=TelemetrySnapshot(fix(sec,id=d.id),FixStatus.FRESH,true)
        test("recording cancellation before atomic commit preserves old file") {
            val s=hs("cancel"); val d=s.add("Dog",DeviceFamily.OTHER,""); val r=hr(s,d); r.observe(mapOf(d.id to sample(d,0)),now)
            var calls=0; reject { r.observe(mapOf(d.id to sample(d,1)),now.plusSeconds(1)) { if(++calls==3) throw java.util.concurrent.CancellationException() } }
            check(s.history(d.id).single().pointCount==1); check(r.observe(mapOf(d.id to sample(d,2)),now.plusSeconds(2)).failedDogs.isEmpty()); check(s.history(d.id).single().pointCount==2)
        }
        test("cached recording count detects external replacement") {
            val s=hs("replace"); val d=s.add("Dog",DeviceFamily.OTHER,""); val r=hr(s,d); r.observe(mapOf(d.id to sample(d,0)),now)
            val key=s.entries(d.id).single().key; val file=java.io.File(hardenedRoot,"replace/${d.id}/$key"); file.writeBytes(fixture)
            check(r.observe(mapOf(d.id to sample(d,1)),now.plusSeconds(1)).failedDogs==setOf(d.id)); check(file.readBytes().contentEquals(fixture))
        }
        test("cached history count invalidates after another store deletes old session") {
            val s=hs("delete-other"); val d=s.add("Dog",DeviceFamily.OTHER,""); s.importTrack(d.id,fixture); val old=s.entries(d.id).single().key; val r=hr(s,d)
            r.observe(mapOf(d.id to sample(d,0)),now); check(hs("delete-other").deleteEntry(d.id,old)); r.observe(mapOf(d.id to sample(d,1)),now.plusSeconds(1)); check(s.history(d.id).single().pointCount==2)
        }
    } finally { hardenedRoot.deleteRecursively() }
    test("Garmin diagnostic distinguishes rejected envelope reasons") {
        val p=probe(); val r=reply(p.begin(5,123,100));
        p.accept(6,GarminProbe.APP_ID,r,101,now); p.accept(5,"bad",r,101,now)
        p.accept(5,GarminProbe.APP_ID,r+ ("extra" to 1),101,now)
        p.accept(5,GarminProbe.APP_ID,r+ ("version" to 2),101,now)
        p.accept(5,GarminProbe.APP_ID,r+ ("kind" to "bad"),101,now)
        p.accept(5,GarminProbe.APP_ID,r+ ("nonce" to "bad"),101,now)
        p.accept(5,GarminProbe.APP_ID,r+ ("transmitter" to 4),101,now)
        p.accept(5,GarminProbe.APP_ID,r+ ("first" to emptyList<Int>()),101,now)
        check(p.report().rejected.size==8 && p.report().rejected.values.all{it==1})
        check(p.accept(5,GarminProbe.APP_ID,r,105,now)!=null && p.report().durationMs==5L)
    }
    test("Garmin safe report excludes coordinates and identifiers") {
        val p=probe(); val r=reply(p.begin(987654321,54321,100)); p.accept(987654321,GarminProbe.APP_ID,r,105,now)
        val text=p.report().safeText(); check(listOf("987654321","54321","test-nonce","45.0","-90.0",GarminProbe.APP_ID,now.toString()).none{text.contains(it)})
        check(text.contains("state=RECEIVED") && text.contains("gpsLost=false"))
    }
    test("Garmin rejection counters saturate and reset") {
        val p=probe(); val r=reply(p.begin(5,123,100)); repeat(1500){p.accept(6,GarminProbe.APP_ID,r,101,now)}
        check(p.report().rejected[GarminReject.WRONG_WATCH]==1000); p.stop(); p.begin(5,123,200); check(p.report().rejected.isEmpty() && p.report().durationMs==null && p.report().gpsLost==null)
    }
    test("Garmin timeout and rollback are distinct report reasons") {
        val p=probe(); p.begin(5,123,100); p.tick(30100); check(p.report().durationMs==30000L && p.report().rejected==mapOf(GarminReject.TIMEOUT to 1))
        p.begin(5,123,400); p.tick(399); check(p.report().durationMs==null && p.report().rejected==mapOf(GarminReject.CLOCK_RESET to 1))
    }
    test("Garmin page pair exact boundary and one shot") {
        val p=GarminPagePair(123); check(p.receive(pageA,100,now)==null); check(p.receive(pageB,1100,now)?.latitude==45.0); check(p.receive(pageB,1101,now)==null)
    }
    test("Garmin page pair rejects stale or rolled back pages") {
        val p=GarminPagePair(123); p.receive(pageA,100,now); check(p.receive(pageB,1101,now)==null); p.receive(pageA,200,now); check(p.receive(pageB,199,now)==null)
    }
    test("Garmin page pair resets on malformed or unrelated pages") {
        val p=GarminPagePair(123); p.receive(pageA,100,now); p.receive(listOf(3),101,now); check(p.receive(pageB,102,now)==null)
        p.receive(pageA,200,now); p.reset(); check(p.receive(pageB,201,now)==null)
    }
    test("Garmin page pair rejects removed slot and different slot") {
        val p=GarminPagePair(123); p.receive(pageA.toMutableList().apply{set(5,64)},100,now); check(p.receive(pageB,101,now)==null)
        p.receive(pageA,200,now); check(p.receive(pageB.toMutableList().apply{set(1,8)},201,now)==null)
    }
    fun nmea(body:String):String = "$"+body+"*"+body.fold(0){acc,c->acc xor c.code}.toString(16).padStart(2,'0').uppercase()
    val rmcBody="GNRMC,123519.125,A,4807.038,N,01131.000,E,0.0,0.0,121226,,,A"
    val rmc=nmea(rmcBody)
    val json="""{"version":1,"device":"gps-1","latitude":-12.5,"longitude":179.5,"fixTime":"2026-12-12T12:35:19Z","batteryPercent":100}"""
    test("NMEA RMC checksum UTC decimal coordinates") {
        val p=NmeaRmcDecoder.decode(rmc)!!.point
        check(kotlin.math.abs(p.latitude-48.1173)<1e-8 && kotlin.math.abs(p.longitude-11.5166666667)<1e-8 && p.time==Instant.parse("2026-12-12T12:35:19.125Z"))
    }
    test("NMEA south west and century mapping") {
        val p=NmeaRmcDecoder.decode(nmea(rmcBody.replace(",N,",",S,").replace(",E,",",W,").replace("121226","121299")))!!.point
        check(p.latitude<0 && p.longitude<0 && p.time==Instant.parse("1999-12-12T12:35:19.125Z"))
    }
    test("NMEA rejects checksum mismatch and missing checksum") {
        check(NmeaRmcDecoder.decode(rmc.dropLast(2)+"ZZ")==null && NmeaRmcDecoder.decode(rmc.substringBefore('*'))==null && NmeaRmcDecoder.decode(rmc.replace("4807.038","4808.038"))==null)
    }
    test("NMEA rejects void, estimated, simulated and unknown modes") {
        check(listOf(rmcBody.replace(",A,",",V,"),rmcBody.dropLast(1)+"E",rmcBody.dropLast(1)+"S",rmcBody.dropLast(1)+"N").all{NmeaRmcDecoder.decode(nmea(it))==null})
    }
    test("NMEA rejects impossible coordinates or hemisphere") {
        check(listOf(rmcBody.replace("4807.038","4860.038"),rmcBody.replace("4807.038","9000.01"),rmcBody.replace(",N,",",E,"),rmcBody.replace("01131.000","18100.000")).all{NmeaRmcDecoder.decode(nmea(it))==null})
    }
    test("NMEA rejects impossible dates and times, no date guessed from GGA") {
        check(listOf(rmcBody.replace("121226","300226"),rmcBody.replace("123519.125","246000"),rmcBody.replace("123519.125","123560"),"GPGGA,123519,4807.038,N,01131.000,E,1,08,0.9,545.4,M,46.9,M,,").all{NmeaRmcDecoder.decode(nmea(it))==null})
    }
    test("JSON v1 decodes typed sample and optional battery") {
        val p=DalveterJsonDecoder.decode(json)!!; check(p.device=="gps-1" && p.point.latitude==-12.5 && p.batteryPercent==100)
        check(DalveterJsonDecoder.decode(json.replace(",\"batteryPercent\":100",""))?.batteryPercent==null && DalveterJsonDecoder.decode(json.replace("-12.5","-1.25e1"))?.point?.latitude==-12.5)
    }
    test("JSON rejects duplicate fields, unknown fields, wrong version and trailing comma") {
        check(listOf(json.replace("{","{\"version\":1,"),json.replace("{","{\"extra\":0,"),json.replace("\"version\":1","\"version\":2"),json.dropLast(1)+",}").all{DalveterJsonDecoder.decode(it)==null})
    }
    test("JSON rejects strings as numbers, nonfinite, nested and malformed fields") {
        check(listOf(json.replace("-12.5","\"-12.5\""),json.replace("-12.5","1e999"),json.replace("-12.5","[1]"),json.replace("100}","101}"),json.replace("gps-1","../x"),json.replace("12:35:19","12:35:60")).all{DalveterJsonDecoder.decode(it)==null})
    }
    test("protocol diagnostics count valid, rejected, ignored, fresh and stale samples") {
        val input=listOf(rmc,nmea(rmcBody.replace("121226","111226")),nmea("GPGGA,1"),"bad","").joinToString("\r\n")
        val report=inspectProtocol(ByteArrayInputStream(input.toByteArray()),GpsProtocol.NMEA_RMC,Instant.parse("2026-12-12T12:35:20Z"))
        check(report.accepted==2 && report.rejected==1 && report.ignored==1 && report.freshTimestamp==1)
    }
    test("protocol diagnostics resynchronize after oversized or non-ASCII lines") {
        val data=("x".repeat(2000)+"\n"+"я\n"+json+"\n").toByteArray()
        val report=inspectProtocol(ByteArrayInputStream(data),GpsProtocol.DALVETER_JSON_V1,Instant.parse("2026-12-12T12:35:18Z"))
        check(report.accepted==1 && report.rejected==2 && report.freshTimestamp==0)
    }
    test("protocol diagnostics cap file size and honor cancellation") {
        reject { inspectProtocol(ByteArrayInputStream(ByteArray(1024*1024+1)),GpsProtocol.NMEA_RMC,Instant.now()) }
        var calls=0; reject { inspectProtocol(ByteArrayInputStream(rmc.toByteArray()),GpsProtocol.NMEA_RMC,Instant.now()) { if(++calls==2) error("cancel") } }; check(calls==2)
    }
    fun diagnoseProtocol(text:String,protocol:GpsProtocol)=inspectProtocol(ByteArrayInputStream(text.toByteArray()),protocol,Instant.parse("2026-12-12T12:35:20Z"))
    val protocolLines=listOf(GpsProtocol.NMEA_RMC to rmc,GpsProtocol.DALVETER_JSON_V1 to json)
    test("protocol diagnostics preserve valid CRLF at EOF") {
        for((protocol,line) in protocolLines){
            val report=diagnoseProtocol(line+"\r\n",protocol)
            check(report.accepted==1 && report.rejected==0 && report.freshTimestamp==1 && report.last!=null)
        }
    }
    test("protocol diagnostics reject bare CR at EOF") {
        for((protocol,line) in protocolLines){
            val report=diagnoseProtocol(line+"\r",protocol)
            check(report.accepted==0 && report.rejected==1 && report.ignored==0 && report.freshTimestamp==0 && report.last==null) { "Bare CR at EOF must reject $protocol" }
        }
        val empty=diagnoseProtocol("\r",GpsProtocol.NMEA_RMC)
        check(empty.accepted==0 && empty.rejected==1 && empty.ignored==0 && empty.last==null) { "A bare CR-only line must be rejected" }
    }
    fun retry()=ConnectRetry { 0 }
    test("retry exponential backoff and cap") {
        val r=retry(); check(listOf(20L,40L,60L,60L)==List(4){r.fail(java.io.IOException(),now).delaySeconds}); check(r.decision.consecutiveFailures==4)
    }
    test("retry success restores normal interval") {
        val r=retry(); r.fail(java.io.IOException(),now); check(r.success()==RetryDecision(null,10,0)); check(r.fail(java.io.IOException(),now).delaySeconds==20L)
    }
    test("retry jitter stays bounded") {
        val r=ConnectRetry{999}; check(r.fail(java.io.IOException(),now).delaySeconds==25L); repeat(10){r.fail(java.io.IOException(),now)}; check(r.decision.delaySeconds==65L)
    }
    test("authorization failures stop permanently until new policy") {
        for(code in listOf(401,403)) { val r=retry(); val stopped=r.fail(ConnectHttpFailure(code),now); check(stopped.stopped && stopped.failure==ConnectFailure.AUTH); check(r.success()==stopped && r.fail(java.io.IOException(),now)==stopped) }
    }
    test("TLS and invalid response fail closed") {
        check(retry().fail(javax.net.ssl.SSLHandshakeException("secret"),now).failure==ConnectFailure.TLS)
        check(retry().fail(ConnectFormatFailure(),now).stopped && retry().fail(IllegalArgumentException("secret"),now).stopped)
        check(retry().fail(ConnectHttpFailure(302),now).stopped && retry().fail(ConnectHttpFailure(404),now).stopped)
    }
    test("rate limit respects server delay and local minimum") {
        check(retry().fail(ConnectHttpFailure(429,"120"),now).delaySeconds==120L)
        check(retry().fail(ConnectHttpFailure(429,"1"),now).delaySeconds==20L)
        check(retry().fail(ConnectHttpFailure(503,"300"),now).delaySeconds==300L)
    }
    test("retry-after HTTP date and fractional rounding") {
        val t=Instant.parse("2026-12-12T10:00:00.500Z")
        check(retry().fail(ConnectHttpFailure(503,"Sat, 12 Dec 2026 10:01:00 GMT"),t).delaySeconds==60L)
        check(retry().fail(ConnectHttpFailure(429,"Sat, 12 Dec 2026 09:00:00 GMT"),t).delaySeconds==20L)
    }
    test("long server delay never retried prematurely") {
        for(value in listOf("301","9999999999999999999999999")) { val r=retry().fail(ConnectHttpFailure(429,value),now); check(r.stopped && r.failure==ConnectFailure.LONG_WAIT) }
    }
    test("invalid retry-after falls back without exposing remote input") {
        val d=retry().fail(ConnectHttpFailure(429,"secret token"),now); check(d.delaySeconds==20L && !d.safeText().contains("secret"))
        val network=retry().fail(java.io.IOException("https://private/token"),now); check(!network.safeText().contains("private"))
    }
    test("HTTP and GPS freshness independently recover") {
        val m=ConnectMonitor("dog"); val r=retry(); m.received(listOf(trfix(0)),now); r.fail(java.io.IOException(),now); m.failed(now.plusSeconds(1)); r.success()
        check(m.received(emptyList(),now.plusSeconds(2)).snapshot?.status==FixStatus.STALE)
        check(m.received(listOf(trfix(3)),now.plusSeconds(3)).events==listOf(ConnectMonitor.Event.FIX_RESTORED))
    }
    fun pref(origin: String="https://tracker.example",id: Long=1, mode: ConnectCadence=ConnectCadence.STANDARD)=ConnectDevicePreferences.create(origin,id,mode)
    test("preferences canonical HTTPS origin") { check(pref(" HTTPS://Tracker.Example:443/ ").origin=="https://tracker.example"); check(pref("https://tracker.example:8443/").origin=="https://tracker.example:8443") }
    test("preferences reject unsafe origin and ID") { listOf("http://tracker.example","https://u:p@tracker.example","https://tracker.example/api","https://tracker.example?token=x","https://tracker.example#x","https://tracker.example:0").forEach { reject { pref(it) } }; reject { pref(id=0) } }
    test("cadence presets roundtrip") { for(mode in ConnectCadence.entries) { val p=pref(mode=mode); check(decodeConnectPreferences(encodeConnectPreferences(p))==p) } }
    test("configuration rejects damaged data") { val data=encodeConnectPreferences(pref()); reject { decodeConnectPreferences(data.copyOf(data.size-1)) }; reject { decodeConnectPreferences(data+byteArrayOf(0)) }; reject { decodeConnectPreferences(data.clone().apply { this[3]=2 }) }; reject { decodeConnectPreferences(ByteArray(1025)) } }
    test("group config matches server and excludes duplicate IDs") { val saved=mapOf("a" to pref(id=1),"b" to pref(id=1),"c" to pref(id=2),"d" to pref("https://other.example",id=3),"e" to pref("https://tracker.example:8443",id=4)); check(compatibleDevicePreferences("https://TRACKER.example:443/",saved).keys==setOf("c")); check(compatibleDevicePreferences("https://tracker.example:8443",saved).keys==setOf("e")) }
    val preferencesRoot=Files.createTempDirectory("connect-preferences").toFile()
    val restoredRoot=Files.createTempDirectory("connect-pref-restore").toFile()
    try {
        val store=ConnectStore(preferencesRoot); val a=store.add("A",DeviceFamily.OTHER,""); val b=store.add("B",DeviceFamily.OTHER,"")
        test("profile-specific persistence and atomic overwrite") { check(store.devicePreferences(a.id)==null); store.saveDevicePreferences(a.id,pref(id=12)); store.saveDevicePreferences(b.id,pref(id=23,mode=ConnectCadence.ECONOMY)); val again=ConnectStore(preferencesRoot); check(again.devicePreferences(a.id)==pref(id=12)); store.saveDevicePreferences(a.id,pref(id=34,mode=ConnectCadence.BALANCED)); check(again.devicePreferences(a.id)==pref(id=34,mode=ConnectCadence.BALANCED) && again.devicePreferences(b.id)==pref(id=23,mode=ConnectCadence.ECONOMY)) }
        test("configuration survives editing and GPX import") { store.edit(a.id,"Renamed",DeviceFamily.GARMIN,"Alpha"); store.importTrack(a.id,fixture); check(store.devicePreferences(a.id)==pref(id=34,mode=ConnectCadence.BALANCED)) }
        test("portable backups exclude server configuration") { val out=java.io.ByteArrayOutputStream(); store.backup(out); check(!String(out.toByteArray(),Charsets.ISO_8859_1).contains("tracker.example")); val restored=ConnectStore(restoredRoot); restored.restore(ByteArrayInputStream(out.toByteArray())); check(restored.devicePreferences(a.id)==null && restored.history(a.id).size==2) }
        test("corrupt saved preferences fail closed and can be cleared") { java.io.File(preferencesRoot,a.id+"/device-preferences.bin").writeBytes(ByteArray(1025)); reject { store.devicePreferences(a.id) }; store.clearDevicePreferences(a.id); check(store.devicePreferences(a.id)==null && store.history(a.id).size==2) }
        test("profile deletion deletes settings and isolates other dogs") { store.saveDevicePreferences(a.id,pref()); store.delete(a.id); reject { store.devicePreferences(a.id) }; reject { store.saveDevicePreferences(a.id,pref()) }; reject { store.saveDevicePreferences("../escape",pref()) }; check(store.devicePreferences(b.id)==pref(id=23,mode=ConnectCadence.ECONOMY)) }
    } finally { preferencesRoot.deleteRecursively(); restoredRoot.deleteRecursively() }
    test("cadence controls successful requests and bounded retries") { for(mode in ConnectCadence.entries) { val r=ConnectRetry(mode){0}; check(r.decision.delaySeconds==mode.seconds && r.fail(java.io.IOException(),now).delaySeconds==minOf(mode.seconds*2,60)); repeat(5){r.fail(java.io.IOException(),now)}; check(r.decision.delaySeconds==60L && r.success().delaySeconds==mode.seconds) } }
    test("economy preserves server limits and GPS freshness") { val r=ConnectRetry(ConnectCadence.ECONOMY){0}; check(r.fail(ConnectHttpFailure(429,"180"),now).delaySeconds==180L); check(r.fail(ConnectHttpFailure(401),now).stopped); check(fix(-31).status(now)==FixStatus.STALE && fix(-30).status(now)==FixStatus.FRESH) }
    run {
        val searchNow=Instant.parse("2026-12-12T10:00:00Z")
        val origin=ConnectPoint(0.0,0.0,searchNow)
        val east=ConnectPoint(0.0,0.01,searchNow.minusSeconds(5))
        fun searchSample(point: ConnectPoint=east, kind: FeedKind=FeedKind.LIVE, open: Boolean=true, status: FixStatus=FixStatus.FRESH, id: String="search")=TelemetrySnapshot(DogFix(id,point,kind),status,open)
        test("search chooses live fix and reevaluates freshness") { check(selectSearchTarget("search",searchSample(),null,searchNow)?.kind==SearchTargetKind.FRESH); check(selectSearchTarget("search",searchSample(),null,searchNow.plusSeconds(26))?.kind==SearchTargetKind.LAST_KNOWN) }
        test("search rejects demo, foreign and future fixes") { for(s in listOf(searchSample(kind=FeedKind.DEMO),searchSample(id="other"),searchSample(point=east.copy(time=searchNow.plusSeconds(1))),searchSample(point=east.copy(time=null)))) check(selectSearchTarget("search",s,null,searchNow)==null) }
        test("search prefers newer saved point over older live and flags history") { val saved=east.copy(time=searchNow); check(selectSearchTarget("search",searchSample(),saved,searchNow)==SearchTarget(saved,SearchTargetKind.HISTORICAL)); check(selectSearchTarget("search",null,saved.copy(time=searchNow.plusSeconds(1)),searchNow)==null) }
        test("search history skips future points without losing earlier positions") { val dog=DogProfile("search","Dog",DeviceFamily.GARMIN,""); val entry=ConnectHistoryEntry("history",listOf(DogTrack("track",listOf(listOf(east,east.copy(time=searchNow.plusSeconds(1))))))); check(latestHistoricalPosition(dog,listOf(entry),searchNow)?.point==east) }
        test("search handles unknown GPX time and closed source") { check(selectSearchTarget("search",null,east.copy(time=null),searchNow)?.kind==SearchTargetKind.HISTORICAL); check(selectSearchTarget("search",searchSample(open=false),null,searchNow)?.kind==SearchTargetKind.LAST_KNOWN) }
        val searchTarget=SearchTarget(east,SearchTargetKind.LAST_KNOWN)
        test("search checks origin timestamps and missing position") { check(searchGuidance(null,5.0,searchTarget,searchNow).state==SearchOriginState.MISSING); for(t in listOf(null,searchNow.minusSeconds(61),searchNow.plusSeconds(1))) check(searchGuidance(origin.copy(time=t),5.0,searchTarget,searchNow).state==SearchOriginState.STALE); check(searchGuidance(origin.copy(time=searchNow.minusSeconds(60)),5.0,searchTarget,searchNow).state==SearchOriginState.READY) }
        test("search rejects absent or invalid accuracy") { for(a in listOf(null,-1.0,Double.NaN,Double.POSITIVE_INFINITY,100.1)) check(searchGuidance(origin,a,searchTarget,searchNow).state==SearchOriginState.INACCURATE) }
        test("search calculates true bearing and distance") { val g=searchGuidance(origin,10.0,searchTarget,searchNow); check(g.state==SearchOriginState.READY && g.distanceMeters!! in 1111.0..1113.0 && g.trueBearing!! in 89.99..90.01 && g.targetAgeSeconds==5L) }
        test("search suppresses ambiguous near and antipodal bearings") { val near=SearchTarget(origin.copy(longitude=0.00001),SearchTargetKind.HISTORICAL); check(searchGuidance(origin,1.0,near,searchNow).trueBearing==null); check(searchGuidance(origin,5.0,SearchTarget(origin.copy(longitude=180.0),SearchTargetKind.HISTORICAL),searchNow).trueBearing==null) }
        test("compass corrects declination and wraps signed angle") { check(relativeSearchHeading(90.0,80.0,10.0)==0.0); check(relativeSearchHeading(1.0,359.0,0.0)==2.0); check(relativeSearchHeading(359.0,1.0,0.0)==-2.0); check(relativeSearchHeading(0.0,10.0,-10.0)==0.0); reject { normalizeHeading(Double.NaN) } }
        test("search coordinate text is locale independent and age unknown explicit") { check(searchCoordinateText(ConnectPoint(-12.3456789,179.1))=="-12.345679, 179.100000"); check(searchAgeSeconds(east.copy(time=null),searchNow)==null && searchAgeSeconds(east.copy(time=searchNow.plusSeconds(1)),searchNow)==null) }
    }
    run {
        fun p(sec: Long?, lon: Double = 0.0) = ConnectPoint(0.0, lon, sec?.let { now.plusSeconds(it) })
        fun track(vararg seg: List<ConnectPoint>) = DogTrack("private-name", seg.toList())
        fun a(vararg seg: List<ConnectPoint>) = analyzeTrackActivity(listOf(track(*seg)))
        test("activity empty and single point") { for (s in listOf(analyzeTrackActivity(emptyList()),a(listOf(p(0))))) check(s.validEdges==0 && s.activityPercent==null && s.edgeCoveragePercent==null && s.peakSpeedKmh==null) }
        test("activity weighted speed") { val s=a(listOf(p(0),p(30,.001),p(90,.002))); check(s.validEdges==2 && s.movingSeconds==90.0 && s.activityPercent==100.0 && s.meanSpeedKmh!! in 8.8..9.0 && s.peakSpeedKmh!! in 13.3..13.4) }
        test("low-speed runs aggregate when long enough") { val s=a(listOf(p(0),p(30),p(60),p(90,.001),p(110,.001))); check(s.probableStops==1 && s.probableStopSeconds==60.0 && s.lowSpeedSeconds==80.0 && s.movingSeconds==30.0) }
        test("segment boundaries never join stops") { val s=a(listOf(p(0),p(30)),listOf(p(30),p(60))); check(s.probableStops==0 && s.lowSpeedSeconds==60.0 && s.totalEdges==2) }
        test("large gaps exclude distance and stop continuity") { val s=a(listOf(p(0),p(30),p(151,.001),p(181,.001))); check(s.gapEdges==1 && s.validEdges==2 && s.probableStops==0 && s.rawDistanceMeters>100 && s.assessedDistanceMeters==0.0) }
        test("gap boundary") { val s=a(listOf(p(0),p(120),p(241))); check(s.validEdges==1 && s.gapEdges==1 && s.probableStops==1 && s.probableStopSeconds==120.0) }
        test("missing, equal and reverse timestamps") { val s=a(listOf(p(0),p(null),p(10),p(10),p(9))); check(s.missingTimeEdges==2 && s.nonIncreasingEdges==2 && s.validEdges==0 && s.edgeCoveragePercent==0.0 && s.meanSpeedKmh==null) }
        test("speed outlier excluded without discarding raw geometry") { val s=a(listOf(p(0),p(1,1.0),p(61,1.0))); check(s.implausibleEdges==1 && s.rawDistanceMeters>100000 && s.assessedDistanceMeters==0.0 && s.peakSpeedKmh==0.0 && s.probableStops==1) }
        test("activity antimeridian and fractional seconds") { val s=analyzeTrackActivity(listOf(track(listOf(ConnectPoint(0.0,179.99999,now),ConnectPoint(0.0,-179.99999,now.plusMillis(500)))))); check(s.validEdges==1 && s.movingSeconds==0.5 && s.assessedDistanceMeters in 2.2..2.3) }
        test("activity comparison unavailable metrics and signed deltas") { val x=a(listOf(p(0),p(60,.001))); val y=a(listOf(p(0),p(60))); val d=compareActivity(x,y); check(d.distanceDeltaMeters!! in 111.0..112.0 && d.activityDeltaPercentagePoints==100.0 && d.speedDeltaKmh!!>0); check(compareActivity(x,a(listOf(p(null)))).distanceDeltaMeters==null) }
        test("activity report excludes names coordinates timestamps") { val s=a(listOf(ConnectPoint(47.123456,11.123456,now),ConnectPoint(47.123456,11.123456,now.plusSeconds(60)))); val r=activityReport(s,s); check(!r.contains("private-name") && !r.contains("47.123456") && !r.contains(now.toString()) && r.contains("Маршрут B") && r.contains("Разница A")); check(activityReport(a(listOf(p(null)))).contains("нет данных")) }
        test("activity invalid policy and cancellation") { reject { ActivityPolicy(maxGapSeconds=Double.NaN) }; reject { ActivityPolicy(movingThresholdKmh=70.0) }; reject { ActivityPolicy(minStopSeconds=0.0) }; reject { analyzeTrackActivity(listOf(track(listOf(p(0),p(30))))) { error("cancel") } } }
        test("activity 100000 points") { val seg=List(100000) { p(it.toLong()) }; val s=a(seg); check(s.validEdges==99999 && s.probableStops==1 && s.probableStopSeconds==99999.0 && s.rawDistanceMeters==0.0) }
    }
    run {
        val temp=Files.createTempDirectory("connect-protection").toFile()
        val password="test_dalveter_connect_fixture_only".toCharArray()
        fun bytes(store:ConnectStore):ByteArray=java.io.ByteArrayOutputStream().let { store.backupEncrypted(it,password); it.toByteArray() }
        fun restore(name:String, data:ByteArray, pass:CharArray=password):List<DogProfile> = ConnectStore(java.io.File(temp,name)).restoreEncrypted(ByteArrayInputStream(data),pass)
        fun fails(name:String,data:ByteArray,pass:CharArray=password){reject{restore(name,data,pass)};check(!java.io.File(temp,name).exists())}
        try {
            val source=ConnectStore(java.io.File(temp,"source")); val dog=source.add("SecretDog",DeviceFamily.OTHER,"secret-model")
            val longGpx=gpx("<trk><trkseg>"+"<trkpt lat='45.12' lon='33.45'/>".repeat(4000)+"</trkseg></trk>")
            source.importTrack(dog.id,longGpx)
            source.saveDevicePreferences(dog.id,ConnectDevicePreferences.create("https://secret.example",123,ConnectCadence.STANDARD))
            val encrypted=bytes(source)
            test("encrypted backup multichunk round trip and no plaintext") { check(encrypted.size>65536 && !encrypted.toString(Charsets.ISO_8859_1).contains("SecretDog")); check(restore("round",encrypted)==listOf(dog)); val dest=ConnectStore(java.io.File(temp,"round")); check(dest.export(dog.id)!!.contentEquals(longGpx) && dest.devicePreferences(dog.id)==null) }
            test("backup uses new random salt and nonce") { val again=bytes(source);check(!encrypted.copyOfRange(4,28).contentEquals(again.copyOfRange(4,28))) }
            test("wrong password leaves store untouched") { fails("wrong",encrypted,"incorrect password".toCharArray()) }
            test("ciphertext and header tamper rejected") { fails("tamper",encrypted.clone().also{it[100]=(it[100].toInt() xor 1).toByte()}); fails("header",encrypted.clone().also{it[20]=(it[20].toInt() xor 1).toByte()}) }
            test("truncation including terminal record rejected") { fails("truncated",encrypted.copyOf(encrypted.size-20)); fails("shorttag",encrypted.copyOf(encrypted.size-1)) }
            test("trailing bytes and forged chunk lengths rejected") { fails("extra",encrypted+byteArrayOf(1)); fails("length",encrypted.clone().also{it[28]=127}) }
            test("chunk reordering rejected") { val n=65536+20; val first=encrypted.copyOfRange(28,28+n); val second=encrypted.copyOfRange(28+n,encrypted.size); fails("order",encrypted.copyOfRange(0,28)+second+first) }
            test("encrypted restore refuses nonempty store") { reject{restore("source",encrypted)};check(source.profiles()==listOf(dog)) }
            test("short password and plaintext downgrade rejected") { reject{source.backupEncrypted(java.io.ByteArrayOutputStream(),"short".toCharArray())};val old=java.io.ByteArrayOutputStream();source.backup(old);fails("downgrade",old.toByteArray()); check(ConnectStore(java.io.File(temp,"legacy")).restore(ByteArrayInputStream(old.toByteArray()))==listOf(dog)) }
            test("encrypted backup cancelled before any output or password derivation") {
                val out = java.io.ByteArrayOutputStream()
                val invalidPassword = "short".toCharArray()
                val failure = runCatching {
                    source.backupEncrypted(out, invalidPassword) {
                        throw java.util.concurrent.CancellationException("before backup")
                    }
                }.exceptionOrNull()
                check(failure is java.util.concurrent.CancellationException)
                check(out.size() == 0)
            }
            test("encrypted restore cancelled before any input is consumed") {
                val input = ByteArrayInputStream(encrypted)
                val target = java.io.File(temp, "cancel-before-read")
                val failure = runCatching {
                    ConnectStore(target).restoreEncrypted(input, password) {
                        throw java.util.concurrent.CancellationException("before input")
                    }
                }.exceptionOrNull()
                check(failure is java.util.concurrent.CancellationException)
                check(input.available() == encrypted.size && !target.exists())
            }
            test("encrypted restore cancelled after header before password derivation") {
                val input = ByteArrayInputStream(encrypted)
                val target = java.io.File(temp, "cancel-after-header")
                var calls = 0
                val failure = runCatching {
                    ConnectStore(target).restoreEncrypted(input, "short".toCharArray()) {
                        if (++calls == 2) throw java.util.concurrent.CancellationException("after header")
                    }
                }.exceptionOrNull()
                check(failure is java.util.concurrent.CancellationException)
                check(input.available() == encrypted.size - 28 && !target.exists())
            }
            test("encrypted restore cancelled after ciphertext read leaves no staging") {
                val target = java.io.File(temp, "cancel-after-ciphertext")
                val input = ByteArrayInputStream(encrypted)
                val failure = runCatching {
                    ConnectStore(target).restoreEncrypted(input, password) {
                        if (input.available() < encrypted.size - 28 - 4) {
                            throw java.util.concurrent.CancellationException("after ciphertext")
                        }
                    }
                }.exceptionOrNull()
                check(failure is java.util.concurrent.CancellationException)
                check(!target.exists() && temp.listFiles().orEmpty().none { it.name.startsWith("connect-restore-") })
            }
            test("cancelled restore leaves no committed store") { var calls=0; reject{ConnectStore(java.io.File(temp,"cancel")).restoreEncrypted(ByteArrayInputStream(encrypted),password){if(++calls==4)error("cancel")}};check(!java.io.File(temp,"cancel").exists()) }
            val key=javax.crypto.spec.SecretKeySpec(ByteArray(32){it.toByte()},"AES")
            val protection=AesConnectPreferencesProtection(key); val pref=ConnectDevicePreferences.create("https://private.example",42,ConnectCadence.BALANCED)
            val protected=ConnectStore(java.io.File(temp,"source"),protection)
            val file=java.io.File(temp,"source/${dog.id}/device-preferences.bin")
            test("plaintext settings migrate atomically on read") { val old=source.devicePreferences(dog.id); check(protected.devicePreferences(dog.id)==old);check(java.nio.ByteBuffer.wrap(file.readBytes()).int==PROTECTED_PREFS_MAGIC);reject{source.devicePreferences(dog.id)} }
            test("encrypted preferences roundtrip randomized and ID bound") { protected.saveDevicePreferences(dog.id,pref); val first=file.readBytes();protected.saveDevicePreferences(dog.id,pref);check(protected.devicePreferences(dog.id)==pref && !first.contentEquals(file.readBytes())); reject{protection.open("other-profile",first)};check(!first.toString(Charsets.ISO_8859_1).contains("private.example")) }
            test("encrypted preferences wrong key or tampered file fail closed") { val original=file.readBytes();val wrong=ConnectStore(java.io.File(temp,"source"),AesConnectPreferencesProtection(javax.crypto.spec.SecretKeySpec(ByteArray(32),"AES")));reject{wrong.devicePreferences(dog.id)};file.writeBytes(original.clone().also{it[it.lastIndex]=(it.last().toInt() xor 1).toByte()});reject{protected.devicePreferences(dog.id)};protected.clearDevicePreferences(dog.id);check(protected.devicePreferences(dog.id)==null && source.export(dog.id)!!.contentEquals(longGpx)) }
        } finally {password.fill('\u0000');temp.deleteRecursively()}
    }
    run {
        fun pt(i:Int)=ConnectPoint(i/10000.0, i/10000.0)
        test("playback segment prefix index and clamping") { val t=DogTrack("x",listOf(listOf(pt(0)),listOf(pt(1),pt(2)),listOf(pt(3)))); val p=ConnectPlayback(t);check(p.size==4 && p.frame(-1)==ConnectPlayback.Frame(pt(0),0,0) && p.frame(1)==ConnectPlayback.Frame(pt(1),1,0) && p.frame(2)==ConnectPlayback.Frame(pt(2),1,1) && p.frame(Int.MAX_VALUE)==ConnectPlayback.Frame(pt(3),2,0));check(p.next(1,Int.MAX_VALUE)==3);reject{p.next(0,0)} }
        test("playback 100000 points exact segment indexing") { val points=List(100000){pt(it)}; val p=ConnectPlayback(DogTrack("x",points.chunked(37)));for(i in listOf(0,36,37,999,99999)){check(p.frame(i).point===points[i] && p.frame(i).segmentIndex==i/37 && p.frame(i).pointIndex==i%37)} }
        test("preview small track preserves segment breaks") {val t=DogTrack("x",listOf(listOf(pt(0),pt(1)),listOf(pt(20),pt(21))));val p=buildConnectPreview(t);check(p.drawnPoints==4 && p.originalPoints==4 && p.segments.map{it.size}==listOf(2,2) && p.segments[1][0]==p.project(pt(20)))}
        test("preview 100000 points bounded and endpoints preserved") {val points=List(100000){pt(it)};val t=DogTrack("x",listOf(points));val p=buildConnectPreview(t);check(p.drawnPoints==2000 && p.segments.sumOf{it.size}==2000 && p.segments.first().first()==p.project(points.first()) && p.segments.last().last()==p.project(points.last()) && t.pointCount==100000)}
        test("preview many short segments never joins") {val t=DogTrack("x",List(5000){listOf(pt(it))});val p=buildConnectPreview(t,100);check(p.segments.size==100 && p.segments.all{it.size==1})}
        test("preview unsampled extremes included in bounds") {val t=DogTrack("x",listOf(listOf(pt(0),ConnectPoint(20.0,0.0),pt(2))));val p=buildConnectPreview(t,2);check(p.maxY==20.0 && p.drawnPoints==2)}
        test("preview crossing dateline near origin remains local") {val p=buildConnectPreview(DogTrack("x",listOf(listOf(ConnectPoint(0.0,179.9),ConnectPoint(0.0,-179.9)))));check(p.segments.size==1 && p.maxX-p.minX in .19..0.21)}
        test("preview projection seam splits even if crossing not sampled") {val p=buildConnectPreview(DogTrack("x",listOf(listOf(ConnectPoint(0.0,0.0),ConnectPoint(0.0,179.0),ConnectPoint(0.0,-179.0),ConnectPoint(0.0,-178.0)))),2);check(p.segments.size==2 && p.drawnPoints==2)}
        test("preview single point and cancellation") {val t=DogTrack("x",listOf(listOf(pt(0))));val p=buildConnectPreview(t);check(p.drawnPoints==1 && p.minX==0.0 && p.maxY==0.0);reject{buildConnectPreview(t,1)};reject{buildConnectPreview(t){error("cancel")}}}
        test("profile filter case insensitive, multi terms, stable order") {val a=DogProfile("a","Гром",DeviceFamily.GARMIN,"TT25");val b=DogProfile("b","Тайга",DeviceFamily.GARMIN,"T20");val c=DogProfile("c","Гром 2",DeviceFamily.OTHER,"LTE");val all=listOf(b,a,c);check(filterConnectProfiles(all,"  ")==all && filterConnectProfiles(all,"гРОМ")==listOf(a,c) && filterConnectProfiles(all,"garmin  tt25")==listOf(a) && filterConnectProfiles(all,"absent").isEmpty() && filterConnectProfiles(all,"LTE гром")==listOf(c))}
    }
    run {
        fun group50()=ConnectGroup((1L..50L).associateWith { "load-$it" })
        fun rows(sec:Long, ids:IntRange=1..50)=ids.map { TraccarFix(fix(sec,it/100.0,id="load-$it"),3.0) }
        test("load 50 dogs over two virtual hours: 36000 distinct fixes") {
            val g=ConnectGroupMonitor(group50()); var accepted=0
            repeat(720){i-> val sec=i*10L; val at=now.plusSeconds(sec); val result=g.received(rows(sec).reversed(),at); check(result.freshCount==50 && result.alerts.isEmpty()); check(result.snapshots.all{(id,sample)->sample!!.fix.dogId==id && sample.fix.point.time==at}); accepted+=result.freshCount }
            check(accepted==36000); g.stop(); check(g.tick(now.plusSeconds(7200)).freshCount==0)
        }
        test("load repeated partial outages and recovery isolated to missing dogs") {
            val g=ConnectGroupMonitor(group50()); g.received(rows(0),now)
            repeat(20){i-> val sec=1L+i*60; val full=g.received(rows(sec),now.plusSeconds(sec)); check(full.freshCount==50)
                g.received(rows(sec+20,1..25),now.plusSeconds(sec+20)); val lost=g.tick(now.plusSeconds(sec+31)); check(lost.freshCount==25 && lost.alerts.size==25 && lost.alerts.all{it.event==ConnectMonitor.Event.FIX_LOST && it.dogId.substringAfterLast('-').toInt()>25}); check(g.tick(now.plusSeconds(sec+32)).alerts.isEmpty()); val back=g.received(rows(sec+33),now.plusSeconds(sec+33)); check(back.freshCount==50 && back.alerts.size==25 && back.alerts.all{it.event==ConnectMonitor.Event.FIX_RESTORED}) }
        }
        test("load shuffled duplicates never roll back any of 50 fixes") {
            val g=ConnectGroupMonitor(group50()); g.received(rows(0),now)
            repeat(100){i-> val sec=i+1L; val fresh=rows(sec); val packets=(fresh+rows(sec-1)+fresh).shuffled(kotlin.random.Random(i)); val result=g.received(packets,now.plusSeconds(sec)); check(result.freshCount==50 && result.snapshots.values.all{it!!.fix.point.time==now.plusSeconds(sec)}) }
        }
        test("load bounded telemetry history 50 profiles with 1000 samples each") {
            val t=ConnectTelemetry(maxHistory=100); val dogs=group50().dogs.toSet(); val token=t.open("load",FeedKind.LIVE,dogs)
            repeat(1000){i-> val sec=i.toLong(); rows(sec).forEach{check(t.ingest("load",token,it.fix,now.plusSeconds(sec)))}}
            check(dogs.all{t.history(it).size==100 && t.history(it).first().point.time==now.plusSeconds(900) && t.snapshot(it,now.plusSeconds(999))!!.status==FixStatus.FRESH}); check(t.close("load",token)); check(dogs.all{t.snapshot(it,now.plusSeconds(999))!!.status==FixStatus.STALE})
        }
        test("load parallel session ingress and close blocks every late callback") {
            val t=ConnectSessions(); val h=t.start("parallel",FeedKind.LIVE,group50().dogs.toSet()); val pool=java.util.concurrent.Executors.newFixedThreadPool(8)
            try { val futures=group50().dogs.map{id->pool.submit<Boolean>{(0L..199L).all{sec->t.accept(h,fix(sec,id=id),now.plusSeconds(sec))}}}; check(futures.all{it.get(30,java.util.concurrent.TimeUnit.SECONDS)}); check(t.stop(h)); check(group50().dogs.all{!t.accept(h,fix(200,id=it),now.plusSeconds(200)) && t.history(it).size==200}) } finally {pool.shutdownNow()}
        }
        test("load retry policy remains bounded after 10000 failures") {
            val r=ConnectRetry(jitter={0}); repeat(10000){check(r.fail(java.io.IOException(),now).delaySeconds!! in 20..60)}; check(r.decision.consecutiveFailures==1000); check(r.success().consecutiveFailures==0 && r.decision.delaySeconds==10L)
        }
        test("response deadline rejects late EOF and late data") {
            for(end in listOf(-1,1)){var n=0L; val stream=object:java.io.InputStream(){override fun read()=end; override fun read(b:ByteArray,off:Int,len:Int):Int{n=16_000_000_000L;return end}}; check(runCatching{readTraccarResponseBounded(stream,{n})}.exceptionOrNull() is java.net.SocketTimeoutException)}
        }
        test("response deadline monotonic clock wrap is safe") {var n=Long.MAX_VALUE-100; val input=object:java.io.InputStream(){override fun read()=-1; override fun read(b:ByteArray,off:Int,len:Int):Int{n=Long.MIN_VALUE+100;return -1}}; check(readTraccarResponseBounded(input,{n}).isEmpty())}
        val temp=Files.createTempDirectory("connect-load").toFile()
        try {
            test("recording ticker gap splits one dog even when fix timestamps overlap freshness window") {
                val store=ConnectStore(java.io.File(temp,"gap")); val a=store.add("A",DeviceFamily.OTHER,""); val b=store.add("B",DeviceFamily.OTHER,""); val rec=ConnectLiveRecorder(store,java.util.UUID.randomUUID().toString(),setOf(a.id,b.id))
                fun samples(sec:Long)=listOf(a,b).associate{it.id to TelemetrySnapshot(fix(sec,id=it.id),FixStatus.FRESH,true)}
                rec.observe(samples(0),now); rec.markGaps(setOf(a.id,"foreign")); rec.observe(samples(25),now.plusSeconds(32)); check(store.history(a.id).single().segments.map{it.size}==listOf(1,1)); check(store.history(b.id).single().segments.map{it.size}==listOf(2))
            }
            test("load 50 independent GPX recordings, cancellation and restart") {
                val store=ConnectStore(java.io.File(temp,"group")); val dogs=(1..50).map{store.add("Dog $it",DeviceFamily.OTHER,"")}; val ids=dogs.map{it.id}.toSet(); val rec=ConnectLiveRecorder(store,java.util.UUID.randomUUID().toString(),ids)
                fun samples(sec:Long)=dogs.associate{it.id to TelemetrySnapshot(fix(sec,id=it.id),FixStatus.FRESH,true)}
                repeat(20){i->val sec=i*10L; val result=rec.observe(samples(sec),now.plusSeconds(sec)); check(result.failedDogs.isEmpty() && result.fullDogs.isEmpty() && result.trails.size==50)}
                reject{rec.observe(samples(200),now.plusSeconds(200)){throw java.util.concurrent.CancellationException()}}; check(dogs.all{store.history(it.id).single().pointCount==20}); val next=ConnectLiveRecorder(ConnectStore(java.io.File(temp,"group")),java.util.UUID.randomUUID().toString(),ids); check(next.observe(samples(210),now.plusSeconds(210)).failedDogs.isEmpty()); check(dogs.all{store.history(it.id).map{t->t.pointCount}.sorted()==listOf(1,20)})
            }
        } finally {temp.deleteRecursively()}
    }
    run {
        test("final audit demo cannot replace last real position or history") {
            val t=ConnectTelemetry(maxHistory=2); val live=t.open("live",FeedKind.LIVE,setOf("dog"))
            check(t.ingest("live",live,fix(0),now)); check(t.close("live",live)); val demo=t.open("demo",FeedKind.DEMO,setOf("dog"))
            repeat(5){i-> val sec=i+1L; check(t.ingest("demo",demo,fix(sec,.01,FeedKind.DEMO),now.plusSeconds(sec)))}
            check(t.snapshot("dog",now.plusSeconds(5))!!.let{it.fix.kind==FeedKind.LIVE && it.status==FixStatus.STALE && !it.sourceOpen})
            check(t.history("dog").single().kind==FeedKind.LIVE && t.history("dog",FeedKind.DEMO).size==2)
            check(t.snapshot("dog",now.plusSeconds(5),FeedKind.DEMO)!!.status==FixStatus.DEMO)
        }
        test("final audit live supersedes demo without merging histories") {
            val s=ConnectSessions(); val d=s.start("demo",FeedKind.DEMO,setOf("dog")); check(s.accept(d,fix(5,kind=FeedKind.DEMO),now.plusSeconds(5))); s.stop(d)
            val l=s.start("live",FeedKind.LIVE,setOf("dog")); check(s.accept(l,fix(0),now.plusSeconds(5)))
            check(s.snapshot("dog",now.plusSeconds(5))!!.status==FixStatus.FRESH); check(s.history("dog").single().kind==FeedKind.LIVE)
            check(s.history("dog",FeedKind.DEMO).single().kind==FeedKind.DEMO)
        }
        test("final audit forget removes both feed kinds and replay watermarks") {
            val t=ConnectTelemetry(); for(kind in listOf(FeedKind.DEMO,FeedKind.LIVE)) {val token=t.open("x",kind,setOf("dog"));check(t.ingest("x",token,fix(0,kind=kind),now));t.close("x",token)}
            t.forget("dog"); check(t.snapshot("dog",now)==null && t.history("dog",FeedKind.DEMO).isEmpty() && t.history("dog",FeedKind.LIVE).isEmpty())
            val token=t.open("x",FeedKind.LIVE,setOf("dog"));check(t.ingest("x",token,fix(0),now))
        }
        test("final audit same dog in two histories counts once against global cap") {
            val t=ConnectTelemetry(); for(kind in listOf(FeedKind.DEMO,FeedKind.LIVE)) {val token=t.open("x",kind,setOf("dog"));check(t.ingest("x",token,fix(0,kind=kind),now));t.close("x",token)}
            t.open("other",FeedKind.LIVE,(1..49).map{"dog-$it"}.toSet()); reject{t.open("extra",FeedKind.DEMO,setOf("extra"))}
        }
        test("final audit zone gap with fractional second resets baseline") {
            val z=ZoneMonitor(ConnectZone("z",ConnectPoint(0.0,0.0),100.0),"dog")
            fun sample(t:Instant,lat:Double)=TelemetrySnapshot(DogFix("dog",ConnectPoint(lat,0.0,t),FeedKind.LIVE),FixStatus.FRESH,true)
            for(i in 0L..1L){val t=now.plusSeconds(i);check(z.observe(sample(t,0.0),t,3.0)==null)}
            val later=now.plusSeconds(31).plusMillis(1); check(z.observe(sample(later,.002),later,3.0)==null)
            val later2=later.plusSeconds(1); check(z.observe(sample(later2,.002),later2,3.0)==null)
        }
    }
    test("restore admission blocks CONNECT profile, history and credential mutations") {
        val root = Files.createTempDirectory("connect-barrier").toFile()
        try {
            val source = ConnectStore(java.io.File(root,"source"))
            val dog = source.add("Test", DeviceFamily.OTHER, "")
            source.importTrack(dog.id,fixture)
            val pref = ConnectDevicePreferences.create("https://test.example", 42, ConnectCadence.BALANCED)
            source.saveDevicePreferences(dog.id,pref)
            val profileDir = java.io.File(root,"source/"+dog.id)
            fun snapshot() = profileDir.listFiles()!!.associate { it.name to it.readBytes().toList() }
            val before = snapshot()
            val out = java.io.ByteArrayOutputStream(); source.backup(out)
            val target = java.io.File(root,"target")
            val protected = ConnectStore(java.io.File(root,"source"),
                AesConnectPreferencesProtection(javax.crypto.spec.SecretKeySpec(ByteArray(32),"AES")))
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
                reject { source.add("Other",DeviceFamily.OTHER,"") }
                reject { source.edit(dog.id,"Changed",DeviceFamily.OTHER,"") }
                reject { source.importTrack(dog.id,fixture) }
                reject { source.deleteEntry(dog.id,source.entries(dog.id).single().key) }
                reject { source.delete(dog.id) }
                reject { source.saveDevicePreferences(dog.id,pref) }
                reject { source.clearDevicePreferences(dog.id) }
                reject { protected.devicePreferences(dog.id) }
                reject { ConnectStore(target).restore(ByteArrayInputStream(out.toByteArray())) }
                check(!target.exists() && before==snapshot() && source.profiles()==listOf(dog))
            }
            check(protected.devicePreferences(dog.id)==pref)
            check(java.nio.ByteBuffer.wrap(java.io.File(profileDir,"device-preferences.bin").readBytes()).int==PROTECTED_PREFS_MAGIC)
            check(ConnectStore(target).restore(ByteArrayInputStream(out.toByteArray()))==listOf(dog))
        } finally { root.deleteRecursively() }
    }
    test("CONNECT live writer denied before disk mutation") {
        val root = Files.createTempDirectory("connect-live-barrier").toFile()
        try {
            val store = ConnectStore(root)
            val dog = store.add("Test",DeviceFamily.OTHER,"")
            val sid = java.util.UUID.randomUUID().toString()
            val track = DogTrack("Test",listOf(listOf(ConnectPoint(55.0,37.0))))
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
                reject { store.writeLiveRecording(dog.id,sid,track,0) }
                check(store.entries(dog.id).isEmpty())
            }
            // Failure in a regular write must release admission too.
            reject { store.delete("bad/id") }
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).close()
        } finally { root.deleteRecursively() }
    }
    test("background admission rejects restore and holds through stopping") {
        val barrier = LocalRestoreWriteBarrier.instance
        val g = ConnectBackgroundLease()
        requireNotNull(barrier.tryExclusive()).use { check(g.reserve("dog", 0) == null) }
        val a = requireNotNull(g.reserve("dog", 0))
        try {
            check(barrier.tryExclusive() == null)
            check(g.claim(a.id, 1))
            check(g.stop(a.id))
            check(!g.expireUnclaimed(a.id, 100_000))
            check(!g.discardUnclaimed(a.id))
            check(!g.release("wrong"))
            check(barrier.tryExclusive() == null)
        } finally { check(g.release(a.id)) }
        requireNotNull(barrier.tryExclusive()).close()
    }
    test("unclaimed launch expiry releases admission, never a later owner") {
        val barrier = LocalRestoreWriteBarrier.instance
        val g = ConnectBackgroundLease(1000, 100)
        val a = requireNotNull(g.reserve("dog", 10))
        try {
            check(!g.expireUnclaimed(a.id, 109))
            check(g.stop(a.id))
            check(barrier.tryExclusive() == null)
            check(g.expireUnclaimed(a.id, 110))
            check(!g.claim(a.id, 110))
            requireNotNull(barrier.tryExclusive()).close()
            val b = requireNotNull(g.reserve("other", 111))
            try {
                check(!g.expireUnclaimed(a.id, 1000))
                check(!g.release(a.id))
                check(g.claim(b.id, 112))
                check(barrier.tryExclusive() == null)
            } finally { check(g.release(b.id)) }
        } finally { g.release(a.id) }
        requireNotNull(barrier.tryExclusive()).close()
    }
    test("rejected start cannot release a claimed or different owner") {
        val barrier = LocalRestoreWriteBarrier.instance
        val g = ConnectBackgroundLease()
        val a = requireNotNull(g.reserve("dog", 0))
        check(!g.discardUnclaimed("wrong"))
        check(g.discardUnclaimed(a.id))
        requireNotNull(barrier.tryExclusive()).close()
        val b = requireNotNull(g.reserve("other", 1))
        try {
            check(!g.discardUnclaimed(a.id))
            check(g.claim(b.id, 2))
            check(!g.discardUnclaimed(b.id))
            check(barrier.tryExclusive() == null)
        } finally { check(g.release(b.id)) }
        requireNotNull(barrier.tryExclusive()).close()
    }
    test("claimed duration expiry never proves quiescence") {
        val barrier = LocalRestoreWriteBarrier.instance
        val g = ConnectBackgroundLease(100, 10)
        val a = requireNotNull(g.reserve("dog", 0))
        try {
            check(g.claim(a.id, 1))
            check(!g.active(a.id, 100))
            check(!g.expireUnclaimed(a.id, 100))
            check(barrier.tryExclusive() == null)
        } finally { check(g.release(a.id)) }
        requireNotNull(barrier.tryExclusive()).close()
    }
    test("CONNECT symbolic profile and history are rejected without touching targets") {
        val root = Files.createTempDirectory("connect-links").toFile()
        try {
            val store = ConnectStore(java.io.File(root, "store"))
            val dog = store.add("Dog", DeviceFamily.OTHER, "")
            val other = java.io.File(root, "other").apply { mkdir() }
            val external = java.io.File(other, "external.gpx").apply { writeBytes(fixture) }
            val profile = java.io.File(root, "store/${dog.id}")
            val link = java.io.File(profile, "history.gpx")
            Files.createSymbolicLink(link.toPath(), external.toPath())
            reject { store.entries(dog.id) }
            reject { store.importTrack(dog.id, fixture) }
            reject { store.backup(java.io.ByteArrayOutputStream()) }
            check(external.readBytes().contentEquals(fixture))
            Files.delete(link.toPath())
            val alias = java.io.File(root, "store/alias")
            Files.createSymbolicLink(alias.toPath(), other.toPath())
            reject { store.profiles() }
            reject { store.delete("alias") }
            check(external.isFile)
        } finally { root.deleteRecursively() }
    }
    test("CONNECT invalid existing root is not an empty store") {
        val root = Files.createTempDirectory("connect-invalid-root").toFile()
        try {
            val invalid = java.io.File(root, "store").apply { writeText("keep") }
            val store = ConnectStore(invalid)
            reject { store.profiles() }
            reject { store.add("Dog", DeviceFamily.OTHER, "") }
            check(invalid.readText() == "keep")
        } finally { root.deleteRecursively() }
    }
    test("bounded CONNECT reader rejects impossible stream counts") {
        for (count in listOf(-2, 0, 100)) {
            val input = object : java.io.InputStream() {
                override fun read(): Int = -1
                override fun read(b: ByteArray, off: Int, len: Int): Int = count
            }
            reject { readBoundedConnect(input, 1, 8) }
        }
    }
    test("compass freshness uses exact monotonic age, not the wall-clock UI tick") {
        check(searchHeadingMillisUntilHidden(10_010, 10_010) == 2_001L)
        check(searchHeadingMillisUntilHidden(10_010, 12_009) == 2L)
        check(searchHeadingMillisUntilHidden(10_010, 12_010) == 1L)
        check(searchHeadingMillisUntilHidden(10_010, 12_011) == null)
        check(searchHeadingMillisUntilHidden(10_010, 12_500) == null)
        check(searchHeadingMillisUntilHidden(10_010, 10_009) == null)
        check(searchHeadingMillisUntilHidden(-1, 0) == null)
    }
    test("compass timer rechecks the newest reading instead of hiding it at the older deadline") {
        val first = 10_010L
        val replacement = 11_900L
        val firstDeadline = first + requireNotNull(searchHeadingMillisUntilHidden(first, first))
        check(searchHeadingMillisUntilHidden(first, firstDeadline) == null)
        check(searchHeadingMillisUntilHidden(replacement, firstDeadline) == 1_890L)
        check(searchHeadingMillisUntilHidden(replacement, 13_901L) == null)
    }
    println("$passed checks passed")
}
