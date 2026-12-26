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
import androidx.compose.ui.text.AnnotatedString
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

/** Test-first Swiss field-kit layout against the real existing ToolsHubScreen.
 * Components inject local callback witnesses; direct destination integration is a separate root gate.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="ru-rRU-w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwissToolsReferenceUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val callbacks=mutableMapOf<String,Int>()
    private val directCallbacks=mutableMapOf<DalveterDirectFieldTool,Int>()
    private fun cb(key:String):()->Unit = { callbacks[key]=(callbacks[key]?:0)+1 }
    @Test fun swissFieldKitEightRealRowsAndCompactFavorites()=verify(1f,390,844,true)
    @Test @Config(qualifiers="ru-rRU-w320dp-h760dp-mdpi")
    fun swissFieldKitDoubleFontExistingControls()=verify(2f,320,760,false)

    private fun verify(font:Float,width:Int,height:Int,normal:Boolean) {
        val settings=AppearanceSettings(basePalette=AppearanceBasePalette.SWISS,cardShape=AppearanceCardShape.ROUNDED,
            density=AppearanceDensity.COMPACT,glassMode=AppearanceGlassMode.OFF,glassIntensity=0,
            iconStyle=AppearanceIconStyle.OUTLINE,motion=AppearanceMotion.OFF)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f,font)) {
                DikoraAppearanceTheme(darkTheme=false,appearance=settings) {
                    CompositionLocalProvider(LocalDalveterVisualGrammar provides DalveterVisualGrammar.SWISS) {
                        Box(Modifier.size(width.dp,height.dp)) {
                            ToolsHubScreen(onOpenCatalog=cb("catalog"),onOpenKnowledge=cb("nature"),onOpenAi=cb("ai"),
                                onOpenGear=cb("gear"),onOpenSafety=cb("safety"),onOpenWeather=cb("weather"),
                                onOpenOfflineCenter=cb("offline"),onOpenFieldMode=cb("field"),onOpenPlaces=cb("places"),
                                onOpenDirectFieldTool={ destination -> directCallbacks[destination]=(directCallbacks[destination]?:0)+1 })
                        }
                    }
                }
            }
        }
        val root="dalveter-hub-tools"
        fun search(query:String) {
            compose.onNodeWithTag("$root-search").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
                .performTextInput(query)
            compose.onNodeWithTag("$root-search").assert(SemanticsMatcher.expectValue(
                SemanticsProperties.EditableText,AnnotatedString(query)))
        }
        fun clear() {
            compose.onNodeWithTag("$root-clear-search").performScrollTo().assertIsDisplayed().performClick()
            compose.onNodeWithTag("$root-search").assert(SemanticsMatcher.expectValue(
                SemanticsProperties.EditableText,AnnotatedString("")))
        }
        // Old exact query capabilities retained as aliases even if future Swiss display titles become shorter.
        // Never tap map/offline or invoke network/location: callbacks only count synthetic local intent.
        for((query,key) in listOf("Прогноз и небесные явления" to "weather","Справочник" to "nature","План безопасности" to "safety")) {
            search(query)
            val actual=compose.onNodeWithTag("dalveter-hub-section-0-action-0")
                .performScrollTo().assertIsDisplayed().assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            compose.onNodeWithText("Карта и места").assertDoesNotExist()
            compose.onNodeWithText("Офлайн-карты").assertDoesNotExist()
            actual.performTouchInput{click(center)}
            compose.runOnIdle{assertEquals(1,callbacks[key] ?: 0)}
            clear()
        }
        // Genuine independent editor and filter; their compact presentation must not destroy functionality.
        val edit=compose.onNodeWithTag("$root-edit-favorites").performScrollTo().assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).assertHasClickAction()
        val filter=compose.onNodeWithTag("$root-only-favorites").performScrollTo().assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).assertIsOff()
        filter.performClick()
        compose.onNodeWithText("Нет закреплённых инструментов").performScrollTo().assertIsDisplayed()
        filter.performScrollTo().performClick()
        filter.assertIsOff()
        edit.performScrollTo().performClick()
        val pin=compose.onNodeWithText("Закрепить: Карта и места").performScrollTo().assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp).assertIsOff()
        pin.performClick();pin.assertIsOn()
        edit.performScrollTo().performClick()
        filter.performScrollTo().performClick()
        filter.assertIsOn()
        compose.onNodeWithText("Карта и места").assertExists()
        compose.onNodeWithText("Офлайн-карты").assertDoesNotExist()
        filter.performScrollTo().performClick()
        edit.performScrollTo().performClick()
        pin.performScrollTo().performClick();pin.assertIsOff()
        edit.performScrollTo().performClick()
        compose.runOnIdle{assertEquals(mapOf("weather" to 1,"nature" to 1,"safety" to 1),callbacks)}
        val scope=if(normal)"normal" else "large"
        println("SWISS_FIELD_KIT_ORIGINAL_CONTROLS_OK scope=$scope weather=1 nature=1 safety=1 favorites=1 noOther=1")
        val names=listOf("Компас","Высота","Расстояние","Солнце","Луна","Погода","Природа","Безопасность")
        val found=names.count { label -> compose.onAllNodes(hasText(label) and hasClickAction()).fetchSemanticsNodes().size==1 }
        assertTrue("SWISS_FIELD_KIT_REFERENCE_REQUIRED visible=$found expected=8",found==8)
        // Compact favorites must be genuinely accessible in the initial header, not a second tall panel.
        if(normal) {
            val editBounds=edit.performScrollTo().getUnclippedBoundsInRoot()
            val filterBounds=filter.performScrollTo().getUnclippedBoundsInRoot()
            assertTrue("Swiss compact independent favorites controls",abs(editBounds.top.value-filterBounds.top.value)<=8f)
        }
        val rows=names.map { label ->
            compose.onNode(hasText(label) and hasClickAction()).performScrollTo().assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).getUnclippedBoundsInRoot()
        }
        if(normal) rows.chunked(2).forEach { pair ->
            val (a,b)=pair
            assertEquals((a.right-a.left).value,(b.right-b.left).value,1f)
            assertEquals((a.bottom-a.top).value,(b.bottom-b.top).value,1f)
            assertEquals(a.top.value,b.top.value,1f)
            assertTrue(a.right.value<=b.left.value)
        } else rows.forEach { bounds -> assertEquals((width-36).toFloat(),(bounds.right-bounds.left).value,1f) }
        val typed=listOf("Компас" to DalveterDirectFieldTool.COMPASS,"Высота" to DalveterDirectFieldTool.ALTITUDE,
            "Расстояние" to DalveterDirectFieldTool.DISTANCE,"Солнце" to DalveterDirectFieldTool.SUN,"Луна" to DalveterDirectFieldTool.MOON)
        typed.forEach { (label,destination) ->
            compose.onNode(hasText(label) and hasClickAction()).performScrollTo().assertIsDisplayed()
                .performTouchInput{click(center)}
            compose.runOnIdle{assertEquals(1,directCallbacks[destination] ?: 0)}
        }
        compose.runOnIdle { assertEquals(DalveterDirectFieldTool.entries.associateWith{1},directCallbacks) }
        for((label,key) in listOf("Погода" to "weather","Природа" to "nature","Безопасность" to "safety")) {
            compose.onNode(hasText(label) and hasClickAction()).performScrollTo().assertIsDisplayed()
                .performTouchInput{click(center)}
            compose.runOnIdle{assertEquals(2,callbacks[key] ?: 0)}
        }
        compose.runOnIdle{assertEquals(mapOf("weather" to 2,"nature" to 2,"safety" to 2),callbacks)}
        println("SWISS_FIELD_KIT_GEOMETRY_PASS scope=$scope direct=8")
        if(!normal) println("SWISS_FIELD_KIT_CONTROL_PASS scope=large")
    }
}
