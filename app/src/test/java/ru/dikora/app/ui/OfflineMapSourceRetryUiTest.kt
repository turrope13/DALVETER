package ru.dikora.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import java.io.File
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicInteger
import java.util.Properties
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertArrayEquals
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
class OfflineMapSourceRetryUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun selectedOfflineSourceCanBeRetriedWithoutSwitchingOnlineOrMutatingCatalog() {
        val context = compose.activity.applicationContext
        val owner = File(context.filesDir, "offline-map-catalog")
        assertTrue(owner.isDirectory || owner.mkdirs())
        val index = File(owner, "catalog.properties")
        val id = "39d94cac-3611-4ad3-9bc5-9d27f858106b"
        val restoredFile = File(owner, "$id.map")
        val data = byteArrayOf(1, 2, 3, 4)
        Properties().apply {
            setProperty("count", "1")
            setProperty("activeMapId", id)
            setProperty("entry.0.id", id)
            setProperty("entry.0.name", "Synthetic candidate map")
            setProperty("entry.0.bytes", data.size.toString())
            setProperty("entry.0.sha256", "0".repeat(64))
            setProperty("entry.0.imported", "1")
            setProperty("entry.0.state", "RENDERER_OPENED")
        }.also { settings -> index.outputStream().use { settings.store(it, null) } }
        val originalIndex = index.readBytes()
        val offlineCalls = AtomicInteger()
        val onlineCalls = AtomicInteger()
        try {
            compose.setContent {
                DikoraTheme(darkTheme = false) {
                    PlacesScreen(
                        repository = LocalPlaceRepository(LocalStore(context), InternalPlacePhotoStorage(context)),
                        historySource = { flowOf(emptyList()) },
                        placeVisitStore = PlaceVisitStore(context),
                        onOpenOuting = {},
                        basemapProvider = fakeSource(true, "SYNTHETIC_OFFLINE", offlineCalls),
                        onlineBasemapProvider = fakeSource(false, "SYNTHETIC_ONLINE", onlineCalls),
                        networkMapsEnabled = true,
                    )
                }
            }
            val blocked = "Выбранная офлайн-карта недоступна. Проверьте файл или снимите выбор карты."
            val retry = "Повторить чтение офлайн-карты"
            // Wait for the existing failure reason, not the new button. On the old source
            // this reaches the absent-button assertion rather than timing out on the condition.
            compose.waitUntil(10_000) {
                compose.onAllNodes(androidx.compose.ui.test.hasText(blocked)).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("SYNTHETIC_ONLINE", substring = true).assertDoesNotExist()
            compose.onNodeWithText(retry).assertExists("Retry button missing: $retry").assertIsDisplayed()
            assertTrue("Offline renderer must not enter with a missing selected file", offlineCalls.get() == 0)
            assertTrue("Online renderer must not enter with a blocked offline source", onlineCalls.get() == 0)
            restoredFile.writeBytes(data)
            compose.onNodeWithText(retry).performClick()
            // Availability text can be composed before the viewport's asynchronous
            // camera restore finishes. Retry is inside the viewport item, so keep that
            // item on-screen and separately wait for actual provider Content entry.
            compose.waitUntil(10_000) {
                assertTrue("Online renderer must never be entered", onlineCalls.get() == 0)
                offlineCalls.get() > 0
            }
            compose.onNodeWithText("SYNTHETIC_OFFLINE", substring = true).assertExists()
            compose.onNodeWithText("SYNTHETIC_ONLINE", substring = true).assertDoesNotExist()
            assertTrue("Offline renderer boundary must be entered", offlineCalls.get() > 0)
            assertTrue("Online renderer boundary must never be entered", onlineCalls.get() == 0)
            assertArrayEquals(data, restoredFile.readBytes())
            assertArrayEquals(originalIndex, index.readBytes())
        } finally {
            restoredFile.delete()
            index.delete()
        }
    }

    // Do not define a test @Composable override: main and unit-test compilation
    // transform that signature differently. The proxy handles the JVM ABI without
    // creating tiles, rendering a map, or invoking a live provider.
    private fun fakeSource(offline: Boolean, marker: String, calls: AtomicInteger): MapBasemapProvider =
        Proxy.newProxyInstance(MapBasemapProvider::class.java.classLoader,
            arrayOf(MapBasemapProvider::class.java)) { proxy, method, args ->
            when (method.name) {
                "getAvailability" -> MapBasemapAvailability.Available(marker, offline)
                "Content" -> { calls.incrementAndGet(); null }
                "equals" -> proxy === args?.firstOrNull()
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> marker
                else -> error("Unexpected provider method: ${method.name}")
            }
        } as MapBasemapProvider
}
