package ru.dikora.app.ui.screens

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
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
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache
import kotlin.math.abs
import kotlin.math.roundToInt

/** Actual native component pixels, bundled scenery only, no user media or export. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=Application::class,qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi",fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterPlannerJournalV2NativeArtUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Test fun bothDecorativeStripsMatchRealBundledPhotoAndMotifsDraw() {
        val asset="images/planner_hero.jpg"
        val key=DikoraAssetBitmapCache.key(asset,640)
        DikoraAssetBitmapCache.drop(key)
        var width=0; var height=0; var density=0f; var font=0f; var toggles=0
        compose.setContent {
            val config=LocalConfiguration.current; val d=LocalDensity.current
            SideEffect { width=config.screenWidthDp; height=config.screenHeightDp; density=d.density; font=d.fontScale }
            DikoraAppearanceTheme(darkTheme=true,appearance=AppearanceSettings(basePalette=AppearanceBasePalette.TAIGA_V2,glassMode=AppearanceGlassMode.CLEAR,glassIntensity=100,motion=AppearanceMotion.OFF)) {
                Column(Modifier.fillMaxSize().padding(horizontal=16.dp).verticalScroll(rememberScrollState())) {
                    PlannerWorkspaceSummaryFrame(false,{toggles++}) { Text("Планов: 0") }
                    JournalAnalyticsCard("Выезды",decorativeAssetPath=asset) { Text("Всего записей: 0") }
                }
            }
        }
        compose.runOnIdle { assertEquals(390,width); assertEquals(844,height); assertEquals(1f,density,0f); assertEquals(1f,font,0f) }
        compose.waitUntil(20_000) { DikoraAssetBitmapCache.get(key)?.let { !it.isRecycled && it.width>0 && it.height>0 }==true }
        val ref=requireNotNull(DikoraAssetBitmapCache.get(key))
        for (scope in listOf("planner","journal")) {
            val photo=crop("$scope-v2-photo")
            val scale=maxOf(photo.w/ref.width.toFloat(),photo.h/ref.height.toFloat())
            val dx=(photo.w-ref.width*scale)/2f; val dy=(photo.h-ref.height*scale)/2f
            var samples=0;var matches=0;val bins=mutableSetOf<Int>()
            for (y in 8 until photo.h-8 step 3) for (x in 8 until photo.w-8 step 3) {
                val sx=((x+0.5f-dx)/scale-0.5f).roundToInt();val sy=((y+0.5f-dy)/scale-0.5f).roundToInt()
                if(sx !in 2 until ref.width-2 || sy !in 2 until ref.height-2) continue
                val p=ref.getPixel(sx,sy)
                if(Color.alpha(p)<250 || (-2..2).any { yy -> (-2..2).any { xx -> distance(p,ref.getPixel(sx+xx,sy+yy))>20 } }) continue
                samples++;bins.add((Color.red(p)/32)*64+(Color.green(p)/32)*8+Color.blue(p)/32)
                if(distance(p,photo[x,y])<=38) matches++
            }
            assertTrue("$scope real photo sample coverage",samples>=20 && bins.size>=4)
            assertTrue("$scope real photo matches crop reference",matches*100>=samples*80)
            val motif=crop("$scope-v2-motif")
            var detail=0
            for(y in 2 until motif.h-2) {
                val row=(2 until motif.w-2).map { x -> motif[x,y] }
                val dominant=row.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: error("empty motif row")
                detail+=row.count { distance(it,dominant)>=2 }
            }
            assertTrue("$scope actual decorative line pixels",detail>=12)
            println("PLANNER_JOURNAL_V2_NATIVE_ART_OK scope=$scope samples=$samples matched=$matches bins=${bins.size} motifPixels=$detail")
        }
        compose.onNodeWithTag("planner-summary-toggle").performScrollTo().assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp).performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1,toggles) }
        compose.onNodeWithText("Всего записей: 0").performScrollTo().assertIsDisplayed()
    }
    private class Crop(val w:Int,val h:Int,private val data:IntArray) { operator fun get(x:Int,y:Int)=data[y*w+x] }
    private fun distance(a:Int,b:Int)=maxOf(abs(Color.red(a)-Color.red(b)),abs(Color.green(a)-Color.green(b)),abs(Color.blue(a)-Color.blue(b)))
    private fun crop(tag:String):Crop {
        val node=compose.onNodeWithTag(tag,useUnmergedTree=true).performScrollTo().assertIsDisplayed().assertHasNoClickAction()
        val a=node.getBoundsInRoot();val b=node.getUnclippedBoundsInRoot()
        assertEquals((b.right-b.left).value,(a.right-a.left).value,1f);assertEquals((b.bottom-b.top).value,(a.bottom-a.top).value,1f)
        compose.waitForIdle();val bounds=node.fetchSemanticsNode().boundsInWindow
        return compose.runOnIdle {
            val view=compose.activity.window.decorView;val origin=IntArray(2);view.getLocationInWindow(origin)
            val left=(bounds.left-origin[0]).roundToInt();val top=(bounds.top-origin[1]).roundToInt()
            val w=bounds.width.roundToInt();val h=bounds.height.roundToInt()
            check(view.isAttachedToWindow&&view.isLaidOut&&view.resources.displayMetrics.densityDpi==160&&w>0&&h>0&&left>=0&&top>=0&&left+w<=view.width&&top+h<=view.height)
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try { view.draw(Canvas(frame));val pixels=IntArray(w*h);frame.getPixels(pixels,0,w,left,top,w,h);assertTrue(pixels.all { Color.alpha(it)==255 });Crop(w,h,pixels) } finally { frame.recycle() }
        }
    }
}
