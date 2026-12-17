package ru.dikora.app.ui.screens

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertArrayEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.RouteStop
import ru.dikora.app.data.map.SavedRoute
import ru.dikora.app.ui.theme.DikoraTheme
import java.io.File
import java.util.Properties
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RouteMapSelectionUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun aMissingSelectedFileIsNotReportedAsNoSelection() {
        val index = catalog(selected = true, actualBytes = null)
        val before = index.readBytes()
        openAndWaitForSelectionResult()
        compose.onNodeWithText(UNAVAILABLE).assertExists()
        compose.onNodeWithText("Синтетическая карта.map").assertExists()
        compose.onNodeWithText("Локальный файл карты отсутствует.").assertExists()
        compose.onNodeWithText(NO_SELECTION).assertDoesNotExist()
        compose.onNodeWithText("Промежуточные точки плановой линии").assertDoesNotExist()
        assertArrayEquals(before, index.readBytes())
    }

    @Test fun aChangedSelectedFileReportsTheActualReason() {
        val index = catalog(selected = true, actualBytes = byteArrayOf(1, 2))
        val before = index.readBytes()
        openAndWaitForSelectionResult()
        compose.onNodeWithText(UNAVAILABLE).assertExists()
        compose.onNodeWithText("Размер файла изменился. Проверьте карту.").assertExists()
        compose.onNodeWithText(NO_SELECTION).assertDoesNotExist()
        assertArrayEquals(before, index.readBytes())
    }

    @Test fun aTrulyUnselectedCatalogKeepsTheExistingPrompt() {
        catalog(selected = false, actualBytes = byteArrayOf(1))
        openAndWaitForSelectionResult()
        compose.onNodeWithText(NO_SELECTION).assertExists()
        compose.onNodeWithText(UNAVAILABLE).assertDoesNotExist()
    }

    private fun openAndWaitForSelectionResult() {
        val route = SavedRoute("synthetic-route", "Тест", listOf(
            RouteStop("a", "А", PlaceCoordinates(55.0, 37.0)),
            RouteStop("b", "Б", PlaceCoordinates(55.1, 37.1))
        ))
        compose.setContent { DikoraTheme(darkTheme = false) { RouteMapCoveragePanel(route) } }
        compose.onNodeWithText("Проверить локальную карту").performClick()
        compose.waitUntil(timeoutMillis = 15_000) {
            compose.onAllNodes(hasText(NO_SELECTION) or hasText(UNAVAILABLE)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun catalog(selected: Boolean, actualBytes: ByteArray?): File {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = File(context.filesDir, "offline-map-catalog").apply { mkdirs() }
        val id = UUID.randomUUID().toString()
        if (actualBytes != null) File(root, "$id.map").writeBytes(actualBytes)
        val properties = Properties().apply {
            setProperty("count", "1")
            setProperty("entry.0.id", id)
            setProperty("entry.0.name", "Синтетическая карта.map")
            setProperty("entry.0.bytes", "1")
            setProperty("entry.0.sha256", "a".repeat(64))
            setProperty("entry.0.imported", "1")
            setProperty("entry.0.state", "RENDERER_OPENED")
            if (selected) setProperty("activeMapId", id)
        }
        return File(root, "catalog.properties").apply { outputStream().use { properties.store(it, null) } }
    }

    private companion object {
        const val NO_SELECTION = "Нет активной карты Mapsforge. Выберите её в разделе карт."
        const val UNAVAILABLE = "Карта выбрана, но недоступна"
    }
}
