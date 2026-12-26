package ru.dikora.app.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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
import ru.dikora.app.ui.theme.*

/** Existing callbacks only. No analytics callback exists in this exact source, so no fake stats test. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="ru-rRU-w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwissOutingDirectRowsUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val calls=mutableListOf<String>()
    private val button=SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.Button)
    private fun cb(id:String):()->Unit={calls.add(id)}
    private fun setup(width:Int,height:Int,font:Float){
        val appearance=AppearanceSettings(basePalette=AppearanceBasePalette.SWISS,density=AppearanceDensity.COMPACT,
            glassMode=AppearanceGlassMode.OFF,iconStyle=AppearanceIconStyle.OUTLINE,motion=AppearanceMotion.OFF)
        compose.setContent{
            CompositionLocalProvider(LocalDensity provides Density(1f,font)){
                DikoraAppearanceTheme(false,appearance){
                    CompositionLocalProvider(LocalDalveterVisualGrammar provides DalveterVisualGrammar.SWISS){
                        Box(Modifier.size(width.dp,height.dp)){
                            OutingHubScreen(onOpenDiary=cb("diary"),onCreateOuting=cb("start"),onOpenPlanner=cb("planner"),
                                onCreatePlan=cb("createPlan"),onOpenFieldMode=cb("field"),onOpenGear=cb("gear"),
                                onOpenSafety=cb("safety"),onOpenWeather=cb("weather"),directLayout=true)
                        }
                    }
                }
            }
        }
        compose.onNodeWithTag("dalveter-hub-outing").assertIsDisplayed()
        compose.runOnIdle{assertTrue(calls.isEmpty())}
    }
    private fun segment(id:String){
        compose.onNodeWithTag("dalveter-outing-segment-$id").performScrollTo().assertIsDisplayed().assertIsEnabled()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performTouchInput{click(center)}.assertIsSelected()
    }
    private fun matcher(label:String)=button and hasClickAction() and hasText(label) and hasAnyAncestor(hasTestTag("dalveter-hub-outing"))
    private fun tap(label:String,id:String){
        val before=compose.runOnIdle{calls.size}
        compose.onAllNodes(matcher(label)).assertCountEquals(1)
        compose.onNode(matcher(label)).performScrollTo().assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp).performTouchInput{click(center)}
        compose.runOnIdle{assertEquals(before+1,calls.size);assertEquals(id,calls.last())}
    }
    private fun originalControls(){
        segment("planned");tap("Мои планы","planner");tap("Создать план","createPlan")
        segment("active");tap("Начать выезд","start");tap("Дневник выезда","diary");tap("Полевой режим","field")
        tap("Снаряжение","gear");tap("Безопасность","safety");tap("Погода","weather")
        segment("history");tap("История и статистика","diary")
        segment("planned")
        compose.runOnIdle{assertEquals(listOf("planner","createPlan","start","diary","field","gear","safety","weather","diary"),calls)}
    }
    @Test fun plannedDirectExistingActionsReachableWithoutChangingSegment(){
        setup(390,844,1f);originalControls();println("OUTING_DIRECT_ORIGINAL_CONTROLS_OK calls=9")
        val labels=listOf("Снаряжение","Дневник","Начать выезд")
        val visible=labels.map{compose.onAllNodes(matcher(it)).fetchSemanticsNodes().size}
        println("OUTING_DIRECT_ROW_COUNTS gear=${visible[0]} diary=${visible[1]} start=${visible[2]}")
        assertTrue("OUTING_DIRECT_EXISTING_ROWS_REQUIRED gear=${visible[0]} diary=${visible[1]} start=${visible[2]}",visible==listOf(1,1,1))
        // Native direct rows share exact width and ordered 66dp rhythm; primary action has its own touch target.
        compose.onNodeWithTag("dalveter-hub-outing-swiss-masthead",useUnmergedTree=true).performScrollTo()
        val rowLabels=listOf("Мои планы","Снаряжение","Дневник","Создать план")
        val rects=rowLabels.map{label->compose.onNode(matcher(label)).assertIsDisplayed().getUnclippedBoundsInRoot()}
        rects.forEach{r->assertEquals(18f,r.left.value,2f);assertEquals(354f,(r.right-r.left).value,2f);assertEquals(66f,(r.bottom-r.top).value,2f)}
        rects.zipWithNext().forEach{(first,next)->assertEquals(first.bottom.value,next.top.value,2f)}
        val start=compose.onNode(matcher("Начать выезд")).assertIsDisplayed().getUnclippedBoundsInRoot()
        assertEquals(354f,(start.right-start.left).value,2f);assertTrue((start.bottom-start.top).value>=53f);assertTrue(start.top.value>=rects.last().bottom.value-1f)
        // GREEN: real independent taps, not only label presence. Segment remains planned.
        tap("Снаряжение","gear");tap("Дневник","diary");tap("Начать выезд","start")
        compose.onNodeWithTag("dalveter-outing-segment-planned").performScrollTo().assertIsSelected()
        println("OUTING_DIRECT_EXISTING_ROWS_PASS calls=12")
    }
    @Test @Config(qualifiers="ru-rRU-w320dp-h760dp-mdpi")
    fun doubleFontOriginalSegmentActionsRemainReachable(){
        setup(320,760,2f);originalControls();println("OUTING_DIRECT_FALLBACK_PASS calls=9")
    }
}
