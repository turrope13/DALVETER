package ru.dikora.app.ui.map

import android.app.Application
import android.content.res.AssetManager
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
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
import java.io.InputStream
import java.io.SequenceInputStream
import java.security.MessageDigest
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger

/** Closed edition admission and runner-only candidate asset. No production display or provider. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class PinnedReproducibleOverviewEditionTest {
    @get:Rule val folder = TemporaryFolder()
    private val old = PinnedOverviewEdition.C004_FIXTURE
    private val physical = PinnedOverviewEdition.PHYSICAL_110M_CANDIDATE
    private val tile = OnlineTileCoordinates(0, 0, 0)
    private val oldTileSha = "38c4d9883f9bfb189070bd4bf3f8fb73b83e7eeeaecf1067add1902523528ee4"
    private val newTileSha = "4d5c380e6ec6fb98e9ca3c37f59d52bd8149862054a32dd4cb8a0b1cec881fc4"
    private fun cache() = folder.newFolder().canonicalFile
    private fun sha(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {
        (it.toInt() and 255).toString(16).padStart(2, '0')
    }
    private fun source(edition: PinnedOverviewEdition): InputStream {
        val inputs = mutableListOf<InputStream>()
        val (prefix, count) = when (edition) {
            PinnedOverviewEdition.C004_FIXTURE -> "/c005/C004-overview.part-" to 6
            PinnedOverviewEdition.PHYSICAL_110M_CANDIDATE -> "/c008/general-world-110m-v1.part-" to 4
        }
        try {
            for (i in 0 until count) inputs += requireNotNull(javaClass.getResourceAsStream(prefix + i.toString().padStart(2, '0')))
            return SequenceInputStream(Collections.enumeration(inputs))
        } catch (error: Throwable) { inputs.forEach { runCatching { it.close() } }; throw error }
    }
    private fun store(cache: File, edition: PinnedOverviewEdition, input: () -> InputStream = { source(edition) }) =
        PinnedOverviewStore(cache, input, edition)
    private fun assertOnlyLock(cache: File, edition: PinnedOverviewEdition) {
        val directory = File(cache, edition.directory)
        assertEquals(listOf("session.lock"), directory.listFiles().orEmpty().map { it.name })
        assertTrue(java.nio.file.Files.isRegularFile(File(directory, "session.lock").toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS))
    }
    private fun provenance() = requireNotNull(javaClass.getResourceAsStream("/c008/general-world-110m-v1.provenance.json")).use { it.readBytes() }

    @Test fun exactNewEditionProvenanceAndTransportAreImmutable() {
        assertEquals(2, PinnedOverviewEdition.entries.size)
        assertEquals(PINNED_OVERVIEW_SIZE, old.size)
        assertEquals(PINNED_OVERVIEW_SHA256, old.sha256)
        assertEquals(15157, old.maxTileBytes)
        assertEquals(1_695_744L, physical.size)
        assertEquals("dc65f6353c8b18f3a1f36857329d3a6c722ef79559fbbadec14e88f32377ffee", physical.sha256)
        assertEquals(22224, physical.maxTileBytes)
        assertNotEquals(old.directory, physical.directory)
        assertNotEquals(old.expectedMetadata(), physical.expectedMetadata())
        val manifest = JSONObject(provenance().toString(Charsets.UTF_8))
        assertEquals(physical.size, manifest.getLong("bytes"))
        assertEquals(physical.sha256, manifest.getString("sha256"))
        assertEquals("1:110m", manifest.getString("source_scale"))
        assertEquals("Public domain (Natural Earth source data)", manifest.getString("license"))
        assertEquals("https://www.naturalearthdata.com/about/terms-of-use/", manifest.getString("terms_url"))
        assertEquals("none", manifest.getJSONObject("render").getString("font"))
        assertEquals("none", manifest.getJSONObject("render").getString("labels"))
        assertTrue(manifest.getString("status").contains("NOT_CONNECTED_TO_ANDROID_OR_UI"))
        val inputs = manifest.getJSONArray("inputs")
        assertEquals(3, inputs.length())
        assertEquals("4.1.0", inputs.getJSONObject(0).getString("version"))
        assertEquals("5.0.0", inputs.getJSONObject(1).getString("version"))
        assertEquals("5.1.2", inputs.getJSONObject(2).getString("version"))
        assertFalse(inputs.getJSONObject(2).getBoolean("used_in_world_raster"))
        assertEquals(newTileSha, manifest.getJSONObject("validation").getString("z0_sha256"))
        assertEquals(1365, manifest.getJSONObject("validation").getInt("decoded_png_count"))
        val all = source(physical).use { it.readBytes() }
        assertEquals(physical.size, all.size.toLong()); assertEquals(physical.sha256, sha(all))
    }

    @Test fun exactPhysicalEditionMetadataNativeDecoderAndClosedSession() = runBlocking {
        val cache = cache(); var escaped: PinnedOverviewSession? = null
        store(cache, physical).withSession { session ->
            escaped = session
            assertEquals(physical.attribution, session.credit)
            assertEquals((0..5).toList(), session.levels)
            val bytes = session.readTile(tile)
            assertEquals(physical.maxTileBytes, bytes.size)
            assertEquals(newTileSha, sha(bytes))
            val bitmap = decodeRasterTile(bytes)
            try { assertEquals(256, bitmap.width); assertEquals(256, bitmap.height) } finally { bitmap.recycle() }
            assertTrue(runCatching { session.readTile(OnlineTileCoordinates(6, 0, 0)) }.exceptionOrNull() is OnlineTileMissingException)
        }
        assertOnlyLock(cache, physical)
        assertFalse(File(cache, old.directory).exists())
        assertTrue(runCatching { requireNotNull(escaped).readTile(tile) }.exceptionOrNull() is CancellationException)
    }

    @Test fun bothCrossEditionInputsAndSameSizeMetadataMutationFailClosed() = runBlocking {
        val cache = cache(); var opened = 0
        assertTrue(runCatching { store(cache, old) { source(physical) }.withSession { opened++ } }.isFailure)
        assertTrue(runCatching { store(cache, physical) { source(old) }.withSession { opened++ } }.isFailure)
        val bytes = source(physical).use { it.readBytes() }
        val token = "Natural Earth".toByteArray(Charsets.UTF_8)
        val offset = (0..bytes.size-token.size).first { start -> token.indices.all { i -> bytes[start+i] == token[i] } }
        bytes[offset] = 'X'.code.toByte() // Same-length caption mutation; must not reach the reader.
        assertEquals(physical.size, bytes.size.toLong())
        assertNotEquals(physical.sha256, sha(bytes))
        assertTrue(runCatching { store(cache, physical) { ByteArrayInputStream(bytes) }.withSession { opened++ } }.isFailure)
        assertEquals(0, opened)
        assertOnlyLock(cache, old); assertOnlyLock(cache, physical)
        store(cache, physical).withSession { assertEquals(newTileSha, sha(it.readTile(tile))) }
        assertOnlyLock(cache, physical)
    }

    @Test fun samePrivateCacheHasIndependentEditionLocksAndNoCrossDeletion() = runBlocking {
        val cache = cache(); val oldOpens = AtomicInteger(); val newOpens = AtomicInteger()
        val oldStore = store(cache, old) { oldOpens.incrementAndGet(); source(old) }
        val newStore = store(cache, physical) { newOpens.incrementAndGet(); source(physical) }
        oldStore.withSession { oldSession ->
            newStore.withSession { newSession ->
                assertTrue(runCatching { oldStore.withSession { error("Duplicate owner") } }.isFailure)
                assertTrue(runCatching { newStore.withSession { error("Duplicate owner") } }.isFailure)
                assertEquals(1, oldOpens.get()); assertEquals(1, newOpens.get())
                assertEquals(oldTileSha, sha(oldSession.readTile(tile)))
                assertEquals(newTileSha, sha(newSession.readTile(tile)))
                assertEquals(old.attribution, oldSession.credit); assertEquals(physical.attribution, newSession.credit)
            }
            assertOnlyLock(cache, physical)
            assertTrue(File(File(cache, old.directory), "overview.mbtiles").isFile)
            assertEquals(oldTileSha, sha(oldSession.readTile(tile)))
        }
        assertOnlyLock(cache, old); assertOnlyLock(cache, physical)
    }

    @Test fun physicalEditionDrainsActiveAndRejectsLateReadsDuringClose() = runBlocking {
        val cache = cache(); val entered = CompletableDeferred<Unit>(); val release = CompletableDeferred<Unit>()
        val admitted = AtomicInteger()
        PinnedOverviewStore(cache, { source(physical) }, physical) {
            admitted.incrementAndGet(); entered.complete(Unit); release.await()
        }.withSession { session ->
            coroutineScope {
                val active = async(Dispatchers.Default) { sha(session.readTile(tile)) }
                try {
                    withTimeout(10_000) { entered.await() }
                    val queued = async(start = CoroutineStart.UNDISPATCHED) { runCatching { session.readTile(tile) } }
                    val closer = launch(start = CoroutineStart.UNDISPATCHED) { session.close() }
                    assertFalse(closer.isCompleted)
                    assertTrue(runCatching { session.readTile(tile) }.exceptionOrNull() is CancellationException)
                    release.complete(Unit)
                    assertEquals(newTileSha, withTimeout(10_000) { active.await() })
                    assertTrue(withTimeout(10_000) { queued.await() }.exceptionOrNull() is CancellationException)
                    withTimeout(10_000) { closer.join() }
                    assertEquals(1, admitted.get()); assertOnlyLock(cache, physical)
                } finally { release.complete(Unit) }
            }
        }
    }

    @Test fun actualAssetManagerPhysicalOverlayUsesOnlyExplicitEditionAndCleansUp() = runBlocking {
        assumeTrue("Dedicated test-only asset overlay gate", System.getProperty("dalveter.testOnlyPhysicalOverviewAssets") == "true")
        val app = ApplicationProvider.getApplicationContext<Application>()
        val cache = app.cacheDir.absoluteFile
        val overlayAsset = "map/general-overview/physical-110m-test-v1.mbtiles"
        val overlayNotice = "licenses/natural-earth-physical-110m-test-v1.json"
        assertFalse(File(cache, physical.directory).exists()); assertFalse(File(cache, old.directory).exists())
        assertArrayEquals(provenance(), app.assets.open(overlayNotice, AssetManager.ACCESS_STREAMING).use { it.readBytes() })
        val store = PinnedOverviewStore(cache, { app.assets.open(overlayAsset, AssetManager.ACCESS_STREAMING) }, physical)
        store.withSession { session ->
            assertEquals(physical.attribution, session.credit)
            val bytes = session.readTile(tile)
            assertEquals(newTileSha, sha(bytes))
            val image = decodeRasterTile(bytes)
            try { assertEquals(256, image.width); assertEquals(256, image.height) } finally { image.recycle() }
        }
        assertOnlyLock(cache, physical); assertFalse(File(cache, old.directory).exists())
        store.withSession { assertEquals(newTileSha, sha(it.readTile(tile))) }
        assertOnlyLock(cache, physical)
    }
}
