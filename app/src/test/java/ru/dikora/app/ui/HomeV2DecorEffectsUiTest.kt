package ru.dikora.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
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
import ru.dikora.app.ui.theme.resolveDalveterAppearanceScheme
import kotlin.math.roundToInt

/** Native actual component, synthetic Home status only, no preference/provider/map reads. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeV2DecorEffectsUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @Test fun v2PhotoReadyRendersActualPixelsAndOffZeroLargeFontRemoveIt() {
        val theme = mutableStateOf(AppearanceSettings(basePalette = AppearanceBasePalette.TAIGA_V2,
            glassMode = AppearanceGlassMode.OFF, glassIntensity = 65, motion = AppearanceMotion.OFF))
        val scale = mutableStateOf(1f)
        var opens = 0
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, scale.value)) {
                DikoraAppearanceTheme(true, theme.value) {
                    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
                        HomeDashboardBlock("weather", "Погода", DalveterIconKey.WEATHER, "Подробнее о погоде", { opens++ },
                            subtitle = "Нет сохранённых данных") {
                            HomeDashboardInfoPanel { Text("Прогноз и журнал наблюдений", style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
            }
        }
        val photo = hasTestTag("home-v2-photo-weather")
        compose.onNode(photo, useUnmergedTree = true).assertDoesNotExist()
        val off = actualCrop(hasTestTag("home-block-weather"))
        compose.runOnIdle { theme.value = theme.value.copy(glassMode = AppearanceGlassMode.FROST) }
        // Establish unaffected native geometry and genuine old chrome before
        // asking for the new decorative tag, so RED is not an unrelated UI failure.
        compose.onNodeWithTag("home-block-weather", useUnmergedTree = true)
            .assertWidthIsEqualTo(354.dp).assertHeightIsEqualTo(198.dp).assertHasNoClickAction()
        compose.onNodeWithTag("home-cta-weather").assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        val baselineTitle = compose.onNode(hasText("Погода") and hasAnyAncestor(hasTestTag("home-block-weather")) and
            SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).assertIsDisplayed()
        val baselineLayout = mutableListOf<TextLayoutResult>()
        baselineTitle.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(baselineLayout)) }
        assertEquals(1, baselineLayout.single().lineCount)
        assertEquals(6, baselineLayout.single().getLineEnd(0, visibleEnd = true))
        assertFalse(baselineLayout.single().didOverflowHeight)
        assertTrue("Actual existing FROST chrome should repaint", !actualCrop(hasTestTag("home-block-weather")).contentEquals(off))
        println("HOME_V2_DECOR_CONTROL_OK case=photo")
        // Real decoded Image (no readiness placeholder): on old production this exact tag is absent.
        try { compose.waitUntil(15_000) { compose.onAllNodes(photo, useUnmergedTree = true).fetchSemanticsNodes().size == 1 } }
        catch (failure: androidx.compose.ui.test.ComposeTimeoutException) {
            assertEquals("HOME_V2_PHOTO_READY_REQUIRED", 1, compose.onAllNodes(photo, useUnmergedTree = true).fetchSemanticsNodes().size)
            throw failure
        }
        val node = compose.onNode(photo, useUnmergedTree = true).assertIsDisplayed().assertHasNoClickAction()
        node.assertWidthIsEqualTo(160.dp).assertHeightIsEqualTo(56.dp)
        val native = actualCrop(photo)
        assertTrue("Real image must show nonblank, varied pixels", native.toSet().size >= 12)
        val card = compose.onNodeWithTag("home-block-weather", useUnmergedTree = true)
            .assertWidthIsEqualTo(354.dp).assertHeightIsEqualTo(198.dp).assertHasNoClickAction()
        val action = compose.onNodeWithTag("home-cta-weather").assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        val title = compose.onNode(hasText("Погода") and hasAnyAncestor(hasTestTag("home-block-weather")) and
            SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
        val layout = mutableListOf<TextLayoutResult>()
        title.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layout)) }
        assertEquals(1, layout.single().lineCount)
        assertEquals(6, layout.single().getLineEnd(0, visibleEnd = true))
        assertFalse(layout.single().didOverflowHeight)
        assertEquals((title.getUnclippedBoundsInRoot().right-title.getUnclippedBoundsInRoot().left).value, (title.getBoundsInRoot().right-title.getBoundsInRoot().left).value, 1f)
        // Verify actual unobstructed pixels in the right-side image, not a guessed
        // text/container pair. Use measured line extents to exclude both labels.
        val subtitle = compose.onNode(hasText("Нет сохранённых данных") and hasAnyAncestor(hasTestTag("home-block-weather")) and
            SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
        val subLayouts = mutableListOf<TextLayoutResult>()
        subtitle.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(subLayouts)) }
        val titleRight = title.fetchSemanticsNode().positionInRoot.x + layout.single().getLineRight(0)
        val subtitleRight = subtitle.fetchSemanticsNode().positionInRoot.x +
            (0 until subLayouts.single().lineCount).maxOf(subLayouts.single()::getLineRight)
        val photoBounds = node.fetchSemanticsNode().boundsInRoot
        val sampleX = maxOf(136, kotlin.math.ceil(maxOf(titleRight, subtitleRight) - photoBounds.left + 2f).toInt())
        assertTrue("Actual contrast sample must be outside all text", sampleX <= 152)
        val scheme = resolveDalveterAppearanceScheme(theme.value, true)
        for (y in 12 until 44) for (x in sampleX until 154) {
            val bg = Color(native[y * 160 + x])
            for (ink in listOf(scheme.onSurface, scheme.onSurfaceVariant)) {
                val a = ink.luminance(); val b = bg.luminance()
                assertTrue("Actual photo background must protect both text roles", (maxOf(a,b)+0.05f)/(minOf(a,b)+0.05f) >= 4.5f)
            }
        }
        val enabled = actualCrop(hasTestTag("home-block-weather"))
        assertTrue("FROST image/chrome must actually repaint real card", enabled.indices.count { enabled[it] != off[it] } >= 500)
        action.performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1, opens); theme.value = theme.value.copy(glassIntensity = 0) }
        compose.onNode(photo, useUnmergedTree = true).assertDoesNotExist()
        assertTrue("Zero intensity is exact OFF raster", actualCrop(hasTestTag("home-block-weather")).contentEquals(off))
        compose.runOnIdle { theme.value = theme.value.copy(glassIntensity = 65); scale.value = 2f }
        compose.onNode(photo, useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("home-cta-weather").assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        card.assertHasNoClickAction()
        compose.runOnIdle { theme.value = theme.value.copy(basePalette = AppearanceBasePalette.TAIGA); scale.value = 1f }
        compose.onNode(photo, useUnmergedTree = true).assertDoesNotExist()
    }

    private fun actualCrop(matcher: SemanticsMatcher): IntArray {
        compose.waitForIdle()
        val bounds = compose.onNode(matcher, useUnmergedTree = true).fetchSemanticsNode().boundsInWindow
        return compose.runOnIdle {
            val view = compose.activity.window.decorView
            val offset = IntArray(2); view.getLocationInWindow(offset)
            val left = (bounds.left-offset[0]).roundToInt(); val top = (bounds.top-offset[1]).roundToInt()
            val width = bounds.width.roundToInt(); val height = bounds.height.roundToInt()
            check(view.isAttachedToWindow && view.isLaidOut && view.resources.displayMetrics.densityDpi == 160)
            check(width > 0 && height > 0 && left >= 0 && top >= 0 && left + width <= view.width && top + height <= view.height)
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                IntArray(width * height).also { pixels ->
                    bitmap.getPixels(pixels, 0, width, left, top, width, height)
                    assertTrue(pixels.all { android.graphics.Color.alpha(it) == 255 })
                }
            } finally { bitmap.recycle() }
        }
    }
}

/** Actual root Home uses only the approved three blocks and five dock tabs.
 * Synthetic Application and exact raw preference restoration; no navigation or location action. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeV2WallpaperUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @Test fun actualRootHasReadyWallpaperMotifAndThreeCardsFiveTabs() {
        val context = compose.activity.applicationContext
        val local = context.getSharedPreferences("dikora_local", android.content.Context.MODE_PRIVATE)
        val appearance = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, android.content.Context.MODE_PRIVATE)
        val welcome = "welcome_complete"
        val key = AppearancePreferences.DOCUMENT_KEY
        val localBefore = local.all.toMap()
        val appearanceBefore = appearance.all.toMap()
        check(localBefore[welcome] == null || localBefore[welcome] is Boolean)
        check(appearanceBefore[key] == null || appearanceBefore[key] is String)
        val settings = AppearanceSettings(basePalette = AppearanceBasePalette.TAIGA_V2,
            glassMode = AppearanceGlassMode.FROST, glassIntensity = 65, motion = AppearanceMotion.OFF)
        check(local.edit().putBoolean(welcome, true).commit())
        check(appearance.edit().putString(key, requireNotNull(AppearanceCodec.encode(settings))).commit())
        try {
            compose.activityRule.scenario.onActivity { it.enableEdgeToEdge() }
            compose.setContent { ru.dikora.app.DikoraApp() }
            val home = hasTestTag("home-journal-CREATE")
            compose.waitUntil(20_000) { compose.onAllNodes(home).fetchSemanticsNodes().size == 1 }
            // Establish the actual pre-existing primary Home layout and empty-store
            // statuses before requiring its additional wallpaper readiness.
            listOf("Нет сохранённых данных", "Подготовка, планирование и запись", "Нет локальных черновиков").forEach { ready ->
                compose.waitUntil(20_000) { compose.onAllNodes(hasText(ready), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
            }
            val baselineBlocks = SemanticsMatcher("Home block") { it.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.TestTag)?.startsWith("home-block-") == true }
            val baselineDock = hasTestTag("dv_nav_glass_surface")
            val baselineRole = SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Tab)
            compose.onAllNodes(baselineBlocks, useUnmergedTree = true).assertCountEquals(3)
            compose.onAllNodes(baselineRole and hasAnyAncestor(baselineDock)).assertCountEquals(5)
            listOf("weather", "outing", "community").forEach { tag ->
                compose.onNodeWithTag("home-block-$tag", useUnmergedTree = true).assertWidthIsEqualTo(354.dp).assertHeightIsEqualTo(198.dp)
                compose.onNodeWithTag("home-cta-$tag").assertIsEnabled().assertHasClickAction().assertHeightIsAtLeast(48.dp)
            }
            println("HOME_V2_DECOR_CONTROL_OK case=root")
            val wallpaper = hasTestTag("home-v2-wallpaper")
            try { compose.waitUntil(15_000) { compose.onAllNodes(wallpaper, useUnmergedTree = true).fetchSemanticsNodes().size == 1 } }
            catch (failure: androidx.compose.ui.test.ComposeTimeoutException) {
                assertEquals("HOME_V2_WALLPAPER_READY_REQUIRED", 1, compose.onAllNodes(wallpaper, useUnmergedTree = true).fetchSemanticsNodes().size)
                throw failure
            }
            compose.onNode(wallpaper, useUnmergedTree = true).assertIsDisplayed().assertHasNoClickAction()
            compose.onNodeWithTag("home-v2-motif-TAIGA_V2", useUnmergedTree = true).assertIsDisplayed().assertHasNoClickAction()
            listOf("Нет сохранённых данных", "Подготовка, планирование и запись", "Нет локальных черновиков").forEach { ready ->
                compose.waitUntil(20_000) { compose.onAllNodes(hasText(ready), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
            }
            // Sample actual uncovered left/right gutters in the native render, not
            // the wallpaper bitmap in isolation. Root cards have 18dp gutters.
            val nativeGutters = compose.runOnIdle {
                val view = compose.activity.window.decorView
                check(view.width == 390 && view.height == 844 && view.resources.displayMetrics.densityDpi == 160)
                val frame = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                try {
                    view.draw(Canvas(frame))
                    (150..650 step 25).flatMap { y -> listOf(frame.getPixel(7,y),frame.getPixel(382,y)) }
                } finally { frame.recycle() }
            }
            assertTrue("Real wallpaper and motif must visibly vary empty gutters", nativeGutters.toSet().size >= 6)
            assertTrue(nativeGutters.all { android.graphics.Color.alpha(it) == 255 })
            val blocks = SemanticsMatcher("Home block") { it.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.TestTag)?.startsWith("home-block-") == true }
            val dock = hasTestTag("dv_nav_glass_surface")
            compose.onAllNodes(blocks, useUnmergedTree = true).assertCountEquals(3)
            val role = SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Tab)
            compose.onAllNodes(role and hasAnyAncestor(dock)).assertCountEquals(5)
            listOf("weather", "outing", "community").forEach { tag ->
                compose.onNodeWithTag("home-block-$tag", useUnmergedTree = true).assertWidthIsEqualTo(354.dp).assertHeightIsEqualTo(198.dp)
            }
        } finally {
            val le = local.edit()
            if (localBefore.containsKey(welcome)) le.putBoolean(welcome, localBefore[welcome] as Boolean) else le.remove(welcome)
            assertTrue(le.commit())
            val ae = appearance.edit()
            if (appearanceBefore.containsKey(key)) ae.putString(key, appearanceBefore[key] as String) else ae.remove(key)
            assertTrue(ae.commit())
            assertEquals(localBefore, local.all.toMap())
            assertEquals(appearanceBefore, appearance.all.toMap())
        }
    }
}
