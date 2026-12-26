package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.screens.HomeDashboardBlock
import ru.dikora.app.ui.screens.HomeDashboardInfoPanel
import ru.dikora.app.ui.theme.DalveterIconKey
import ru.dikora.app.ui.theme.DikoraAppearanceTheme

/** Production card, synthetic content only. No preference writes or real location. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w844dp-h844dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeV2AlignmentUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun portrait390TitleBaselineAndActualCtaLineCenters() = verify(390, 844, 1f)
    @Test fun narrow320LargeFontTitleBaselineAndActualCtaLineCenters() = verify(320, 760, 2f)
    @Test fun landscapeLargeFontTitleBaselineAndActualCtaLineCenters() = verify(844, 390, 2f)

    private data class CardSpec(val tag: String, val title: String, val caption: String, val subtitle: String, val icon: DalveterIconKey)
    private val cards = listOf(
        CardSpec("weather", "Погода", "Подробнее о погоде", "Нет сохранённых данных", DalveterIconKey.WEATHER),
        CardSpec("outing", "Выезд", "Начать выезд", "Подготовка, планирование и запись", DalveterIconKey.NAV_OUTING),
        CardSpec("community", "Сообщество", "Открыть сообщество", "Мои материалы", DalveterIconKey.PROFILE),
    )

    private fun verify(width: Int, height: Int, font: Float) {
        val clicks = mutableListOf<String>()
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, font)) {
                DikoraAppearanceTheme(false, AppearanceSettings(basePalette = AppearanceBasePalette.TAIGA,
                    motion = AppearanceMotion.OFF)) {
                    Column(Modifier.size(width.dp, height.dp).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        cards.forEach { spec ->
                            HomeDashboardBlock(spec.tag, spec.title, spec.icon, spec.caption, { clicks += spec.tag },
                                subtitle = spec.subtitle) {
                                HomeDashboardInfoPanel { Text("Локальные данные", style = MaterialTheme.typography.bodySmall) }
                            }
                        }
                    }
                }
            }
        }
        val origins = mutableListOf<Pair<Float, Float>>()
        var cardWidth: Int? = null
        for (spec in cards) {
            val cardTag = hasTestTag("home-block-${spec.tag}")
            val title = compose.onNode(hasText(spec.title) and hasAnyAncestor(cardTag), useUnmergedTree = true)
            title.performScrollTo().assertIsDisplayed()
            val titleNode = title.fetchSemanticsNode()
            val cardNode = compose.onNode(cardTag, useUnmergedTree = true).fetchSemanticsNode()
            val layout = textLayout(title)
            origins += (titleNode.positionInRoot.x - cardNode.positionInRoot.x) to
                (titleNode.positionInRoot.y - cardNode.positionInRoot.y + layout.getLineBaseline(0))
            cardWidth?.let { assertEquals("Card columns must match", it, cardNode.size.width) }
            cardWidth = cardNode.size.width
            assertEquals(spec.title.length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
            assertFalse(layout.didOverflowHeight || layout.multiParagraph.didExceedMaxLines)
            assertFalse((0 until layout.lineCount).any(layout::isLineEllipsized))
            val actionTag = hasTestTag("home-cta-${spec.tag}")
            val action = compose.onNode(actionTag and hasClickAction()).performScrollTo().assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            val button = action.fetchSemanticsNode()
            val caption = compose.onNode(hasText(spec.caption) and hasAnyAncestor(actionTag), useUnmergedTree = true)
            val captionNode = caption.fetchSemanticsNode()
            val cap = textLayout(caption)
            assertEquals(spec.caption.length, cap.getLineEnd(cap.lineCount - 1, visibleEnd = true))
            assertFalse(cap.didOverflowHeight || cap.multiParagraph.didExceedMaxLines)
            val buttonCenter = button.positionInRoot.x + button.size.width / 2f
            for (line in 0 until cap.lineCount) {
                val lineCenter = captionNode.positionInRoot.x + (cap.getLineLeft(line) + cap.getLineRight(line)) / 2f
                assertEquals("Actual glyph-line center ${spec.tag} line=$line", buttonCenter, lineCenter, 2f)
                assertFalse(cap.isLineEllipsized(line))
            }
            action.performTouchInput { click(center) }
        }
        for (origin in origins) {
            assertEquals("HOME_TITLE_COLUMN_MISMATCH width=$width font=$font", origins.first().first, origin.first, 1f)
            assertEquals("HOME_TITLE_BASELINE_MISMATCH width=$width font=$font", origins.first().second, origin.second, 1f)
        }
        compose.runOnIdle { assertEquals(cards.map { it.tag }, clicks) }
    }

    private fun textLayout(node: SemanticsNodeInteraction): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(results)) }
        return results.single()
    }
}

/** Actual Home entry point on a synthetic Robolectric Application. No navigation
 * or map-consent action. Restore exact presence/raw type of the one fixture key. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w440dp-h844dp-mdpi", fontScale = 1.25f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeV2ShortcutAlignmentUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun enlargedHorizontalShortcutsHaveEqualGeometryAndIndependentTargets() = verify(440, true)

    @Test
    @Config(qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1.25f)
    fun enlargedNarrowShortcutsRemainIntentionallyStacked() = verify(390, false)

    private fun verify(width: Int, horizontal: Boolean) {
        val context = compose.activity.applicationContext
        val prefs = context.getSharedPreferences("dikora_local", android.content.Context.MODE_PRIVATE)
        val appearancePrefs=context.getSharedPreferences(ru.dikora.app.data.appearance.AppearancePreferences.PREFERENCES_NAME, android.content.Context.MODE_PRIVATE)
        val appearanceKey=ru.dikora.app.data.appearance.AppearancePreferences.DOCUMENT_KEY
        val appearanceBefore=appearancePrefs.all.toMap()
        assertFalse("Fresh appearance document must be absent",appearancePrefs.contains(appearanceKey))
        val key = "welcome_complete"
        val before = prefs.all.toMap()
        val old = before[key]
        check(old == null || old is Boolean) { "Unexpected nonboolean synthetic welcome fixture" }
        assertTrue(prefs.edit().putBoolean(key, true).commit())
        try {
            var measuredWidth = 0
            var measuredFont = 0f
            compose.setContent {
                val configuration = androidx.compose.ui.platform.LocalConfiguration.current
                val density = LocalDensity.current
                androidx.compose.runtime.SideEffect {
                    measuredWidth = configuration.screenWidthDp
                    measuredFont = density.fontScale
                }
                ru.dikora.app.DikoraApp()
            }
            val home = hasTestTag("home-journal-CREATE")
            compose.waitUntil(15_000) { compose.onAllNodes(home).fetchSemanticsNodes().size == 1 }
            compose.runOnIdle {
                assertEquals(width, measuredWidth)
                assertEquals(1.25f, measuredFont, 0f)
            }
            compose.onNodeWithTag("dv_nav_swiss_surface",useUnmergedTree=true).assertIsDisplayed()
            compose.onNode(home).performScrollToNode(hasTestTag("home-swiss-title-outing"))
            compose.onNodeWithTag("home-swiss-title-outing",useUnmergedTree=true).assertIsDisplayed()
            assertFalse(appearancePrefs.contains(appearanceKey))
            println("HOME_SHORTCUT_FRESH_SWISS width=$width absent=1 dock=1 title=1")
            val tags = listOf("plan", "gear", "diary")
            val targets = tags.map { tag ->
                compose.onNode(home).performScrollToNode(hasTestTag("home-outing-shortcut-$tag"))
                compose.onNodeWithTag("home-outing-shortcut-$tag").assertIsDisplayed()
                    .assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).fetchSemanticsNode()
            }
            val glyphs = tags.map { tag ->
                compose.onNode(home).performScrollToNode(hasTestTag("home-outing-shortcut-$tag"))
                compose.onNodeWithTag("home-outing-shortcut-icon-$tag", useUnmergedTree = true)
                    .assertIsDisplayed().assertHasNoClickAction().fetchSemanticsNode()
            }
            println("HOME_SHORTCUT_DIAG width=$width font=1.25 targets="+
                targets.joinToString(","){ "${it.size.width}:${it.size.height}:${kotlin.math.round(it.positionInRoot.x).toInt()}" }+
                " glyphs="+glyphs.joinToString(","){ "${it.size.width}:${kotlin.math.round(it.positionInRoot.x).toInt()}" })
            if (horizontal) {
                // Scroll all three into the same row for genuine shared coordinates.
                compose.onNode(home).performScrollToNode(hasTestTag("home-outing-shortcut-gear"))
                val rowTargets = tags.map { compose.onNodeWithTag("home-outing-shortcut-$it").fetchSemanticsNode() }
                val rowGlyphs = tags.map { compose.onNodeWithTag("home-outing-shortcut-icon-$it", useUnmergedTree = true).fetchSemanticsNode() }
                assertTrue("Fixture must actually take horizontal branch", rowTargets.zipWithNext().all { (a,b) ->
                    a.positionInRoot.x < b.positionInRoot.x && a.positionInRoot.x+a.size.width <= b.positionInRoot.x+1f
                })
                rowTargets.forEach { node ->
                    assertEquals("HOME_SHORTCUT_WIDTH_MISMATCH", rowTargets.first().size.width.toFloat(), node.size.width.toFloat(), 1f)
                    assertEquals("HOME_SHORTCUT_HEIGHT_MISMATCH", rowTargets.first().size.height, node.size.height)
                    assertEquals("HOME_SHORTCUT_ROW_MISMATCH", rowTargets.first().positionInRoot.y, node.positionInRoot.y, 1f)
                }
                rowGlyphs.zip(rowTargets).forEach { (glyph, target) ->
                    assertEquals("HOME_SHORTCUT_GLYPH_CENTER_MISMATCH",
                        target.positionInRoot.x + target.size.width / 2f, glyph.positionInRoot.x + glyph.size.width / 2f, 1f)
                    assertEquals("HOME_SHORTCUT_GLYPH_ROW_MISMATCH", rowGlyphs.first().positionInRoot.y, glyph.positionInRoot.y, 1f)
                }
            } else {
                // Stacked controls need equal x/width and left glyph column;
                // do not compare y across separate scroll positions.
                targets.forEach { node ->
                    assertEquals("Stacked control width", targets.first().size.width, node.size.width)
                    assertEquals("Stacked control column", targets.first().positionInRoot.x, node.positionInRoot.x, 1f)
                }
                glyphs.forEach { glyph ->
                    assertEquals("Stacked glyph column", glyphs.first().positionInRoot.x, glyph.positionInRoot.x, 1f)
                }
                assertTrue("Fixture must actually take stacked branch", targets.first().size.width > 250)
            }
        } finally {
            val edit = prefs.edit()
            if (before.containsKey(key)) edit.putBoolean(key, old as Boolean) else edit.remove(key)
            assertTrue(edit.commit())
            assertEquals("Synthetic shared preferences must remain byte-equivalent", before, prefs.all.toMap())
            assertFalse(appearancePrefs.contains(appearanceKey))
            assertEquals("Appearance document unchanged",appearanceBefore,appearancePrefs.all.toMap())
        }
    }
}
