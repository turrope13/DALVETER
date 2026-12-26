package ru.dikora.app.ui
import android.app.Application
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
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
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache
import ru.dikora.app.ui.theme.resolveDalveterV2ThemeArtwork
import ru.dikora.app.ui.theme.resolveDalveterAppearanceScheme

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=Application::class,qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi",fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterV3AppearanceArtworkFallbackUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Test fun legacyPreviewHasNoArtwork()=verify("legacy",390,844,1f)
    @Test fun offPreviewHasNoArtwork()=verify("off",390,844,1f)
    @Test fun zeroPreviewHasNoArtwork()=verify("zero",390,844,1f)
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun enlargedPreviewHasNoArtwork()=verify("enlarged",320,760,2f)
    @Test @Config(qualifiers="ru-rRU-sw390dp-w844dp-h390dp-land-mdpi",fontScale=1f)
    fun landscapePreviewHasNoArtwork()=verify("landscape",844,390,1f)
    private fun verify(mode:String,width:Int,height:Int,font:Float) {
        val config=compose.activity.resources.configuration
        assertEquals(width,config.screenWidthDp);assertEquals(height,config.screenHeightDp);assertEquals(font,config.fontScale,0f)
        val ready=dalveterReadyAppearanceSettings().toMap().getValue("taiga-v2")
        val current=when(mode) {
            "legacy"->ready.copy(basePalette=AppearanceBasePalette.PEARL)
            "off"->ready.copy(glassMode=AppearanceGlassMode.OFF)
            "zero"->ready.copy(glassIntensity=0)
            else->ready
        }
        assertNull(resolveDalveterV2ThemeArtwork(current,width,height,font))
        val key=DikoraAssetBitmapCache.key("images/dalveter/themes-v2/taiga.webp",384)
        DikoraAssetBitmapCache.drop(key)
        val submissions=mutableListOf<AppearanceSettings>()
        compose.activityRule.scenario.onActivity{it.enableEdgeToEdge()}
        compose.setContent {
            DikoraAppearanceTheme(true,current) {
                Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background,contentColor=MaterialTheme.colorScheme.onBackground) {
                    AppearanceScreen(current=current,previewScheme=::resolveDalveterAppearanceScheme,onApply={submissions.add(it)},onBack={})
                }
            }
        }
        fun node(tag:String)=compose.onNodeWithTag(tag)
        node("dalveter-appearance").assertIsDisplayed()
        node("appearance-motion-REDUCED").performScrollTo().assertIsEnabled().performTouchInput{click(center)}.assertIsSelected()
        for((i,night) in listOf(false,true).withIndex()) {
            compose.onNodeWithText(if(night)"Тёмная тема" else "Светлая тема").performScrollTo().assertIsDisplayed().assertHasNoClickAction()
            val cards=compose.onAllNodes(hasText("Пример карточки") and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true)
            assertEquals(2,cards.fetchSemanticsNodes().size)
            cards[i].performScrollTo().assertIsDisplayed().assertHasNoClickAction()
        }
        for(tag in listOf("appearance-v2-preview-art-light","appearance-v2-preview-art-dark","dv_v2_theme_artwork","dv_v2_theme_photo","dv_v2_theme_pattern","dv_v2_theme_icon_well"))
            compose.onNodeWithTag(tag,useUnmergedTree=true).assertDoesNotExist()
        compose.runOnIdle{assertNull(DikoraAssetBitmapCache.get(key))}
        node("appearance-apply").performScrollTo().assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp).performTouchInput{click(center)}
        node("appearance-confirm").assertIsDisplayed()
        compose.onNode(hasText("Анимации: Меньше движения") and hasAnyAncestor(hasTestTag("appearance-confirm-body"))).performScrollTo().assertIsDisplayed()
        node("appearance-cancel-confirm").assertIsDisplayed().assertHeightIsAtLeast(48.dp).performTouchInput{click(center)}
        node("appearance-confirm").assertDoesNotExist()
        compose.runOnIdle{assertTrue(submissions.isEmpty());assertNull(DikoraAssetBitmapCache.get(key))}
        println("V3_APPEARANCE_ART_FALLBACK_OK mode=$mode width=$width height=$height font=$font cancel=1")
    }
}
