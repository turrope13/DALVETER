package ru.dikora.app.ui
import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.screens.AppearanceScreen
import ru.dikora.app.ui.screens.dalveterReadyAppearanceSettings
import ru.dikora.app.ui.theme.*

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=Application::class,qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi",fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterSwissAppearanceUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val submissions=mutableListOf<AppearanceSettings>()
    private val current=AppearanceSettings(accentHex="#246BD6",iconStyle=AppearanceIconStyle.ROUNDED,
        basePalette=AppearanceBasePalette.TAIGA_V2,glassMode=AppearanceGlassMode.FROST,glassIntensity=65,
        cardShape=AppearanceCardShape.ROUNDED,density=AppearanceDensity.COMPACT,navigationAccentHex="#168C85",
        motion=AppearanceMotion.REDUCED,badgeStyle=AppearanceBadgeStyle.RELIEF)
    private val bases=listOf("SWISS","TAIGA_V2","MARBLE_V2","WOOD_V2","AURORA_V2","GRAPHITE_V2","STONE_V2","LAKE_V2")
    private val ready=listOf("pearl","forest","taiga","marble","wood","aurora","lake","sunrise","graphite","violet","taiga-v2","marble-v2","aurora-v2","graphite-v2","wood-v2","lake-v2","stone-v2")
    private fun node(tag:String)=compose.onNodeWithTag(tag)
    private fun setup(){
        compose.setContent{
            DikoraAppearanceTheme(false,current){
                CompositionLocalProvider(LocalDalveterVisualGrammar provides DalveterVisualGrammar.SWISS){
                    Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){
                        AppearanceScreen(current,::resolveDalveterAppearanceScheme,{submissions.add(it)},{})
                    }
                }
            }
        }
        node("dalveter-appearance").assertIsDisplayed()
        assertEquals(ready,dalveterReadyAppearanceSettings().map{it.first})
        node("appearance-base-TAIGA_V2").performScrollTo().assertIsDisplayed().assertIsSelected()
        compose.runOnIdle{assertTrue(submissions.isEmpty())}
    }
    @Test fun swissSelectionKeepsDraftAndRequiresActualConfirmation(){
        setup()
        println("SWISS_APPEARANCE_ORIGINAL_CONTROLS_OK scope=select")
        val actual=compose.onAllNodesWithTag("appearance-swiss-featured-bases",useUnmergedTree=true).fetchSemanticsNodes().size
        assertEquals("SWISS_APPEARANCE_FEATURED_REQUIRED scope=select actual=$actual",1,actual)
        node("appearance-base-SWISS").performScrollTo().assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).performTouchInput{click(center)}.assertIsSelected()
        node("appearance-apply").performScrollTo().assertIsDisplayed().assertIsEnabled().performTouchInput{click(center)}
        node("appearance-confirm").assertIsDisplayed()
        val labels=listOf("Основа: Swiss","Акцент: #246BD6","Значки: Скруглённые","Значки главной: Объёмные декоративные","Стекло: Матовое стекло, 65%","Карточки: Более округлые","Плотность: Компактная","Цвет навигации: #168C85","Анимации: Меньше движения")
        labels.forEach{compose.onNode(hasText(it) and hasAnyAncestor(hasTestTag("appearance-confirm-body"))).performScrollTo().assertIsDisplayed()}
        node("appearance-cancel-confirm").assertIsDisplayed().performTouchInput{click(center)}
        node("appearance-confirm").assertDoesNotExist()
        compose.runOnIdle{assertTrue(submissions.isEmpty())}
        node("appearance-apply").performScrollTo().assertIsEnabled().performTouchInput{click(center)}
        node("appearance-confirm").assertIsDisplayed().performTouchInput{click(center)}
        compose.runOnIdle{assertEquals(listOf(current.copy(basePalette=AppearanceBasePalette.SWISS)),submissions)}
        println("SWISS_APPEARANCE_SELECTION_OK cancel=1 exactPreserved=1")
    }
    @Test fun allFeaturedAndOldRecipesRemainAccessible390()=gallery(390,1f,4)
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun allFeaturedAndOldRecipesRemainAccessible320DoubleFont()=gallery(320,2f,1)
    private fun gallery(width:Int,font:Float,columns:Int){
        setup()
        assertEquals(width,compose.activity.resources.configuration.screenWidthDp)
        assertEquals(font,compose.activity.resources.configuration.fontScale,0f)
        println("SWISS_APPEARANCE_ORIGINAL_CONTROLS_OK scope=gallery-$width")
        val actual=compose.onAllNodesWithTag("appearance-swiss-featured-bases",useUnmergedTree=true).fetchSemanticsNodes().size
        assertEquals("SWISS_APPEARANCE_FEATURED_REQUIRED scope=gallery-$width actual=$actual",1,actual)
        val tags=bases.map{"appearance-base-$it"}
        tags.forEach{tag->
            assertEquals(1,compose.onAllNodesWithTag(tag).fetchSemanticsNodes().size)
            node(tag).performScrollTo().assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        }
        node(tags.first()).performScrollTo().assertIsDisplayed()
        val first=node(tags.first()).getUnclippedBoundsInRoot()
        if(columns==4){
            for(tag in tags.take(4).drop(1)){
                val b=node(tag).assertIsDisplayed().getUnclippedBoundsInRoot()
                assertEquals(first.top.value,b.top.value,1f);assertEquals((first.right-first.left).value,(b.right-b.left).value,1f)
            }
        }else{
            val next=node(tags[1]).performScrollTo().getUnclippedBoundsInRoot()
            assertEquals(first.left.value,next.left.value,1f);assertEquals(first.right.value,next.right.value,1f)
        }
        ready.forEach{k->node("appearance-ready-$k").performScrollTo().assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp)}
        node("appearance-apply").performScrollTo().assertIsDisplayed().assertIsNotEnabled()
        compose.runOnIdle{assertTrue(submissions.isEmpty())}
        println("SWISS_APPEARANCE_GALLERY_OK width=$width font=$font columns=$columns featured=8 previous=17")
    }
}
