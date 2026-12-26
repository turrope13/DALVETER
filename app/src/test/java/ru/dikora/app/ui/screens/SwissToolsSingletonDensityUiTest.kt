package ru.dikora.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt
import java.security.MessageDigest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.theme.*

/** Actual Tools singleton density, exact same production controls and no fake route. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="ru-rRU-w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwissToolsSingletonDensityUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private var weatherCalls=0
    private var otherCalls=0
    private val other:()->Unit={otherCalls++}
    @Test fun swissToolsWeatherSingletonUsesCompactEditorialRow()=verify(1f,390,844,true)
    @Test @Config(qualifiers="ru-rRU-w320dp-h760dp-mdpi")
    fun swissToolsWeatherSingletonDoubleFontControlsRemainComplete()=verify(2f,320,760,false)

    private fun verify(font:Float,width:Int,height:Int,compact:Boolean) {
        val settings=AppearanceSettings(basePalette=AppearanceBasePalette.SWISS,cardShape=AppearanceCardShape.ROUNDED,
            density=AppearanceDensity.COMPACT,glassMode=AppearanceGlassMode.OFF,motion=AppearanceMotion.OFF)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f,font)) {
                DikoraAppearanceTheme(darkTheme=false,appearance=settings) {
                    CompositionLocalProvider(LocalDalveterVisualGrammar provides DalveterVisualGrammar.SWISS) {
                        Box(Modifier.size(width.dp,height.dp)) {
                            ToolsHubScreen(other,other,other,other,other,{weatherCalls++},other,
                                onOpenFieldMode=other,onOpenPlaces=other)
                        }
                    }
                }
            }
        }
        val root="dalveter-hub-tools"
        complete("Инструменты",font)
        val a=card("dalveter-hub-section-0-action-0").performScrollTo().assertIsDisplayed().getUnclippedBoundsInRoot()
        val b=card("dalveter-hub-section-0-action-1").performScrollTo().assertIsDisplayed().getUnclippedBoundsInRoot()
        if(compact) {
            assertEquals((a.bottom-a.top).value,(b.bottom-b.top).value,1f)
            assertEquals((a.right-a.left).value,(b.right-b.left).value,1f)
            assertEquals(a.top.value,b.top.value,1f)
            assertTrue((a.bottom-a.top).value>=119f)
        }
        val query="Прогноз и небесные явления"
        val search=compose.onNodeWithTag("$root-search").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        search.performTextInput(query)
        compose.onNodeWithTag("$root-search").assert(SemanticsMatcher.expectValue(
            SemanticsProperties.EditableText,androidx.compose.ui.text.AnnotatedString(query)))
        compose.onNodeWithText("Карта и места").assertDoesNotExist()
        compose.onNodeWithText("Офлайн-карты").assertDoesNotExist()
        complete(query,font,"dalveter-hub-section-0-action-0")
        complete("Погода, наблюдения, восход и закат",font,"dalveter-hub-section-0-action-0")
        val row=card("dalveter-hub-section-0-action-0").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("dalveter-hub-section-0-action-1").assertDoesNotExist()
        val bounds=row.getUnclippedBoundsInRoot()
        assertEquals((width-36).toFloat(),(bounds.right-bounds.left).value,1f)
        row.performTouchInput{click(center)}
        compose.runOnIdle{assertEquals(1,weatherCalls);assertEquals(0,otherCalls)}
        compose.onNodeWithTag("$root-clear-search").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithTag("$root-search").assert(SemanticsMatcher.expectValue(
            SemanticsProperties.EditableText,androidx.compose.ui.text.AnnotatedString("")))
        compose.onNodeWithText("Карта и места").assertExists()
        compose.onNodeWithText("Офлайн-карты").assertExists()
        compose.runOnIdle{assertEquals(1,weatherCalls);assertEquals(0,otherCalls)}
        val scope=if(compact)"normal" else "large"
        println("HUB_SWISS_SINGLETON_CONTROLS_OK scope=$scope realWeather=1 other=0")
        if(compact) {
            val actual=(bounds.bottom-bounds.top).value.roundToInt()
            assertTrue("HUB_SWISS_SINGLETON_DENSITY_REQUIRED actual=$actual upper=76",actual in 66..76)
        }
        println("HUB_SWISS_SINGLETON_PASS scope=$scope")
    }

    private fun card(tag:String)=compose.onNodeWithTag(tag).assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
    private fun complete(text:String,font:Float,ancestorTag:String?=null):TextLayoutResult{
        val label=hasText(text) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
        val n=compose.onNode(if(ancestorTag==null) label else label and hasAnyAncestor(hasTestTag(ancestorTag)),useUnmergedTree=true)
            .performScrollTo().assertIsDisplayed()
        val results=mutableListOf<TextLayoutResult>();n.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(results))}
        val l=results.single();assertEquals(text,l.layoutInput.text.text);assertEquals(font,l.layoutInput.density.fontScale,0f)
        assertFalse(l.didOverflowHeight || l.didOverflowWidth || l.multiParagraph.didExceedMaxLines || (0 until l.lineCount).any(l::isLineEllipsized))
        assertEquals(text.length,l.getLineEnd(l.lineCount-1,visibleEnd=true))
        return l
    }
}
