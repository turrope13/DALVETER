package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.screens.AppearanceScreen
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.resolveDalveterAppearanceScheme

/** Actual production Appearance form and resolver/palette/badge renderers. In-memory host,
 * no root data, preferences, permissions, network or map. Only a fake submission callback. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class,
    qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppearancePremiumStylesUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private data class Recipe(val key: String, val label: String, val palette: AppearanceBasePalette,
        val badge: AppearanceBadgeStyle, val primary: String? = null, val nav: String? = null)
    private val recipes = listOf(
        Recipe("pearl", "Жемчуг / Полночь", AppearanceBasePalette.PEARL, AppearanceBadgeStyle.RELIEF),
        Recipe("forest", "Лес", AppearanceBasePalette.NATURE, AppearanceBadgeStyle.RELIEF),
        Recipe("taiga", "Тайга", AppearanceBasePalette.TAIGA, AppearanceBadgeStyle.RELIEF),
        Recipe("marble", "Мрамор", AppearanceBasePalette.MARBLE, AppearanceBadgeStyle.RELIEF),
        Recipe("wood", "Дерево", AppearanceBasePalette.WOOD, AppearanceBadgeStyle.RELIEF),
        Recipe("aurora", "Северное сияние", AppearanceBasePalette.PEARL, AppearanceBadgeStyle.RELIEF, "#7049CE", "#168C85"),
        Recipe("lake", "Горное озеро", AppearanceBasePalette.TAIGA, AppearanceBadgeStyle.RELIEF, "#246BD6", "#28765D"),
        Recipe("sunrise", "Горный рассвет", AppearanceBasePalette.WOOD, AppearanceBadgeStyle.RELIEF, "#B65C20", "#A34446"),
        Recipe("graphite", "Спокойный графит", AppearanceBasePalette.NEUTRAL, AppearanceBadgeStyle.FLAT),
        Recipe("violet", "Фиолетовый · классика", AppearanceBasePalette.VIOLET, AppearanceBadgeStyle.FLAT),
    )

    @Test fun allSevenV2RecipesAreSelectableDistinctDraftsAtDoubleFont() {
        val configuration = compose.activity.resources.configuration
        assertEquals(320, configuration.screenWidthDp)
        assertEquals(2f, configuration.fontScale, 0f)
        val submitted = mutableListOf<AppearanceSettings>()
        compose.setContent {
            DikoraAppearanceTheme(false, AppearanceSettings()) {
                AppearanceScreen(current = AppearanceSettings(), previewScheme = ::resolveDalveterAppearanceScheme,
                    onApply = { submitted.add(it) }, onBack = {})
            }
        }
        val choices = listOf(
            Triple("taiga-v2", "Тайга V2", "TAIGA_V2"),
            Triple("marble-v2", "Мрамор V2", "MARBLE_V2"),
            Triple("aurora-v2", "Северное сияние V2", "AURORA_V2"),
            Triple("graphite-v2", "Графит V2", "GRAPHITE_V2"),
            Triple("wood-v2", "Дерево V2", "WOOD_V2"),
            Triple("lake-v2", "Озеро V2", "LAKE_V2"),
            Triple("stone-v2", "Горный камень V2", "STONE_V2"),
        )
        choices.forEachIndexed { index, (key, title, palette) ->
            val tag = "appearance-ready-$key"
            // The form is an eager verticalScroll Column. Prove the exact recipe exists
            // once before scrolling, with a bounded marker instead of a semantics dump.
            assertEquals("V2_STYLE_RECIPE_REQUIRED $tag", 1,
                compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().size)
            val row = node(tag).performScrollTo().assertIsDisplayed().assertIsEnabled().assertHasClickAction()
            assertTarget(row)
            val label = compose.onNode(hasText(title) and hasAnyAncestor(hasTestTag(tag)) and
                SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
                .assertIsDisplayed()
            assertCompleteText(label, title, index)
            row.performTouchInput { click(center) }.assertIsSelected()
            node("appearance-base-$palette").performScrollTo().assertIsSelected()
            node("appearance-badge-FLAT").performScrollTo().assertIsSelected()
            node("appearance-accent-default").performScrollTo().assertIsSelected()
            node("appearance-nav-accent-inherit").performScrollTo().assertIsSelected()
            compose.runOnIdle { assertTrue("Draft cannot submit", submitted.isEmpty()) }
        }
    }

    @Test fun allTenReadyRecipesAreDistinctDraftsAndRealBadgeChoicesAtDoubleFont() {
        val configuration = compose.activity.resources.configuration
        assertEquals(320, configuration.screenWidthDp)
        assertEquals(2f, configuration.fontScale, 0f)
        val submitted = mutableListOf<AppearanceSettings>()
        compose.setContent {
            DikoraAppearanceTheme(false, AppearanceSettings()) {
                AppearanceScreen(current = AppearanceSettings(), previewScheme = ::resolveDalveterAppearanceScheme,
                    onApply = { submitted.add(it) }, onBack = {})
            }
        }
        val selectedPreset = SemanticsMatcher("Selected ready recipe") { node ->
            node.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("appearance-ready-") == true &&
                node.config.getOrNull(SemanticsProperties.Selected) == true
        }
        compose.onNodeWithTag("appearance-ready-graphite").assertIsSelected()
        recipes.forEachIndexed { index, recipe ->
            val rowTag = "appearance-ready-${recipe.key}"
            val row = node(rowTag).performScrollTo().assertIsDisplayed().assertIsEnabled().assertHasClickAction()
            assertTarget(row)
            val label = compose.onNode(hasText(recipe.label) and hasAnyAncestor(hasTestTag(rowTag)) and
                SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
                .assertIsDisplayed()
            assertCompleteText(label, recipe.label, index)
            row.performTouchInput { click(center) }.assertIsSelected()
            compose.onAllNodes(selectedPreset).assertCountEquals(1)
            node("appearance-base-${recipe.palette.name}").performScrollTo().assertIsSelected()
            node("appearance-badge-${recipe.badge.name}").performScrollTo().assertIsSelected()
            if (recipe.primary != null) {
                assertFalse(node("appearance-accent-default").performScrollTo().fetchSemanticsNode().config[SemanticsProperties.Selected])
                assertEquals(recipe.primary, editable("appearance-hex"))
                node("appearance-nav-accent-custom").performScrollTo().assertIsSelected()
                assertEquals(recipe.nav, editable("appearance-nav-hex"))
            } else {
                node("appearance-accent-default").performScrollTo().assertIsSelected()
                node("appearance-nav-accent-inherit").performScrollTo().assertIsSelected()
            }
            compose.runOnIdle { assertTrue("Preset may not submit", submitted.isEmpty()) }
        }
        // Real HomePremiumBadge sample of each style in both actual draft palette modes.
        for (style in AppearanceBadgeStyle.entries) for (index in 0..1) {
            val example = compose.onNodeWithTag("appearance-badge-example-${style.name}-$index", useUnmergedTree = true)
                .performScrollTo().assertIsDisplayed().assertHasNoClickAction()
            assertEquals(1, compose.onAllNodes(hasTestTag("appearance-badge-example-${style.name}-$index"), useUnmergedTree = true).fetchSemanticsNodes().size)
            example.assertWidthIsEqualTo(56.dp).assertHeightIsEqualTo(56.dp)
            assertUnclipped(example)
        }
        // A manual relief choice and functional vector pack are independent draft options.
        node("appearance-badge-RELIEF").performScrollTo().assertIsEnabled().performTouchInput { click(center) }.assertIsSelected()
        node("appearance-pack-ROUNDED").performScrollTo().assertIsEnabled().performTouchInput { click(center) }.assertIsSelected()
        node("appearance-badge-RELIEF").performScrollTo().assertIsSelected()
        compose.onAllNodes(selectedPreset).assertCountEquals(0)
        compose.onNodeWithText("Светлая тема").performScrollTo().assertIsDisplayed().assertHasNoClickAction()
        compose.onNodeWithText("Тёмная тема").performScrollTo().assertIsDisplayed().assertHasNoClickAction()
        node("appearance-apply").performScrollTo().assertIsEnabled().performTouchInput { click(center) }
        node("appearance-confirm").assertIsDisplayed().assertIsEnabled()
        compose.onNode(hasText("Значки главной: Объёмные декоративные") and hasAnyAncestor(hasTestTag("appearance-confirm-body")))
            .performScrollTo().assertIsDisplayed()
        node("appearance-cancel-confirm").assertIsDisplayed().performTouchInput { click(center) }
        node("appearance-confirm").assertDoesNotExist()
        compose.runOnIdle { assertTrue("Cancel may not submit", submitted.isEmpty()) }
    }

    private fun node(tag: String) = compose.onNodeWithTag(tag)
    private fun editable(tag: String): String = node(tag).performScrollTo().assertIsDisplayed().fetchSemanticsNode()
        .config[SemanticsProperties.EditableText].text

    private fun assertTarget(target: SemanticsNodeInteraction) {
        target.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        val actual = target.fetchSemanticsNode()
        val touchWidth = with(actual.layoutInfo.density) { actual.touchBoundsInRoot.width.toDp() }
        val touchHeight = with(actual.layoutInfo.density) { actual.touchBoundsInRoot.height.toDp() }
        assertTrue("Actual target must retain at least48dp", touchWidth >= 48.dp && touchHeight >= 48.dp)
        assertUnclipped(target)
    }

    private fun assertCompleteText(node: SemanticsNodeInteraction, label: String, index: Int) {
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        val result = layouts.single()
        assertEquals(label, result.layoutInput.text.text)
        assertEquals(2f, result.layoutInput.density.fontScale, 0f)
        val lineCount = result.lineCount
        val lastEnd = if (lineCount > 0) result.getLineEnd(lineCount - 1, visibleEnd = true) else -1
        val lastBottom = if (lineCount > 0) result.getLineBottom(lineCount - 1) else -1f
        val ellipsized = (0 until lineCount).any(result::isLineEllipsized)
        val left = (0 until lineCount).minOfOrNull(result::getLineLeft) ?: 0f
        val right = (0 until lineCount).maxOfOrNull(result::getLineRight) ?: 0f
        fun bound(value: Int) = value.coerceIn(-1, 99999)
        fun px(value: Float) = if (value.isFinite()) bound(kotlin.math.ceil(value).toInt()) else -1
        val diagnostic = "DV_APPEARANCE_LAYOUT widthPx=${bound(result.size.width)} heightPx=${bound(result.size.height)} " +
            "paragraphWidthPx=${px(result.multiParagraph.width)} paragraphHeightPx=${px(result.multiParagraph.height)} " +
            "overflowWidth=${result.didOverflowWidth} overflowHeight=${result.didOverflowHeight} " +
            "lines=${bound(lineCount)} lastEnd=${bound(lastEnd)} expectedEnd=${bound(label.length)} ellipsized=$ellipsized leftPx=${px(left)} rightPx=${px(right)} bottomPx=${px(lastBottom)}"
        assertTrue("Preset index outside fixed fixture", index in 0..9)
        assertFalse(diagnostic, result.didOverflowHeight || result.multiParagraph.didExceedMaxLines)
        assertTrue(result.lineCount > 0 && !result.multiParagraph.didExceedMaxLines &&
            (0 until result.lineCount).none(result::isLineEllipsized))
        assertEquals(label.length, result.getLineEnd(result.lineCount-1, visibleEnd = true))
        assertUnclipped(node)
    }

    private fun assertUnclipped(node: SemanticsNodeInteraction) {
        val visible = node.getBoundsInRoot(); val full = node.getUnclippedBoundsInRoot()
        assertEquals((full.right-full.left).value, (visible.right-visible.left).value, 1f)
        assertEquals((full.bottom-full.top).value, (visible.bottom-visible.top).value, 1f)
    }
}
