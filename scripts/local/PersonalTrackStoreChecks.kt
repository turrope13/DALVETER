import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.*
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import java.io.File
import java.nio.file.Files
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger

fun main() {
    var passed = 0
    fun test(name: String, block: () -> Unit) { block(); passed++; println("PASS $name") }
    fun p(t: Long, lon: Double = 37.0, lat: Double = 55.0, acc: Float = 5f) = PersonalTrackFix(PlaceCoordinates(lat, lon), t, acc)
    fun snap(vararg seg: List<PersonalTrackFix>) = PersonalTrackSnapshot(seg.toList(), seg.sumOf { it.size }, 0.0, false, false)
    fun bad(block: () -> Unit) { check(runCatching(block).isFailure) }
    fun withStore(block: (File, PersonalTrackStore, String) -> Unit) {
        val dir = Files.createTempDirectory("dalveter-track-test").toFile()
        try { block(dir, PersonalTrackStore(dir), UUID.randomUUID().toString()) } finally { dir.deleteRecursively() }
    }
    val base = snap(listOf(p(0), p(5, 37.01)), listOf(p(9, 38.0)))
    val extended = snap(base.segments[0], base.segments[1] + p(10, 38.01))
    test("empty snapshot") { val x = PersonalTrackCodec.decode(PersonalTrackCodec.encode(snap())); check(x.snapshot.pointCount == 0 && x.revision.length == 64) }
    test("segments and distances") { val x = PersonalTrackCodec.decode(PersonalTrackCodec.encode(base)); check(x.snapshot.segments == base.segments && x.snapshot.pointCount == 3); check(x.snapshot.estimatedMeters == OfflineGeodesy.leg(p(0).coordinates,p(5,37.01).coordinates)!!.meters) }
    test("flags and stable revision") { val x = base.copy(paused=true,full=true); val a=PersonalTrackCodec.decode(PersonalTrackCodec.encode(x));check(a.snapshot.paused && a.snapshot.full && a.revision==PersonalTrackCodec.decode(PersonalTrackCodec.encode(x)).revision) }
    test("count and structure validation") { bad { PersonalTrackCodec.encode(base.copy(pointCount=4)) }; bad { PersonalTrackCodec.encode(snap(emptyList(),listOf(p(0)))) }; bad { PersonalTrackCodec.encode(snap(List(10001){p(it.toLong())})) } }
    test("invalid fixes and times") { for (x in listOf(snap(listOf(p(-1))),snap(listOf(p(1),p(1))),snap(listOf(p(2)),listOf(p(1))),snap(listOf(p(1,lat=91.0))),snap(listOf(p(1,acc=Float.NaN))))) bad { PersonalTrackCodec.encode(x) } }
    test("tamper and truncation") { val b=PersonalTrackCodec.encode(base); for(i in b.indices) { val c=b.copyOf(); c[i]=(c[i].toInt() xor 1).toByte();bad { PersonalTrackCodec.decode(c) } };bad { PersonalTrackCodec.decode(b.copyOf(b.size-1)) };bad { PersonalTrackCodec.decode(b+0.toByte()) } }
    test("maximum segmented track") { val x=snap(*Array(10000){listOf(p(it.toLong()))});val b=PersonalTrackCodec.encode(x);check(b.size<=PersonalTrackCodec.MAX_BYTES && PersonalTrackCodec.decode(b).snapshot.pointCount==10000) }
    test("create reopen and append") { withStore { dir,s,id -> check(s.load(id)==null);val a=s.save(id,base,null);val b=PersonalTrackStore(dir).save(id,extended,a.revision);check(s.load(id)==b && b.snapshot.pointCount==4 && a.revision!=b.revision) } }
    test("stale revision and point loss refused") { withStore { _,s,id -> val a=s.save(id,base,null);bad{s.save(id,extended,null)};bad{s.save(id,extended,"stale")};bad{s.save(id,snap(listOf(p(0))),a.revision)};bad{s.save(id,snap(listOf(p(0),p(5,37.01),p(9,38.0))),a.revision)};check(s.load(id)==a) } }
    test("damaged record is preserved") { withStore { dir,s,id -> s.save(id,base,null);val f=File(dir,"$id.dvt");val bytes=f.readBytes();bytes[0]=0;f.writeBytes(bytes);bad{s.load(id)};bad{s.save(id,base,null)};check(f.readBytes().contentEquals(bytes)) } }
    test("invalid identifier and symlink") { withStore { dir,s,id -> bad{s.load("../outside")};val other=File(dir,"other");other.writeText("sentinel");Files.createSymbolicLink(File(dir,"$id.dvt").toPath(),other.toPath());bad{s.save(id,base,null)};check(other.readText()=="sentinel") } }
    test("full session cannot grow or clear full") { withStore { _,s,id -> val a=s.save(id,base.copy(full=true),null);bad{s.save(id,extended.copy(full=true),a.revision)};bad{s.save(id,base,a.revision)};check(s.load(id)==a) } }
    test("concurrent same revision only one wins") { withStore { dir,s,id -> val a=s.save(id,base,null);val start=CountDownLatch(1);val wins=AtomicInteger();val rows=listOf(extended, snap(base.segments[0],base.segments[1]+p(11,38.02)));val threads=rows.map { row -> Thread { start.await();if(runCatching{PersonalTrackStore(dir).save(id,row,a.revision)}.isSuccess)wins.incrementAndGet() }.apply{start()} };start.countDown();threads.forEach{it.join()};check(wins.get()==1 && s.load(id)!!.snapshot.pointCount==4);check(dir.list()!!.none{it.endsWith(".tmp")}) } }
    test("interrupted temporary writes never replace committed records") {
        withStore { dir,store,id ->
            val old=store.save(id,base,null)
            val committed=File(dir,"$id.dvt");val original=committed.readBytes()
            val partial=File(dir,".track-interrupted.tmp").apply{writeBytes(byteArrayOf(1,2,3))}
            val complete=File(dir,".track-uncommitted.tmp").apply{writeBytes(PersonalTrackCodec.encode(extended))}
            val reopened=PersonalTrackStore(dir)
            check(reopened.load(id)==old && committed.readBytes().contentEquals(original))
            check(reopened.save(id,extended,old.revision).snapshot.pointCount==4)
            check(partial.readBytes().contentEquals(byteArrayOf(1,2,3)) && complete.readBytes().contentEquals(PersonalTrackCodec.encode(extended)))
        }
    }
    test("stable ID selection despite insertion and reorder") {
        val a=PersonalTrackEntry("a",100); val b=PersonalTrackEntry("b",200); val c=PersonalTrackEntry("c",300)
        check(selectPersonalTrackId(listOf(b,a),null)=="b")
        check(selectPersonalTrackId(listOf(c,b,a),"a")=="a")
        check(selectPersonalTrackId(listOf(a,c,b),"a")=="a")
        check(selectPersonalTrackId(listOf(c,b),"a")=="c")
        check(selectPersonalTrackId(emptyList(),"a")==null)
    }
    test("inventory deterministic order ignores links and temp files") {
        withStore { dir,s,id ->
            val other=UUID.randomUUID().toString();s.save(id,base,null);s.save(other,base,null)
            for (key in listOf(id,other)) Files.setLastModifiedTime(File(dir,"$key.dvt").toPath(),java.nio.file.attribute.FileTime.fromMillis(1000))
            val invalid=File(dir,"bad.dvt").apply{writeText("bad")}
            val link=UUID.randomUUID().toString();Files.createSymbolicLink(File(dir,"$link.dvt").toPath(),invalid.toPath())
            File(dir,".track-partial.tmp").writeText("partial")
            check(s.list().map{it.id}==listOf(id,other).sorted())
        }
    }
    test("damaged record remains visible and cannot be deleted as reviewed") {
        withStore { dir,s,id ->
            val old=s.save(id,base,null);val f=File(dir,"$id.dvt");f.writeBytes(byteArrayOf(0,1,2))
            check(s.list().single().id==id);bad{s.deleteReviewed(id,old.revision)};check(f.readBytes().contentEquals(byteArrayOf(0,1,2)))
        }
    }
    test("delete only matching reviewed ID and revision") {
        withStore { dir,s,id ->
            val a=s.save(id,base,null);val other=UUID.randomUUID().toString();val b=s.save(other,base,null)
            val gpx=File(dir,"export.gpx").apply{writeText("external copy")}
            bad{s.deleteReviewed(id,"stale")};check(s.load(id)==a)
            s.deleteReviewed(id,a.revision);check(s.load(id)==null && s.load(other)==b && gpx.readText()=="external copy")
            bad{s.deleteReviewed(id,a.revision)};bad{s.deleteReviewed("../export",a.revision)}
        }
    }
    test("changed track cannot be deleted with old confirmation") {
        withStore { _,s,id -> val old=s.save(id,base,null);val newer=s.save(id,extended,old.revision)
            bad{s.deleteReviewed(id,old.revision)};check(s.load(id)==newer)
        }
    }
    test("concurrent append and reviewed deletion only one wins") {
        withStore { dir,s,id ->
            val old=s.save(id,base,null);val start=CountDownLatch(1);val wins=AtomicInteger()
            val a=Thread{start.await();if(runCatching{PersonalTrackStore(dir).save(id,extended,old.revision)}.isSuccess)wins.incrementAndGet()}
            val b=Thread{start.await();if(runCatching{PersonalTrackStore(dir).deleteReviewed(id,old.revision)}.isSuccess)wins.incrementAndGet()}
            a.start();b.start();start.countDown();a.join();b.join()
            check(wins.get()==1);check(s.load(id)?.snapshot?.pointCount in listOf(null,4))
        }
    }
    test("inventory failure is not an empty list") {
        val path=Files.createTempFile("dalveter-not-directory", ".tmp").toFile()
        try { bad { PersonalTrackStore(path).list() } } finally { path.delete() }
    }
    test("DVT1 legacy fixture bytes and digest") {
        val body=java.io.ByteArrayOutputStream()
        java.io.DataOutputStream(body).use { out ->
            out.writeInt(0x44565431); out.writeInt(3); out.writeInt(2); out.writeByte(0); out.writeByte(0)
            for (segment in base.segments) { out.writeInt(segment.size); for (p in segment) {
                out.writeDouble(p.coordinates.latitude); out.writeDouble(p.coordinates.longitude); out.writeLong(p.elapsedNanos); out.writeFloat(p.accuracyMeters)
            } }
        }
        val legacy=body.toByteArray(); val bytes=legacy+java.security.MessageDigest.getInstance("SHA-256").digest(legacy)
        check(PersonalTrackCodec.encode(base).contentEquals(bytes))
        check(PersonalTrackCodec.decode(bytes).snapshot.segments==base.segments)
    }
    test("unchanged checkpoint preserves file and modification time") {
        withStore { dir,s,id ->
            val old=s.save(id,base,null); val path=File(dir,"$id.dvt").toPath()
            val original=Files.readAllBytes(path); val marker=java.nio.file.attribute.FileTime.fromMillis(1000)
            Files.setLastModifiedTime(path,marker)
            check(s.save(id,base,old.revision)==old)
            check(Files.getLastModifiedTime(path)==marker && Files.readAllBytes(path).contentEquals(original))
            // State-only changes must still be saved, not skipped.
            val paused=s.save(id,base.copy(paused=true),old.revision)
            check(paused.revision!=old.revision && s.load(id)==paused && Files.getLastModifiedTime(path)!=marker)
        }
    }
    test("unchanged checkpoint refuses stale or corrupted disk revision") {
        withStore { dir,s,id ->
            val old=s.save(id,base,null); val newer=s.save(id,extended,old.revision)
            bad { s.save(id,base,old.revision) }; check(s.load(id)==newer)
            val f=File(dir,"$id.dvt"); val bytes=f.readBytes().apply { this[0]=0 }; f.writeBytes(bytes)
            bad { s.save(id,extended,newer.revision) }; check(f.readBytes().contentEquals(bytes))
        }
    }
    test("dangling symbolic link is not an absent track") {
        withStore { dir,s,id ->
            val link=File(dir,"$id.dvt").toPath()
            val missing=File(dir,"missing-target").toPath()
            Files.createSymbolicLink(link,missing)
            bad { s.load(id) }; bad { s.save(id,base,null) }
            check(Files.isSymbolicLink(link) && Files.notExists(missing))
        }
    }
    test("non-regular track entry is rejected without replacing it") {
        withStore { dir,s,id ->
            val path=File(dir,"$id.dvt").apply { mkdir() }
            val sentinel=File(path,"keep").apply { writeText("keep") }
            bad { s.load(id) }; bad { s.save(id,base,null) }
            check(path.isDirectory && sentinel.readText()=="keep")
        }
    }
    test("oversized and truncated track files remain unchanged") {
        withStore { dir,s,id ->
            val path=File(dir,"$id.dvt")
            for (bytes in listOf(ByteArray(PersonalTrackCodec.MAX_BYTES+1), ByteArray(45))) {
                path.writeBytes(bytes)
                bad { s.load(id) }; bad { s.save(id,base,null) }
                check(path.readBytes().contentEquals(bytes))
            }
        }
    }
    test("exclusive restore rejects track reads and writes without creating directory") {
        withStore { dir, _, id ->
            val missing = File(dir, "not-created")
            val store = PersonalTrackStore(missing)
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
                bad { store.load(id) }; bad { store.list() }; bad { store.save(id, base, null) }
                bad { store.deleteReviewed(id, "unknown") }
                check(!missing.exists())
            }
            check(store.save(id, base, null).snapshot.pointCount == 3)
        }
    }
    test("exclusive restore preserves existing file and rejects new and stale writes") {
        withStore { dir, store, id ->
            val saved = store.save(id, base, null)
            val file = File(dir, "$id.dvt")
            val bytes = file.readBytes()
            val mtime = file.lastModified()
            val other = UUID.randomUUID().toString()
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
                bad { store.save(id, extended, saved.revision) }
                bad { store.save(id, base, saved.revision) }
                bad { store.deleteReviewed(id, saved.revision) }
                bad { store.save(other, base, null) }
                check(file.readBytes().contentEquals(bytes) && file.lastModified() == mtime)
                check(!File(dir, "$other.dvt").exists())
            }
            check(store.load(id) == saved)
        }
    }
    test("failed filesystem operation releases admission") {
        val path = Files.createTempFile("dalveter-track-block", ".tmp").toFile()
        try {
            bad { PersonalTrackStore(path).save(UUID.randomUUID().toString(), base, null) }
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).close()
        } finally { path.delete() }
    }
    test("nested writer admission remains held across track operations") {
        val barrier = LocalRestoreWriteBarrier.instance
        withStore { _, store, id ->
            requireNotNull(barrier.tryWriter()).use {
                val saved = store.save(id, base, null)
                check(barrier.state().writers == 1 && barrier.tryExclusive() == null)
                store.deleteReviewed(id, saved.revision)
                check(barrier.state().writers == 1)
            }
            requireNotNull(barrier.tryExclusive()).close()
        }
    }
    test("paused boundary cannot be cleared without a new segment") {
        withStore { dir, store, id ->
            val saved = store.save(id, base.copy(paused = true), null)
            val file = File(dir, "$id.dvt")
            val bytes = file.readBytes()
            val reopened = PersonalTrackStore(dir)
            bad { reopened.save(id, base, saved.revision) }
            bad { reopened.save(id, extended, saved.revision) }
            bad { reopened.save(id, extended.copy(paused = true), saved.revision) }
            check(reopened.load(id) == saved && file.readBytes().contentEquals(bytes))
        }
    }
    test("resume accepts separate segment and excludes paused travel") {
        withStore { dir, store, id ->
            val saved = store.save(id, base.copy(paused = true), null)
            val next = snap(*base.segments.toTypedArray(), listOf(p(20, 40.0), p(30, 40.01)))
            val resumed = PersonalTrackStore(dir).save(id, next, saved.revision)
            val expected = saved.snapshot.estimatedMeters + OfflineGeodesy.leg(p(20, 40.0).coordinates, p(30, 40.01).coordinates)!!.meters
            check(resumed.snapshot.segments == next.segments && !resumed.snapshot.paused)
            check(kotlin.math.abs(resumed.snapshot.estimatedMeters - expected) < 1e-8)
            val follow = snap(*base.segments.toTypedArray(), next.segments.last() + p(40, 40.02))
            check(store.save(id, follow, resumed.revision).snapshot.pointCount == 6)
        }
    }
    test("empty pause can resume and accept first segment") {
        withStore { _, store, id ->
            val saved = store.save(id, snap().copy(paused = true), null)
            val resumed = store.save(id, snap(), saved.revision)
            check(store.save(id, snap(listOf(p(1))), resumed.revision).snapshot.pointCount == 1)
        }
    }
    test("paused checkpoint is idempotent and preserves previous segments") {
        withStore { _, store, id ->
            val saved = store.save(id, base.copy(paused = true), null)
            check(store.save(id, saved.snapshot, saved.revision) == saved)
            val invalid = snap(base.segments[0] + p(7, 37.02), base.segments[1], listOf(p(20)))
            bad { store.save(id, invalid, saved.revision) }
            check(store.load(id) == saved)
        }
    }
    test("large inventory uses one metadata read per valid filename") {
        withStore { dir, _, _ ->
            val start = 1_700_000_000_000L
            val expected = (1L..500L).map { n ->
                val id = UUID(0L, n).toString()
                val marker = start + (n % 5) * 1000
                val file = File(dir, "$id.dvt").apply { writeText("damaged $n") }
                Files.setLastModifiedTime(file.toPath(), java.nio.file.attribute.FileTime.fromMillis(marker))
                PersonalTrackEntry(id, marker)
            }.sortedWith(compareByDescending<PersonalTrackEntry> { it.modified }.thenBy { it.id })
            File(dir, "invalid.dvt").writeText("skip")
            val target = File(dir, "outside-dvt-name").apply { writeText("target") }
            Files.createSymbolicLink(File(dir, "${UUID(0L, 501L)}.dvt").toPath(), target.toPath())
            var probes = 0
            val store = PersonalTrackStore(dir) { path ->
                probes++
                check(path.fileName.toString() != "invalid.dvt")
                Files.readAttributes(path, java.nio.file.attribute.BasicFileAttributes::class.java,
                    java.nio.file.LinkOption.NOFOLLOW_LINKS)
            }
            check(store.list() == expected)
            println("TRACK_INVENTORY regular=500 link=1 metadata_reads=$probes")
            check(probes == 501) { "valid regular records were queried twice" }
            check(target.readText() == "target")
        }
    }
    test("directory inventory skips a concurrent disappearance but surfaces unexpected metadata I/O") {
        withStore { dir, _, id ->
            val missing = File(dir, "$id.dvt").apply { writeText("durable") }
            val survivorId = UUID(0L, 113L).toString()
            File(dir, "$survivorId.dvt").writeText("keep")
            val disappeared = PersonalTrackStore(dir) { path ->
                if (path == missing.toPath()) throw java.nio.file.NoSuchFileException(path.toString())
                Files.readAttributes(path, java.nio.file.attribute.BasicFileAttributes::class.java,
                    java.nio.file.LinkOption.NOFOLLOW_LINKS)
            }
            check(disappeared.list().single().id == survivorId)
            val inaccessible = PersonalTrackStore(dir) { path ->
                throw java.nio.file.AccessDeniedException(path.toString())
            }
            check(runCatching { inaccessible.list() }.exceptionOrNull() is java.nio.file.AccessDeniedException)
            check(missing.readText() == "durable")
        }
    }
    println("Personal track store: $passed scenarios passed")
}
