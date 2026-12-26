package ru.dikora.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.screens.AppearanceScreen
import ru.dikora.app.ui.theme.*

/** Actual production Compose Appearance component in isolated synthetic guest settings.
 * No application DB/preferences/network/maps, no saved settings, no images composited over the view. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=Application::class,qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi",fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterSwissAppearanceCaptureTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val submissions=mutableListOf<AppearanceSettings>()
    private val current=AppearanceCodec.decode("4|swiss|default|outline|off|50|normal|compact|inherit|system|flat")
    private fun node(tag:String)=compose.onNodeWithTag(tag)
    @Test fun actualSwissGalleryAndCustomization() {
        val config=compose.activity.resources.configuration
        assertEquals(390,config.screenWidthDp);assertEquals(844,config.screenHeightDp);assertEquals(1f,config.fontScale,0f)
        assertEquals(AppearanceBasePalette.SWISS,current.basePalette)
        val assets=listOf("images/dalveter/swiss/weather_panorama.webp")+listOf("taiga","marble","wood","aurora","graphite","stone","lake").map{"images/dalveter/themes-v2/$it.webp"}
        val keys=assets.map{DikoraAssetBitmapCache.key(it,128)}
        keys.forEach{DikoraAssetBitmapCache.drop(it)}
        compose.activityRule.scenario.onActivity{it.enableEdgeToEdge()}
        compose.setContent {
            DikoraAppearanceTheme(false,current) {
                CompositionLocalProvider(LocalDalveterVisualGrammar provides DalveterVisualGrammar.SWISS) {
                    Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){
                        AppearanceScreen(current,::resolveDalveterAppearanceScheme,{submissions.add(it)},{})
                    }
                }
            }
        }
        node("dalveter-appearance").assertIsDisplayed()
        compose.onNodeWithText("Внешний вид").assertIsDisplayed()
        val bases=listOf("SWISS","TAIGA_V2","MARBLE_V2","WOOD_V2","AURORA_V2","GRAPHITE_V2","STONE_V2","LAKE_V2")
        node("appearance-swiss-featured-bases").assertIsDisplayed()
        bases.forEach{
            val tile=node("appearance-base-$it").assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            val full=tile.getUnclippedBoundsInRoot();val actual=tile.getBoundsInRoot()
            assertEquals(full.top.value,actual.top.value,1f);assertEquals(full.bottom.value,actual.bottom.value,1f)
            assertEquals(full.left.value,actual.left.value,1f);assertEquals(full.right.value,actual.right.value,1f)
        }
        node("appearance-base-SWISS").assertIsSelected()
        compose.waitUntil(20_000){keys.all{DikoraAssetBitmapCache.get(it)?.let{b->!b.isRecycled && b.width>0 && b.height>0}==true}}
        compose.waitForIdle()
        capture("swiss-appearance-gallery")
        node("appearance-accent-ocean").performScrollTo().assertIsEnabled().performTouchInput{click(center)}.assertIsSelected()
        val hue=node("appearance-hue").performScrollTo().assertIsEnabled()
        hue.performSemanticsAction(SemanticsActions.SetProgress){assertTrue(it(210f))}
        // The native Slider merges its passive track semantics. The accepted
        // earlier hue proof uses the unmerged tree for the actual track/swatch.
        val spectrum=compose.onNodeWithTag("appearance-hue-spectrum",useUnmergedTree=true)
        val hex=node("appearance-hex")
        val swatch=compose.onNodeWithTag("appearance-hue-draft-swatch",useUnmergedTree=true)
        // Actual scroll, not a crop/reposition: HEX precedes the slider and
        // swatch immediately follows it in the production screen.
        hex.performScrollTo()
        spectrum.performScrollTo()
        swatch.performScrollTo()
        compose.waitForIdle()
        hue.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"210°"))
        hex.assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText,AnnotatedString("#4F90D1")))
        assertFullyVisible(compose.onNodeWithText("Оттенок для выбора: 210°"))
        assertFullyVisible(hex)
        assertFullyVisible(hue.assertHeightIsAtLeast(48.dp))
        assertFullyVisible(spectrum.assertHasNoClickAction().assertHeightIsEqualTo(16.dp))
        assertFullyVisible(swatch.assertHasNoClickAction())
        assertFullyVisible(compose.onNodeWithText("Черновик акцента: #4F90D1"))
        println("SWISS_APPEARANCE_CUSTOMIZATION_VIEW_READY hue=210 hex=4F90D1 spectrum=1 swatch=1 full=1")
        capture("swiss-appearance-customization")
        node("appearance-apply").performScrollTo().assertIsEnabled().performTouchInput{click(center)}
        node("appearance-confirm").assertIsDisplayed()
        node("appearance-cancel-confirm").assertIsDisplayed().performTouchInput{click(center)}
        node("appearance-confirm").assertDoesNotExist()
        compose.runOnIdle{assertTrue(submissions.isEmpty())}
        println("SWISS_APPEARANCE_CAPTURE_VERIFIED featured=8 controls=1 cancelled=1 writes=0")
    }
    private fun assertFullyVisible(n:SemanticsNodeInteraction) {
        n.assertIsDisplayed()
        val full=n.getUnclippedBoundsInRoot();val actual=n.getBoundsInRoot()
        assertEquals(full.top.value,actual.top.value,1f);assertEquals(full.bottom.value,actual.bottom.value,1f)
        assertEquals(full.left.value,actual.left.value,1f);assertEquals(full.right.value,actual.right.value,1f)
    }
    private fun capture(name:String) {
        compose.waitForIdle()
        compose.runOnIdle {
            assertTrue(submissions.isEmpty())
            val view=compose.activity.window.decorView
            check(view.isAttachedToWindow && view.width==390 && view.height==844)
            val bitmap=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                val colors=mutableSetOf<Int>()
                for(y in 20 until bitmap.height step 10) for(x in 20 until bitmap.width step 10) colors.add(bitmap.getPixel(x,y))
                check(colors.size>=24)
                System.getProperty("dalveter.previewDir")?.let{output->
                    val directory=File(output);check(directory.isDirectory)
                    Files.newOutputStream(File(directory,"$name.png").toPath(),StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE).use{
                        check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it))
                    }
                }
            }finally{bitmap.recycle()}
        }
    }
}
