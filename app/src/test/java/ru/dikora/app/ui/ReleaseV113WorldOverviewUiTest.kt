package ru.dikora.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

/** Same entry point as the Map tab; no synthetic marker, no external map or location. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class ReleaseV113WorldOverviewUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun optionalWorldOverviewShowsRealLocalImageThenClosesAndReopensWithoutOnlineConsent() {
        val calls = AtomicInteger()
        val context = compose.activity.applicationContext
        val prefs = context.getSharedPreferences("map_network", 0)
        val privateDirectory = context.cacheDir.resolve("dalveter-pinned-physical-110m-test-v1")
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                V1FieldMapScreen(onOpenGrounds = {}, onlineProvider = offlineControl(calls))
            }
        }
        compose.onNodeWithContentDescription("Обзор Северной Евразии").assertIsDisplayed()
        compose.onNodeWithText("Офлайн-обзор · Natural Earth · не для навигации").assertIsDisplayed()
        assertEquals(0, calls.get())
        assertFalse(prefs.contains("enabled"))
        assertFalse(privateDirectory.exists())
        val open = compose.onNodeWithTag("v113-world-preview-open")
        // RED must fail on this explicit entry assertion, not an asset or timeout.
        open.assertExists().performScrollTo().assertIsDisplayed().performClick()
        fun awaitImage() {
            compose.waitUntil(20_000) {
                compose.onAllNodes(hasTestTag("v113-world-preview-image")).fetchSemanticsNodes().size == 1
            }
            compose.onNodeWithTag("v113-world-preview-image").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Обзор мира · не для навигации").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Natural Earth · общественное достояние · обзор 1:110 млн").performScrollTo().assertIsDisplayed()
            assertFalse(privateDirectory.resolve("overview.mbtiles").exists())
            assertFalse(privateDirectory.resolve("overview.part").exists())
            assertFalse(privateDirectory.resolve("session.claim").exists())
            assertEquals(0, calls.get())
            assertFalse(prefs.contains("enabled"))
        }
        awaitImage()
        compose.onNodeWithTag("v113-world-preview-close").performScrollTo().performClick()
        compose.onNodeWithTag("v113-world-preview-image").assertDoesNotExist()
        compose.onNodeWithContentDescription("Обзор Северной Евразии").performScrollTo().assertIsDisplayed()
        open.performScrollTo().performClick()
        awaitImage()
    }

    @Test fun originalStarterAndDirectoryRemainAvailableWithoutPreviewOrNetwork() {
        val calls = AtomicInteger()
        val directory = AtomicInteger()
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                V1FieldMapScreen(onOpenGrounds = { directory.incrementAndGet() }, onlineProvider = offlineControl(calls))
            }
        }
        compose.onNodeWithContentDescription("Обзор Северной Евразии").assertIsDisplayed()
        compose.onNodeWithText("Выбрать хозяйство или угодье").assertIsDisplayed().performClick()
        compose.runOnIdle {
            assertEquals(1, directory.get())
            assertEquals(0, calls.get())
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
