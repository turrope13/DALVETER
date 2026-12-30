package ru.dikora.app.ui.map

import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

// Test-only candidate. The actual production map/reader and network policies are untouched.
private class OverviewReadGateFixture {
    private val closing = AtomicBoolean(false)
    private val mutex = Mutex()
    private val outcome = CompletableDeferred<Result<Unit>>()

    suspend fun <T> read(action: suspend () -> T): T = mutex.withLock {
        currentCoroutineContext().ensureActive()
        if (closing.get()) throw CancellationException("Overview session closed")
        action()
    }

    suspend fun close(action: () -> Unit) {
        val owner = closing.compareAndSet(false, true)
        withContext(NonCancellable + Dispatchers.IO) {
            if (owner) outcome.complete(runCatching { mutex.withLock { action() } })
            outcome.await().getOrThrow()
        }
    }
}

class C006OverviewSessionLifecycleTest {
    @Test fun activeReadDrainsBeforeOneCloseAndLateReadDenied() = runBlocking {
        val gate = OverviewReadGateFixture()
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val calls = AtomicInteger()
        val lateCalls = AtomicInteger()
        val reading = async { gate.read { entered.complete(Unit); release.await(); 42 } }
        try {
            withTimeout(5000) { entered.await() }
            val close1 = async(start = CoroutineStart.UNDISPATCHED) { gate.close { calls.incrementAndGet() } }
            val close2 = async(start = CoroutineStart.UNDISPATCHED) { gate.close { calls.incrementAndGet() } }
            val late = async(start = CoroutineStart.UNDISPATCHED) { runCatching { gate.read { lateCalls.incrementAndGet() } } }
            assertFalse(close1.isCompleted)
            assertEquals(0, calls.get())
            release.complete(Unit)
            withTimeout(5000) {
                assertEquals(42, reading.await())
                close1.await(); close2.await()
                assertTrue(late.await().exceptionOrNull() is CancellationException)
            }
            assertEquals(1, calls.get())
            assertEquals(0, lateCalls.get())
            assertTrue(runCatching { gate.read { error("must not run") } }.exceptionOrNull() is CancellationException)
        } finally { release.complete(Unit) }
    }

    @Test fun cancellationDoesNotCloseUnderNonCooperativeIo() = runBlocking {
        val gate = OverviewReadGateFixture()
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val closed = AtomicInteger()
        val reading = launch {
            gate.read { withContext(Dispatchers.IO) { entered.countDown(); check(release.await(10, TimeUnit.SECONDS)) } }
        }
        try {
            assertTrue(withContext(Dispatchers.IO) { entered.await(5, TimeUnit.SECONDS) })
            reading.cancel()
            val closing = async(start = CoroutineStart.UNDISPATCHED) { gate.close { closed.incrementAndGet() } }
            assertEquals(0, closed.get())
            assertFalse(closing.isCompleted)
            release.countDown()
            withTimeout(5000) { reading.join(); closing.await() }
            assertEquals(1, closed.get())
        } finally { release.countDown() }
    }

    @Test fun closeFailureIsStickyAndNoReadReopens() = runBlocking {
        val gate = OverviewReadGateFixture()
        val problem = IllegalStateException("synthetic close failure")
        val first = runCatching { gate.close { throw problem } }.exceptionOrNull()
        val repeated = AtomicInteger()
        val second = runCatching { gate.close { repeated.incrementAndGet() } }.exceptionOrNull()
        assertTrue(first is IllegalStateException)
        assertTrue(second is IllegalStateException)
        assertEquals(problem.message, first?.message)
        assertEquals(problem.message, second?.message)
        assertEquals(0, repeated.get())
        assertTrue(runCatching { gate.read { error("must not read") } }.exceptionOrNull() is CancellationException)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class C006OverviewActualReaderLifecycleTest {
    @get:Rule val folder = TemporaryFolder()

    private fun openReadOnly(): SQLiteDatabase {
        val file = folder.newFile()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE metadata(name TEXT, value TEXT)")
            db.execSQL("INSERT INTO metadata VALUES('format','png'), ('scheme','tms')")
            db.execSQL("CREATE TABLE tiles(zoom_level INTEGER, tile_column INTEGER, tile_row INTEGER, tile_data BLOB)")
            db.execSQL("INSERT INTO tiles VALUES(3,5,1,X'89504E47')")
        }
        return SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)
    }

    @Test fun gatedRealReadOnlyReaderDrainsActiveReadAndClosesExactlyOnce() = runBlocking {
        val db = openReadOnly()
        val reader = MbTilesReader(db)
        val gate = OverviewReadGateFixture()
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val closeCalls = AtomicInteger()
        val lateCalls = AtomicInteger()
        val reading = async { gate.read { entered.complete(Unit); release.await(); reader.load(reader.initial) } }
        try {
            withTimeout(5000) { entered.await() }
            val closer = async(start = CoroutineStart.UNDISPATCHED) {
                gate.close { closeCalls.incrementAndGet(); db.close(); check(!db.isOpen) }
            }
            val late = async(start = CoroutineStart.UNDISPATCHED) {
                runCatching { gate.read { lateCalls.incrementAndGet(); reader.load(reader.initial) } }
            }
            assertTrue(db.isOpen)
            assertFalse(closer.isCompleted)
            release.complete(Unit)
            withTimeout(5000) {
                assertArrayEquals(byteArrayOf(0x89.toByte(),80,78,71), reading.await())
                closer.await()
                assertTrue(late.await().exceptionOrNull() is CancellationException)
            }
            gate.close { error("must not close twice") }
            assertFalse(db.isOpen)
            assertEquals(1, closeCalls.get())
            assertEquals(0, lateCalls.get())
        } finally {
            release.complete(Unit)
            withContext(NonCancellable) {
                gate.close { if (db.isOpen) db.close() }
            }
        }
    }

    @Test fun closedLegacyReaderReferenceCannotReadAfterDatabaseClose() = runBlocking {
        val db = openReadOnly()
        val reader = MbTilesReader(db)
        try {
            assertArrayEquals(byteArrayOf(0x89.toByte(),80,78,71), reader.load(reader.initial))
            db.close()
            assertFalse(db.isOpen)
            // This establishes stale-reference behavior, not a production race occurrence.
            assertTrue(runCatching { reader.load(reader.initial) }.isFailure)
        } finally { if (db.isOpen) db.close() }
    }
}
