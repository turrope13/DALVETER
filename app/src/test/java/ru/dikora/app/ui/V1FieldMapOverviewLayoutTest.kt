package ru.dikora.app.ui

import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.ui.map.MapBasemapAvailability
import ru.dikora.app.ui.map.MapBasemapProvider
import ru.dikora.app.ui.map.V1FieldMapScreen
import ru.dikora.app.ui.map.V1MapGroundSelection
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class V1FieldMapOverviewLayoutTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    @Config(qualifiers = "ru-rRU-w600dp-h1000dp-notnight-mdpi", fontScale = 1f)
    fun daylightOverviewZoomsPansAndReturnsWithoutNetwork() = assertFrame(expectNight = false)

    @Test
    @Config(qualifiers = "ru-rRU-w600dp-h1000dp-night-mdpi", fontScale = 1f)
    fun nightOverviewKeepsTheSameFrameControls() = assertFrame(expectNight = true)

    @Test
    @Config(qualifiers = "ru-rRU-w320dp-h640dp-notnight-mdpi", fontScale = 2f)
    fun narrowWidthAnd200PercentFontKeepsOverviewControls() {
        val config = compose.activity.resources.configuration
        assertEquals(320, config.screenWidthDp)
        assertEquals(2f, config.fontScale, 0.01f)
        val calls = AtomicInteger()
        show(calls, null)
        compose.onNodeWithContentDescription("Обзор Северной Евразии").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Офлайн-обзор · Natural Earth · не для навигации").performScrollTo().assertIsDisplayed()
        val tags = listOf("overview-zoom-in", "overview-zoom-out", "overview-reset", "overview-pan-west", "overview-pan-east", "overview-pan-north", "overview-pan-south")
        val bounds = tags.map { tag ->
            compose.onNodeWithTag(tag).performScrollTo().assertIsDisplayed().getUnclippedBoundsInRoot().also { box ->
                assertTrue("$tag height ${box.bottom - box.top}", box.bottom - box.top >= 48.dp)
                assertTrue("$tag width ${box.right - box.left}", box.right - box.left >= 48.dp)
                assertTrue("$tag outside viewport", box.left >= 0.dp && box.right <= 320.dp)
            }
        }
        assertTrue(bounds[0].right <= bounds[1].left + 1.dp)
        assertTrue(bounds[3].right <= bounds[4].left + 1.dp)
        assertTrue(bounds[5].right <= bounds[6].left + 1.dp)
        listOf("Крупнее", "Мельче", "Весь обзор", "Запад", "Восток", "Север", "Юг").forEach { label ->
            compose.onNodeWithText(label).performScrollTo().assertIsDisplayed()
        }
        assertEquals(0, calls.get())
    }

    @Test
    @Config(qualifiers = "ru-rRU-w600dp-h900dp-notnight-mdpi", fontScale = 1f)
    fun pointOutsideTheBundledExtentIsNotDrawn() {
        show(AtomicInteger(), V1MapGroundSelection("Южная точка", PlaceCoordinates(20.0, 30.0), "approximate_center"))
        compose.onNodeWithTag("overview-outside-crop").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("overview-ground-dot").assertDoesNotExist()
        compose.onNodeWithContentDescription("Обзор Северной Евразии").performScrollTo().assertIsDisplayed()
    }

    private fun assertFrame(expectNight: Boolean) {
        val config = compose.activity.resources.configuration
        assertEquals(600, config.screenWidthDp)
        assertEquals(1f, config.fontScale, 0.01f)
        val night = config.uiMode and Configuration.UI_MODE_NIGHT_MASK
        assertEquals(if (expectNight) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO, night)
        val calls = AtomicInteger()
        show(calls, V1MapGroundSelection("Тестовое хозяйство", PlaceCoordinates(56.0, 39.0), "office"))
        compose.onNodeWithTag("overview-ground-dot").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("overview-outside-frame").assertDoesNotExist()
        compose.onNodeWithTag("overview-zoom-in").performScrollTo().performClick()
        compose.onNodeWithTag("overview-scale").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Кадр обзора ×2 · не навигация").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("overview-outside-frame").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("overview-ground-dot").assertDoesNotExist()
        compose.onNodeWithContentDescription("Обзор Северной Евразии").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("overview-pan-west").performScrollTo().performClick()
        compose.onNodeWithTag("overview-ground-dot").assertDoesNotExist()
        compose.onNodeWithTag("overview-pan-west").performScrollTo().performClick()
        compose.onNodeWithTag("overview-ground-dot").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("overview-outside-frame").assertDoesNotExist()
        compose.onNodeWithText("Кадр обзора ×2 · не навигация").performScrollTo().assertIsDisplayed()
        // A two-step north movement frames the image above the office; south restores it.
        repeat(2) { compose.onNodeWithTag("overview-pan-north").performScrollTo().assertIsEnabled().performClick() }
        compose.onNodeWithTag("overview-outside-frame").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("overview-ground-dot").assertDoesNotExist()
        repeat(2) { compose.onNodeWithTag("overview-pan-south").performScrollTo().assertIsEnabled().performClick() }
        compose.onNodeWithTag("overview-ground-dot").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("overview-outside-frame").assertDoesNotExist()
        repeat(2) { compose.onNodeWithTag("overview-pan-east").performScrollTo().assertIsEnabled().performClick() }
        compose.onNodeWithTag("overview-outside-frame").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("overview-ground-dot").assertDoesNotExist()
        repeat(2) { compose.onNodeWithTag("overview-pan-west").performScrollTo().assertIsEnabled().performClick() }
        compose.onNodeWithTag("overview-ground-dot").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("overview-reset").performScrollTo().performClick()
        compose.onNodeWithText("Кадр обзора ×1 · не навигация").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("overview-ground-dot").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("overview-reset").performScrollTo().assertIsNotEnabled()
        listOf("overview-pan-west", "overview-pan-east", "overview-pan-north", "overview-pan-south").forEach { tag ->
            compose.onNodeWithTag(tag).performScrollTo().assertIsNotEnabled()
        }
        compose.onNodeWithTag("overview-zoom-out").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("overview-zoom-in").performScrollTo().assertIsEnabled()
        assertEquals(0, calls.get())
    }

    private fun show(calls: AtomicInteger, ground: V1MapGroundSelection?) {
        compose.setContent {
            DikoraTheme(darkTheme = isSystemInDarkTheme()) {
                V1FieldMapScreen(
                    selectedGround = ground,
                    onOpenGrounds = {},
                    onlineProvider = Proxy.newProxyInstance(
                        MapBasemapProvider::class.java.classLoader,
                        arrayOf(MapBasemapProvider::class.java),
                    ) { proxy, method, args ->
                        when (method.name) {
                            "getAvailability" -> MapBasemapAvailability.Available("SYNTHETIC_ONLINE", false)
                            "Content" -> {
                                calls.incrementAndGet()
                                null
                            }
                            "equals" -> proxy === args?.firstOrNull()
                            "hashCode" -> System.identityHashCode(proxy)
                            "toString" -> "SYNTHETIC_ONLINE"
                            else -> error(method.name)
                        }
                    } as MapBasemapProvider,
                )
            }
        }
    }
}
