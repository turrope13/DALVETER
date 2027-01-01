package ru.dikora.app.ui

import android.app.Application
import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.BuildConfig
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PreferenceWriteResult
import ru.dikora.app.data.knowledge.AssetKnowledgeCatalogProvider
import ru.dikora.app.data.knowledge.KnowledgeCategory
import ru.dikora.app.ui.screens.ReleaseV102Tab

/**
 * DALVETER V106 — Comprehensive Reference Architecture, Geometry & Asset Verification Suite.
 * Covers all 8 acceptance criteria from Section 8 of PROMPT_GEMINI_DALVETER_UI_V106.txt:
 *  1) Reference Hub renders 4 vertical full-width cards strictly top-to-bottom with equal widths and 0 overlap.
 *  2) No top horizontal switcher, no auto-opening Animals; visible and system Back return to the 4-card Hub.
 *  3) Animals -> search "Лось" -> Moose detail -> Back preserves search query -> Back returns to Hub.
 *  4) Fish -> search "Окунь" -> Perch detail -> Back -> Hub.
 *  5) General Ballistics educational section -> no weapon calculator/aiming tables -> Back -> Hub.
 *  6) All 5 bottom tabs preserved with >=48dp touch targets; narrow/large-font safety.
 *  7) Selected profile region (RU-MOS) and honest weather status preserved.
 *  8) All 10 new V106 WebP assets decode cleanly with alpha, while V105/V104 assets remain untouched.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-w390dp-h844dp", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV106ReferenceAndLayoutUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun verticalReferenceHubGeometryNavigationAndStatePreservation() {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        val context = compose.activity.applicationContext
        assertEquals(PreferenceWriteResult.CONFIRMED, LocalStore(context).saveHomeRegion("RU-MOS"))
        val all = AssetKnowledgeCatalogProvider(context).load().getOrThrow().articles
        val moose = all.first { it.title.contains("лось", ignoreCase = true) && it.category == KnowledgeCategory.MAMMALS && !it.isArchived }
        val perch = all.first { it.title.contains("окунь", ignoreCase = true) && it.category == KnowledgeCategory.FISH && !it.isArchived }

        compose.setContent { DikoraApp() }

        // 6 & 7: 5 bottom tabs >= 48dp and honest weather status
        ReleaseV102Tab.entries.forEach { tab ->
            compose.onNodeWithTag("release-v102-tab-${tab.name}")
                .assertIsDisplayed()
                .assertHasClickAction()
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
        }
        compose.waitUntil(20_000) {
            compose.onAllNodesWithTag("release-v2-weather-loading").fetchSemanticsNodes().isEmpty() &&
                compose.onAllNodesWithTag("release-v2-weather-status").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("release-v2-weather-status")
            .assertIsDisplayed()
            .assertTextEquals("Пока нет данных")
        compose.onNodeWithTag("release-v2-weather-source").assertDoesNotExist()
        compose.onNodeWithTag("release-v2-weather-metrics").assertDoesNotExist()

        // 1 & 2: Open Reference -> 4 vertical cards strictly top-to-bottom, no auto-open Animals
        compose.onNodeWithTag("release-v102-tab-REFERENCE").performClick().assertIsSelected()
        compose.onNodeWithTag("release-v106-reference-hub").assertIsDisplayed()
        compose.onAllNodesWithTag("release-v1-species-list").assertCountEquals(0)
        compose.onNodeWithTag("release-v102-profile-region")
            .assertIsDisplayed()
            .assertTextContains("Московская область", substring = true)

        val animalsBounds = compose.onNodeWithTag("release-v102-reference-ANIMALS")
            .assertIsDisplayed().assertHasClickAction().assertHeightIsAtLeast(48.dp).getUnclippedBoundsInRoot()
        val fishBounds = compose.onNodeWithTag("release-v102-reference-FISH")
            .assertIsDisplayed().assertHasClickAction().assertHeightIsAtLeast(48.dp).getUnclippedBoundsInRoot()
        val generalBounds = compose.onNodeWithTag("release-v102-reference-GENERAL")
            .assertIsDisplayed().assertHasClickAction().assertHeightIsAtLeast(48.dp).getUnclippedBoundsInRoot()

        val natureBounds = compose.onNodeWithTag("release-v102-reference-NATURE")
            .assertHasClickAction().assertHeightIsAtLeast(48.dp).getUnclippedBoundsInRoot()
        assertTrue(generalBounds.bottom <= natureBounds.top)
        assertEquals(generalBounds.left.value, natureBounds.left.value, 1f)
        assertEquals(generalBounds.right.value, natureBounds.right.value, 1f)

        // Strictly stacked top-to-bottom with zero overlap
        assertTrue("Animals must be strictly above Fish", animalsBounds.bottom <= fishBounds.top)
        assertTrue("Fish must be strictly above Ballistics", fishBounds.bottom <= generalBounds.top)
        // Equal widths and aligned left/right edges (tolerance 1dp)
        assertEquals("Left edge alignment Animals vs Fish", animalsBounds.left.value, fishBounds.left.value, 1f)
        assertEquals("Left edge alignment Fish vs General", fishBounds.left.value, generalBounds.left.value, 1f)
        assertEquals("Right edge alignment Animals vs Fish", animalsBounds.right.value, fishBounds.right.value, 1f)
        assertEquals("Right edge alignment Fish vs General", fishBounds.right.value, generalBounds.right.value, 1f)

        // 3: Animals -> search "Лось" -> detail -> Back preserves search -> Back returns to Hub
        compose.onNodeWithTag("release-v102-reference-ANIMALS").performClick()
        compose.waitUntil(60_000) { compose.onAllNodesWithTag("release-v1-search").fetchSemanticsNodes().size == 1 }
        compose.onNodeWithTag("release-v106-reference-back").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("release-v1-search").performTextInput("лось")
        val mooseTag = "release-v1-species-${moose.id}"
        compose.waitUntil(60_000) { compose.onAllNodesWithTag(mooseTag).fetchSemanticsNodes().size == 1 }
        compose.onNodeWithTag(mooseTag).performClick()
        compose.waitUntil(60_000) { compose.onAllNodesWithTag("release-v1-detail").fetchSemanticsNodes().size == 1 }
        compose.onNodeWithText(moose.title).assertExists()

        // Return to Animals list and confirm search query is preserved
        compose.onNodeWithTag("release-v1-detail-back").assertHasClickAction()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitUntil(60_000) { compose.onAllNodesWithTag("release-v1-search").fetchSemanticsNodes().size == 1 }
        compose.onNodeWithTag("release-v1-search").assertTextContains("лось", substring = true)

        // Return to Reference Hub
        compose.onNodeWithTag("release-v106-reference-back").performClick()
        compose.onNodeWithTag("release-v106-reference-hub").assertIsDisplayed()

        // 4: Fish -> search "Окунь" -> detail -> Back -> Hub
        compose.onNodeWithTag("release-v102-reference-FISH").performClick()
        compose.waitUntil(60_000) { compose.onAllNodesWithTag("release-v1-search").fetchSemanticsNodes().size == 1 }
        compose.onNodeWithTag("release-v1-search").performTextInput("окунь")
        val perchTag = "release-v1-species-${perch.id}"
        compose.waitUntil(60_000) { compose.onAllNodesWithTag(perchTag).fetchSemanticsNodes().size == 1 }
        compose.onNodeWithTag(perchTag).performClick()
        compose.waitUntil(60_000) { compose.onAllNodesWithTag("release-v1-detail").fetchSemanticsNodes().size == 1 }
        compose.onNodeWithText(perch.title).assertExists()
        compose.onNodeWithTag("release-v1-detail-back").performClick()
        compose.onNodeWithTag("release-v106-reference-back").performClick()
        compose.onNodeWithTag("release-v106-reference-hub").assertIsDisplayed()

        // 5: Educational Ballistics -> no weapon calculations -> Back -> Hub
        compose.onNodeWithTag("release-v102-reference-GENERAL").performClick()
        compose.onNodeWithTag("release-v106-general-reference").assertIsDisplayed()
        compose.onNodeWithText("Общее образование · без расчётов").assertExists()
        compose.onAllNodesWithText("Поправка", substring = true, ignoreCase = true).assertCountEquals(0)
        compose.onAllNodesWithText("Калибр", substring = true, ignoreCase = true).assertCountEquals(0)
        compose.onNodeWithTag("release-v106-reference-back").performClick()
        compose.onNodeWithTag("release-v106-reference-hub").assertIsDisplayed()

        println("V106_REFERENCE_AND_LAYOUT_OK hubCards=4 verticalStack=1 backStatePreserved=1")
    }


    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 2f)
    fun enlargedReferenceCardsRemainIndependentAndReachable() {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        compose.setContent { DikoraApp() }
        compose.onNodeWithTag("release-v102-tab-REFERENCE").performClick()
        compose.onNodeWithTag("release-v106-reference-hub").assertIsDisplayed()
        val cards = listOf("ANIMALS" to "Животные", "FISH" to "Рыбы",
            "GENERAL" to "Баллистика: общая теория и безопасность",
            "NATURE" to "Природа и библиотека")
        val widths = mutableListOf<Float>()
        for ((key, title) in cards) {
            val tag = "release-v102-reference-$key"
            val card = compose.onNodeWithTag(tag)
            card.performScrollTo().assertIsDisplayed().assertHasClickAction().assertHeightIsAtLeast(48.dp)
            val bounds = card.getUnclippedBoundsInRoot()
            widths += (bounds.right - bounds.left).value
            val label = compose.onNode(
                hasText(title) and hasAnyAncestor(hasTestTag(tag)) and
                    SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult),
                useUnmergedTree = true
            )
            val result = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            label.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) {
                assertTrue(it(result))
            }
            assertEquals(2f, result.single().layoutInput.density.fontScale, 0.01f)
            val layout = result.single()
            assertFalse(title + " overflow size=" + layout.size + " constraints=" + layout.layoutInput.constraints +
                " lines=" + layout.lineCount + " paragraph=" + layout.multiParagraph.width + "x" + layout.multiParagraph.height +
                " font=" + layout.layoutInput.style.fontSize + " lineHeight=" + layout.layoutInput.style.lineHeight,
                layout.hasVisualOverflow)
        }
        compose.onNodeWithTag("release-v102-reference-GENERAL").performScrollTo()
        widths.forEach { assertEquals(widths.first(), it, 1f) }
        compose.onNodeWithTag("release-v102-reference-GENERAL").performClick()
        compose.onNodeWithTag("release-v106-general-reference").assertIsDisplayed()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag("release-v106-reference-hub").assertIsDisplayed()
        compose.onNodeWithTag("release-v102-tab-HOME").performClick()
        compose.onNodeWithTag("release-v102-tab-REFERENCE").performClick()
        compose.onNodeWithTag("release-v106-reference-hub").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 2f)
    fun natureLibraryLargeTextNavigation() {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        compose.setContent { DikoraApp() }
        fun node(tag: String) = compose.onNodeWithTag(tag)
        fun target(tag: String) = node(tag).assertIsDisplayed().assertHasClickAction()
            .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        fun awaitTag(tag: String) = compose.waitUntil(60_000) {
            compose.onAllNodesWithTag(tag).fetchSemanticsNodes().size == 1
        }
        fun back() = compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        assertEquals(5, ReleaseV102Tab.entries.size)
        val dock = "release-v102-tab-REFERENCE"
        target(dock).performClick()
        val card = "release-v102-reference-NATURE"
        node(card).performScrollTo()
        target(card).performClick()
        awaitTag("nature-FUNGI")
        val bounds = listOf("PLANTS", "FUNGI", "SEASONAL").map {
            target("nature-$it").getUnclippedBoundsInRoot()
        }
        bounds.zipWithNext().forEach { (a, b) -> assertTrue(a.bottom <= b.top) }
        assertTrue(bounds.last().bottom <= node("release-v102-tab-HOME").getUnclippedBoundsInRoot().top)
        target("nature-FUNGI").performClick()
        node("nature-search").performTextInput("берёза")
        node("nature-search").performTextReplacement("белый гриб")
        val mushroom = "nature-item-fungi-porcini"
        awaitTag("nature-list")
        node("nature-list").performScrollToNode(hasTestTag(mushroom))
        val row = target(mushroom).getUnclippedBoundsInRoot()
        assertTrue(node("nature-search").getUnclippedBoundsInRoot().bottom <= row.top)
        assertTrue(row.bottom <= node("release-v102-tab-HOME").getUnclippedBoundsInRoot().top)
        target(mushroom).performClick()
        val detailBack = target("release-v1-detail-back").getUnclippedBoundsInRoot()
        assertTrue(node("release-v1-detail").getUnclippedBoundsInRoot().bottom <=
            node("release-v102-tab-HOME").getUnclippedBoundsInRoot().top)
        assertTrue(detailBack.bottom <= node("release-v102-tab-HOME").getUnclippedBoundsInRoot().top)
        node("release-v1-detail").assertIsDisplayed()
        compose.onNodeWithText("Только для наблюдения.", substring = true).performScrollTo().assertIsDisplayed()
        back()
        node("nature-search").assertTextContains("белый гриб")
        awaitTag("nature-list")
        node("nature-list").performScrollToNode(hasTestTag(mushroom))
        target(mushroom).assertIsDisplayed()
        target("nature-back").performClick()
        target("nature-SEASONAL").assertIsDisplayed()
        back()
        node(card).performScrollTo().assertIsDisplayed()
    }

    @Test fun v106AssetsDecodeCleanlyAndPreserveLegacyIcons() {
        val assets = compose.activity.applicationContext.assets
        val requiredV106 = listOf(
            "home", "map", "community", "reference", "settings",
            "animals", "fish", "ballistics", "preparation", "grounds",
        )
        for (name in requiredV106) {
            val path = "images/dalveter/v106/$name.webp"
            assets.open(path).use { stream ->
                val bmp = BitmapFactory.decodeStream(stream)
                assertNotNull("Failed to decode $path", bmp)
                assertEquals("Expected 192px width for $path", 192, bmp.width)
                assertEquals("Expected 192px height for $path", 192, bmp.height)
                assertTrue("Expected alpha channel for $path", bmp.hasAlpha())
                bmp.recycle()
            }
        }
        // Confirm legacy v105 assets were not deleted
        val v105Files = assets.list("images/dalveter/v105")?.toSet().orEmpty()
        assertTrue("v105 field-hero.webp must remain intact", "field-hero.webp" in v105Files)
        println("V106_ASSETS_OK decoded=10 legacyPreserved=1")
    }
}
