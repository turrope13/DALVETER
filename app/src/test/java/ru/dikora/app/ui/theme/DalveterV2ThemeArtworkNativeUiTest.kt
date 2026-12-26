package ru.dikora.app.ui.theme

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.screens.dalveterReadyAppearanceSettings

/** Actual helper native render, synthetic passive content only; no map/data/user media.
 * Tests after accepted asset characterization, not compile-failure RED. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=Application::class,qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi",fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterV2ThemeArtworkNativeUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()

    @Test fun taigaDarkActualPhoto()=verify("taiga",true)
    @Test fun marbleLightActualPhoto()=verify("marble",false)
    @Test fun auroraDarkActualPhoto()=verify("aurora",true)
    @Test fun graphiteDarkActualPhoto()=verify("graphite",true)
    @Test fun woodDarkActualPhoto()=verify("wood",true)
    @Test fun lakeDarkActualPhoto()=verify("lake",true)
    @Test fun stoneDarkActualPhoto()=verify("stone",true)
    @Test fun legacyNoArtwork()=verify("taiga",true,legacy=true,show=false)
    @Test fun offNoArtwork()=verify("taiga",true,glass=AppearanceGlassMode.OFF,show=false)
    @Test fun zeroNoArtwork()=verify("taiga",true,intensity=0,show=false)
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun enlargedNoArtwork()=verify("taiga",true,width=320,height=760,font=2f,show=false)
    @Test @Config(qualifiers="ru-rRU-sw390dp-w844dp-h390dp-land-mdpi",fontScale=1f)
    fun landscapeNoArtwork()=verify("taiga",true,width=844,height=390,show=false)

    @Test fun exactMappingAndOpaqueIconContrastAllFourteenSchemes() {
        val expected=mapOf(
            AppearanceBasePalette.TAIGA_V2 to "taiga",
            AppearanceBasePalette.MARBLE_V2 to "marble",
            AppearanceBasePalette.AURORA_V2 to "aurora",
            AppearanceBasePalette.GRAPHITE_V2 to "graphite",
            AppearanceBasePalette.WOOD_V2 to "wood",
            AppearanceBasePalette.LAKE_V2 to "lake",
            AppearanceBasePalette.STONE_V2 to "stone"
        )
        for(palette in AppearanceBasePalette.entries) {
            val name=expected[palette]
            assertEquals(name?.let{"images/dalveter/themes-v2/$it.webp"},dalveterV2ThemeArtworkPath(palette))
            if(name==null) continue
            val base=AppearanceSettings(basePalette=palette,glassMode=AppearanceGlassMode.FROST,glassIntensity=65)
            for(dark in listOf(false,true)) {
                val colors=resolveDalveterAppearanceScheme(base,dark)
                val well=requireNotNull(dalveterV2ArtworkIconWell(colors))
                val a=well.first.luminance();val b=well.second.luminance()
                assertEquals(1f,well.first.alpha,0f);assertEquals(1f,well.second.alpha,0f)
                assertTrue((maxOf(a,b)+0.05f)/(minOf(a,b)+0.05f)>=4.5f)
            }
            assertNull(resolveDalveterV2ThemeArtwork(base.copy(glassMode=AppearanceGlassMode.OFF),390,844,1f))
            assertNull(resolveDalveterV2ThemeArtwork(base.copy(glassIntensity=0),390,844,1f))
            assertNull(resolveDalveterV2ThemeArtwork(base,320,760,2f))
            assertNull(resolveDalveterV2ThemeArtwork(base,844,390,1f))
            assertNull(resolveDalveterV2ThemeArtwork(base,390,844,Float.NaN))
        }
        println("V2_THEME_ARTWORK_MAPPING_CONTRAST_OK palettes=7 schemes=14")
    }

    private fun verify(name:String,dark:Boolean,glass:AppearanceGlassMode=AppearanceGlassMode.FROST,
        intensity:Int=65,legacy:Boolean=false,width:Int=390,height:Int=844,font:Float=1f,show:Boolean=true) {
        val path="images/dalveter/themes-v2/$name.webp"
        val recipeKey="$name-v2"
        val raw="5|$recipeKey|default|outline|frost|65|rounded|compact|inherit|system|flat"
        val expected=AppearanceCodec.decode(raw)
        assertEquals(raw,AppearanceCodec.encode(expected))
        assertEquals(expected,dalveterReadyAppearanceSettings().toMap().getValue(recipeKey))
        val appearance=if(legacy) expected.copy(basePalette=AppearanceBasePalette.PEARL,glassMode=glass,glassIntensity=intensity)
            else expected.copy(glassMode=glass,glassIntensity=intensity)
        assertEquals(if(legacy)null else path,dalveterV2ThemeArtworkPath(appearance.basePalette))
        assertEquals(if(show)path else null,resolveDalveterV2ThemeArtwork(appearance,width,height,font))
        val key=DikoraAssetBitmapCache.key(path,384)
        DikoraAssetBitmapCache.drop(key)
        var widthActual=0;var heightActual=0;var scaleActual=0f;var densityActual=0f
        var surface=0;var wellColor=0;var clicks=0
        compose.setContent {
            val config=LocalConfiguration.current;val density=LocalDensity.current
            SideEffect { widthActual=config.screenWidthDp;heightActual=config.screenHeightDp;scaleActual=density.fontScale;densityActual=density.density }
            DikoraAppearanceTheme(dark,appearance) {
                val colors=MaterialTheme.colorScheme;val well=dalveterV2ArtworkIconWell(colors)
                SideEffect { surface=colors.surface.toArgb();wellColor=well?.first?.toArgb()?:0 }
                Column(Modifier.fillMaxSize().padding(16.dp)) {
                    Text("Проверочная карточка")
                    DalveterV2ThemeArtwork(appearance,colors,DalveterIconKey.NAV_OUTING)
                    Text("Локальная информация")
                    Button(onClick={clicks++},modifier=Modifier.heightIn(min=48.dp).testTag("theme-art-fixture-action")) { Text("Проверочное действие") }
                }
            }
        }
        compose.runOnIdle { assertEquals(width,widthActual);assertEquals(height,heightActual);assertEquals(font,scaleActual,0f);assertEquals(1f,densityActual,0f) }
        val title=compose.onNodeWithText("Проверочная карточка").assertIsDisplayed().assertHasNoClickAction()
        val body=compose.onNodeWithText("Локальная информация").assertIsDisplayed().assertHasNoClickAction()
        val action=compose.onNodeWithTag("theme-art-fixture-action")
        val full=action.getUnclippedBoundsInRoot(); val visible=action.getBoundsInRoot()
        val dw=(full.right-full.left).value; val dh=(full.bottom-full.top).value
        val vw=(visible.right-visible.left).value; val vh=(visible.bottom-visible.top).value
        assertTrue(listOf(dw,dh,vw,vh).all { it.isFinite() && it in 0f..2000f })
        println("THEME_ART_FIXTURE_BUTTON_BOUNDS width=$dw height=$dh visibleWidth=$vw visibleHeight=$vh")
        action.assertIsDisplayed().assertIsEnabled().assertHasClickAction().assertTextEquals("Проверочное действие")
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        assertTrue(vw>=48f && vh>=48f)
        if(!show) {
            for(tag in listOf("dv_v2_theme_artwork","dv_v2_theme_photo","dv_v2_theme_pattern","dv_v2_theme_icon_well"))
                compose.onNodeWithTag(tag,useUnmergedTree=true).assertDoesNotExist()
            assertNull(DikoraAssetBitmapCache.get(key))
            action.performTouchInput{click(center)}
            compose.runOnIdle { assertEquals(1,clicks) }
            println("V2_THEME_ARTWORK_FALLBACK_OK width=$width height=$height font=$font legacy=$legacy glass=${glass.name} intensity=$intensity")
            return
        }
        compose.waitUntil(20_000) {
            DikoraAssetBitmapCache.get(key)?.let{!it.isRecycled && it.width==384 && it.height==384}==true
        }
        val photo=compose.onNodeWithTag("dv_v2_theme_photo",useUnmergedTree=true).assertIsDisplayed().assertHasNoClickAction()
            .assertWidthIsEqualTo(88.dp).assertHeightIsEqualTo(88.dp)
        val motif=compose.onNodeWithTag("dv_v2_theme_pattern",useUnmergedTree=true).assertIsDisplayed().assertHasNoClickAction()
            .assertWidthIsEqualTo(88.dp).assertHeightIsEqualTo(12.dp)
        val well=compose.onNodeWithTag("dv_v2_theme_icon_well",useUnmergedTree=true).assertIsDisplayed().assertHasNoClickAction()
            .assertWidthIsEqualTo(44.dp).assertHeightIsEqualTo(44.dp)
        val slot=compose.onNodeWithTag("dv_v2_theme_artwork",useUnmergedTree=true).assertIsDisplayed().assertHasNoClickAction()
        val a=photo.getUnclippedBoundsInRoot();val m=motif.getUnclippedBoundsInRoot();val i=well.getUnclippedBoundsInRoot()
        val all=slot.getUnclippedBoundsInRoot()
        assertTrue(title.getUnclippedBoundsInRoot().bottom<=all.top && all.bottom<=body.getUnclippedBoundsInRoot().top)
        assertTrue(a.bottom<=m.top && a.right<=i.left && m.right<=i.left)
        for(node in listOf(photo,motif,well,slot)) {
            val full=node.getUnclippedBoundsInRoot();val visible=node.getBoundsInRoot()
            assertEquals(full.left.value,visible.left.value,1f);assertEquals(full.top.value,visible.top.value,1f)
            assertEquals(full.right.value,visible.right.value,1f);assertEquals(full.bottom.value,visible.bottom.value,1f)
        }
        assertPhotoPixels(photo,key,name)
        val motifPixels=crop(motif,88,12)
        val motifChanged=motifPixels.count{distance(it,surface)>1}
        val counts=motifPixels.asList().groupingBy { it }.eachCount()
        val background=counts.maxByOrNull { it.value }!!
        val backgroundChanged=motifPixels.count { distance(it,background.key)>1 }
        val surfaceExact=motifPixels.count { it==surface }
        println("THEME_ART_MOTIF_DIAG theme=$name total=${motifPixels.size} changed=$motifChanged " +
            "surface=${surface.toUInt().toString(16).padStart(8,'0')} background=${background.key.toUInt().toString(16).padStart(8,'0')} " +
            "backgroundCount=${background.value} backgroundChanged=$backgroundChanged exactSurface=$surfaceExact " +
            "surfaceDistance=${distance(surface,background.key)} unique=${counts.size}")
        assertTrue("V2_THEME_PATTERN_REAL_PIXELS",motifChanged>=8 && motifChanged<motifPixels.size/2)
        val wellPixels=crop(well,44,44)
        // The 1dp perimeter is decorative and cannot prove an icon. Measure
        // only its actual centered 24x24 allocation, excluding all rim pixels.
        var iconChanged=0
        for(y in 10 until 34) for(x in 10 until 34) {
            if(distance(wellPixels[y*44+x],wellColor)>=32) iconChanged++
        }
        assertTrue("V2_THEME_ICON_REAL_PIXELS",iconChanged>=8)
        val actionBefore=action.getUnclippedBoundsInRoot()
        action.performTouchInput{click(center)}
        compose.runOnIdle { assertEquals(1,clicks) }
        assertEquals(actionBefore,action.getUnclippedBoundsInRoot())
        println("V2_THEME_ARTWORK_NATIVE_OK theme=$name photo=88x88 patternChanged=$motifChanged iconChanged=$iconChanged")
    }

    private fun distance(a:Int,b:Int)=maxOf(abs(Color.red(a)-Color.red(b)),abs(Color.green(a)-Color.green(b)),abs(Color.blue(a)-Color.blue(b)))

    private fun crop(node:SemanticsNodeInteraction,width:Int,height:Int):IntArray {
        compose.waitForIdle()
        val bounds=node.fetchSemanticsNode().boundsInWindow
        assertEquals(width.toFloat(),bounds.width,1f);assertEquals(height.toFloat(),bounds.height,1f)
        return compose.runOnIdle {
            val view=compose.activity.window.decorView
            assertTrue(view.isAttachedToWindow && view.isLaidOut && view.width==390 && view.height==844)
            val origin=IntArray(2);view.getLocationInWindow(origin)
            val left=(bounds.left-origin[0]).roundToInt();val top=(bounds.top-origin[1]).roundToInt()
            assertTrue(left>=0 && top>=0 && left+width<=view.width && top+height<=view.height)
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                IntArray(width*height).also { pixels ->
                    frame.getPixels(pixels,0,width,left,top,width,height)
                    assertTrue(pixels.all{Color.alpha(it)==255})
                }
            } finally { frame.recycle() }
        }
    }

    /** Compare real native pixels against actual cached source image; stable
     * opaque interior probes, one common rounding offset. No injected bitmap. */
    private fun assertPhotoPixels(node:SemanticsNodeInteraction,key:String,name:String) {
        val pixels=crop(node,88,88)
        val bitmap=requireNotNull(DikoraAssetBitmapCache.get(key))
        assertFalse(bitmap.isRecycled);assertEquals(384,bitmap.width);assertEquals(384,bitmap.height)
        val samples=mutableListOf<Triple<Int,Int,Int>>()
        val bins=mutableSetOf<Int>()
        fun bin(c:Int)=(Color.red(c)/32)*64+(Color.green(c)/32)*8+Color.blue(c)/32
        for(y in 10 until 78 step 3) for(x in 10 until 78 step 3) {
            val sx=((x+0.5f)*384f/88f-0.5f).roundToInt()
            val sy=((y+0.5f)*384f/88f-0.5f).roundToInt()
            val p=bitmap.getPixel(sx,sy)
            if(Color.alpha(p)!=255 || (-2..2).any{dy->(-2..2).any{dx->distance(p,bitmap.getPixel(sx+dx,sy+dy))>25}}) continue
            samples.add(Triple(x,y,p));bins.add(bin(p))
        }
        var best=0;var actualBins=0
        for(dy in -1..1) for(dx in -1..1) {
            val matched=samples.mapNotNull{(x,y,p)->
                val actual=pixels[(y+dy)*88+x+dx]
                if(distance(actual,p)<=30)actual else null
            }
            if(matched.size>best) { best=matched.size;actualBins=matched.map(::bin).toSet().size }
        }
        assertTrue("V2_THEME_PHOTO_NATIVE_MATCH theme=$name samples=${samples.size} bins=${bins.size} match=$best actualBins=$actualBins",
            samples.size>=60 && bins.size>=10 && best*100>=samples.size*75 && actualBins>=8)
        println("V2_THEME_PHOTO_NATIVE_OK theme=$name samples=${samples.size} bins=${bins.size} matched=$best actualBins=$actualBins")
    }
}
