import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.*
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import java.io.File
import java.nio.file.Files
import java.util.UUID

fun main() {
    var passed = 0
    fun test(name: String, block: () -> Unit) { block(); passed++; println("PASS $name") }
    fun withStore(block: (File, PersonalTrackStore, String) -> Unit) {
        val dir = Files.createTempDirectory("dalveter-session-test").toFile()
        try { block(dir, PersonalTrackStore(dir), UUID.randomUUID().toString()) } finally { dir.deleteRecursively() }
    }
    fun PersonalTrackSession.add(i: Int) = observe(PersonalTrackFix(PlaceCoordinates(55.0,37.0+i*0.001),i*5_000_000_000L,5f),i*5_000_000_000L)
    test("start and first point durable") { withStore { _,s,id -> val a=PersonalTrackSession.start(s,id);check(s.load(id)!!.snapshot.pointCount==0);check(a.add(0)==PersonalTrackDecision.RECORDED);check(s.load(id)!!.snapshot.pointCount==1 && a.status().savedPointCount==1) } }
    test("batch and explicit checkpoint") { withStore { _,s,id -> val a=PersonalTrackSession.start(s,id);repeat(10){a.add(it)};check(a.status().snapshot.pointCount==10 && a.status().savedPointCount==1);a.add(10);check(s.load(id)!!.snapshot.pointCount==11);a.add(11);a.checkpoint();check(s.load(id)!!.snapshot.pointCount==12) } }
    test("pause resume preserve break and flush") { withStore { _,s,id -> val a=PersonalTrackSession.start(s,id);a.add(0);a.add(1);a.pause();check(s.load(id)!!.snapshot.paused && s.load(id)!!.snapshot.pointCount==2);check(runCatching{a.add(2)}.isFailure);a.resume();a.add(3);a.finish();val b=s.load(id)!!.snapshot;check(b.paused && b.segments.map{it.size}==listOf(2,1) && a.status().state==PersonalTrackSessionState.FINISHED);check(runCatching{a.resume()}.isFailure) } }
    test("capacity finishes and flushes") { withStore { _,s,id -> val a=PersonalTrackSession.start(s,id,2);a.add(0);a.add(1);check(a.status().state==PersonalTrackSessionState.FINISHED && s.load(id)!!.snapshot.full && s.load(id)!!.snapshot.pointCount==2) } }
    test("existing session never implicitly resumed") { withStore { dir,s,id -> val a=PersonalTrackSession.start(s,id);a.add(0);val b=PersonalTrackStore(dir);check(b.load(id)!!.snapshot.pointCount==1);check(runCatching{PersonalTrackSession.start(b,id)}.isFailure) } }
    test("storage conflict halts recording and retains unsaved memory") { withStore { _,s,id -> val a=PersonalTrackSession.start(s,id);a.add(0);a.add(1);val b=s.load(id)!!;s.save(id,b.snapshot.copy(paused=true),b.revision);check(runCatching{a.checkpoint()}.isFailure);check(a.status().state==PersonalTrackSessionState.STORAGE_FAILED && a.status().snapshot.pointCount==2 && a.status().savedPointCount==1);check(runCatching{a.add(2)}.isFailure);check(s.load(id)!!.snapshot.pointCount==1) } }
    test("recover through new paused copy, never join across GPS gap") {
        withStore { dir, store, id ->
            val original = PersonalTrackSession.start(store, id)
            original.add(0)
            original.add(1)
            original.checkpoint()
            original.add(2) // Simulated process loss before next flush.
            val reopened = PersonalTrackStore(dir)
            val before = reopened.load(id)!!
            val copyId = UUID.randomUUID().toString()
            val copy = PersonalTrackSession.continueCopy(reopened, id, before.revision, copyId, 15_000_000_000L)
            check(copy.status().state == PersonalTrackSessionState.PAUSED)
            check(copy.status().savedPointCount == 2 && reopened.load(copyId)!!.snapshot.paused)
            check(runCatching { copy.add(4) }.isFailure)
            copy.resume()
            check(copy.add(2) == PersonalTrackDecision.REJECTED)
            check(copy.add(3) == PersonalTrackDecision.OUT_OF_ORDER)
            check(copy.add(40) == PersonalTrackDecision.RECORDED)
            val after = PersonalTrackStore(dir).load(copyId)!!.snapshot
            check(after.segments.map { it.size } == listOf(2, 1))
            check(after.estimatedMeters == before.snapshot.estimatedMeters)
            copy.add(41)
            copy.finish()
            check(reopened.load(copyId)!!.snapshot.estimatedMeters > after.estimatedMeters)
            check(reopened.load(id) == before)
        }
    }
    test("reject stale review, clock regression, ID collision and insufficient capacity") {
        withStore { _, store, id ->
            val a = PersonalTrackSession.start(store, id)
            val dest = UUID.randomUUID().toString()
            val empty = store.load(id)!!
            fun attempt(rev: String, time: Long, limit: Int = 10000) =
                runCatching { PersonalTrackSession.continueCopy(store, id, rev, dest, time, limit) }
            check(attempt(empty.revision, 0).isFailure)
            a.add(4)
            val live = store.load(id)!!
            check(attempt(empty.revision, Long.MAX_VALUE).isFailure)
            check(attempt(live.revision, 0).isFailure)
            check(attempt(live.revision, 25_000_000_000L, 1).isFailure)
            check(store.load(dest) == null)
            PersonalTrackSession.start(store, dest)
            check(attempt(live.revision, 25_000_000_000L).isFailure)
            check(store.load(dest) == empty && store.load(id) == live)
        }
    }
    test("full or corrupt source cannot be continued") {
        withStore { dir, store, id ->
            PersonalTrackSession.start(store, id, 1).add(0)
            val dest = UUID.randomUUID().toString()
            val revision = store.load(id)!!.revision
            repeat(2) { step ->
                if (step == 1) File(dir, "$id.dvt").appendBytes(byteArrayOf(0))
                check(runCatching { PersonalTrackSession.continueCopy(store, id, revision, dest, 1) }.isFailure)
                check(store.load(dest) == null)
            }
        }
    }
    test("transient storage failure is terminal even after storage returns") {
        withStore { dir, store, id ->
            val session = PersonalTrackSession.start(store, id)
            session.add(0)
            session.add(1)
            val durable = store.load(id)!!
            val lockFile = File(dir, ".track.lock")
            check(lockFile.delete() && lockFile.mkdir())
            try {
                check(runCatching { session.checkpoint() }.isFailure)
                check(session.status().state == PersonalTrackSessionState.STORAGE_FAILED)
                check(session.status().savedPointCount == 1)
            } finally { check(lockFile.delete()) }
            check(store.load(id) == durable)
            check(runCatching { session.finish() }.isFailure)
            check(session.status().state == PersonalTrackSessionState.STORAGE_FAILED)
            check(store.load(id) == durable)
        }
    }
    test("durable observation reports confirmed points after each fix") {
        withStore { _, store, id ->
            val session = PersonalTrackSession.start(store, id, 3)
            fun durable(i: Int, lon: Double) = session.observeAndCheckpoint(
                PersonalTrackFix(PlaceCoordinates(55.0, lon), i*5_000_000_000L, 5f), i*5_000_000_000L)
            check(durable(0, 37.0).savedPointCount == 1)
            val second = durable(1, 37.001)
            check(second.savedPointCount == 2 && second.snapshot.pointCount == 2)
            check(store.load(id)!!.snapshot.pointCount == 2)
            check(durable(2, 37.001).savedPointCount == 2)
            val last = durable(3, 37.002)
            check(last.savedPointCount == 3 && last.state == PersonalTrackSessionState.FINISHED)
        }
    }
    test("durable observation throws on checkpoint failure and preserves last saved count") {
        withStore { dir, store, id ->
            val session = PersonalTrackSession.start(store, id)
            session.add(0)
            val before = store.load(id)!!
            val lock = File(dir, ".track.lock")
            check(lock.delete() && lock.mkdir())
            try {
                check(runCatching { session.observeAndCheckpoint(PersonalTrackFix(PlaceCoordinates(55.0,37.001),5_000_000_000L,5f),5_000_000_000L) }.isFailure)
                check(session.status().state == PersonalTrackSessionState.STORAGE_FAILED && session.status().savedPointCount == 1)
            } finally { check(lock.delete()) }
            check(store.load(id) == before)
        }
    }
    test("exclusive restore blocks session creation and reviewed continuation") {
        withStore { dir, store, id ->
            val session = PersonalTrackSession.start(store, id)
            session.add(0)
            val saved = store.load(id)!!
            val copyId = UUID.randomUUID().toString()
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
                check(runCatching { PersonalTrackSession.start(store, copyId) }.isFailure)
                check(runCatching { PersonalTrackSession.continueCopy(store, id, saved.revision, copyId, 1) }.isFailure)
                check(!File(dir, "$copyId.dvt").exists())
            }
            check(store.load(id) == saved)
            check(PersonalTrackSession.continueCopy(store, id, saved.revision, copyId, 1).status().savedPointCount == 1)
        }
    }
    test("blocked checkpoint retains durable track and stops recording") {
        withStore { _, store, id ->
            val session = PersonalTrackSession.start(store, id)
            session.add(0); session.add(1)
            val before = store.load(id)!!
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
                check(runCatching { session.checkpoint() }.isFailure)
                check(session.status().state == PersonalTrackSessionState.STORAGE_FAILED)
                check(session.status().savedPointCount == 1 && session.status().snapshot.pointCount == 2)
            }
            check(store.load(id) == before)
        }
    }
    test("foreground recording lease spans GPS gaps and final checkpoint") {
        withStore { _, store, id ->
            val lease = requireNotNull(PersonalTrackSession.tryAcquireRecordingLease())
            lease.use {
                check(LocalRestoreWriteBarrier.instance.tryExclusive() == null)
                val session = PersonalTrackSession.start(store, id)
                session.add(0)
                session.markGap()
                check(LocalRestoreWriteBarrier.instance.tryExclusive() == null)
                session.finish()
                check(LocalRestoreWriteBarrier.instance.tryExclusive() == null)
            }
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
                check(PersonalTrackSession.tryAcquireRecordingLease() == null)
            }
            check(store.load(id)!!.snapshot.paused)
        }
    }
    test("resume checkpoint before GPS fix preserves durable pause across reopen") {
        withStore { dir, store, id ->
            val session = PersonalTrackSession.start(store, id)
            session.add(0); session.add(1); session.pause()
            val saved = store.load(id)!!
            session.resume()
            check(session.status().state == PersonalTrackSessionState.ACTIVE && !session.status().snapshot.paused)
            repeat(3) { session.checkpoint() }
            val reopened = PersonalTrackStore(dir)
            check(reopened.load(id) == saved && saved.snapshot.paused)
            session.add(40)
            val resumed = reopened.load(id)!!.snapshot
            check(!resumed.paused && resumed.segments.map { it.size } == listOf(2, 1))
            check(resumed.estimatedMeters == saved.snapshot.estimatedMeters)
            session.add(41); session.finish()
            check(reopened.load(id)!!.snapshot.segments.map { it.size } == listOf(2, 2))
        }
    }
    test("resume before fix detects stale disk and halts recording") {
        withStore { _, store, id ->
            val session = PersonalTrackSession.start(store, id)
            session.add(0); session.pause()
            val saved = store.load(id)!!
            val external = saved.snapshot.copy(full = true)
            val newer = store.save(id, external, saved.revision)
            check(runCatching { session.resume() }.isFailure)
            check(session.status().state == PersonalTrackSessionState.STORAGE_FAILED && store.load(id) == newer)
        }
    }
    println("Personal track session: $passed scenarios passed")
}
