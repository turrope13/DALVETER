package ru.dikora.app.ui.screens

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.*
import ru.dikora.app.data.ai.*
import ru.dikora.app.data.community.*
import ru.dikora.app.data.gear.*
import ru.dikora.app.data.journal.*
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.data.planner.*
import ru.dikora.app.data.safety.*
import ru.dikora.app.data.weather.*
import ru.dikora.app.ui.theme.DikoraTheme
import java.io.File
import java.util.Properties
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OfflineCenterMapSelectionUiTest {
    @get:Rule val compose = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = Room.inMemoryDatabaseBuilder(context, JournalDatabase::class.java).build()

    @After fun closeDatabase() { database.close() }

    @Test fun missingSelectedMapShowsItsNameAndReasonWithoutWritingTheIndex() {
        val index = catalog(selected = true, actualBytes = null)
        val before = index.readBytes()
        openMapStatus()
        compose.onNodeWithText("выбранная карта недоступна: Синтетическая карта.map", substring = true).assertExists()
        compose.onNodeWithText("Локальный файл карты отсутствует.", substring = true).assertExists()
        compose.onNodeWithText("базовая карта не выбрана", substring = true).assertDoesNotExist()
        assertArrayEquals(before, index.readBytes())
    }

    @Test fun noSelectionKeepsTheNoSelectionStatus() {
        catalog(selected = false, actualBytes = byteArrayOf(1))
        openMapStatus()
        compose.onNodeWithText("базовая карта не выбрана", substring = true).assertExists()
        compose.onNodeWithText("выбранная карта недоступна", substring = true).assertDoesNotExist()
    }

    private fun openMapStatus() {
        val visit = PlaceVisitStore(context)
        val journal = JournalRepository(database, InternalJournalPhotoStore(context), visit)
        val place = LocalPlaceRepository(LocalStore(context), InternalPlacePhotoStorage(context))
        val gear = GearRepository(SharedPreferencesGearStorage(context), InternalGearPhotoStorage(context))
        val maintenance = GearMaintenanceStore(context)
        val planner = PlannerRepository(SharedPreferencesPlannerStorage(context))
        val preparation = PlannerGearPreparationStore(context)
        val knowledge = KnowledgeRepository(SharedPreferencesKnowledgeCatalogStorage(context),
            SharedPreferencesKnowledgePersonalStorage(context), AssetKnowledgeCatalogProvider(context))
        val weather = WeatherRepository(SharedPreferencesWeatherStorage(context), WeatherPhotoStore(context))
        val safety = SafetyRepository(SharedPreferencesSafetyStorage(context))
        val community = CommunityRepository(SharedPreferencesCommunityStorage(context), CommunityPhotoStore(context))
        val localHistory = AiRepository(SharedPreferencesAiStorage(context), AiContextGateway(
            journal, place, visit, gear, maintenance, JournalGearRepository(SharedPreferencesJournalGearStorage(context)),
            planner, preparation, PlannerTripLinksStore(context), knowledge, weather, safety, community))
        val journalFavorites = JournalFavoriteStore(context)
        val gearFavorites = GearFavoriteStore(context)
        val plannerFavorites = PlannerFavoriteStore(context)
        val reminders = SafetyReminderScheduler(context)
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                OfflineCenterScreen(journal, journalFavorites, place, visit, gear, gearFavorites, maintenance,
                    planner, plannerFavorites, preparation, knowledge, weather, safety, reminders, community,
                    localHistory, onOpenModule = { _, _ -> }, onBack = {})
            }
        }
        compose.waitUntil(timeoutMillis = 30_000) {
            compose.onAllNodesWithText("Обновить локальные данные").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("MAP"))
    }

    private fun catalog(selected: Boolean, actualBytes: ByteArray?): File {
        val root = File(context.filesDir, "offline-map-catalog").apply { mkdirs() }
        val id = UUID.randomUUID().toString()
        if (actualBytes != null) File(root, "$id.map").writeBytes(actualBytes)
        val props = Properties().apply {
            setProperty("count", "1")
            setProperty("entry.0.id", id)
            setProperty("entry.0.name", "Синтетическая карта.map")
            setProperty("entry.0.bytes", "1")
            setProperty("entry.0.sha256", "a".repeat(64))
            setProperty("entry.0.imported", "1")
            setProperty("entry.0.state", "RENDERER_OPENED")
            if (selected) setProperty("activeMapId", id)
        }
        return File(root, "catalog.properties").apply { outputStream().use { props.store(it, null) } }
    }
}
