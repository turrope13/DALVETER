package ru.dikora.app.ui

import android.Manifest
import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.BuildConfig
import ru.dikora.app.DikoraApp
import ru.dikora.app.ReleaseV1App
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.grounds.HuntingGroundCatalog
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.ui.screens.ReleaseV1Tab
import ru.dikora.app.ui.screens.releaseV1Species

/** Actual Android Compose first-release graph, enlarged text, no online map consent or external links. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 2f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV1CompactRootUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val tabRole = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
    private fun tabTag(tab: ReleaseV1Tab) = "release-v1-tab-" + tab.name
    private fun tab(tab: ReleaseV1Tab) = compose.onNodeWithTag(tabTag(tab))

    private fun awaitTag(tag: String) {
        compose.waitUntil(60_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().size == 1 }
    }

    private fun assertTabLabels() {
        compose.onAllNodes(tabRole).assertCountEquals(5)
        for (destination in ReleaseV1Tab.entries) {
            val tag = tabTag(destination)
            tab(destination).assertIsDisplayed().assertHasClickAction().assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
            val label = compose.onNode(
                hasText(destination.label) and hasAnyAncestor(hasTestTag(tag)) and
                    SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
                useUnmergedTree = true
            )
            label.assertIsDisplayed()
            val actual = label.getBoundsInRoot()
            val full = label.getUnclippedBoundsInRoot()
            assertEquals(destination.label + " clipped width", (full.right - full.left).value, (actual.right - actual.left).value, 1f)
            assertEquals(destination.label + " clipped height", (full.bottom - full.top).value, (actual.bottom - actual.top).value, 1f)
            val result = mutableListOf<TextLayoutResult>()
            label.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(result)) }
            val layout = result.single()
            assertEquals(destination.label, layout.layoutInput.text.text)
            assertEquals("Do not shrink the system font scale", 2f, layout.layoutInput.density.fontScale, 0.01f)
            println("V1_TAB_LAYOUT tab=${destination.name} " +
                "labelDp=${(actual.right - actual.left).value}x${(actual.bottom - actual.top).value} " +
                "sizePx=${layout.size.width}x${layout.size.height} " +
                "paragraphPx=${layout.multiParagraph.width}x${layout.multiParagraph.height} " +
                "constraints=${layout.layoutInput.constraints} maxLines=${layout.layoutInput.maxLines} " +
                "lineCount=${layout.lineCount} softWrap=${layout.layoutInput.softWrap} " +
                "overflowWidth=${layout.didOverflowWidth} overflowHeight=${layout.didOverflowHeight}")
            assertFalse(destination.label + " has text overflow", layout.hasVisualOverflow)
        }
    }

    private fun back(requiredMarker: String) {
        compose.runOnIdle {
            val dispatcher = compose.activity.onBackPressedDispatcher
            assertTrue(requiredMarker, dispatcher.hasEnabledCallbacks())
            dispatcher.onBackPressed()
        }
    }

    @Test fun enlargedRootTabsAndSystemBackFromGroundDetails() {
        val context = compose.activity.applicationContext
        shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(
            Manifest.permission.INTERNET, Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        val assets = AssetKnowledgeCatalogProvider(context).load().getOrThrow().articles
            .map { KnowledgeEntry(it, KnowledgePersonalRecord(it.id)) }
        val animal = releaseV1Species(assets, ReleaseV1Tab.ANIMALS).first()
        val firstGround = HuntingGroundCatalog.load(context).entries.first()
        val store = LocalStore(context)
        compose.setContent {
            if (BuildConfig.DALVETER_RELEASE_V1) DikoraApp() else ReleaseV1App(context, store)
        }
        awaitTag("release-v1-species-list")
        assertTabLabels()
        tab(ReleaseV1Tab.ANIMALS).assertIsSelected()
        val animalTag = "release-v1-species-" + animal.article.id
        awaitTag(animalTag)
        compose.onNodeWithTag(animalTag).assertIsDisplayed().performClick()
        awaitTag("release-v1-detail")
        back("V1_SPECIES_BACK_HANDLER_REQUIRED")
        awaitTag("release-v1-species-list")
        tab(ReleaseV1Tab.FISH).performClick()
        awaitTag("release-v1-species-list")
        tab(ReleaseV1Tab.FISH).assertIsSelected()
        tab(ReleaseV1Tab.MAP).performClick()
        tab(ReleaseV1Tab.MAP).assertIsSelected()
        compose.onNodeWithContentDescription("Обзор Северной Евразии").performScrollTo().assertIsDisplayed()
        // Only the locally bundled image is used. Do not select the online map button.
        compose.onNodeWithText("Выбрать хозяйство или угодье").performScrollTo().assertIsDisplayed().performClick()
        tab(ReleaseV1Tab.GROUNDS).assertIsSelected()
        awaitTag("v1-grounds-search")
        val groundTag = "v1-ground-" + firstGround.id
        awaitTag(groundTag)
        compose.onNodeWithTag(groundTag).assertIsDisplayed().performClick()
        awaitTag("v1-ground-back")
        println("V1_COMPACT_ROOT_PRE_BACK_OK tabs=5 speciesBack=1 bundledMap=1 groundsDetail=1")
        back("V1_GROUND_BACK_HANDLER_REQUIRED")
        awaitTag("v1-grounds-search")
        tab(ReleaseV1Tab.GROUNDS).assertIsSelected()
        tab(ReleaseV1Tab.PREPARATION).performClick()
        tab(ReleaseV1Tab.PREPARATION).assertIsSelected()
        awaitTag("v1-preparation-title-input")
        compose.onNodeWithTag("v1-preparation-title-input").performScrollTo().assertIsDisplayed().assertIsEnabled()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsActions.SetText))
        compose.onNodeWithText("Что взять?", useUnmergedTree = true).assertIsDisplayed()
        assertTabLabels()
        println("V1_COMPACT_ROOT_OK tabs=5 fontScale=2 speciesBack=1 groundBack=1 mapOffline=1 preparation=1 actualFlag=${if (BuildConfig.DALVETER_RELEASE_V1) 1 else 0}")
    }
}
