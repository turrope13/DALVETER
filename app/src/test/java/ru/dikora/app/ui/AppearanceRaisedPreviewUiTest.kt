package ru.dikora.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.view.View
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.graphics.luminance
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.semantics.SemanticsActions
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
import org.robolectric.shadows.ShadowDialog
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.screens.AppearanceScreen
import ru.dikora.app.ui.screens.dalveterReadyAppearanceSettings
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.resolveDalveterAppearanceScheme

/** Genuine native Compose frames of the production Appearance form using synthetic V2 confirmed values
 * and the real palette/badge resolver. No app data, Preference writes, actual save,
 * network, map, personal data or stitched/mock images. Cancellation is tested, not a save. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class,
    qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppearanceRaisedPreviewUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Test fun normalV2PreviewActionCenteredAndTextComplete()=verify(390,844,1f)
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun enlargedV2PreviewActionCenteredAndTextComplete()=verify(320,760,2f)
    private fun node(tag:String)=compose.onNodeWithTag(tag)
    private fun choose(tag:String) { node(tag).performScrollTo().assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp).performTouchInput { click(center) }.assertIsSelected() }
    private data class Measure(val night:Boolean,val line:Int,val expected:Float,val actual:Float)
    private fun verify(width:Int,height:Int,font:Float) {
        val current=dalveterReadyAppearanceSettings().toMap().getValue("taiga-v2")
        val submissions=mutableListOf<AppearanceSettings>()
        val cfg=compose.activity.resources.configuration
        assertEquals(width,cfg.screenWidthDp);assertEquals(height,cfg.screenHeightDp);assertEquals(font,cfg.fontScale,0f)
        compose.activityRule.scenario.onActivity { it.enableEdgeToEdge() }
        compose.setContent {
            DikoraAppearanceTheme(true,current) {
                Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background,contentColor=MaterialTheme.colorScheme.onBackground) {
                    AppearanceScreen(current=current,previewScheme=::resolveDalveterAppearanceScheme,onApply={ submissions.add(it) },onBack={})
                }
            }
        }
        node("dalveter-appearance").assertIsDisplayed()
        choose("appearance-ready-pearl");choose("appearance-ready-taiga-v2")
        choose("appearance-pack-ROUNDED");choose("appearance-badge-RELIEF")
        choose("appearance-motion-REDUCED")
        node("appearance-apply").performScrollTo().assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp).performTouchInput { click(center) }
        node("appearance-confirm").assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp)
        for (label in listOf("Основа: Тайга V2","Значки: Скруглённые","Значки главной: Объёмные декоративные","Анимации: Меньше движения")) {
            compose.onNode(hasText(label) and hasAnyAncestor(hasTestTag("appearance-confirm-body"))).performScrollTo().assertIsDisplayed()
        }
        node("appearance-cancel-confirm").assertIsDisplayed().assertHeightIsAtLeast(48.dp).performTouchInput { click(center) }
        node("appearance-confirm").assertDoesNotExist()
        compose.runOnIdle { assertTrue(submissions.isEmpty()) }
        // Both actual variants, separately scrolled: no requirement they fit in the viewport together.
        val measures=mutableListOf<Measure>()
        for ((i,night) in listOf(false,true).withIndex()) {
            compose.onNodeWithText(if(night)"Тёмная тема" else "Светлая тема").performScrollTo().assertIsDisplayed().assertHasNoClickAction()
            val labels=listOf("Пример карточки","Подпись и локальные данные","Основное действие","Значки главной","Навигация","Анимации: Меньше движения")
            val positions=mutableMapOf<String,Float>()
            for (label in labels) {
                val nodes=compose.onAllNodes(hasText(label) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true)
                assertEquals("Both real preview labels must exist: $label",2,nodes.fetchSemanticsNodes().size)
                val target=nodes[i].performScrollTo().assertIsDisplayed().assertHasNoClickAction()
                val layout=complete(target,label,font)
                val bounds=target.getUnclippedBoundsInRoot()
                positions[label]=bounds.left.value+layout.getLineLeft(0)
                if(label=="Основное действие") {
                    val scheme=resolveDalveterAppearanceScheme(current,night)
                    assertNativeActionContrast(target,scheme)
                    for(line in 0 until layout.lineCount) {
                        val center=bounds.left.value+(layout.getLineLeft(line)+layout.getLineRight(line))/2f
                        assertTrue(center.isFinite() && center in 0f..width.toFloat())
                        measures+=Measure(night,line,width/2f,center)
                    }
                }
            }
            assertEquals("Title and description share text axis",positions.getValue("Пример карточки"),positions.getValue("Подпись и локальные данные"),2f)
        }
        compose.runOnIdle { assertTrue(submissions.isEmpty()) }
        assertTrue(measures.isNotEmpty())
        println("APPEARANCE_RAISED_ORIGINAL_CONTROLS_OK width=$width height=$height font=$font")
        measures.firstOrNull { abs(it.actual-it.expected)>2f }?.let { m ->
            fail("APPEARANCE_PREVIEW_ACTION_CENTER_REJECTED width=$width height=$height font=$font night=${m.night} line=${m.line} expected=${m.expected} actual=${m.actual} delta=${abs(m.actual-m.expected)}")
        }
        println("APPEARANCE_RAISED_ALIGNMENT_OK width=$width height=$height font=$font")
    }
    private fun complete(target:SemanticsNodeInteraction,label:String,font:Float):TextLayoutResult {
        val layouts=mutableListOf<TextLayoutResult>()
        target.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        val result=layouts.single()
        assertEquals(label,result.layoutInput.text.text);assertEquals(font,result.layoutInput.density.fontScale,0f)
        assertTrue(result.lineCount>0);assertFalse(result.didOverflowHeight || result.multiParagraph.didExceedMaxLines)
        assertTrue((0 until result.lineCount).none(result::isLineEllipsized))
        assertEquals(label.length,result.getLineEnd(result.lineCount-1,visibleEnd=true))
        assertTrue(result.multiParagraph.width <= result.layoutInput.constraints.maxWidth)
        val v=target.getBoundsInRoot();val f=target.getUnclippedBoundsInRoot()
        assertEquals((f.right-f.left).value,(v.right-v.left).value,1f)
        assertEquals((f.bottom-f.top).value,(v.bottom-v.top).value,1f)
        return result
    }
    private fun assertNativeActionContrast(target:SemanticsNodeInteraction,scheme:ColorScheme) {
        compose.waitForIdle()
        val b=target.fetchSemanticsNode().boundsInWindow
        compose.runOnIdle {
            val view=compose.activity.window.decorView
            val origin=IntArray(2);view.getLocationInWindow(origin)
            val x=(b.left-origin[0]).roundToInt();val y=(b.top-origin[1]).roundToInt()
            val w=b.width.roundToInt();val h=b.height.roundToInt()
            check(view.isAttachedToWindow && view.isLaidOut && view.resources.displayMetrics.densityDpi==160)
            check(w>0 && h>0 && x>=0 && y>=0 && x+w<=view.width && y+h<=view.height)
            val bitmap=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                val pixels=IntArray(w*h);bitmap.getPixels(pixels,0,w,x,y,w,h)
                fun matches(p:Int,c:Int)=android.graphics.Color.alpha(p)==255 && abs(android.graphics.Color.red(p)-android.graphics.Color.red(c))+abs(android.graphics.Color.green(p)-android.graphics.Color.green(c))+abs(android.graphics.Color.blue(p)-android.graphics.Color.blue(c))<=3
                assertTrue("Actual action background pixels missing",pixels.count{matches(it,scheme.primary.toArgb())}>=20)
                assertTrue("Actual action foreground pixels missing",pixels.count{matches(it,scheme.onPrimary.toArgb())}>=10)
                val a=scheme.primary.luminance();val c=scheme.onPrimary.luminance()
                assertTrue("Actual rendered action contrast below 4.5:1",(maxOf(a,c)+0.05f)/(minOf(a,c)+0.05f)>=4.5f)
            } finally { bitmap.recycle() }
        }
    }
}
