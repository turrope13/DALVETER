package ru.dikora.app.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PreferenceWriteResult
import ru.dikora.app.data.appearance.AppearanceCardShape
import ru.dikora.app.data.appearance.AppearanceDensity
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearancePreferences
import ru.dikora.app.data.appearance.AppearanceSettings

/** Actual guest Home, synthetic app storage only. No weather refresh, map or outing operation is fired. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeExpressiveBadgeUiTest {
    @get:Rule val compose = createComposeRule()

    private data class Dashboard(val tag: String, val title: String, val action: String, val ready: String)
    private val cards = listOf(
        Dashboard("weather", "Погода", "Подробнее о погоде", "Нет сохранённых данных"),
        Dashboard("outing", "Выезд", "Начать выезд", "Подготовка, планирование и запись"),
        Dashboard("community", "Сообщество", "Открыть сообщество", "Нет локальных черновиков")
    )

    @Test fun enlargedDecorativeBadgesKeepNormalCardSymmetryAndLabels() = verify(390, 1f)

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f)
    fun compactDoubleFontKeepsFullTitlesAndAllActionTargets() = verify(320, 2f)

    @Test fun normalRoundedCompactAppearanceKeepsEqualCards() = verify(390, 1f, roundedCompact())

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f)
    fun roundedCompactAppearanceStillKeepsDoubleFontActionTargets() = verify(320, 2f, roundedCompact())

    @Test fun frostChevronKeepsNormalGeometryAndTargets() = verify(390, 1f,
        AppearanceSettings(glassMode = AppearanceGlassMode.FROST, glassIntensity = 100))

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f)
    fun clearChevronKeepsDoubleFontGeometryAndTargets() = verify(320, 2f,
        roundedCompact().copy(glassMode = AppearanceGlassMode.CLEAR, glassIntensity = 100))

    private fun roundedCompact() = AppearanceSettings(
        cardShape = AppearanceCardShape.ROUNDED,
        density = AppearanceDensity.COMPACT,
    )

    private fun verify(width: Int, font: Float, appearance: AppearanceSettings? = null) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalStore(context)
        val oldWelcome = store.hasCompletedWelcome
        val ap = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, android.content.Context.MODE_PRIVATE)
        val ak = AppearancePreferences.DOCUMENT_KEY
        val beforeAppearance = ap.all.toMap()
        check(!beforeAppearance.containsKey(ak) || beforeAppearance[ak] is String)
        val selected = appearance ?: AppearanceSettings()
        var androidWidth = 0
        var androidFont = 0f
        var composeDensity = 0f
        var composeFont = 0f
        try {
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(true))
            assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.save(context, selected))
            assertEquals(selected, AppearancePreferences.read(context))
            compose.setContent {
                val configuration = LocalContext.current.resources.configuration
                val density = LocalDensity.current
                SideEffect {
                    androidWidth = configuration.screenWidthDp
                    androidFont = configuration.fontScale
                    composeDensity = density.density
                    composeFont = density.fontScale
                }
                Box(Modifier.fillMaxSize()) { DikoraApp() }
            }
            val home = hasTestTag("home-journal-CREATE")
            compose.waitUntil(15_000) { compose.onAllNodes(home).fetchSemanticsNodes().size == 1 }
            compose.runOnIdle {
                assertEquals(width, androidWidth)
                assertEquals(font, androidFont, 0f)
                assertEquals(1f, composeDensity, 0f)
                assertEquals(font, composeFont, 0f)
            }
            val list = compose.onNode(home)
            val anchors = mutableListOf<Float>()
            for (item in cards) {
                val cardTag = hasTestTag("home-block-${item.tag}")
                val badgeTag = hasTestTag("home-expressive-icon-${item.tag}")
                val actionTag = hasTestTag("home-cta-${item.tag}")
                val chevronTag = hasTestTag("home-forward-chevron-${item.tag}")
                val title = layoutMatcher(item.title) and hasAnyAncestor(cardTag)
                val actionText = layoutMatcher(item.action) and hasAnyAncestor(actionTag)
                list.performScrollToNode(badgeTag)
                compose.waitUntil(15_000) {
                    compose.onAllNodes(hasText(item.ready) and hasAnyAncestor(cardTag), useUnmergedTree = true)
                        .fetchSemanticsNodes().isNotEmpty()
                }
                val card = compose.onNode(cardTag, useUnmergedTree = true).assertWidthIsEqualTo((width - 36).dp)
                if (font == 1f) card.assertHeightIsEqualTo(198.dp)
                anchors += card.fetchSemanticsNode().boundsInRoot.left
                val badge = compose.onNode(badgeTag, useUnmergedTree = true).assertIsDisplayed()
                    .assertWidthIsEqualTo(56.dp).assertHeightIsEqualTo(56.dp)
                badge.assert(hasClickAction().not())
                list.performScrollToNode(title)
                assertCompleteText(compose.onNode(title, useUnmergedTree = true), item.title, font)
                list.performScrollToNode(actionTag)
                val target = compose.onNode(actionTag).assertIsDisplayed().assertIsEnabled().assertHasClickAction()
                    .assertHeightIsAtLeast(if (font == 2f) 80.dp else 48.dp)
                val arrow = compose.onNode(chevronTag, useUnmergedTree = true).assertIsDisplayed()
                    .assertWidthIsEqualTo(30.dp).assertHeightIsEqualTo(30.dp)
                arrow.assert(hasClickAction().not())
                val targetBounds = target.fetchSemanticsNode().boundsInRoot
                val arrowBounds = arrow.fetchSemanticsNode().boundsInRoot
                assertTrue("Decorative arrow must stay inside the existing target", arrowBounds.left >= targetBounds.left &&
                    arrowBounds.right <= targetBounds.right && arrowBounds.top >= targetBounds.top &&
                    arrowBounds.bottom <= targetBounds.bottom)
                assertCompleteText(compose.onNode(actionText, useUnmergedTree = true), item.action, font)
            }
            assertTrue("Equal horizontal gutters", anchors.all { kotlin.math.abs(it - anchors.first()) <= 1f })
        } finally {
            val restoreAppearance = ap.edit()
            if (beforeAppearance.containsKey(ak)) restoreAppearance.putString(ak, beforeAppearance[ak] as String)
            else restoreAppearance.remove(ak)
            assertTrue(restoreAppearance.commit())
            assertEquals(beforeAppearance, ap.all.toMap())
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(oldWelcome))
        }
    }

    private fun layoutMatcher(text: String): SemanticsMatcher = hasText(text) and
        SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)

    private fun assertCompleteText(node: SemanticsNodeInteraction, text: String, font: Float) {
        val layouts = mutableListOf<TextLayoutResult>()
        node.assertIsDisplayed().performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
            assertTrue("Real label layout required: $text", it(layouts))
        }
        val layout = layouts.single()
        assertEquals(text, layout.layoutInput.text.text)
        assertEquals(font, layout.layoutInput.density.fontScale, 0f)
        assertTrue(layout.lineCount > 0)
        assertFalse("Label must not be clipped or ellipsized: $text", layout.didOverflowHeight ||
            layout.multiParagraph.width > layout.layoutInput.constraints.maxWidth ||
            (0 until layout.lineCount).any(layout::isLineEllipsized))
        assertEquals(text.length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
        val semantics = node.fetchSemanticsNode()
        assertEquals("Label bounds must not clip horizontally", semantics.size.width.toFloat(), semantics.boundsInRoot.width, 1f)
        assertEquals("Label bounds must not clip vertically", semantics.size.height.toFloat(), semantics.boundsInRoot.height, 1f)
    }
}
