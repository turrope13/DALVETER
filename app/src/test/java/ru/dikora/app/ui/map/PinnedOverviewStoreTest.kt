package ru.dikora.app.ui.map

import android.app.Application
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.io.SequenceInputStream
import java.nio.file.Files
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** Uses only the preexisting exact C007 test resources; the APK has no new asset. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class PinnedOverviewStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private fun cache() = folder.newFolder().canonicalFile
    private fun dir(cache: File) = File(cache, PINNED_OVERVIEW_DIRECTORY)
    private fun source(): InputStream {
        val inputs = mutableListOf<InputStream>()
        try {
            for (i in 0..5) inputs += requireNotNull(javaClass.getResourceAsStream("/c005/C004-overview.part-${i.toString().padStart(2, '0')}"))
            return SequenceInputStream(Collections.enumeration(inputs))
        } catch (error: Throwable) {
            inputs.forEach { runCatching { it.close() } }; throw error
        }
    }
    private fun assertOnlyLock(cache: File) {
        val files = dir(cache).listFiles().orEmpty()
        assertEquals(listOf("session.lock"), files.map { it.name })
        assertTrue(Files.isRegularFile(files.single().toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS))
    }
    private val firstTile get() = OnlineTileCoordinates(0, 0, 0)

    @Test fun exactPinnedRealSqliteReturnsBoundedTileBytesAndRejectsEscapedClosedSession() = runBlocking {
        val cache = cache()
        var escaped: PinnedOverviewSession? = null
        val size = PinnedOverviewStore(cache, ::source).withSession { session ->
            escaped = session
            assertEquals((0..5).toList(), session.levels)
            assertTrue(session.credit.contains("Natural Earth", ignoreCase = true))
            val bytes = session.readTile(firstTile)
            assertTrue(bytes.size in 1..15157)
            // Same exact z0 fixture bytes already decoded by C005's native graphics test.
            assertEquals("38c4d9883f9bfb189070bd4bf3f8fb73b83e7eeeaecf1067add1902523528ee4",
                java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {
                    (it.toInt() and 255).toString(16).padStart(2, '0')
                })
            val image = decodeRasterTile(bytes)
            try { assertEquals(256, image.width); assertEquals(256, image.height) } finally { image.recycle() }
            assertTrue(runCatching { session.readTile(OnlineTileCoordinates(6, 0, 0)) }.exceptionOrNull() is OnlineTileMissingException)
            bytes.size
        }
        assertTrue(size > 0)
        assertOnlyLock(cache)
        assertTrue(runCatching { requireNotNull(escaped).readTile(firstTile) }.exceptionOrNull() is CancellationException)
        // Reopening acquires the same stable lock inode and reads the actual file again.
        PinnedOverviewStore(cache, ::source).withSession { assertEquals(size, it.readTile(firstTile).size) }
        assertOnlyLock(cache)
    }

    @Test fun truncatedOversizedAndWrongDigestInputsCloseSourceAndReleaseOwnedCopy() = runBlocking {
        val cache = cache()
        val altered = source().use { it.readBytes() }.also { bytes -> bytes[bytes.lastIndex] = (bytes.last().toInt() xor 1).toByte() }
        assertEquals(PINNED_OVERVIEW_SIZE, altered.size.toLong())
        val factories = listOf<() -> InputStream>(
            { ByteArrayInputStream(byteArrayOf(1, 2, 3)) },
            { SequenceInputStream(source(), ByteArrayInputStream(byteArrayOf(7))) },
            { ByteArrayInputStream(altered) },
        )
        val closed = AtomicInteger()
        for (factory in factories) {
            val result = runCatching {
                PinnedOverviewStore(cache, { object : FilterInputStream(factory()) {
                    override fun close() { try { super.close() } finally { closed.incrementAndGet() } }
                } }).withSession { error("Corrupt input must not publish a session") }
            }
            assertTrue(result.isFailure)
            assertOnlyLock(cache)
        }
        assertEquals(3, closed.get())
        PinnedOverviewStore(cache, ::source).withSession { assertTrue(it.readTile(firstTile).isNotEmpty()) }
        assertOnlyLock(cache)
    }

    @Test fun fixedPathAndSymlinkConflictsFailBeforeInputAndNeverDeleteForeignFiles() = runBlocking {
        val cache = cache()
        val directory = dir(cache).also { assertTrue(it.mkdir()) }
        val foreign = File(cache, "outside").also { it.writeText("foreign") }
        val sourceCalls = AtomicInteger()
        val store = PinnedOverviewStore(cache, { sourceCalls.incrementAndGet(); source() })
        val lock = File(directory, "session.lock")
        Files.createSymbolicLink(lock.toPath(), foreign.toPath())
        assertTrue(runCatching { store.withSession { error("unexpected") } }.isFailure)
        assertTrue(Files.isSymbolicLink(lock.toPath())); assertEquals("foreign", foreign.readText())
        Files.delete(lock.toPath())
        val part = File(directory, "overview.part").also { it.writeText("unowned") }
        assertTrue(runCatching { store.withSession { error("unexpected") } }.isFailure)
        assertEquals("unowned", part.readText()); assertEquals(0, sourceCalls.get())
        assertTrue(part.delete())
        val copy = File(directory, "overview.mbtiles")
        Files.createSymbolicLink(copy.toPath(), foreign.toPath())
        assertTrue(runCatching { store.withSession { error("unexpected") } }.isFailure)
        assertTrue(Files.isSymbolicLink(copy.toPath())); assertEquals("foreign", foreign.readText())
        assertEquals(0, sourceCalls.get())
        Files.delete(copy.toPath())
        val claim = File(directory, "session.claim").also { it.writeText("foreign claim") }
        assertTrue(runCatching { store.withSession { error("unexpected") } }.isFailure)
        assertEquals("foreign claim", claim.readText()); assertEquals(0, sourceCalls.get())
        assertTrue(claim.delete())
        assertOnlyLock(cache)
    }

    @Test fun directoryFileLockRejectsSameCacheButAllowsIndependentCacheAndReopens() = runBlocking {
        val a = cache(); val b = cache(); val opens = AtomicInteger()
        val first = PinnedOverviewStore(a, { opens.incrementAndGet(); source() })
        first.withSession { session ->
            assertTrue(runCatching { first.withSession { error("concurrent owner") } }.isFailure)
            assertEquals(1, opens.get())
            assertTrue(session.readTile(firstTile).isNotEmpty())
            PinnedOverviewStore(b, ::source).withSession { assertTrue(it.readTile(firstTile).isNotEmpty()) }
            assertOnlyLock(b)
            assertTrue(session.readTile(firstTile).isNotEmpty())
        }
        assertOnlyLock(a)
        first.withSession { assertTrue(it.readTile(firstTile).isNotEmpty()) }
        assertEquals(2, opens.get()); assertOnlyLock(a)
    }

    @Test fun closeDrainsAdmittedReadRejectsQueuedAndLateReadsEvenWhenCloseCallerCancelled() = runBlocking {
        val cache = cache()
        val entered = CompletableDeferred<Unit>(); val release = CompletableDeferred<Unit>()
        val admissions = AtomicInteger()
        val store = PinnedOverviewStore(cache, ::source) {
            admissions.incrementAndGet(); entered.complete(Unit); release.await()
        }
        store.withSession { session ->
            coroutineScope {
                val active = async(Dispatchers.Default) { session.readTile(firstTile) }
                try {
                    withTimeout(10_000) { entered.await() }
                    val queued = async(start = CoroutineStart.UNDISPATCHED) { runCatching { session.readTile(firstTile) } }
                    val closer = launch(start = CoroutineStart.UNDISPATCHED) { session.close() }
                    assertFalse(closer.isCompleted)
                    assertTrue(runCatching { session.readTile(firstTile) }.exceptionOrNull() is CancellationException)
                    assertEquals(1, admissions.get())
                    closer.cancel()
                    release.complete(Unit)
                    assertTrue(withTimeout(10_000) { active.await() }.isNotEmpty())
                    assertTrue(withTimeout(10_000) { queued.await() }.exceptionOrNull() is CancellationException)
                    withTimeout(10_000) { closer.join() }
                    assertEquals(1, admissions.get())
                    assertOnlyLock(cache)
                } finally { release.complete(Unit) }
            }
        }
        assertOnlyLock(cache)
    }

    @Test fun cancellationDuringCopyNeverPublishesAndReleasesFileLock() = runBlocking {
        val cache = cache()
        val entered = CountDownLatch(1); val release = CountDownLatch(1)
        val published = AtomicInteger(); val closed = AtomicInteger()
        val store = PinnedOverviewStore(cache, { object : FilterInputStream(source()) {
            private var first = true
            override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
                if (first) { first = false; entered.countDown(); check(release.await(15, TimeUnit.SECONDS)) }
                return super.read(bytes, offset, length)
            }
            override fun close() { try { super.close() } finally { closed.incrementAndGet() } }
        } })
        val worker = launch(Dispatchers.Default) { store.withSession { published.incrementAndGet() } }
        try {
            assertTrue(withContext(Dispatchers.IO) { entered.await(10, TimeUnit.SECONDS) })
            worker.cancel(); release.countDown()
            withTimeout(15_000) { worker.join() }
            assertEquals(0, published.get()); assertEquals(1, closed.get()); assertOnlyLock(cache)
        } finally { release.countDown(); worker.cancelAndJoin() }
        PinnedOverviewStore(cache, ::source).withSession { assertTrue(it.readTile(firstTile).isNotEmpty()) }
        assertOnlyLock(cache)
    }

    @Test fun replacedPartIsNotDeletedAsOwnedOnClose() = runBlocking {
        val cache = cache()
        val directory = dir(cache)
        val part = File(directory, "overview.part")
        val moved = File(directory, "foreign-renamed")
        val outcome = runCatching {
            PinnedOverviewStore(cache, ::source).withSession { session ->
                assertTrue(session.readTile(firstTile).isNotEmpty())
                Files.move(part.toPath(), moved.toPath())
                part.writeText("unowned replacement")
            }
        }
        assertTrue(outcome.isFailure)
        assertEquals("unowned replacement", part.readText())
        assertEquals(PINNED_OVERVIEW_SIZE, moved.length())
        assertFalse(File(directory, "overview.mbtiles").exists())
        assertTrue(part.delete()); assertTrue(moved.delete()); assertOnlyLock(cache)
    }
}
