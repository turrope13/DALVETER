package ru.dikora.app.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.AnnotatedString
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

/** Existing More callbacks only. No AI or appearance callback has been invented. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="ru-rRU-w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwissMoreDirectRowsUiTest {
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
                            MoreHubScreen(onOpenProfile=cb("profile"),onOpenSearch=cb("search"),onOpenCommunity=cb("community"),
                                onOpenControlCenter=cb("settings"),onOpenOfflineCenter=cb("offline"),onOpenBackupCenter=cb("backup"),
                                onOpenCatalog=cb("catalog"),onOpenKnowledge=cb("knowledge"),directLayout=true)
                        }
                    }
                }
            }
        }
        compose.onNodeWithTag("dalveter-hub-more").assertIsDisplayed()
        compose.runOnIdle{assertTrue(calls.isEmpty())}
    }
    private fun matcher(label:String)=button and hasClickAction() and hasText(label) and hasAnyAncestor(hasTestTag("dalveter-hub-more"))
    private fun tap(label:String,id:String){
        val before=compose.runOnIdle{calls.size}
        compose.onAllNodes(matcher(label)).assertCountEquals(1)
        compose.onNode(matcher(label)).performScrollTo().assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp).performTouchInput{click(center)}
        compose.runOnIdle{assertEquals(before+1,calls.size);assertEquals(id,calls.last())}
    }
    private fun groupedControls(){
        val field=compose.onNodeWithTag("dalveter-hub-more-search").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        field.performTextInput("Справочник")
        field.assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText,AnnotatedString("Справочник")))
        val result=hasText("Справочник") and hasAnyAncestor(hasTestTag("dalveter-hub-section-0-action-0")) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
        compose.onAllNodes(result,useUnmergedTree=true).assertCountEquals(1)
        compose.onAllNodes(matcher("Личный профиль")).assertCountEquals(0)
        tap("Справочник","knowledge")
        compose.onNodeWithTag("dalveter-hub-more-clear-search").performScrollTo().assertIsDisplayed().performTouchInput{click(center)}
        field.assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText,AnnotatedString("")))
        tap("Личный профиль","profile");tap("Все разделы","catalog");tap("Поиск по приложению","search")
        tap("Черновики и публикации","community");tap("Офлайн-центр","offline");tap("Резервное копирование","backup");tap("Центр управления","settings")
        compose.runOnIdle{assertEquals(listOf("knowledge","profile","catalog","search","community","offline","backup","settings"),calls)}
    }
    private fun directDataOpen(){
        val before=compose.runOnIdle{calls.size}
        compose.onNode(matcher("Данные и офлайн")).performScrollTo().assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp)
            .performTouchInput{click(center)}
        compose.onNodeWithTag("dalveter-hub-more-data-dialog").assertIsDisplayed()
        compose.runOnIdle{assertEquals(before,calls.size)}
    }
    private fun dataChoice(tag:String,id:String){
        directDataOpen();val before=compose.runOnIdle{calls.size}
        compose.onNodeWithTag(tag).assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp).performTouchInput{click(center)}
        compose.onNodeWithTag("dalveter-hub-more-data-dialog").assertDoesNotExist()
        compose.runOnIdle{assertEquals(before+1,calls.size);assertEquals(id,calls.last())}
    }
    private fun directControls(){
        val toggle=compose.onNodeWithTag("dalveter-hub-more-direct-search-toggle").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        toggle.performTouchInput{click(center)}
        val field=compose.onNodeWithTag("dalveter-hub-more-search").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        field.performTextInput("Справочник")
        field.assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText,AnnotatedString("Справочник")))
        val result=hasText("Энциклопедия") and hasAnyAncestor(hasTestTag("dalveter-hub-section-0-action-0")) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
        compose.onAllNodes(result,useUnmergedTree=true).assertCountEquals(1)
        compose.onAllNodes(matcher("Профиль")).assertCountEquals(0)
        tap("Энциклопедия","knowledge")
        compose.onNodeWithTag("dalveter-hub-more-clear-search").performScrollTo().assertIsDisplayed().performTouchInput{click(center)}
        field.assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText,AnnotatedString("")))
        toggle.performScrollTo().assertIsDisplayed().performTouchInput{click(center)}
        compose.onNodeWithTag("dalveter-hub-more-search").assertDoesNotExist()
        tap("Профиль","profile");tap("Каталог занятий","catalog");tap("Поиск по приложению","search");tap("Сообщество","community")
        directDataOpen();compose.onNodeWithTag("dalveter-hub-more-data-cancel").assertIsDisplayed().assertHeightIsAtLeast(48.dp).performTouchInput{click(center)}
        compose.onNodeWithTag("dalveter-hub-more-data-dialog").assertDoesNotExist()
        dataChoice("dalveter-hub-more-data-offline","offline");dataChoice("dalveter-hub-more-data-backup","backup");tap("Настройки","settings")
        compose.runOnIdle{assertEquals(listOf("knowledge","profile","catalog","search","community","offline","backup","settings"),calls)}
    }
    @Test fun directExistingDestinationsAreOneFlatMenu(){
        setup(390,844,1f);directControls();println("MORE_DIRECT_ORIGINAL_CONTROLS_OK calls=8 search=1")
        val labels=listOf("Профиль","Каталог занятий","Энциклопедия","Сообщество","Данные и офлайн","Настройки")
        val counts=labels.map{compose.onAllNodes(matcher(it)).fetchSemanticsNodes().size}
        // All six exact real destination labels must be actual clickable rows, not heading or input echo.
        println("MORE_DIRECT_ROW_COUNTS profile=${counts[0]} catalog=${counts[1]} knowledge=${counts[2]} community=${counts[3]} data=${counts[4]} settings=${counts[5]}")
        assertTrue("MORE_DIRECT_EXISTING_ROWS_REQUIRED profile=${counts[0]} catalog=${counts[1]} knowledge=${counts[2]} community=${counts[3]} data=${counts[4]} settings=${counts[5]}",counts==List(6){1})
        compose.onNodeWithTag("dalveter-hub-more-swiss-masthead",useUnmergedTree=true).performScrollTo()
        val rects=labels.map{label->compose.onNode(matcher(label)).assertIsDisplayed().getUnclippedBoundsInRoot()}
        rects.forEach{r->assertEquals(18f,r.left.value,2f);assertEquals(354f,(r.right-r.left).value,2f);assertEquals(61f,(r.bottom-r.top).value,2f)}
        rects.zipWithNext().forEach{(first,next)->assertEquals(first.bottom.value,next.top.value,2f)}
        // Real direct actions, including previously validated data choice and settings routes.
        tap("Профиль","profile");tap("Каталог занятий","catalog");tap("Энциклопедия","knowledge");tap("Сообщество","community")
        println("MORE_DIRECT_EXISTING_ROWS_PASS calls=12")
    }
    @Test @Config(qualifiers="ru-rRU-w320dp-h760dp-mdpi")
    fun doubleFontOriginalBrowseAndSearchRemainReachable(){
        setup(320,760,2f);groupedControls();println("MORE_DIRECT_FALLBACK_PASS calls=8 search=1")
    }
}
