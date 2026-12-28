package ru.dikora.app.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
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
import ru.dikora.app.ui.theme.*

/** Actual OutingHub, explicit action callbacks; no real records, no map or network. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="ru-rRU-w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutingHubLaconicDirectActionUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Test fun plannedDirectStartNormal390() = verify(390,844,1f)
    @Test @Config(qualifiers="ru-rRU-w320dp-h760dp-mdpi")
    fun plannedDirectStartLarge320() = verify(320,760,2f)

    private fun verify(width:Int,height:Int,font:Float) {
        val calls=IntArray(8)
        val settings=AppearanceSettings(basePalette=AppearanceBasePalette.SWISS,
            cardShape=AppearanceCardShape.ROUNDED,density=AppearanceDensity.COMPACT,
            glassMode=AppearanceGlassMode.FROST,glassIntensity=65,iconStyle=AppearanceIconStyle.OUTLINE,
            motion=AppearanceMotion.OFF)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f,font)) {
                DikoraAppearanceTheme(darkTheme=false,appearance=settings) {
                    CompositionLocalProvider(LocalDalveterVisualGrammar provides DalveterVisualGrammar.SWISS) {
                        Box(Modifier.size(width.dp,height.dp)) {
                            OutingHubScreen({calls[0]++},{calls[1]++},{calls[2]++},{calls[3]++},
                                {calls[4]++},{calls[5]++},{calls[6]++},{calls[7]++})
                        }
                    }
                }
            }
        }
        val base="dalveter-hub-section-0-action-"
        val planned=compose.onNodeWithTag("dalveter-outing-segment-planned")
        planned.performScrollTo().assertIsDisplayed().assertIsSelected().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("dalveter-outing-segment-active").assertIsNotSelected()
        compose.onNodeWithTag("dalveter-outing-segment-history").assertIsNotSelected()
        fun titleMatcher(tag:String,label:String) = hasText(label) and hasAnyAncestor(hasTestTag(tag)) and
            SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
        fun verifyRow(index:Int,label:String) {
            val tag=base+index
            val row=compose.onNodeWithTag(tag).performScrollTo().assertIsDisplayed().assertHasClickAction()
                .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.Button))
            val text=compose.onNode(titleMatcher(tag,label),useUnmergedTree=true).assertIsDisplayed()
            val results=mutableListOf<TextLayoutResult>()
            text.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(results))}
            val l=results.single()
            assertEquals(label,l.layoutInput.text.text);assertEquals(font,l.layoutInput.density.fontScale,0f)
            assertFalse(l.didOverflowHeight || l.didOverflowWidth || l.multiParagraph.didExceedMaxLines)
            assertEquals(label.length,l.getLineEnd(l.lineCount-1,visibleEnd=true))
            assertTrue((0 until l.lineCount).none { l.isLineEllipsized(it) })
            row.performTouchInput{click(center)}
        }
        // Both existing planned routes retain their actual independent callbacks and accessible controls.
        verifyRow(0,"Мои планы")
        verifyRow(1,"Создать план")
        compose.runOnIdle { assertArrayEquals(intArrayOf(0,0,1,1,0,0,0,0),calls) }
        planned.assertIsSelected()
        val direct=compose.onAllNodes(titleMatcher(base+"2","Начать выезд"),useUnmergedTree=true).fetchSemanticsNodes().size
        val redundant=compose.onAllNodesWithText("Подготовка, работа в поле и история поездок",useUnmergedTree=true).fetchSemanticsNodes().size
        val duplicate=compose.onAllNodes(hasText("Запланированные") and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true).fetchSemanticsNodes().size
        println("OUTING_LACONIC_OBSERVED font=${if(font==2f)200 else 100} planned=1 controls=2 direct=$direct redundant=$redundant selectedLabel=$duplicate")
        assertTrue("OUTING_LACONIC_DIRECT_AND_NO_DUPLICATE",direct==1 && redundant==0 && duplicate==1)
        verifyRow(2,"Начать выезд")
        compose.runOnIdle { assertArrayEquals(intArrayOf(0,1,1,1,0,0,0,0),calls) }
        planned.assertIsSelected()
        // Original active actions and history remain; no synthetic state claims or extra route change.
        compose.onNodeWithTag("dalveter-outing-segment-active").performScrollTo().assertHeightIsAtLeast(48.dp).performTouchInput{click(center)}
        compose.onNodeWithTag("dalveter-outing-segment-active").assertIsSelected()
        listOf("Начать выезд","Дневник выезда","Полевой режим","Снаряжение","Безопасность","Погода").forEachIndexed { index,label ->
            compose.onNodeWithTag(base+index).performScrollTo().assertIsDisplayed().assertHasClickAction().assertHeightIsAtLeast(48.dp)
            compose.onNode(titleMatcher(base+index,label),useUnmergedTree=true).assertIsDisplayed()
        }
        compose.onNodeWithTag("dalveter-outing-segment-history").performScrollTo().assertHeightIsAtLeast(48.dp).performTouchInput{click(center)}
        compose.onNodeWithTag("dalveter-outing-segment-history").assertIsSelected()
        compose.onNodeWithTag(base+"0").performScrollTo().assertIsDisplayed().assertHasClickAction().assertHeightIsAtLeast(48.dp)
        compose.onNode(titleMatcher(base+"0","История и статистика"),useUnmergedTree=true).assertIsDisplayed()
        compose.runOnIdle { assertArrayEquals(intArrayOf(0,1,1,1,0,0,0,0),calls) }
        println("OUTING_LACONIC_DIRECT_OK font=${if(font==2f)200 else 100} start=1 plans=1 createPlan=1 active6=1 history1=1 noDuplicate=1 controls48=1 synthetic=1")
    }
}
