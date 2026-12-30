package ru.dikora.app.ui

import android.app.Application
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.BuildConfig
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.appearance.*
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.ui.screens.*
import ru.dikora.app.ui.theme.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 2f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReferenceQualityUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val swiss = AppearanceSettings(basePalette = AppearanceBasePalette.SWISS)
    private val context get() = compose.activity.applicationContext

    private fun target(tag: String) = compose.onNodeWithTag(tag).performScrollTo()
        .assertIsDisplayed().assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)

    private fun checkWindow(width: Int) {
        val config = compose.activity.resources.configuration
        assertEquals(width, config.screenWidthDp)
        assertEquals(2f, config.fontScale, 0.01f)
        assertEquals(160, config.densityDpi)
    }

    private fun checkLabel(label: String, tag: String) {
        val result = mutableListOf<TextLayoutResult>()
        compose.onNode(hasText(label) and hasAnyAncestor(hasTestTag(tag)) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
            useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(result)) }
        assertFalse(label, result.single().hasVisualOverflow)
        assertEquals(2f, result.single().layoutInput.density.fontScale, 0.01f)
    }

    private fun capture(name: String) {
        val dir = System.getProperty("dalveter.previewDir") ?: return
        compose.waitForIdle()
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            val frame = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                val colors = mutableSetOf<Int>()
                for (y in 0 until frame.height step 5) for (x in 0 until frame.width step 5) colors += frame.getPixel(x, y)
                assertTrue("Empty capture", colors.size > 64)
                File(dir, "$name.png").outputStream().use { assertTrue(frame.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            } finally { frame.recycle() }
        }
    }

    @Test fun reviewedRowsAt320() = rows(320, false)

    @Test @Config(qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 2f)
    fun reviewedRowsAt390() = rows(390, true)

    private fun rows(width: Int, dark: Boolean) {
        checkWindow(width)
        val catalog = AssetKnowledgeCatalogProvider(context).load().getOrThrow()
        val articles = listOf("fish-perch-eu", "mammal-moose").map { id -> catalog.articles.single { it.id == id } } +
            listOf("plants-pine", "fungi-porcini").map { id -> reviewedNatureEntries(catalog).single { it.article.id == id }.article }
        var opened = ""
        compose.setContent {
            DikoraAppearanceTheme(dark, swiss) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        articles.forEach { article ->
                            ReferenceSpeciesRow(article, article.id) { opened = article.id }
                        }
                    }
                }
            }
        }
        compose.waitUntil(20_000) {
            compose.onAllNodesWithContentDescription("Иллюстрация к материалу", useUnmergedTree = true)
                .fetchSemanticsNodes().size == 4
        }
        capture("species-$width")
        for (article in articles) {
            target(article.id).performClick()
            assertEquals(article.id, opened)
            checkLabel(article.title, article.id)
            compose.onNodeWithTag("v107-species-preview-${article.id}", useUnmergedTree = true)
                .assertWidthIsEqualTo(80.dp).assertHeightIsEqualTo(60.dp)
        }
    }

    @Test fun savedSwissChoiceAt320() = themes(320, false)

    @Test @Config(qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 2f)
    fun savedSwissChoiceAt390() = themes(390, true)

    private fun themes(width: Int, dark: Boolean) {
        checkWindow(width)
        val store = LocalStore(context)
        store.saveDarkTheme(dark)
        AppearancePreferences.save(context, swiss)
        compose.setContent {
            if (BuildConfig.DALVETER_RELEASE_NEXT) {
                DikoraApp()
            } else {
                val state = rememberReleaseV102SettingsState(context, store)
                DikoraAppearanceTheme(state.darkTheme, state.appearance) {
                    Surface(Modifier.fillMaxSize()) { ReleaseV102SettingsScreen(state) }
                }
            }
        }
        if (BuildConfig.DALVETER_RELEASE_NEXT) {
            compose.onNodeWithTag("release-v102-tab-SETTINGS").assertIsDisplayed().performClick()
        }
        target("v102-settings-appearance").performClick()
        val cases = listOf("SWISS" to "Swiss", "TAIGA_V2" to "Тайга", "MARBLE_V2" to "Мрамор",
            "WOOD_V2" to "Дерево", "AURORA_V2" to "Сияние", "GRAPHITE_V2" to "Графит",
            "STONE_V2" to "Камень", "LAKE_V2" to "Озеро")
        for ((key, title) in cases) {
            target("appearance-base-$key")
            checkLabel(title, "appearance-base-$key")
        }
        val first = target("appearance-base-SWISS").assertIsSelected().getUnclippedBoundsInRoot()
        val second = target("appearance-base-TAIGA_V2").getUnclippedBoundsInRoot()
        assertTrue(first.right <= second.left)
        assertEquals(first.top, second.top)
        assertEquals(first.bottom, second.bottom)
        target("appearance-base-TAIGA_V2").performClick().assertIsSelected()
        assertEquals(swiss, AppearancePreferences.readForRoot(context))
        capture("themes-$width")
        target("appearance-apply").performClick()
        compose.onNodeWithTag("appearance-confirm").assertHeightIsAtLeast(48.dp).performClick()
        compose.waitUntil(20_000) { AppearancePreferences.readForRoot(context).basePalette == AppearanceBasePalette.TAIGA_V2 }
        assertEquals(dark, LocalStore(context).isDarkTheme)
    }

    @Test fun actualPerchSwipeZoomAndRestore() {
        checkWindow(320)
        val fish = AssetKnowledgeCatalogProvider(context).load().getOrThrow().articles.single { it.id == "fish-perch-eu" }
        val path = requireNotNull(fish.imageAssetPath)
        val gallery = BundledKnowledgePhotoCredits.gallery(context, fish.id, path)
        assertEquals(3, gallery.photos.size)
        fun attach(activity: ComponentActivity) {
            activity.setContent {
                DikoraAppearanceTheme(false, swiss) {
                    Surface(Modifier.fillMaxSize()) {
                        Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp)) {
                            KnowledgeGalleryBody(fish.id, fish.title, path, gallery, inlineSwipe = true)
                        }
                    }
                }
            }
        }
        val scenario = compose.activityRule.scenario
        scenario.onActivity { attach(it) }
        val panel = compose.onNodeWithTag("v107-photo-panel")
        panel.performTouchInput { swipeLeft() }
        compose.onNodeWithTag("v107-photo-indicator").assertTextEquals("2 / 3")
        target("v107-photo-info").performClick()
        val photo = gallery.photos[1]
        compose.onNodeWithText("Фото: ${photo.author} · ${photo.license}").assertExists()
        compose.waitUntil(20_000) {
            DikoraAssetBitmapCache.get(DikoraAssetBitmapCache.key(photo.path, KNOWLEDGE_READER_IMAGE_EDGE)) != null
        }
        capture("perch-320")
        compose.onNodeWithTag("v107-photo-1").performClick()
        compose.onNodeWithContentDescription("Увеличить").assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithContentDescription("Увеличить").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "200 %"))
        compose.onNodeWithContentDescription("Сбросить увеличение").performClick().assertIsNotEnabled()
        compose.onNodeWithTag("reference-viewer").performTouchInput { swipeLeft() }
        compose.onNodeWithText("3 из 3").assertIsDisplayed()
        compose.onNodeWithContentDescription("Закрыть").performClick()
        compose.onNodeWithTag("v107-photo-indicator").assertTextEquals("3 / 3")
        compose.runOnIdle { RuntimeEnvironment.setQualifiers("ru-rRU-sw320dp-w844dp-h320dp-land-mdpi") }
        scenario.recreate()
        scenario.onActivity { attach(it) }
        compose.waitForIdle()
        checkWindow(844)
        assertEquals(Configuration.ORIENTATION_LANDSCAPE, compose.activity.resources.configuration.orientation)
        compose.onNodeWithTag("v107-photo-indicator").assertTextEquals("3 / 3")
        compose.onNodeWithTag("v107-photo-credit").assertExists()
    }
}
