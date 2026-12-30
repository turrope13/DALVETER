package ru.dikora.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode
import ru.dikora.app.ui.map.MapBasemapAvailability
import ru.dikora.app.ui.map.MapBasemapProvider
import ru.dikora.app.ui.theme.DikoraTheme
import ru.dikora.app.ui.map.V1FieldMapScreen

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class ReleaseV113WorldOverviewFailureUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun existingForeignClaimIsPreservedAndOnlyExplicitRetryCanOpen() {
        val calls = AtomicInteger()
        val context = compose.activity.applicationContext
        val directory = context.cacheDir.resolve("dalveter-pinned-physical-110m-test-v1")
        assertTrue(directory.mkdirs() || directory.isDirectory)
        val claim = directory.resolve("session.claim")
        assertTrue(claim.createNewFile())
        val sentinel = byteArrayOf(3, 5, 7)
        claim.writeBytes(sentinel)
        try {
            compose.setContent {
                DikoraTheme(darkTheme = false) {
                    V1FieldMapScreen(onOpenGrounds = {}, onlineProvider = offlineControl(calls))
                }
            }
            compose.onNodeWithTag("v113-world-preview-open").performScrollTo().performClick()
            await("v113-world-preview-error")
            compose.onNodeWithTag("v113-world-preview-error").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("v113-world-preview-image").assertDoesNotExist()
            assertArrayEquals(sentinel, claim.readBytes())
            compose.onNodeWithContentDescription("Обзор Северной Евразии").performScrollTo().assertIsDisplayed()
            assertEquals(0, calls.get())
            // The test alone relinquishes its owned sentinel. Production must not unlink it.
            assertTrue(claim.delete())
            compose.waitForIdle()
            compose.onNodeWithTag("v113-world-preview-error").assertExists()
            compose.onNodeWithTag("v113-world-preview-image").assertDoesNotExist()
            compose.onNodeWithTag("v113-world-preview-retry").performScrollTo().performClick()
            await("v113-world-preview-image")
            compose.onNodeWithTag("v113-world-preview-image").performScrollTo().assertIsDisplayed()
            assertFalse(claim.exists())
            assertFalse(directory.resolve("overview.part").exists())
            assertFalse(directory.resolve("overview.mbtiles").exists())
            assertEquals(0, calls.get())
            compose.onNodeWithTag("v113-world-preview-close").performScrollTo().performClick()
            compose.onNodeWithTag("v113-world-preview-image").assertDoesNotExist()
        } finally {
            // No deletion of a replacement file on failed assertions.
            if (claim.isFile && claim.readBytes().contentEquals(sentinel)) claim.delete()
        }
    }

    private fun await(tag: String) {
        compose.waitUntil(20_000) {
            compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().size == 1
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
