package ru.dikora.app.ui.screens

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import java.io.File
import java.util.UUID

/** Native Robolectric decor renders of actual standalone preview, not mockups/device photographs. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class,
    qualifiers = "ru-rRU-sw390dp-w390dp-h703dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EncyclopediaInterfacePreviewV509VisualTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val context: Context get() = compose.activity.applicationContext
    private val prefix = "synthetic-v509-" + UUID.randomUUID()
    private fun node(tag: String, unmerged: Boolean = false) = compose.onNodeWithTag(tag, useUnmergedTree = unmerged)
    private fun await(vararg tags: String) {
        compose.waitUntil(40_000) {
            tags.all { compose.onAllNodesWithTag(it, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        }
    }
    private fun mount(): KnowledgeCatalog {
        val catalog = AssetKnowledgeCatalogProvider(context).load().getOrThrow()
        assertEquals(64, catalog.revision)
        assertEquals(1009, catalog.articles.size)
        assertEquals(1008, catalog.articles.count { !it.isArchived && it.sourceStatus != KnowledgeSourceStatus.WITHDRAWN })
        val repository = KnowledgeRepository(
            SharedPreferencesKnowledgeCatalogStorage(context.getSharedPreferences(prefix + "-catalog", Context.MODE_PRIVATE)),
            SharedPreferencesKnowledgePersonalStorage(context.getSharedPreferences(prefix + "-personal", Context.MODE_PRIVATE)),
            AssetKnowledgeCatalogProvider(context),
        )
        compose.runOnIdle { compose.activity.enableEdgeToEdge() }
        compose.setContent {
            DikoraAppearanceTheme(false, AppearanceSettings(basePalette = AppearanceBasePalette.SWISS)) {
                EncyclopediaInterfacePreviewShell(repository)
            }
        }
        await("encyclopedia-interface-preview", "a002-root-grid")
        node("ency-preview-brand").assertIsDisplayed()
        node("release-v102-tab-REFERENCE").assertIsSelected()
        return catalog
    }
    private fun tilesReady(tags: List<String>) {
        assertEquals(6, tags.size)
        await(*tags.map { "$it-artwork-ready" }.toTypedArray())
        tags.forEach {
            node(it).assertIsDisplayed().assertHasClickAction()
            node("$it-artwork-ready", true).assertIsDisplayed()
            node("$it-artwork-unavailable", true).assertDoesNotExist()
        }
    }
    private fun openHub(hub: EncyclopediaHub) {
        node("a002-hub-card-${hub.name}").performScrollTo().performClick()
        await("a002-hub-screen-${hub.name}")
    }
    private fun capture(name: String) {
        val path = System.getProperty("dalveter.v509.captureDir") ?: return
        if (path.isBlank()) return
        val dir = File(path)
        assertTrue(dir.isDirectory || dir.mkdirs())
        compose.waitForIdle()
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            assertEquals("declared mdpi viewport width", 390, view.width)
            assertEquals("declared mdpi viewport height", 703, view.height)
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                File(dir, "$name.png").outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            } finally { bitmap.recycle() }
        }
    }
    @Test fun rootAndEverySixHubFirstViewport() {
        mount()
        val hubs = EncyclopediaHub.entries
        tilesReady(hubs.map { "a002-hub-card-${it.name}" })
        capture("01-root")
        hubs.forEachIndexed { index, hub ->
            openHub(hub)
            tilesReady(subsectionsFor(hub).map { "a002-sub-card-${it.name}" })
            capture("%02d-hub-%s".format(index + 2, hub.name.lowercase()))
            node("a002-hub-back").performClick()
            await("a002-root-grid")
        }
    }
    private fun detail(hub: EncyclopediaHub, sub: EncyclopediaSubsection, id: String, captureName: String) {
        val catalog = mount()
        val article = catalog.articles.single { it.id == id }
        assertFalse(article.isArchived)
        assertTrue(article.isOfflineAvailable)
        openHub(hub)
        node("a002-sub-card-${sub.name}").performScrollTo().performClick()
        await("a002-list-screen-${sub.name}", "a002-list-lazy")
        node("a002-list-lazy").performScrollToNode(hasTestTag("a002-article-$id"))
        node("a002-article-$id").assertIsDisplayed().performClick()
        await("a002-detail-$id", "a002-preview-illustration-ready")
        node("a002-detail-title").assertTextEquals(article.title).assertIsDisplayed()
        node("a002-preview-illustration-ready", true).assertIsDisplayed()
        node("a002-preview-illustration-unavailable", true).assertDoesNotExist()
        compose.onNodeWithText("Иллюстрация").assertIsDisplayed()
        capture(captureName)
    }
    @Test fun mooseFirstViewport() = detail(EncyclopediaHub.HUNTING, EncyclopediaSubsection.HUNT_ANIMALS_BIRDS, "mammal-moose", "08-detail-moose")
    @Test fun perchFirstViewport() = detail(EncyclopediaHub.FISHING, EncyclopediaSubsection.FISH_SPECIES, "fish-perch-eu", "09-detail-perch")
    @Test fun porciniFirstViewport() = detail(EncyclopediaHub.MUSHROOMS, EncyclopediaSubsection.MUSH_CATALOG, "fungi-porcini", "10-detail-porcini")
    @Test fun lingonberryFirstViewport() = detail(EncyclopediaHub.PLANTS, EncyclopediaSubsection.PLANT_BERRIES, "plants-lingonberry", "11-detail-lingonberry")
    @Test fun firstOutingFirstViewport() = detail(EncyclopediaHub.TOURISM, EncyclopediaSubsection.TOUR_TRIP_TYPES, "guide-first-outing", "12-detail-first-outing")
    @Test fun iceThawFirstViewport() = detail(EncyclopediaHub.SAFETY, EncyclopediaSubsection.SAFE_WATER_ICE, "safety-ice-thaw", "13-detail-ice-thaw")
}
