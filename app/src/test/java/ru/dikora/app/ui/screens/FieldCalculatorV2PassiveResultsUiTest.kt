package ru.dikora.app.ui.screens

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.theme.DikoraAppearanceTheme

/** Only actual local fuel/power calculations, synthetic inputs; no sensors, GPS, permissions, storage or external actions. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FieldCalculatorV2PassiveResultsUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val button=SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.Button)
    private val expanded=SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Развёрнуто")
    private val collapsed=SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Свёрнуто")
    private val fuel="Расход топлива"
    private val power="Запас энергии"
    private val fuelValues=listOf("Расход: 24.00 л","С запасом: 30.00 л")
    private val powerValues=listOf("Доступная энергия: 80.00 Вт·ч","Расчётное время: 26.66 ч")
    private val fuelCaveat="Используйте фактический расход. Учитывайте обратный путь, температуру, нагрузку и объезды."
    private val powerCaveat="Это расчёт по вашим данным, не гарантия работы связи. Потери преобразования, холод и старение аккумулятора уменьшают доступную энергию."

    @Test fun taigaDarkFuelShowsPassiveComputedResult() = exercise(AppearanceBasePalette.TAIGA_V2, true,AppearanceGlassMode.CLEAR,80,390,844,1f,"fuel")
    @Test fun taigaDarkPowerShowsPassiveComputedResult() = exercise(AppearanceBasePalette.TAIGA_V2, true,AppearanceGlassMode.CLEAR,80,390,844,1f,"power")
    @Test fun marbleLightFuelShowsPassiveComputedResult() = exercise(AppearanceBasePalette.MARBLE_V2, false,AppearanceGlassMode.CLEAR,80,390,844,1f,"fuel")
    @Test fun marbleLightPowerShowsPassiveComputedResult() = exercise(AppearanceBasePalette.MARBLE_V2, false,AppearanceGlassMode.CLEAR,80,390,844,1f,"power")
    @Test fun legacyFuelAndPowerRemainPlain() = exercise(AppearanceBasePalette.PEARL,false,AppearanceGlassMode.CLEAR,80,390,844,1f,null)
    @Test fun offFuelAndPowerRemainPlain() = exercise(AppearanceBasePalette.TAIGA_V2,true,AppearanceGlassMode.OFF,80,390,844,1f,null)
    @Test fun zeroFuelAndPowerRemainPlain() = exercise(AppearanceBasePalette.TAIGA_V2,true,AppearanceGlassMode.FROST,0,390,844,1f,null)
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun enlargedFuelAndPowerRemainPlain() = exercise(AppearanceBasePalette.TAIGA_V2,true,AppearanceGlassMode.CLEAR,80,320,760,2f,null)
    @Test @Config(qualifiers="ru-rRU-sw390dp-w844dp-h390dp-mdpi")
    fun landscapeFuelAndPowerRemainPlain() = exercise(AppearanceBasePalette.TAIGA_V2,true,AppearanceGlassMode.CLEAR,80,844,390,1f,null)

    private fun exercise(palette:AppearanceBasePalette,dark:Boolean,glass:AppearanceGlassMode,intensity:Int,width:Int,height:Int,font:Float,target:String?){
        var actualWidth=0;var actualHeight=0;var actualFont=0f
        compose.setContent {
            val cfg=LocalConfiguration.current;val density=LocalDensity.current
            SideEffect {actualWidth=cfg.screenWidthDp;actualHeight=cfg.screenHeightDp;actualFont=density.fontScale}
            DikoraAppearanceTheme(darkTheme=dark,appearance=AppearanceSettings(basePalette=palette,glassMode=glass,
                glassIntensity=intensity,density=AppearanceDensity.COMPACT,motion=AppearanceMotion.OFF)) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=16.dp)){
                    FieldCalculatorsPanel()
                }
            }
        }
        compose.runOnIdle{assertEquals(width,actualWidth);assertEquals(height,actualHeight);assertEquals(font,actualFont,0f)}
        compose.onAllNodes(button and collapsed and hasClickAction()).assertCountEquals(13)
        open(fuel)
        input("Полный путь, км","300")
        input("Расход, л/100 км","8")
        input("Дополнительный запас, %","25")
        verifyResult(fuelValues,fuelCaveat,font)
        if(target==null) noDecor("fuel")
        input("Расход, л/100 км","0")
        fuelValues.forEach{compose.onNodeWithText(it).assertDoesNotExist()}
        complete("Путь 0–10 000 км, расход больше нуля, запас 0–100%.",font)
        complete(fuelCaveat,font);noDecor("fuel")
        input("Расход, л/100 км","8")
        verifyResult(fuelValues,fuelCaveat,font)

        open(power)
        input("Ёмкость источника, Вт·ч","100")
        input("Средняя нагрузка, Вт","3")
        input("Доступная доля ёмкости, %","80")
        verifyResult(powerValues,powerCaveat,font)
        if(target==null) noDecor("power")
        input("Средняя нагрузка, Вт","0")
        powerValues.forEach{compose.onNodeWithText(it).assertDoesNotExist()}
        complete("Введите ёмкость, нагрузку от 0,01 Вт и доступную долю 1–100%.",font)
        complete(powerCaveat,font);noDecor("power")
        input("Средняя нагрузка, Вт","3")
        verifyResult(powerValues,powerCaveat,font)

        // Real forms are restored on switching and collapse; never invoke GPS/GPX.
        open(fuel);verifyResult(fuelValues,fuelCaveat,font)
        close(fuel)
        open(power);verifyResult(powerValues,powerCaveat,font)
        close(power)
        compose.onAllNodes(button and collapsed and hasClickAction()).assertCountEquals(13)
        if(target==null) {
            open(fuel);verifyResult(fuelValues,fuelCaveat,font);noDecor("fuel")
            open(power);verifyResult(powerValues,powerCaveat,font);noDecor("power")
            println("FIELD_V2_CONTROLS_OK scope=both expected=0")
            println("FIELD_V2_PASS scope=both expected=0")
        }else{
            val values=if(target=="fuel")fuelValues else powerValues
            val caveat=if(target=="fuel")fuelCaveat else powerCaveat
            open(if(target=="fuel")fuel else power);verifyResult(values,caveat,font)
            println("FIELD_V2_CONTROLS_OK scope=$target expected=1")
            val tag="dv_field_v2_${target}_result"
            val count=compose.onAllNodesWithTag(tag,useUnmergedTree=true).fetchSemanticsNodes().size
            assertEquals("FIELD_V2_RESULT_REQUIRED scope=$target actual=$count",1,count)
            val panel=compose.onNodeWithTag(tag,useUnmergedTree=true).performScrollTo().assertIsDisplayed().assertHasNoClickAction()
            val motif=compose.onNodeWithTag(tag+"_motif",useUnmergedTree=true).assertIsDisplayed()
                .assertHeightIsEqualTo(12.dp).assertWidthIsAtLeast(48.dp).assertHasNoClickAction()
            val p=panel.getUnclippedBoundsInRoot(); val m=motif.getUnclippedBoundsInRoot()
            val v1=compose.onNodeWithText(values[0],useUnmergedTree=true).getUnclippedBoundsInRoot()
            val v2=compose.onNodeWithText(values[1],useUnmergedTree=true).getUnclippedBoundsInRoot()
            val c=compose.onNodeWithText(caveat,useUnmergedTree=true).getUnclippedBoundsInRoot()
            assertTrue(p.top<=v1.top && v1.bottom<=v2.top && v2.bottom<=m.top && m.bottom<=p.bottom && p.bottom<=c.top)
            assertTrue(p.left<=v1.left && p.right>=v1.right && p.left<=m.left && p.right>=m.right)
            assertMotifPixels(motif)
            println("FIELD_V2_PASS scope=$target expected=1")
        }
    }

    private fun open(label:String){
        compose.onNode(button and collapsed and hasText(label)).performScrollTo().assertIsDisplayed()
            .assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(56.dp)
            .performTouchInput{click(center)}
        compose.onNode(button and expanded and hasText(label)).assertIsDisplayed()
            .assertIsEnabled().assertHasClickAction().assertHeightIsAtLeast(56.dp)
    }
    private fun close(label:String){
        compose.onNodeWithText("Свернуть: $label").performScrollTo().assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performTouchInput{click(center)}
        compose.onNode(button and collapsed and hasText(label)).performScrollTo().assertExists()
    }
    private fun input(label:String,value:String){
        compose.onNode(hasSetTextAction() and hasText(label)).performScrollTo().performTextReplacement(value)
    }
    private fun verifyResult(values:List<String>,caveat:String,font:Float){
        values.forEach{complete(it,font)}
        complete(caveat,font)
    }
    private fun complete(text:String,font:Float){
        val node=compose.onNodeWithText(text,useUnmergedTree=true).performScrollTo().assertIsDisplayed()
        val layouts=mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(layouts))}
        val l=layouts.single()
        assertEquals(font,l.layoutInput.density.fontScale,0f)
        assertFalse(l.didOverflowHeight || l.multiParagraph.didExceedMaxLines)
        assertFalse((0 until l.lineCount).any(l::isLineEllipsized))
        assertEquals(text.length,l.getLineEnd(l.lineCount-1,visibleEnd=true))
    }
    private fun noDecor(scope:String){
        compose.onNodeWithTag("dv_field_v2_${scope}_result",useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithTag("dv_field_v2_${scope}_result_motif",useUnmergedTree=true).assertDoesNotExist()
    }
    private fun assertMotifPixels(node:SemanticsNodeInteraction){
        val b=node.fetchSemanticsNode().boundsInWindow
        compose.runOnIdle {
            val view=compose.activity.window.decorView
            val origin=IntArray(2);view.getLocationInWindow(origin)
            val actual=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(actual))
                val left=b.left.toInt()-origin[0];val top=b.top.toInt()-origin[1]
                var pixels=0
                // The row spans the whole card; compare same scanline to blank inner pad 3px before it.
                for(y in 1 until 11) {
                    val base=actual.getPixel(left-3,top+y)
                    for(x in 2 until b.width.toInt()-2) {
                        val color=actual.getPixel(left+x,top+y)
                        if(listOf(16,8,0).sumOf{shift->abs(((color shr shift) and 255)-((base shr shift) and 255))}>=6)pixels++
                    }
                }
                assertTrue("FIELD_V2_MOTIF_STROKES",pixels>=16)
            }finally{actual.recycle()}
        }
        println("FIELD_V2_MOTIF_PIXELS_OK")
    }
}
