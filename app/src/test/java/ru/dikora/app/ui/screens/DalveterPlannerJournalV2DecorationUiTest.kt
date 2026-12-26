package ru.dikora.app.ui.screens

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterPlannerJournalV2DecorationUiTest {
    @get:Rule val compose=createComposeRule()
    private var toggles=0
    @Test fun v2NormalUsesDecorativePhotoAndSeparateMotifs() = verify(AppearanceBasePalette.TAIGA_V2, AppearanceGlassMode.FROST, 75, 390, 1f, true)
    @Test fun v2OffSuppressesNewDecorations() = verify(AppearanceBasePalette.TAIGA_V2, AppearanceGlassMode.OFF, 75, 390, 1f, false)
    @Test fun v2ZeroIntensitySuppressesNewDecorations() = verify(AppearanceBasePalette.TAIGA_V2, AppearanceGlassMode.FROST, 0, 390, 1f, false)
    @Test fun legacyPaletteDoesNotGainNewDecorations() = verify(AppearanceBasePalette.PEARL, AppearanceGlassMode.FROST, 75, 390, 1f, false)
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun v2LargeTextPrioritizesActualContents() = verify(AppearanceBasePalette.TAIGA_V2, AppearanceGlassMode.FROST, 75, 320, 2f, false)

    private fun verify(palette: AppearanceBasePalette, glass: AppearanceGlassMode, intensity: Int, width: Int, font: Float, decor: Boolean) {
        var actualWidth=0
        var actualHeight=0
        var actualScale=0f
        var actualDensity=0f
        compose.setContent {
            val config=LocalConfiguration.current
            val density=LocalDensity.current
            SideEffect { actualWidth=config.screenWidthDp; actualHeight=config.screenHeightDp; actualScale=density.fontScale; actualDensity=density.density }
            DikoraAppearanceTheme(darkTheme=false, appearance=AppearanceSettings(basePalette=palette, glassMode=glass, glassIntensity=intensity, motion=AppearanceMotion.OFF)) {
                Column(Modifier.fillMaxSize().padding(horizontal=16.dp).verticalScroll(rememberScrollState())) {
                    PlannerWorkspaceSummaryFrame(false,{toggles++}) { Text("Планов: 0") }
                    JournalAnalyticsCard("Выезды") { Text("Всего записей: 0") }
                }
            }
        }
        compose.runOnIdle { assertEquals(width,actualWidth); assertEquals(if(width==390)844 else 760,actualHeight); assertEquals(font,actualScale,0f); assertEquals(1f,actualDensity,0f) }
        val button=compose.onNodeWithTag("planner-summary-toggle").performScrollTo().assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp)
        button.performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1,toggles) }
        compose.onNodeWithText("Планов: 0").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Всего записей: 0").performScrollTo().assertIsDisplayed()
        val tags=listOf("planner-v2-photo","planner-v2-motif","journal-v2-motif")
        if(!decor) {
            tags.forEach { compose.onNodeWithTag(it,useUnmergedTree=true).assertDoesNotExist() }
            println("PLANNER_JOURNAL_V2_DECOR_CONTROL_PASS palette=${palette.name} glass=${glass.name} intensity=$intensity width=$width font=$font")
            return
        }
        println("PLANNER_JOURNAL_V2_DECOR_ORIGINAL_CONTROLS_OK")
        assertEquals("PLANNER_JOURNAL_V2_ART_REQUIRED",1,compose.onAllNodesWithTag("planner-v2-photo",useUnmergedTree=true).fetchSemanticsNodes().size)
        compose.waitUntil(20_000) { DikoraAssetBitmapCache.get(DikoraAssetBitmapCache.key("images/planner_hero.jpg",640))?.let { !it.isRecycled && it.width>0 && it.height>0 }==true }
        tags.forEach { tag ->
            val node=compose.onNodeWithTag(tag,useUnmergedTree=true).assertExists().performScrollTo().assertIsDisplayed().assert(hasClickAction().not())
            val a=node.getBoundsInRoot(); val b=node.getUnclippedBoundsInRoot()
            assertEquals((b.right-b.left).value,(a.right-a.left).value,1f)
            assertEquals((b.bottom-b.top).value,(a.bottom-a.top).value,1f)
        }
        compose.runOnIdle { assertEquals(1,toggles) }
        println("PLANNER_JOURNAL_V2_DECOR_GEOMETRY_OK")
    }
}
