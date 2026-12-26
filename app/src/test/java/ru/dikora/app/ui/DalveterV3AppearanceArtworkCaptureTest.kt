package ru.dikora.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import kotlin.math.abs
import kotlin.math.roundToInt
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache
import ru.dikora.app.ui.theme.dalveterV2ThemeArtworkPath
import android.graphics.Rect
import android.view.View
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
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
class DalveterV3AppearanceArtworkCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val submissions = mutableListOf<AppearanceSettings>()
    @Test fun taigaV2ApprovedDarkPreview() = preview(1,"taiga-v2","Тайга V2",true)
    @Test fun marbleV2ApprovedLightPreview() = preview(2,"marble-v2","Мрамор V2",false)
    @Test fun auroraV2ApprovedDarkPreview() = preview(3,"aurora-v2","Северное сияние V2",true)
    @Test fun graphiteV2ApprovedDarkPreview() = preview(4,"graphite-v2","Графит V2",true)
    @Test fun woodV2ApprovedDarkPreview() = preview(5,"wood-v2","Дерево V2",true)
    @Test fun lakeV2ApprovedDarkPreview() = preview(6,"lake-v2","Озеро V2",true)
    @Test fun stoneV2ApprovedDarkPreview() = preview(7,"stone-v2","Горный камень V2",true)
    private fun node(tag:String) = compose.onNodeWithTag(tag)
    private fun choose(tag:String) { node(tag).performScrollTo().assertIsEnabled().performTouchInput { click(center) }.assertIsSelected() }
    private fun preview(index:Int, key:String, title:String, night:Boolean) {
        val config = compose.activity.resources.configuration
        assertEquals(390,config.screenWidthDp); assertEquals(844,config.screenHeightDp); assertEquals(1f,config.fontScale,0f)
        val current = dalveterReadyAppearanceSettings().toMap().getValue(key)
        assertEquals(AppearanceGlassMode.FROST,current.glassMode)
        assertNull(current.accentHex)
        val theme=key.removeSuffix("-v2")
        val assetPath="images/dalveter/themes-v2/$theme.webp"
        assertEquals(assetPath,dalveterV2ThemeArtworkPath(current.basePalette))
        val bitmapKey=DikoraAssetBitmapCache.key(assetPath,384)
        DikoraAssetBitmapCache.drop(bitmapKey)
        compose.activityRule.scenario.onActivity { it.enableEdgeToEdge() }
        compose.setContent {
            DikoraAppearanceTheme(night,current) {
                Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background,contentColor=MaterialTheme.colorScheme.onBackground) {
                    AppearanceScreen(current=current,previewScheme=::resolveDalveterAppearanceScheme,onApply={ submissions.add(it) },onBack={})
                }
            }
        }
        node("dalveter-appearance").assertIsDisplayed()
        choose("appearance-ready-pearl")
        choose("appearance-ready-$key")
        node("appearance-hue").performScrollTo().assertIsEnabled().performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(210f)) }
        compose.onNodeWithText("Оттенок для выбора: 210°").assertIsDisplayed()
        choose("appearance-accent-default")
        choose("appearance-pack-ROUNDED")
        choose("appearance-badge-RELIEF")
        choose("appearance-nav-accent-custom")
        node("appearance-nav-hex").performScrollTo().performTextReplacement("#168C85")
        choose("appearance-motion-REDUCED")
        node("appearance-jump-to-save").performScrollTo().assertIsEnabled().performTouchInput { click(center) }
        compose.waitUntil(20_000) { compose.onAllNodes(hasTestTag("appearance-apply")).fetchSemanticsNodes().size==1 }
        node("appearance-apply").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText(if(night) "Тёмная тема" else "Светлая тема").performScrollTo().assertIsDisplayed().assertHasNoClickAction()
        // All old controls remain real; scroll each selected preview label separately.
        for (label in listOf("Пример карточки","Значки главной","Навигация","Анимации: Меньше движения")) {
            val nodes=compose.onAllNodes(hasText(label) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true)
            assertEquals(2,nodes.fetchSemanticsNodes().size)
            nodes[if(night) 1 else 0].performScrollTo().assertIsDisplayed().assertHasNoClickAction()
        }
        val suffix=if(night) "dark" else "light"
        val artTag="appearance-v2-preview-art-$suffix"
        println("V3_APPEARANCE_ART_ORIGINAL_CONTROLS_OK theme=$theme night=${if(night)1 else 0}")
        val actualArtwork=compose.onAllNodesWithTag(artTag,useUnmergedTree=true).fetchSemanticsNodes().size
        assertEquals("V3_APPEARANCE_ART_REQUIRED theme=$theme actual=$actualArtwork",1,actualArtwork)
        val wrapper=compose.onNodeWithTag(artTag,useUnmergedTree=true).performScrollTo().assertIsDisplayed().assertHasNoClickAction()
        val heading=compose.onNodeWithText(if(night) "Тёмная тема" else "Светлая тема",useUnmergedTree=true).assertIsDisplayed().assertHasNoClickAction()
        fun within(tag:String)=compose.onNode(hasTestTag(tag) and hasAnyAncestor(hasTestTag(artTag)),useUnmergedTree=true).assertIsDisplayed().assertHasNoClickAction()
        val photo=within("dv_v2_theme_photo").assertWidthIsEqualTo(88.dp).assertHeightIsEqualTo(88.dp)
        val motif=within("dv_v2_theme_pattern").assertWidthIsEqualTo(88.dp).assertHeightIsEqualTo(12.dp)
        val sample=compose.onNodeWithTag("appearance-v2-preview-sample-$suffix",useUnmergedTree=true)
        val a=photo.getUnclippedBoundsInRoot();val m=motif.getUnclippedBoundsInRoot()
        val all=wrapper.getUnclippedBoundsInRoot();val h=heading.getUnclippedBoundsInRoot()
        assertTrue(h.right<=all.left && a.bottom<=m.top && all.bottom<=sample.getUnclippedBoundsInRoot().top)
        for (target in listOf(wrapper,heading,photo,motif)) {
            val full=target.getUnclippedBoundsInRoot();val visible=target.getBoundsInRoot()
            assertEquals(full.left.value,visible.left.value,1f);assertEquals(full.top.value,visible.top.value,1f)
            assertEquals(full.right.value,visible.right.value,1f);assertEquals(full.bottom.value,visible.bottom.value,1f)
        }
        compose.onNode(hasText("Пример карточки") and hasAnyAncestor(hasTestTag("appearance-v2-preview-sample-$suffix")),useUnmergedTree=true).assertIsDisplayed()
        compose.waitUntil(20_000) { DikoraAssetBitmapCache.get(bitmapKey)?.let{!it.isRecycled && it.width==384 && it.height==384}==true }
        assertPhotoPixels(photo,bitmapKey,theme)
        val surface=resolveDalveterAppearanceScheme(current,night).surface.toArgb()
        val mp=crop(motif,88,12)
        val changed=mp.count{distance(it,surface)>1}
        assertTrue("V3_APPEARANCE_MOTIF_NATIVE_REJECTED",changed>=8 && changed<mp.size/2)
        println("V3_APPEARANCE_ART_NATIVE_OK theme=$theme night=${if(night)1 else 0} photo=88x88 motifChanged=$changed")
        val filename="v3-appearance-0$index-${key.removeSuffix("-v2")}-${if(night) "dark" else "light"}"
        capture(filename,current,night)
        node("appearance-apply").performScrollTo().assertIsEnabled().performTouchInput { click(center) }
        node("appearance-confirm").assertIsDisplayed().assertIsEnabled()
        val labels=listOf("Основа: $title","Акцент: Стандартный","Значки: Скруглённые","Значки главной: Объёмные декоративные","Стекло: Матовое стекло, 65%","Карточки: Более округлые","Плотность: Компактная","Цвет навигации: #168C85","Анимации: Меньше движения")
        labels.forEach { label -> compose.onNode(hasText(label) and hasAnyAncestor(hasTestTag("appearance-confirm-body"))).performScrollTo().assertIsDisplayed() }
        node("appearance-cancel-confirm").assertIsDisplayed().performTouchInput { click(center) }
        node("appearance-confirm").assertDoesNotExist()
        compose.runOnIdle { assertTrue(submissions.isEmpty()) }
        println("V3_APPEARANCE_PREVIEW_CAPTURE_VERIFIED index=$index night=${if(night) 1 else 0}")
    }
    private fun capture(name:String,current:AppearanceSettings,night:Boolean) {
        compose.waitForIdle()
        compose.runOnIdle {
            assertTrue(submissions.isEmpty())
            val view=compose.activity.window.decorView
            check(view.isAttachedToWindow && view.width==390 && view.height==844)
            val scheme=resolveDalveterAppearanceScheme(current,night)
            val bitmap=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                assertActualThemeCaptureRaster(bitmap,scheme.background.toArgb(),scheme.onBackground.toArgb())
                val sampledColors=mutableSetOf<Int>()
                for(y in 20 until bitmap.height step 20) for(x in 20 until bitmap.width step 20) sampledColors.add(bitmap.getPixel(x,y))
                check(sampledColors.size>=6)
                // No mock/composite, only measured parent decor. Even full suite without artifact dir verifies raster.
                System.getProperty("dalveter.previewDir")?.let { output ->
                    val directory=File(output); check(directory.isDirectory)
                    Files.newOutputStream(File(directory,"$name.png").toPath(),StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE).use {
                        check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it))
                    }
                }
            } finally { bitmap.recycle() }
        }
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
