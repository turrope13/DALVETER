package ru.dikora.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import java.io.File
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
import ru.dikora.app.ui.map.MapViewRequest
import ru.dikora.app.ui.map.MapViewport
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
        try {
            compose.setContent {
                DikoraTheme(darkTheme = false) {
                    PlacesScreen(
                        repository = LocalPlaceRepository(LocalStore(context), InternalPlacePhotoStorage(context)),
                        historySource = { flowOf(emptyList()) },
                        placeVisitStore = PlaceVisitStore(context),
                        onOpenOuting = {},
                        basemapProvider = FakeSource(true, "SYNTHETIC_OFFLINE"),
                        onlineBasemapProvider = FakeSource(false, "SYNTHETIC_ONLINE"),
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
            compose.onNodeWithText("SYNTHETIC_ONLINE").assertDoesNotExist()
            compose.onNodeWithText(retry).assertIsDisplayed()
            restoredFile.writeBytes(data)
            compose.onNodeWithText(retry).performClick()
            compose.waitUntil(10_000) {
                compose.onAllNodes(androidx.compose.ui.test.hasText("SYNTHETIC_OFFLINE")).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("SYNTHETIC_ONLINE").assertDoesNotExist()
            assertArrayEquals(data, restoredFile.readBytes())
            assertArrayEquals(originalIndex, index.readBytes())
        } finally {
            restoredFile.delete()
            index.delete()
        }
    }

    private class FakeSource(offline: Boolean, private val marker: String) : MapBasemapProvider {
        override val availability = MapBasemapAvailability.Available(marker, offline)
        @Composable
        override fun Content(
            request: MapViewRequest, modifier: Modifier, onPlaceSelected: (String) -> Unit,
            onViewportChanged: (MapViewport) -> Unit, onRendererError: (String) -> Unit,
        ) { Text(marker, modifier = modifier) }
    }
}
