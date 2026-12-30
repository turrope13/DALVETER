package ru.dikora.app.ui.map

import android.app.Application
import android.content.res.AssetManager
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

/** Test-only Android asset packaging candidate. No production entry or asset is committed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class BundledGeneralOverviewCandidateTest {
    private val asset = "map/general-overview/natural-earth-50m-v1.mbtiles"
    private val provenance = "licenses/natural-earth-general-overview-v1.json"
    private val fixtureProvenance = "/c005/general-overview-provenance-v1.json"
    private val overlayProperty = "dalveter.testOnlyOverviewAssets"
    private fun hex(bytes: ByteArray) = bytes.joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') }
    private fun digest(source: InputStream): Pair<Long, String> = source.use {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(32 * 1024)
        var size = 0L
        while (true) {
            val count = it.read(buffer)
            if (count < 0) break
            require(count > 0)
            size += count
            require(size <= PINNED_OVERVIEW_SIZE)
            digest.update(buffer, 0, count)
        }
        size to hex(digest.digest())
    }
    private fun provenanceBytes() = requireNotNull(javaClass.getResourceAsStream(fixtureProvenance)).use { it.readBytes() }

    @Test fun exactCandidateProvenancePreservesSourceAndMissingRenderInputs() {
        val manifest = JSONObject(provenanceBytes().toString(Charsets.UTF_8))
        assertEquals(1, manifest.getInt("schema"))
        assertEquals(asset, manifest.getString("asset"))
        assertEquals(PINNED_OVERVIEW_SIZE, manifest.getLong("bytes"))
        assertEquals(PINNED_OVERVIEW_SHA256, manifest.getString("sha256"))
        assertEquals("Natural Earth", manifest.getString("data_source"))
        assertEquals("https://www.naturalearthdata.com/about/terms-of-use/", manifest.getString("terms_url"))
        assertEquals("Public domain (Natural Earth source data)", manifest.getString("source_data_license"))
        assertEquals("Made with Natural Earth.", manifest.getString("attribution"))
        assertTrue(manifest.isNull("source_dataset_version"))
        assertTrue(manifest.isNull("reproducible_render_recipe"))
        assertTrue(manifest.getString("provenance_status").contains("RELEASE_REVIEW_REQUIRED"))
        assertTrue(manifest.getString("integration_status").contains("NOT_SHIPPED"))
        assertEquals("Общий обзор мира. Не для навигации.", manifest.getString("purpose_ru"))
        assertTrue(manifest.getString("limitations_ru").contains("Нет дорог, троп, маршрутов и границ"))
        assertEquals(0, manifest.getInt("zoom_min")); assertEquals(5, manifest.getInt("zoom_max")); assertEquals(1365, manifest.getInt("tile_count"))
        val resources = mutableListOf<InputStream>()
        try {
            for (i in 0..5) resources += requireNotNull(javaClass.getResourceAsStream("/c005/C004-overview.part-${i.toString().padStart(2, '0')}"))
            val stream = java.io.SequenceInputStream(java.util.Collections.enumeration(resources))
            assertEquals(PINNED_OVERVIEW_SIZE to PINNED_OVERVIEW_SHA256, digest(stream))
        } finally { resources.forEach { runCatching { it.close() } } }
    }

    /** Strict dedicated gate sets the property and requires this method to PASS, never SKIP. */
    @Test fun actualAssetManagerOverlayDecodesThroughPrivatePinnedScopeAndCleansUp() = runBlocking {
        assumeTrue("Only the dedicated no-packaging asset overlay gate enables this test", System.getProperty(overlayProperty) == "true")
        val context = ApplicationProvider.getApplicationContext<Application>()
        val cache = context.cacheDir.absoluteFile
        val directory = File(cache, PINNED_OVERVIEW_DIRECTORY)
        assertFalse("No overview session should exist before explicit open", directory.exists())
        assertArrayEquals(provenanceBytes(), context.assets.open(provenance, AssetManager.ACCESS_STREAMING).use { it.readBytes() })
        assertEquals(PINNED_OVERVIEW_SIZE to PINNED_OVERVIEW_SHA256,
            digest(context.assets.open(asset, AssetManager.ACCESS_STREAMING)))
        assertFalse(directory.exists())
        var escaped: PinnedOverviewSession? = null
        val store = PinnedOverviewStore(cache, { context.assets.open(asset, AssetManager.ACCESS_STREAMING) })
        store.withSession { session ->
            escaped = session
            assertEquals((0..5).toList(), session.levels)
            assertTrue(session.credit.contains("Natural Earth", ignoreCase = true))
            assertTrue(session.credit.contains("не для навигации"))
            val tile = session.readTile(OnlineTileCoordinates(0, 0, 0))
            assertEquals("38c4d9883f9bfb189070bd4bf3f8fb73b83e7eeeaecf1067add1902523528ee4", hex(MessageDigest.getInstance("SHA-256").digest(tile)))
            val decoded = decodeRasterTile(tile)
            try { assertEquals(256, decoded.width); assertEquals(256, decoded.height) } finally { decoded.recycle() }
            assertEquals(cache.canonicalFile, directory.parentFile?.canonicalFile)
            assertTrue(File(directory, "overview.mbtiles").isFile)
        }
        assertEquals(listOf("session.lock"), directory.listFiles().orEmpty().map { it.name })
        assertTrue(runCatching { requireNotNull(escaped).readTile(OnlineTileCoordinates(0, 0, 0)) }.exceptionOrNull() is CancellationException)
        // Explicit next open succeeds with actual AssetManager bytes, not a retained session.
        store.withSession { assertTrue(it.readTile(OnlineTileCoordinates(0, 0, 0)).isNotEmpty()) }
        assertEquals(listOf("session.lock"), directory.listFiles().orEmpty().map { it.name })
    }
}
