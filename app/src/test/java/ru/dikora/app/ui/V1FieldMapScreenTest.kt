package ru.dikora.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.ui.map.MapBasemapAvailability
import ru.dikora.app.ui.map.MapBasemapProvider
import ru.dikora.app.ui.map.MapViewRequest
import ru.dikora.app.ui.map.V1FieldMapScreen
import ru.dikora.app.ui.map.V1MapGroundSelection
import ru.dikora.app.ui.map.v1OverviewFraction
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-mdpi")
class V1FieldMapScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun firstOpenShowsBundledOverviewAndDirectoryWithoutNetworkOrDownload() {
        val calls = AtomicInteger()
        val request = AtomicReference<MapViewRequest>()
        val directory = AtomicInteger()
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                V1FieldMapScreen(onOpenGrounds = { directory.incrementAndGet() }, onlineProvider = fakeProvider(calls, request))
            }
        }
        compose.onNodeWithContentDescription("Обзор Северной Евразии").assertIsDisplayed()
        compose.onNodeWithText("Офлайн-обзор · Natural Earth · не для навигации").assertIsDisplayed()
        compose.onNodeWithText("Выбрать хозяйство или угодье").assertIsDisplayed().performClick()
        compose.runOnIdle {
            assertEquals(1, directory.get())
            assertEquals(0, calls.get())
            assertNull(request.get())
        }
        compose.onNodeWithText("Открыть локальные карты").assertDoesNotExist()
        compose.onNodeWithText("Полевые инструменты").assertDoesNotExist()
        compose.onNodeWithText("Подробная карта по интернету").performScrollTo().assertIsDisplayed().performClick()
        compose.waitUntil(10_000) { calls.get() > 0 }
        assertTrue(request.get().points.isEmpty())
        compose.onNodeWithText("Отключить онлайн-карту").performClick()
        compose.onNodeWithContentDescription("Обзор Северной Евразии").assertIsDisplayed()
    }

    @Test fun selectedGroundOfficeIsPointNotBoundaryAndOnlyEntersOnlineAfterConsent() {
        val calls = AtomicInteger()
        val request = AtomicReference<MapViewRequest>()
        val selected = V1MapGroundSelection(
            "Тестовое хозяйство", PlaceCoordinates(56.0, 39.0), "office"
        )
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                V1FieldMapScreen(selectedGround = selected, onOpenGrounds = {}, onlineProvider = fakeProvider(calls, request))
            }
        }
        compose.onNodeWithText("Тестовое хозяйство").assertIsDisplayed()
        compose.onNodeWithText("Офис · не границы угодья").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, calls.get()); assertNull(request.get()) }
        compose.onNodeWithText("Подробная карта по интернету").performScrollTo().performClick()
        compose.waitUntil(10_000) { calls.get() > 0 }
        val point = request.get().points.single()
        assertEquals(selected.coordinates, point.coordinates)
        assertEquals("Тестовое хозяйство", point.title)
        assertEquals(selected.coordinates, request.get().viewport?.center)
    }

    @Test fun antimeridianOverviewAndUnsupportedLocationsAreHonest() {
        val west = v1OverviewFraction(PlaceCoordinates(60.0, 180.0))
        val east = v1OverviewFraction(PlaceCoordinates(60.0, -180.0))
        assertNotNull(west)
        assertEquals(west, east)
        assertNull(v1OverviewFraction(PlaceCoordinates(20.0, 30.0)))
        assertNull(v1OverviewFraction(PlaceCoordinates(Double.NaN, 30.0)))
        assertThrows(IllegalArgumentException::class.java) {
            V1MapGroundSelection("Тест", PlaceCoordinates(56.0, 39.0), "boundary")
        }
    }

    private fun fakeProvider(calls: AtomicInteger, request: AtomicReference<MapViewRequest>): MapBasemapProvider =
        Proxy.newProxyInstance(MapBasemapProvider::class.java.classLoader, arrayOf(MapBasemapProvider::class.java)) { proxy, method, args ->
            when (method.name) {
                "getAvailability" -> MapBasemapAvailability.Available("SYNTHETIC_ONLINE", false)
                "Content" -> { request.set(args?.firstOrNull() as MapViewRequest); calls.incrementAndGet(); null }
                "equals" -> proxy === args?.firstOrNull()
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> "SYNTHETIC_ONLINE"
                else -> error("Unexpected provider method: ${method.name}")
            }
        } as MapBasemapProvider
}
