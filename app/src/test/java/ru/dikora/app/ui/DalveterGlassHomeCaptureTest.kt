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
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runners.model.Statement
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
    private val compose = createAndroidComposeRule<ComponentActivity>()

    // Diagnostic-only outer rule: Compose/ActivityScenario remains the same inner rule.
    // No new UI actions, idle probes, frame-clock calls, waits or store mutations.
    private var diagnosticCase = 0
    private var diagnosticPhase = 0
    private var diagnosticBodyFailurePhase = 0
    // Pure scalar checkpoint: print only a bounded result/failure/cleanup receipt.
    private fun phase(value: Int) {
        diagnosticPhase = value
    }
    private fun phaseName(value: Int): String = when (value) {
        0 -> "rule_setup"
        1 -> "context_before_try"
        2 -> "save_fixture_preferences"
        3 -> "enable_edge_to_edge"
        4 -> "set_content"
        5 -> "await_home"
        6 -> "home_dimensions_idle"
        7 -> "open_more"
        8 -> "scroll_profile"
        9 -> "open_profile"
        10 -> "open_appearance"
        11 -> "appearance_selected_controls"
        12 -> "appearance_slider"
        13 -> "appearance_apply_and_back"
        14 -> "return_home"
        15 -> "await_empty_home"
        16 -> "wait_idle"
        17 -> "first_viewport"
        18 -> "final_preferences_idle"
        19 -> "capture_enter"
        20 -> "body_complete"
        30 -> "viewport_dock_and_count"
        31 -> "viewport_cards"
        32 -> "viewport_dock_roles"
        33 -> "viewport_dock_targets"
        34 -> "viewport_dock_text"
        35 -> "viewport_final_geometry"
        40 -> "capture_preconditions"
        41 -> "capture_wait_idle"
        42 -> "capture_draw_idle"
        90 -> "cleanup_raw_preferences"
        91 -> "cleanup_dark_theme"
        92 -> "cleanup_welcome"
        93 -> "rule_teardown"
        else -> "unknown"
    }
    private fun systemicResult(passed: Boolean) {
        // Only target method case4 participates in the shared aggregate. No raw JVM
        // text/paths/state. Loader id is an opaque process-local numeric identity.
        if (diagnosticCase != 4) return
        val runtime = Runtime.getRuntime()
        val loader = System.identityHashCode(javaClass.classLoader).toUInt().toLong()
        val used = (runtime.totalMemory() - runtime.freeMemory()).coerceAtLeast(0L)
        val stage = if (passed) "rule_complete"
            else phaseName(if (diagnosticBodyFailurePhase != 0) diagnosticBodyFailurePhase else diagnosticPhase)
        println("SYSTEMIC_COMPOSE_METHOD_RESULT scope=glass state=${if(passed)"PASS" else "FAIL"} stage=$stage loader=$loader heapUsed=$used heapMax=${runtime.maxMemory()} threads=${Thread.activeCount()}")
    }
    private fun failureKind(error: Throwable): String = when (error) {
        is IllegalArgumentException -> "illegal_argument"
        is IllegalStateException -> "illegal_state"
        is AssertionError -> "assertion"
        else -> when (error.javaClass.name) {
            "androidx.compose.ui.test.ComposeTimeoutException" -> "compose_timeout"
            "androidx.test.espresso.AppNotIdleException" -> "app_not_idle"
            else -> "other"
        }
    }

    @get:Rule val diagnosticRule: RuleChain = RuleChain.outerRule(TestRule { statement, description ->
        object : Statement() {
            override fun evaluate() {
                diagnosticCase = when (description.methodName) {
                    "frostComfortableLightHome" -> 1
                    "frostComfortableDarkHome" -> 2
                    "clearRoundedCompactLightHome" -> 3
                    "clearRoundedCompactDarkHome" -> 4
                    else -> 0
                }
                diagnosticPhase = 0
                diagnosticBodyFailurePhase = 0
                println("GLASS_HOME_DIAG_RULE_BEGIN case=$diagnosticCase phase=0")
                try {
                    statement.evaluate()
                    println("GLASS_HOME_DIAG_RULE_RESULT case=$diagnosticCase phase=$diagnosticPhase bodyPhase=$diagnosticBodyFailurePhase result=pass kind=none")
                    runCatching { systemicResult(true) }
                } catch (failure: Throwable) {
                    println("GLASS_HOME_DIAG_RULE_RESULT case=$diagnosticCase phase=$diagnosticPhase bodyPhase=$diagnosticBodyFailurePhase result=fail kind=${failureKind(failure)}")
                    runCatching { systemicResult(false) }
                    throw failure
                }
            }
        }
    }).around(compose)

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
        phase(1)
        val context = compose.activity.applicationContext
        val store = LocalStore(context)
        val prefs = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val key = AppearancePreferences.DOCUMENT_KEY
        val oldRaw = prefs.getString(key, null)
        val oldWelcome = store.hasCompletedWelcome
        val oldDark = store.isDarkTheme
        try {
            phase(2)
            // No content fixture is loaded. Synthetic sandbox preferences are the only changes.
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(true))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(dark))
            assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.save(context, desired))
            assertEquals(raw, prefs.getString(key, null))
            assertEquals(desired, AppearancePreferences.read(context))
            phase(3)
            compose.activityRule.scenario.onActivity { it.enableEdgeToEdge() }
            var width = 0
            var height = 0
            var density = 0f
            var font = 0f
            phase(4)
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
            phase(5)
            await(tab("Главная")).assertIsDisplayed().assertIsSelected()
            phase(6)
            compose.runOnIdle {
                assertEquals(390, width)
                assertEquals(844, height)
                assertEquals(1f, density, 0f)
                assertEquals(1f, font, 0f)
                assertEquals(dark, store.isDarkTheme)
            }
            // Read the persisted settings through the actual user's appearance route, not a
            // testing CompositionLocal or mock preview. Nothing is selected/saved by the test UI.
            phase(7)
            await(tab("Ещё")).assertIsDisplayed().performClick()
            val moreHub = hasTestTag("dalveter-hub-more")
            val profile = hasText("Личный профиль") and hasClickAction() and hasAnyAncestor(moreHub)
            phase(8)
            await(moreHub).performScrollToNode(profile)
            phase(9)
            await(profile).performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
            phase(10)
            await(hasText("Оформление") and hasClickAction()).performScrollTo()
                .assertIsDisplayed().assertIsEnabled().performClick()
            phase(11)
            await(hasTestTag("dalveter-appearance")).assertExists()
            listOf("appearance-base-${desired.basePalette.name}", "appearance-accent-default",
                "appearance-pack-${desired.iconStyle.name}", "appearance-glass-${desired.glassMode.name}",
                "appearance-shape-${desired.cardShape.name}", "appearance-density-${desired.density.name}",
                "appearance-nav-accent-inherit", "appearance-motion-OFF").forEach { tag ->
                compose.onNodeWithTag(tag).performScrollTo().assertIsDisplayed().assertIsSelected()
            }
            phase(12)
            val slider = compose.onNodeWithTag("appearance-glass-intensity").performScrollTo().assertIsEnabled()
            val progress = slider.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
            assertEquals(75f, progress.current, 0f)
            assertEquals(0f, progress.range.start, 0f)
            assertEquals(100f, progress.range.endInclusive, 0f)
            slider.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "75%"))
            phase(13)
            compose.onNodeWithTag("appearance-apply").performScrollTo().assertIsNotEnabled()
            compose.onNodeWithTag("appearance-back").performScrollTo().assertIsDisplayed().performClick()
            phase(14)
            await(tab("Ещё")).assertIsSelected()
            await(tab("Главная")).assertIsDisplayed().performClick()
            await(tab("Главная")).assertIsSelected()
            // Await genuine empty-store load states. No scrolling the Home list is allowed:
            // all three cards and their actions must fit in the captured first viewport.
            phase(15)
            compose.waitUntil(20_000) {
                compose.onAllNodesWithTag("home-journal-CREATE").fetchSemanticsNodes().size == 1 &&
                    compose.onAllNodesWithText("Нет сохранённых данных").fetchSemanticsNodes().size == 1 &&
                    compose.onAllNodesWithText("Нет локальных черновиков").fetchSemanticsNodes().size == 1 &&
                    compose.onAllNodesWithTag("home-cta-outing").fetchSemanticsNodes().size == 1
            }
            phase(16)
            compose.waitForIdle()
            phase(17)
            assertFirstViewport()
            phase(18)
            compose.runOnIdle {
                assertEquals(dark, store.isDarkTheme)
                assertEquals(raw, prefs.getString(key, null))
                assertEquals(desired, AppearancePreferences.read(context))
            }
            phase(19)
            capture(name)
            phase(20)
        } catch (failure: Throwable) {
            diagnosticBodyFailurePhase = diagnosticPhase
            println("GLASS_HOME_DIAG_BODY_FAIL case=$diagnosticCase phase=$diagnosticPhase kind=${failureKind(failure)}")
            throw failure
        } finally {
            phase(90)
            // Restore exact prior raw state (including absent/v2) rather than re-encoding it.
            val editor = prefs.edit()
            if (oldRaw == null) editor.remove(key) else editor.putString(key, oldRaw)
            assertTrue(editor.commit())
            assertEquals(oldRaw, prefs.getString(key, null))
            phase(91)
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(oldDark))
            phase(92)
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(oldWelcome))
            phase(93)
            println("GLASS_HOME_DIAG_CLEANUP_COMPLETE case=$diagnosticCase phase=93")
        }
    }

    private fun assertFirstViewport() {
        phase(30)
        val nav = hasTestTag("dv_nav_glass_surface")
        val navNode = compose.onNode(nav, useUnmergedTree = true).assertIsDisplayed()
        val navBounds = navNode.fetchSemanticsNode().boundsInRoot
        val knownBlocks = SemanticsMatcher("Home block") { node ->
            node.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("home-block-") == true
        }
        compose.onAllNodes(knownBlocks, useUnmergedTree = true).assertCountEquals(3)
        val blocks = listOf(Triple("weather", "Погода", "Подробнее о погоде"),
            Triple("outing", "Выезд", "Начать выезд"), Triple("community", "Сообщество", "Открыть сообщество"))
        phase(31)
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
        phase(32)
        val dockRole = role and hasAnyAncestor(nav)
        val dockCount = compose.onAllNodes(dockRole).fetchSemanticsNodes().size
        assertEquals("NAV_DOCK_ROLE_COUNT count=${dockCount.coerceIn(0, 20)}", 5, dockCount)
        phase(33)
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
        phase(34)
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
        phase(35)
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
        phase(40)
        check(name in CAPTURE_NAMES)
        val output = System.getProperty("dalveter.previewDir") ?: return
        val directory = File(output)
        check(directory.isDirectory)
        phase(41)
        compose.waitForIdle()
        phase(42)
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
