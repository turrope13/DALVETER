package ru.dikora.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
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
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.DalveterVisualGrammar
import ru.dikora.app.ui.theme.LocalDalveterVisualGrammar
import kotlin.math.*

/** Synthetic explicit readout-state fixtures, no sensor/permission simulation,
 * no personal location. Actual native circle/needle rendered, not a mockup. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FieldSwissCompassUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val present=mutableStateOf<Boolean?>(null)
    private val azimuth=mutableStateOf(Float.NaN)
    private val grammar=mutableStateOf(DalveterVisualGrammar.SWISS)

    private fun host(width:Int=390,font:Float=1f) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f,font)) {
                DikoraAppearanceTheme(darkTheme=false,appearance=AppearanceSettings(basePalette=AppearanceBasePalette.SWISS)) {
                    CompositionLocalProvider(LocalDalveterVisualGrammar provides grammar.value) {
                        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                            Box(Modifier.width(width.dp)) { FieldCompassReadout(present.value,azimuth.value) }
                        }
                    }
                }
            }
        }
    }
    private fun reading(p:Boolean?,a:Float) {
        compose.runOnIdle { present.value=p;azimuth.value=a }
        compose.waitForIdle()
    }
    private fun text(label:String)=compose.onNodeWithText(label,useUnmergedTree=true).performScrollTo().assertIsDisplayed()

    @Test fun legacyReadoutSeamKeepsOriginalStatesAndDirection() {
        grammar.value=DalveterVisualGrammar.LEGACY
        host()
        text("Проверяем датчик ориентации…")
        reading(false,42f)
        text("Датчик ориентации недоступен на этом устройстве — компас не показывается.")
        reading(true,Float.NaN)
        text("Держите устройство горизонтально — ждём первых показаний.")
        reading(true,42f);text("Азимут 42° · СВ")
        reading(true,359.9f);text("Азимут 359° · С")
        compose.onNodeWithTag("field-swiss-compass-dial",useUnmergedTree=true).assertDoesNotExist()
    }

    @Test fun swissUnavailableWaitingAndInvalidNeverShowAReading() {
        host()
        text("Проверяем датчик ориентации…")
        reading(false,42f)
        text("Датчик ориентации недоступен на этом устройстве — компас не показывается.")
        compose.onNodeWithTag("field-swiss-compass-dial",useUnmergedTree=true).assertDoesNotExist()
        reading(true,Float.NaN)
        text("Держите устройство горизонтально — ждём первых показаний.")
        compose.onNodeWithTag("field-swiss-compass-dial",useUnmergedTree=true).assertDoesNotExist()
        // Existing legacy state/status contract proved first; new style must exist.
        val header=compose.onAllNodesWithTag("field-swiss-compass",useUnmergedTree=true).fetchSemanticsNodes().size
        assertEquals("SWISS_COMPASS_LAYOUT_REQUIRED scope=states actual=$header",1,header)
        reading(true,Float.POSITIVE_INFINITY)
        text("Держите устройство горизонтально — ждём первых показаний.")
        compose.onNodeWithTag("field-swiss-compass-dial",useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithText("42°").assertDoesNotExist()
    }

    @Test fun swissActualReadingDialMatchesDirectionAndNativeNeedle() {
        host()
        reading(true,42f)
        compose.onNode(hasText("Азимут 42° · СВ") or hasText("42°"),useUnmergedTree=true).assertIsDisplayed()
        val header=compose.onAllNodesWithTag("field-swiss-compass",useUnmergedTree=true).fetchSemanticsNodes().size
        assertEquals("SWISS_COMPASS_LAYOUT_REQUIRED scope=reading actual=$header",1,header)
        complete("42°");complete("СЕВЕРО-ВОСТОК")
        val dial=compose.onNodeWithTag("field-swiss-compass-dial",useUnmergedTree=true).performScrollTo()
            .assertIsDisplayed().assertHasNoClickAction().assertWidthIsEqualTo(250.dp).assertHeightIsEqualTo(250.dp)
        listOf("С","В","Ю","З").forEach { text(it) }
        assertNativeNeedle(dial,42f)
        reading(true,180f);complete("180°");complete("ЮГ");assertNativeNeedle(dial,180f)
        reading(true,359.9f);complete("359°");complete("СЕВЕР");assertNativeNeedle(dial,359.9f)
        reading(true,0f);complete("0°");complete("СЕВЕР");assertNativeNeedle(dial,0f)
        // Explicit legacy scope remains original and no dial is substituted.
        compose.runOnIdle { grammar.value=DalveterVisualGrammar.LEGACY }
        text("Азимут 0° · С")
        compose.onNodeWithTag("field-swiss-compass-dial",useUnmergedTree=true).assertDoesNotExist()
    }

    @Test @Config(qualifiers="w320dp-h760dp-mdpi",fontScale=2f)
    fun swiss320DoubleFontHasFullHeadingAndNoFakeLocation() {
        host(320,2f)
        reading(true,275f)
        compose.onNode(hasText("Азимут 275° · З") or hasText("275°"),useUnmergedTree=true).assertIsDisplayed()
        val header=compose.onAllNodesWithTag("field-swiss-compass",useUnmergedTree=true).fetchSemanticsNodes().size
        assertEquals("SWISS_COMPASS_LAYOUT_REQUIRED scope=large actual=$header",1,header)
        complete("275°");complete("ЗАПАД")
        val dial=compose.onNodeWithTag("field-swiss-compass-dial",useUnmergedTree=true).performScrollTo()
            .assertIsDisplayed().assertWidthIsEqualTo(250.dp).assertHeightIsEqualTo(250.dp)
        listOf("С","В","Ю","З").forEach { text(it) }
        assertNativeNeedle(dial,275f)
        compose.onNodeWithText("42°").assertDoesNotExist()
        compose.onNodeWithText("Демонстрационные данные").assertDoesNotExist()
    }

    private fun complete(label:String) {
        val n=text(label)
        val out=mutableListOf<TextLayoutResult>()
        n.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(out))}
        val l=out.single();val b=n.fetchSemanticsNode().boundsInWindow
        assertEquals(label,l.layoutInput.text.text)
        assertEquals(label.length,l.getLineEnd(l.lineCount-1,visibleEnd=true))
        assertFalse(l.didOverflowHeight || l.multiParagraph.didExceedMaxLines || (0 until l.lineCount).any(l::isLineEllipsized))
        for(i in 0 until l.lineCount) assertTrue(l.getLineLeft(i)>=-1f && l.getLineRight(i)<=b.width+1f &&
            l.getLineTop(i)>=-1f && l.getLineBottom(i)<=b.height+1f)
        label.forEachIndexed { i,c -> if(!c.isWhitespace()) {
            val g=l.getBoundingBox(i)
            assertTrue(g.left>=-1f && g.right<=b.width+1f && g.top>=-1f && g.bottom<=b.height+1f)
        } }
    }

    private fun assertNativeNeedle(dial:SemanticsNodeInteraction,heading:Float) {
        dial.performScrollTo()
        val bounds=dial.fetchSemanticsNode().boundsInWindow
        compose.runOnIdle {
            val view=compose.activity.window.decorView
            val origin=IntArray(2);view.getLocationInWindow(origin)
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                val angle=Math.toRadians(heading.toDouble())
                val cx=bounds.center.x-origin[0];val cy=bounds.center.y-origin[1]
                val r=min(bounds.width,bounds.height)*.24f
                fun px(x:Float,y:Float):Int {
                    val ix=x.roundToInt();val iy=y.roundToInt()
                    assertTrue(ix in 0 until frame.width && iy in 0 until frame.height)
                    return frame.getPixel(ix,iy)
                }
                val red=px(cx+(sin(angle)*r).toFloat(),cy-(cos(angle)*r).toFloat())
                val dark=px(cx-(sin(angle)*r).toFloat(),cy+(cos(angle)*r).toFloat())
                assertTrue("Actual forward needle accent",android.graphics.Color.red(red)>170 &&
                    android.graphics.Color.green(red)<75 && android.graphics.Color.blue(red)<75)
                assertTrue("Actual opposite needle is dark",android.graphics.Color.red(dark)<90 &&
                    android.graphics.Color.green(dark)<90 && android.graphics.Color.blue(dark)<90)
                val center=px(cx,cy)
                assertTrue("Actual needle hub is pale",android.graphics.Color.red(center)>200 &&
                    android.graphics.Color.green(center)>200 && android.graphics.Color.blue(center)>200)
            } finally { frame.recycle() }
        }
    }
}
