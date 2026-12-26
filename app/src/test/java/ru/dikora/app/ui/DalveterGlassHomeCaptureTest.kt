package ru.dikora.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardOpenOption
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
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceCardShape
import ru.dikora.app.data.appearance.AppearanceDensity
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearanceIconStyle
import ru.dikora.app.data.appearance.AppearanceMotion
import ru.dikora.app.data.appearance.AppearancePreferences
import ru.dikora.app.data.appearance.AppearanceSettings

/** Actual app-root, synthetic empty guest captures from the confirmed v3 appearance store.
 * These four full-window screenshots illustrate two different setting combinations, not an
 * isolated glass benchmark or live refraction. No map, GPS, data import, or physical-device claim.
 * Existing component pixel tests remain responsible for isolating visual effect/shape differences. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterGlassHomeCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val frost = AppearanceSettings(glassMode = AppearanceGlassMode.FROST,
        glassIntensity = 75, motion = AppearanceMotion.OFF)
    private val clear = AppearanceSettings(basePalette = AppearanceBasePalette.VIOLET,
        iconStyle = AppearanceIconStyle.ROUNDED, glassMode = AppearanceGlassMode.CLEAR,
        glassIntensity = 75, cardShape = AppearanceCardShape.ROUNDED,
        density = AppearanceDensity.COMPACT, motion = AppearanceMotion.OFF)

    @Test fun frostComfortableLightHome() = render(false, frost, FROST_RAW, "redesign-home-glass-frost-light")
    @Test fun frostComfortableDarkHome() = render(true, frost, FROST_RAW, "redesign-home-glass-frost-dark")
    @Test fun clearRoundedCompactLightHome() = render(false, clear, CLEAR_RAW, "redesign-home-glass-clear-light")
    @Test fun clearRoundedCompactDarkHome() = render(true, clear, CLEAR_RAW, "redesign-home-glass-clear-dark")

    private fun render(dark: Boolean, desired: AppearanceSettings, raw: String, name: String) {
        val context = compose.activity.applicationContext
        val store = LocalStore(context)
        val prefs = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val key = AppearancePreferences.DOCUMENT_KEY
        val oldRaw = prefs.getString(key, null)
        val oldWelcome = store.hasCompletedWelcome
        val oldDark = store.isDarkTheme
        try {
            // No content fixture is loaded. Synthetic sandbox preferences are the only changes.
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(true))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(dark))
            assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.save(context, desired))
            assertEquals(raw, prefs.getString(key, null))
            assertEquals(desired, AppearancePreferences.read(context))
            compose.activityRule.scenario.onActivity { it.enableEdgeToEdge() }
            var width = 0
            var height = 0
            var density = 0f
            var font = 0f
            compose.setContent {
                val configuration = LocalConfiguration.current
                val localDensity = LocalDensity.current
                SideEffect {
                    width = configuration.screenWidthDp
                    height = configuration.screenHeightDp
                    density = localDensity.density
                    font = localDensity.fontScale
                }
                DikoraApp()
            }
            await(tab("Главная")).assertIsDisplayed().assertIsSelected()
            compose.runOnIdle {
                assertEquals(390, width)
                assertEquals(844, height)
                assertEquals(1f, density, 0f)
                assertEquals(1f, font, 0f)
                assertEquals(dark, store.isDarkTheme)
            }
            // Read the persisted settings through the actual user's appearance route, not a
            // testing CompositionLocal or mock preview. Nothing is selected/saved by the test UI.
            await(tab("Ещё")).assertIsDisplayed().performClick()
            val moreHub = hasTestTag("dalveter-hub-more")
            val profile = hasText("Личный профиль") and hasClickAction() and hasAnyAncestor(moreHub)
            await(moreHub).performScrollToNode(profile)
            await(profile).performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
            await(hasText("Оформление") and hasClickAction()).performScrollTo()
                .assertIsDisplayed().assertIsEnabled().performClick()
            await(hasTestTag("dalveter-appearance")).assertExists()
            listOf("appearance-base-${desired.basePalette.name}", "appearance-accent-default",
                "appearance-pack-${desired.iconStyle.name}", "appearance-glass-${desired.glassMode.name}",
                "appearance-shape-${desired.cardShape.name}", "appearance-density-${desired.density.name}",
                "appearance-nav-accent-inherit", "appearance-motion-OFF").forEach { tag ->
                compose.onNodeWithTag(tag).performScrollTo().assertIsDisplayed().assertIsSelected()
            }
            val slider = compose.onNodeWithTag("appearance-glass-intensity").performScrollTo().assertIsEnabled()
            val progress = slider.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
            assertEquals(75f, progress.current, 0f)
            assertEquals(0f, progress.range.start, 0f)
            assertEquals(100f, progress.range.endInclusive, 0f)
            slider.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "75%"))
            compose.onNodeWithTag("appearance-apply").performScrollTo().assertIsNotEnabled()
            compose.onNodeWithTag("appearance-back").performScrollTo().assertIsDisplayed().performClick()
            await(tab("Ещё")).assertIsSelected()
            await(tab("Главная")).assertIsDisplayed().performClick()
            await(tab("Главная")).assertIsSelected()
            // Await genuine empty-store load states. No scrolling the Home list is allowed:
            // all three cards and their actions must fit in the captured first viewport.
            compose.waitUntil(20_000) {
                compose.onAllNodesWithTag("home-journal-CREATE").fetchSemanticsNodes().size == 1 &&
                    compose.onAllNodesWithText("Нет сохранённых данных").fetchSemanticsNodes().size == 1 &&
                    compose.onAllNodesWithText("Нет локальных черновиков").fetchSemanticsNodes().size == 1 &&
                    compose.onAllNodesWithTag("home-cta-outing").fetchSemanticsNodes().size == 1
            }
            compose.waitForIdle()
            assertFirstViewport()
            compose.runOnIdle {
                assertEquals(dark, store.isDarkTheme)
                assertEquals(raw, prefs.getString(key, null))
                assertEquals(desired, AppearancePreferences.read(context))
            }
            capture(name)
        } finally {
            // Restore exact prior raw state (including absent/v2) rather than re-encoding it.
            val editor = prefs.edit()
            if (oldRaw == null) editor.remove(key) else editor.putString(key, oldRaw)
            assertTrue(editor.commit())
            assertEquals(oldRaw, prefs.getString(key, null))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(oldDark))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(oldWelcome))
        }
    }

    private fun assertFirstViewport() {
        val nav = hasTestTag("dv_nav_glass_surface")
        val navNode = compose.onNode(nav, useUnmergedTree = true).assertIsDisplayed()
        val navBounds = navNode.fetchSemanticsNode().boundsInRoot
        val knownBlocks = SemanticsMatcher("Home block") { node ->
            node.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("home-block-") == true
        }
        compose.onAllNodes(knownBlocks, useUnmergedTree = true).assertCountEquals(3)
        val blocks = listOf(Triple("weather", "Погода", "Подробнее о погоде"),
            Triple("outing", "Выезд", "Начать выезд"), Triple("community", "Сообщество", "Открыть сообщество"))
        val boxes = blocks.map { (key, title, action) ->
            val block = hasTestTag("home-block-$key")
            val card = compose.onNode(block, useUnmergedTree = true).assertIsDisplayed()
            assertUnclipped(card, key)
            compose.onNode(hasText(title) and hasAnyAncestor(block), useUnmergedTree = true).assertIsDisplayed()
            val cta = compose.onNode(hasTestTag("home-cta-$key") and hasText(action) and hasClickAction())
                .assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            assertUnclipped(cta, "$key action")
            val bounds = card.fetchSemanticsNode().boundsInRoot
            val actionBounds = cta.fetchSemanticsNode().boundsInRoot
            assertTrue("Action must be inside visible card", actionBounds.left >= bounds.left - 1f &&
                actionBounds.right <= bounds.right + 1f && actionBounds.top >= bounds.top - 1f &&
                actionBounds.bottom <= bounds.bottom + 1f)
            assertTrue("Navigation covers $key", bounds.bottom <= navBounds.top + 1f)
            assertTrue("$key outside 390px viewport", bounds.left >= 0f && bounds.right <= 390f && bounds.top >= 0f)
            assertEquals("Symmetric card gutters", bounds.left, 390f - bounds.right, 1f)
            bounds
        }
        assertTrue("Home cards missing order or overlap", boxes.zipWithNext().all { (a,b) -> a.bottom <= b.top })
        boxes.forEach {
            assertEquals("Common left card edge", boxes.first().left, it.left, 1f)
            assertEquals("Common right card edge", boxes.first().right, it.right, 1f)
        }
        compose.onNodeWithTag("home-detailed-overview").assertDoesNotExist()
        val role = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        val labels = listOf("Главная", "Карта", "Выезд", "Инструменты", "Ещё")
        // Home's mounted NavigationDrawerItem also exposes Role.Tab and "Главная".
        // Scope interaction geometry to the actual glass dock, not off-screen drawer roles.
        // Accessible names locate targets; the independent text layout gate below still
        // requires all five visible, full labels and rejects icon-only fallback at 390dp.
        val dockRole = role and hasAnyAncestor(nav)
        val dockCount = compose.onAllNodes(dockRole).fetchSemanticsNodes().size
        assertEquals("NAV_DOCK_ROLE_COUNT count=${dockCount.coerceIn(0, 20)}", 5, dockCount)
        val targets = labels.mapIndexed { index, label ->
            val matcher = dockRole and (hasText(label) or hasContentDescription(label))
            val count = compose.onAllNodes(matcher).fetchSemanticsNodes().size
            assertEquals("NAV_DOCK_TARGET_COUNT index=$index count=${count.coerceIn(0, 20)}", 1, count)
            val target = compose.onNode(matcher)
            target.assertIsDisplayed()
            target.assertHasClickAction()
            target.assertWidthIsAtLeast(48.dp)
            target.assertHeightIsAtLeast(48.dp)
            if (index == 0) target.assertIsSelected() else target.assertIsNotSelected()
            assertUnclipped(target, "nav $index")
            target.fetchSemanticsNode().boundsInRoot
        }
        assertTrue("Five targets must be disjoint", targets.zipWithNext().all { (a,b) -> a.right <= b.left + 1f })
        targets.forEach { assertEquals("Equal navigation cells", targets.first().width, it.width, 1f) }
        val textGeometry = labels.mapIndexed { index, label ->
            val text = hasText(label) and hasAnyAncestor(nav) and
                SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
            val count = compose.onAllNodes(text, useUnmergedTree = true).fetchSemanticsNodes().size
            assertEquals("NAV_DOCK_LABEL_COUNT index=$index count=${count.coerceIn(0, 20)}", 1, count)
            val node = compose.onNode(text, useUnmergedTree = true).assertIsDisplayed()
            val layouts = mutableListOf<TextLayoutResult>()
            node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { get -> assertTrue(get(layouts)) }
            val layout = layouts.single()
            assertEquals(label, layout.layoutInput.text.text)
            assertEquals("Navigation label $index wraps", 1, layout.lineCount)
            assertFalse("Navigation label $index hidden/ellipsized", layout.isLineEllipsized(0))
            assertFalse("Navigation label $index overflows", layout.didOverflowHeight || layout.multiParagraph.didExceedMaxLines)
            assertEquals(label.length, layout.getLineEnd(0, visibleEnd = true))
            val position = node.fetchSemanticsNode().positionInRoot
            Triple(position.x + layout.getLineLeft(0), position.x + layout.getLineRight(0), position.y + layout.firstBaseline)
        }
        textGeometry.forEachIndexed { index, (left,right,baseline) ->
            assertEquals("Shared label baseline", textGeometry.first().third, baseline, 1f)
            assertEquals("Label centered in its cell", targets[index].center.x, (left + right) / 2f, 1.5f)
        }
        assertTrue("Navigation labels overlap", textGeometry.zipWithNext().all { (a,b) -> b.first - a.second >= 4f })
        assertTrue("Navigation edge labels clipped", textGeometry.first().first >= targets.first().left &&
            textGeometry.last().second <= targets.last().right)
    }

    private fun assertUnclipped(node: SemanticsNodeInteraction, label: String) {
        val visible = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        assertEquals("$label clipped width", (full.right-full.left).value, (visible.right-visible.left).value, 1f)
        assertEquals("$label clipped height", (full.bottom-full.top).value, (visible.bottom-visible.top).value, 1f)
    }

    private fun tab(label: String): SemanticsMatcher {
        val sibling = if (label == "Ещё") "Главная" else "Ещё"
        return SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and
            (hasText(label) or hasContentDescription(label)) and
            hasAnySibling(hasText(sibling) or hasContentDescription(sibling))
    }

    private fun await(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        compose.waitUntil(20_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
        return compose.onNode(matcher)
    }

    private fun capture(name: String) {
        check(name in CAPTURE_NAMES)
        val output = System.getProperty("dalveter.previewDir") ?: return
        val directory = File(output)
        check(directory.isDirectory)
        compose.waitForIdle()
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            check(view.width == 390 && view.height == 844) { "Expected exact 390x844 host" }
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                // Reject a blank decor frame without mistaking this for visual/device acceptance.
                val sampledColors = mutableSetOf<Int>()
                for (y in 20 until bitmap.height step 20) for (x in 20 until bitmap.width step 20) {
                    sampledColors.add(bitmap.getPixel(x,y))
                }
                check(sampledColors.size >= 6) { "Capture has insufficient pixel variation" }
                Files.newOutputStream(File(directory, "$name.png").toPath(),
                    StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            } finally { bitmap.recycle() }
        }
    }

    private companion object {
        const val FROST_RAW = "3|neutral|default|outline|frost|75|normal|comfortable|inherit|off"
        const val CLEAR_RAW = "3|violet|default|rounded|clear|75|rounded|compact|inherit|off"
        val CAPTURE_NAMES = setOf("redesign-home-glass-frost-light", "redesign-home-glass-frost-dark",
            "redesign-home-glass-clear-light", "redesign-home-glass-clear-dark")
    }
}
