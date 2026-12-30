package ru.dikora.app.ui

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.io.File
import java.lang.reflect.Proxy
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode
import ru.dikora.app.ui.map.MapBasemapAvailability
import ru.dikora.app.ui.map.MapBasemapProvider
import ru.dikora.app.ui.map.V1FieldMapScreen
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class ReleaseV116WorldCacheBoundaryUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val cacheName = "dalveter-pinned-physical-110m-test-v1"
    private val sentinel = byteArrayOf(3, 5, 7)

    @Test fun androidAncestorAliasLoadsRealPinnedImageAndReopensWithoutOwnedFiles() =
        withFixture { root, base ->
            val realUser = File(root, "real-user").apply { check(mkdir()) }
            val realData = File(realUser, "app").apply { check(mkdir()) }
            val realCache = File(realData, "cache").apply { check(mkdir()) }
            val alias = File(root, "user0")
            Files.createSymbolicLink(alias.toPath(), realUser.toPath())
            val rawData = File(alias, "app")
            val rawCache = File(rawData, "cache")
            assertEquals(realCache.canonicalFile, rawCache.canonicalFile)
            assertNotEquals(rawCache.absoluteFile, rawCache.canonicalFile)
            assertFalse(Files.isSymbolicLink(rawCache.toPath()))
            val calls = openMap(base, rawData, rawCache)
            openPreview()
            awaitOutcome()
            compose.onNodeWithTag("v113-world-preview-image").assertExists()
                .performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("v113-world-preview-error").assertDoesNotExist()
            assertNoOwnedFiles(realCache)
            closePreview()
            openPreview()
            awaitOutcome()
            compose.onNodeWithTag("v113-world-preview-image").assertExists()
                .performScrollTo().assertIsDisplayed()
            assertNoOwnedFiles(realCache)
            closePreview()
            assertEquals(0, calls.get())
        }

    @Test fun cacheLeafSymlinkFailsClosedWithoutTouchingForeignDirectory() =
        withFixture { root, base ->
            val app = File(root, "app").apply { check(mkdir()) }
            val foreign = File(root, "foreign").apply { check(mkdir()) }
            val marker = File(foreign, "sentinel").apply { writeBytes(sentinel) }
            val cache = File(app, "cache")
            Files.createSymbolicLink(cache.toPath(), foreign.toPath())
            assertTrue(Files.isSymbolicLink(cache.toPath()))
            val calls = openMap(base, app, cache)
            openPreview()
            awaitOutcome()
            compose.onNodeWithTag("v113-world-preview-error").assertExists()
                .performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("v113-world-preview-image").assertDoesNotExist()
            assertArrayEquals(sentinel, marker.readBytes())
            assertFalse(File(foreign, cacheName).exists())
            assertEquals(0, calls.get())
        }

    @Test fun unrelatedCanonicalCacheFailsClosedWithoutTouchingForeignDirectory() =
        withFixture { root, base ->
            val app = File(root, "app").apply { check(mkdir()) }
            File(app, "cache").apply { check(mkdir()) }
            val foreign = File(root, "foreign").apply { check(mkdir()) }
            val cache = File(foreign, "cache").apply { check(mkdir()) }
            val marker = File(cache, "sentinel").apply { writeBytes(sentinel) }
            assertEquals(cache.absoluteFile, cache.canonicalFile)
            assertNotEquals(app, cache.parentFile)
            val calls = openMap(base, app, cache)
            openPreview()
            awaitOutcome()
            compose.onNodeWithTag("v113-world-preview-error").assertExists()
                .performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("v113-world-preview-image").assertDoesNotExist()
            assertArrayEquals(sentinel, marker.readBytes())
            assertFalse(File(cache, cacheName).exists())
            assertEquals(0, calls.get())
        }

    private fun withFixture(block: (File, Context) -> Unit) {
        val base = compose.activity.applicationContext
        val root = Files.createTempDirectory(base.cacheDir.canonicalFile.toPath(), "world-boundary-").toFile()
        try {
            block(root, base)
        } finally {
            // The test owns this unique fixture tree. Walk without following symlinks.
            Files.walk(root.toPath()).use { paths ->
                paths.sorted(Comparator.reverseOrder()).forEach { Files.deleteIfExists(it) }
            }
        }
    }

    private fun openMap(base: Context, data: File, cache: File): AtomicInteger {
        val wrapped = object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this
            override fun getDataDir(): File = data
            override fun getCacheDir(): File = cache
        }
        val calls = AtomicInteger()
        compose.setContent {
            CompositionLocalProvider(LocalContext provides wrapped) {
                DikoraTheme(darkTheme = false) {
                    V1FieldMapScreen(onOpenGrounds = {}, onlineProvider = offlineControl(calls))
                }
            }
        }
        compose.onNodeWithContentDescription("Обзор Северной Евразии").assertIsDisplayed()
        return calls
    }

    private fun openPreview() =
        compose.onNodeWithTag("v113-world-preview-open").performScrollTo().performClick()

    private fun closePreview() {
        compose.onNodeWithTag("v113-world-preview-close").performScrollTo().performClick()
        compose.onNodeWithTag("v113-world-preview-image").assertDoesNotExist()
    }

    private fun awaitOutcome() {
        compose.waitUntil(20_000) {
            compose.onAllNodes(hasTestTag("v113-world-preview-image") or
                hasTestTag("v113-world-preview-error")).fetchSemanticsNodes().size == 1
        }
    }

    private fun assertNoOwnedFiles(cache: File) {
        val dir = cache.resolve(cacheName)
        for (name in listOf("overview.mbtiles", "overview.part", "session.claim",
            "overview.mbtiles-wal", "overview.mbtiles-shm", "overview.mbtiles-journal")) {
            assertFalse(name, dir.resolve(name).exists())
        }
    }

    private fun offlineControl(calls: AtomicInteger): MapBasemapProvider =
        Proxy.newProxyInstance(MapBasemapProvider::class.java.classLoader, arrayOf(MapBasemapProvider::class.java)) { proxy, method, args ->
            when (method.name) {
                "getAvailability" -> MapBasemapAvailability.Available("SYNTHETIC_ONLINE", false)
                "Content" -> { calls.incrementAndGet(); null }
                "equals" -> proxy === args?.firstOrNull()
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> "SYNTHETIC_ONLINE"
                else -> error("Unexpected provider method: ${method.name}")
            }
        } as MapBasemapProvider
}
