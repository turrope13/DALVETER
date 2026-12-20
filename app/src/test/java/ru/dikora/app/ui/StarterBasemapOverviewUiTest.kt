package ru.dikora.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.InternalPlacePhotoStorage
import ru.dikora.app.data.LocalPlaceRepository
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.ui.map.MapBasemapAvailability
import ru.dikora.app.ui.map.MapBasemapProvider
import ru.dikora.app.ui.screens.PlacesScreen
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w480dp-h1050dp-mdpi")
class StarterBasemapOverviewUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun firstOpenShowsBundledGeographyWithoutPersistingNetworkOptIn() {
        val context = compose.activity.applicationContext
        val preferences = context.getSharedPreferences("map_network", 0)
        val onlineCalls = AtomicInteger()
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                PlacesScreen(
                    repository = LocalPlaceRepository(LocalStore(context), InternalPlacePhotoStorage(context)),
                    historySource = { flowOf(emptyList()) },
                    placeVisitStore = PlaceVisitStore(context),
                    onOpenOuting = {},
                    onlineBasemapProvider = fakeOnlineProvider(onlineCalls),
                )
            }
        }
        val imageLabel = "Береговая линия и крупные озёра Северной Евразии"
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasContentDescription(imageLabel)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription(imageLabel).assertIsDisplayed()
        compose.onNodeWithText("Обзор · не для навигации · Natural Earth").assertIsDisplayed()
        compose.onNodeWithText("Онлайн-карта передаёт серверу IP-адрес и область просмотра.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Поиск населённого пункта").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag("bundled-place-query")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("bundled-place-query").performTextInput("анадырь")
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasText("Анадырь")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Анадырь").performClick()
        compose.onNodeWithText("Найдено: Анадырь").assertIsDisplayed()
        assertFalse(preferences.contains("enabled"))
        assertTrue("Online provider entered without consent", onlineCalls.get() == 0)
        compose.onNodeWithText("Включить подробную онлайн-карту").assertIsDisplayed().performClick()
        compose.waitUntil(10_000) { onlineCalls.get() > 0 }
        assertTrue(preferences.getBoolean("enabled", false))
        compose.onNodeWithContentDescription(imageLabel).assertDoesNotExist()
    }

    // Match OfflineMapSourceRetryUiTest: avoid differing @Composable override ABIs.
    private fun fakeOnlineProvider(calls: AtomicInteger): MapBasemapProvider =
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
