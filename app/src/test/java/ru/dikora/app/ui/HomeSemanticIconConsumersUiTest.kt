package ru.dikora.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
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
import ru.dikora.app.R
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PreferenceWriteResult
import ru.dikora.app.data.appearance.AppearanceIconStyle
import ru.dikora.app.data.appearance.AppearanceMotion
import ru.dikora.app.data.appearance.AppearancePreferences
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.screens.HomeDashboardShortcutGlyph
import ru.dikora.app.ui.theme.DalveterIconKey
import ru.dikora.app.ui.theme.DikoraTheme
import ru.dikora.app.ui.theme.LocalAppearanceIconStyle

/** Actual native Compose decor crops and real local guest routes. No external data or map open.
 * Nothing is exported; a screenshot or software host is not physical Android acceptance. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeSemanticIconConsumersUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun outlinePlanGlyphMatchesExactPriorChecklistAndRoundedRepaints() {
        val style = mutableStateOf(AppearanceIconStyle.OUTLINE)
        val production = mutableStateOf(false)
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                CompositionLocalProvider(LocalAppearanceIconStyle provides style.value) {
                    // Compare one invariant interior pixel slot, not two different x
                    // coordinates/edges in separate native decor frames. This controls
                    // spatial rasterization while retaining strict whole-crop equality.
                    Box(Modifier.size(84.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center) {
                        val glyph = Modifier.size(20.dp).testTag("plan-glyph-slot")
                        if (production.value) {
                            HomeDashboardShortcutGlyph(R.drawable.dv_rework_checklist, DalveterIconKey.CALENDAR, glyph)
                        } else {
                            // Exact prior drawing call, same size, tint and physical slot.
                            Icon(painterResource(R.drawable.dv_rework_checklist), contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary, modifier = glyph)
                        }
                    }
                }
            }
        }
        val prior = raster("plan-glyph-slot")
        assertEquals(20, prior.width); assertEquals(20, prior.height)
        compose.runOnIdle { production.value = true }
        val outline = raster("plan-glyph-slot")
        assertSameSlot(prior, outline)
        same(prior, outline, "Exact prior outline checklist")
        compose.runOnIdle { style.value = AppearanceIconStyle.ROUNDED }
        val rounded = raster("plan-glyph-slot")
        assertSameSlot(prior, rounded)
        changed(prior, rounded, "Rounded Plan glyph")
        compose.runOnIdle { production.value = false }
        val referenceInRoundedMode = raster("plan-glyph-slot")
        assertSameSlot(prior, referenceInRoundedMode)
        same(prior, referenceInRoundedMode, "Unchanged static reference")
        compose.runOnIdle { production.value = true }
        val roundedAgain = raster("plan-glyph-slot")
        assertSameSlot(prior, roundedAgain)
        same(rounded, roundedAgain, "Recreated rounded glyph")
        compose.runOnIdle { style.value = AppearanceIconStyle.OUTLINE }
        val restored = raster("plan-glyph-slot")
        assertSameSlot(prior, restored)
        same(prior, restored, "Restored outline checklist")
    }

    @Test fun realGuestPacksChangeOrdinaryHomeDrawerGlyphsButNotSpecializedArtworkAndRoutes() = guest(AppearanceIconStyle.OUTLINE) {
        val outline = captureHomeAndDrawer()
        verifyRoutes()
        selectPack(AppearanceIconStyle.ROUNDED)
        val rounded = captureHomeAndDrawer()
        val changedKeys = listOf("plan", "gear", "diary", "drawer-plan", "drawer-diary", "drawer-settings")
        val invariantKeys = listOf("drawer-home", "drawer-knowledge", "drawer-gear", "drawer-map", "drawer-routes", "drawer-season")
        changedKeys.forEach { changed(outline.getValue(it), rounded.getValue(it), it) }
        invariantKeys.forEach { same(outline.getValue(it), rounded.getValue(it), it) }
        verifyRoutes()
        selectPack(AppearanceIconStyle.OUTLINE)
        val restored = captureHomeAndDrawer()
        outline.forEach { (key, value) -> same(value, restored.getValue(key), "Restored $key") }
    }

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f)
    fun doubleFontPlanAndOrdinaryDrawerActionsStayVisibleReachableAndUnclipped() = guest(AppearanceIconStyle.ROUNDED) {
        val plan = shortcut("plan", "План")
        val text = compose.onNode(hasText("План") and hasAnyAncestor(hasTestTag("home-outing-shortcut-plan")),
            useUnmergedTree = true)
        completeLabel(text, "План")
        compose.onNodeWithTag("home-outing-shortcut-icon-plan", useUnmergedTree = true).assertIsDisplayed()
            .assertWidthIsEqualTo(22.dp).assertHeightIsEqualTo(22.dp).assertHasNoClickAction()
        plan.performTouchInput { click(center) }
        await(hasTestTag("planner-section-trigger")).assertExists()
        backFromPlanner()
        openDrawer()
        listOf("plan" to "План", "diary" to "Дневник", "settings" to "Настройки").forEach { (id, label) ->
            val row = drawerTarget(id, label)
            completeLabel(compose.onNode(hasText(label) and hasAnyAncestor(hasTestTag("home-drawer-destination-$id")),
                useUnmergedTree = true), label)
            compose.onNodeWithTag("home-drawer-icon-$id", useUnmergedTree = true).assertIsDisplayed()
                .assertWidthIsEqualTo(24.dp).assertHeightIsEqualTo(24.dp).assertHasNoClickAction()
            row.assertHasClickAction()
        }
        drawerTarget("plan", "План").performTouchInput { click(center) }
        await(hasTestTag("planner-section-trigger")).assertExists()
        backFromPlanner()
    }

    private fun guest(initial: AppearanceIconStyle, test: () -> Unit) {
        val context = compose.activity.applicationContext
        val store = LocalStore(context)
        val localPrefs = context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)
        val oldWelcome = if (localPrefs.contains("welcome_complete")) localPrefs.getBoolean("welcome_complete", false) else null
        val oldDark = if (localPrefs.contains("dark_theme")) localPrefs.getBoolean("dark_theme", false) else null
        val legacy = localPrefs.getString("journal_entries", null)
        val mapNetwork = context.getSharedPreferences("map_network", Context.MODE_PRIVATE)
        assertTrue("Only absent or empty synthetic legacy input", legacy == null || legacy == "[]")
        assertTrue("Only a synthetic guest without a home region", store.homeRegionId == null)
        assertFalse("No map network consent in this fixture", mapNetwork.getBoolean("enabled", false))
        val prefs = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val key = AppearancePreferences.DOCUMENT_KEY
        val oldRaw = prefs.getString(key, null)
        try {
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(true))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(false))
            val desired = settings(initial)
            assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.save(context, desired))
            assertEquals(desired, AppearancePreferences.read(context))
            compose.activityRule.scenario.onActivity { it.enableEdgeToEdge() }
            compose.setContent { DikoraApp() }
            await(HOME).assertIsDisplayed()
            test()
            compose.runOnIdle {
                assertTrue("Home region must remain unset", store.homeRegionId == null)
                assertFalse("No map consent may be enabled", mapNetwork.getBoolean("enabled", false))
                assertTrue("Legacy journal must remain unchanged", localPrefs.getString("journal_entries", null) == legacy)
            }
        } finally {
            val editor = prefs.edit()
            if (oldRaw == null) editor.remove(key) else editor.putString(key, oldRaw)
            assertTrue(editor.commit())
            assertEquals(oldRaw, prefs.getString(key, null))
            val localEditor = localPrefs.edit()
            if (oldDark == null) localEditor.remove("dark_theme") else localEditor.putBoolean("dark_theme", oldDark)
            if (oldWelcome == null) localEditor.remove("welcome_complete") else localEditor.putBoolean("welcome_complete", oldWelcome)
            assertTrue(localEditor.commit())
            assertEquals(oldDark != null, localPrefs.contains("dark_theme"))
            assertEquals(oldWelcome != null, localPrefs.contains("welcome_complete"))
            assertEquals(oldDark ?: false, store.isDarkTheme)
            assertEquals(oldWelcome ?: false, store.hasCompletedWelcome)
        }
    }

    private fun settings(style: AppearanceIconStyle) = AppearanceSettings(iconStyle = style, motion = AppearanceMotion.OFF)

    private fun captureHomeAndDrawer(): Map<String, Raster> {
        val result = linkedMapOf<String, Raster>()
        for ((id,label) in listOf("plan" to "План", "gear" to "Снаряжение", "diary" to "Дневник")) {
            shortcut(id, label)
            result[id] = raster("home-outing-shortcut-icon-$id")
        }
        openDrawer()
        val rows = listOf("plan" to "План", "diary" to "Дневник", "settings" to "Настройки", "home" to "Главная",
            "knowledge" to "Знания", "gear" to "Снаряжение", "map" to "Карта и места", "routes" to "Маршруты", "season" to "Сезоны")
        for ((id,label) in rows) {
            drawerTarget(id, label)
            result["drawer-$id"] = raster("home-drawer-icon-$id")
        }
        closeDrawer()
        return result
    }

    private fun shortcut(id: String, label: String): SemanticsNodeInteraction {
        val matcher = hasTestTag("home-outing-shortcut-$id") and hasText(label)
        await(HOME).performScrollToNode(matcher)
        return compose.onNode(matcher).performScrollTo().assertIsDisplayed().assertIsEnabled().assertHasClickAction()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
    }

    private fun openDrawer() {
        val menu = hasTestTag("home-header-menu") and hasContentDescription("Открыть меню")
        await(HOME).performScrollToNode(menu)
        compose.onNode(menu).performScrollTo().assertIsDisplayed().assertIsEnabled()
            .assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp).performTouchInput { click(center) }
        compose.waitForIdle()
        // The real drawer keeps its scroll state when closed. Reset to the visible
        // header before asserting its open state (after prior bottom-row captures).
        compose.onNodeWithContentDescription("Закрыть меню").performScrollTo().assertIsDisplayed()
    }

    private fun closeDrawer() {
        val close = compose.onNodeWithContentDescription("Закрыть меню").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        close.assertIsNotDisplayed()
    }

    private fun drawerTarget(id: String, label: String): SemanticsNodeInteraction =
        compose.onNode(hasTestTag("home-drawer-destination-$id") and hasText(label)).performScrollTo()
            .assertIsDisplayed().assertIsEnabled().assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)

    private fun verifyRoutes() {
        shortcut("plan", "План").performTouchInput { click(center) }
        await(hasTestTag("planner-section-trigger")).assertExists()
        backFromPlanner()
        openDrawer()
        drawerTarget("plan", "План").performTouchInput { click(center) }
        await(hasTestTag("planner-section-trigger")).assertExists()
        backFromPlanner()
        openDrawer()
        drawerTarget("diary", "Дневник").performTouchInput { click(center) }
        await(hasText("Выезды, наблюдения и воспоминания")).assertIsDisplayed()
        await(tab("Главная")).assertIsDisplayed().performClick()
        await(HOME).assertIsDisplayed()
        openDrawer()
        drawerTarget("settings", "Настройки").performTouchInput { click(center) }
        await(hasTestTag("profile-hero")).assertIsDisplayed()
        await(tab("Главная")).assertIsDisplayed().performClick()
        await(HOME).assertIsDisplayed()
    }

    private fun backFromPlanner() {
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        await(HOME).assertIsDisplayed()
    }

    private fun selectPack(style: AppearanceIconStyle) {
        val context = compose.activity.applicationContext
        await(tab("Ещё")).assertIsDisplayed().performClick()
        val moreHub = hasTestTag("dalveter-hub-more")
        val profile = hasText("Личный профиль") and hasClickAction() and hasAnyAncestor(moreHub)
        await(moreHub).performScrollToNode(profile)
        await(profile).performScrollTo().assertIsDisplayed().performClick()
        await(hasText("Оформление") and hasClickAction()).performScrollTo().assertIsDisplayed().performClick()
        await(hasTestTag("dalveter-appearance")).assertExists()
        compose.onNodeWithTag("appearance-pack-${style.name}").performScrollTo().assertIsDisplayed().performClick().assertIsSelected()
        compose.onNodeWithTag("appearance-apply").performScrollTo().assertIsEnabled().performClick()
        await(hasTestTag("appearance-confirm")).assertIsDisplayed().assertIsEnabled().performTouchInput { click(center) }
        val desired = settings(style)
        compose.waitUntil(20_000) {
            AppearancePreferences.read(context) == desired &&
                compose.onAllNodes(hasTestTag("appearance-back") and isEnabled()).fetchSemanticsNodes().size == 1 &&
                compose.onAllNodes(hasTestTag("appearance-apply") and
                    SemanticsMatcher.keyIsDefined(SemanticsProperties.Disabled)).fetchSemanticsNodes().size == 1
        }
        compose.onNodeWithTag("appearance-back").performScrollTo().assertIsEnabled().performClick()
        await(tab("Ещё")).assertIsSelected()
        await(tab("Главная")).assertIsDisplayed().performClick()
        await(HOME).assertIsDisplayed()
    }

    private fun completeLabel(node: SemanticsNodeInteraction, label: String) {
        val results = mutableListOf<TextLayoutResult>()
        node.assertIsDisplayed().performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(results)) }
        val layout = results.single()
        assertEquals(label, layout.layoutInput.text.text)
        assertEquals(2f, layout.layoutInput.density.fontScale, 0f)
        assertTrue(layout.lineCount > 0)
        assertFalse(layout.didOverflowHeight || layout.multiParagraph.width > layout.layoutInput.constraints.maxWidth ||
            (0 until layout.lineCount).any(layout::isLineEllipsized))
        assertEquals(label.length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
        val visible = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        assertEquals((full.right-full.left).value, (visible.right-visible.left).value, 1f)
        assertEquals((full.bottom-full.top).value, (visible.bottom-visible.top).value, 1f)
    }

    private fun tab(label: String): SemanticsMatcher =
        SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and (hasText(label) or hasContentDescription(label)) and
            hasAnySibling(hasText(if (label == "Ещё") "Главная" else "Ещё") or
                hasContentDescription(if (label == "Ещё") "Главная" else "Ещё"))

    private fun await(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        compose.waitUntil(20_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
        return compose.onNode(matcher)
    }

    private data class Raster(val width: Int, val height: Int, val pixels: IntArray, val left: Int, val top: Int)
    private fun assertSameSlot(a: Raster, b: Raster) {
        assertEquals("Exact same crop left", a.left, b.left)
        assertEquals("Exact same crop top", a.top, b.top)
        assertEquals("Exact same crop width", a.width, b.width)
        assertEquals("Exact same crop height", a.height, b.height)
    }
    private fun same(a: Raster, b: Raster, label: String) {
        assertEquals("$label width", a.width,b.width)
        assertEquals("$label height", a.height,b.height)
        if (!a.pixels.contentEquals(b.pixels)) {
            val changed = a.pixels.indices.count { a.pixels[it] != b.pixels[it] }
            val maxDelta = a.pixels.indices.maxOf { i ->
                val before = a.pixels[i]; val after = b.pixels[i]
                maxOf(abs((before ushr 16 and 255) - (after ushr 16 and 255)),
                    abs((before ushr 8 and 255) - (after ushr 8 and 255)),
                    abs((before and 255) - (after and 255)))
            }
            // Fixed numeric diagnostics only; never output image bytes or source text.
            assertTrue("$label HOME_GLYPH_RASTER_DIFF width=${a.width} height=${a.height} changed=$changed maxDelta=$maxDelta dx=${b.left-a.left} dy=${b.top-a.top}",
                a.pixels.contentEquals(b.pixels))
        }
    }
    private fun changed(a: Raster, b: Raster, label: String) {
        assertEquals("$label width", a.width,b.width)
        assertEquals("$label height", a.height,b.height)
        assertFalse("$label pixels did not repaint", a.pixels.contentEquals(b.pixels))
    }
    private fun raster(tag: String): Raster {
        compose.waitForIdle()
        val node = compose.onNodeWithTag(tag, useUnmergedTree = true).assertIsDisplayed().assertHasNoClickAction().fetchSemanticsNode()
        val b = node.boundsInWindow
        assertTrue("Glyph must not clip", b.width > 0 && b.height > 0 &&
            abs(b.width-node.size.width)<=1f && abs(b.height-node.size.height)<=1f)
        return compose.runOnIdle {
            val view = compose.activity.window.decorView
            check(view.width == 390 && view.height > 0 && view.resources.displayMetrics.densityDpi == 160)
            val origin = IntArray(2); view.getLocationInWindow(origin)
            val left = (b.left-origin[0]).roundToInt(); val top = (b.top-origin[1]).roundToInt()
            val w = b.width.roundToInt(); val h = b.height.roundToInt()
            check(left >= 0 && top >= 0 && w in 20..30 && h in 20..30 && left+w <= view.width && top+h <= view.height)
            val frame = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                val pixels = IntArray(w*h)
                frame.getPixels(pixels,0,w,left,top,w,h)
                assertTrue("Actual opaque nonblank glyph crop", pixels.all { (it ushr 24)==255 } && pixels.toSet().size >= 3)
                Raster(w,h,pixels,left,top)
            } finally { frame.recycle() }
        }
    }

    private companion object {
        val HOME = hasTestTag("home-journal-CREATE")
    }
}
