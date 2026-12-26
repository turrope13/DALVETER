package ru.dikora.app.ui.screens

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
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
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.roundToInt

/** Actual three native Hubs with distinct selected decorative assets; all callbacks
 * are local labelled counters, never invoke map, account or stored user data. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=Application::class,qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi",fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterHubThemeAtlasUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val invoked=mutableListOf<String>()
    private fun action(id:String):()->Unit = {invoked.add(id)}

    @Test fun taigaOutingActualAtlasPhoto()=verify("outing","taiga",true)
    @Test fun taigaToolsActualAtlasPhoto()=verify("tools","taiga",true)
    @Test fun taigaMoreActualAtlasPhoto()=verify("more","taiga",true)
    @Test fun marbleOutingActualAtlasPhoto()=verify("outing","marble",false)
    @Test fun marbleToolsActualAtlasPhoto()=verify("tools","marble",false)
    @Test fun marbleMoreActualAtlasPhoto()=verify("more","marble",false)
    @Test fun auroraOutingActualAtlasPhoto()=verify("outing","aurora",true)
    @Test fun auroraToolsActualAtlasPhoto()=verify("tools","aurora",true)
    @Test fun auroraMoreActualAtlasPhoto()=verify("more","aurora",true)
    @Test fun graphiteOutingActualAtlasPhoto()=verify("outing","graphite",true)
    @Test fun graphiteToolsActualAtlasPhoto()=verify("tools","graphite",true)
    @Test fun graphiteMoreActualAtlasPhoto()=verify("more","graphite",true)
    @Test fun woodOutingActualAtlasPhoto()=verify("outing","wood",true)
    @Test fun woodToolsActualAtlasPhoto()=verify("tools","wood",true)
    @Test fun woodMoreActualAtlasPhoto()=verify("more","wood",true)
    @Test fun lakeOutingActualAtlasPhoto()=verify("outing","lake",true)
    @Test fun lakeToolsActualAtlasPhoto()=verify("tools","lake",true)
    @Test fun lakeMoreActualAtlasPhoto()=verify("more","lake",true)
    @Test fun stoneOutingActualAtlasPhoto()=verify("outing","stone",true)
    @Test fun stoneToolsActualAtlasPhoto()=verify("tools","stone",true)
    @Test fun stoneMoreActualAtlasPhoto()=verify("more","stone",true)
    @Test fun outingLegacyNoAtlas()=verify("outing","taiga",true,legacy=true,show=false,scope="legacy")
    @Test fun outingOffNoAtlas()=verify("outing","taiga",true,glass=AppearanceGlassMode.OFF,show=false,scope="off")
    @Test fun outingZeroNoAtlas()=verify("outing","taiga",true,intensity=0,show=false,scope="zero")
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun outingLargeNoAtlas()=verify("outing","taiga",true,width=320,height=760,font=2f,show=false,scope="large")
    @Test @Config(qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi",fontScale=1.2f)
    fun outingMediumNoAtlas()=verify("outing","taiga",true,font=1.2f,show=false,scope="medium")
    @Test @Config(qualifiers="ru-rRU-sw390dp-w844dp-h390dp-land-mdpi",fontScale=1f)
    fun outingLandscapeNoAtlas()=verify("outing","taiga",true,width=844,height=390,show=false,scope="landscape")
    @Test fun toolsLegacyNoAtlas()=verify("tools","taiga",true,legacy=true,show=false,scope="legacy")
    @Test fun toolsOffNoAtlas()=verify("tools","taiga",true,glass=AppearanceGlassMode.OFF,show=false,scope="off")
    @Test fun toolsZeroNoAtlas()=verify("tools","taiga",true,intensity=0,show=false,scope="zero")
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun toolsLargeNoAtlas()=verify("tools","taiga",true,width=320,height=760,font=2f,show=false,scope="large")
    @Test @Config(qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi",fontScale=1.2f)
    fun toolsMediumNoAtlas()=verify("tools","taiga",true,font=1.2f,show=false,scope="medium")
    @Test @Config(qualifiers="ru-rRU-sw390dp-w844dp-h390dp-land-mdpi",fontScale=1f)
    fun toolsLandscapeNoAtlas()=verify("tools","taiga",true,width=844,height=390,show=false,scope="landscape")
    @Test fun moreLegacyNoAtlas()=verify("more","taiga",true,legacy=true,show=false,scope="legacy")
    @Test fun moreOffNoAtlas()=verify("more","taiga",true,glass=AppearanceGlassMode.OFF,show=false,scope="off")
    @Test fun moreZeroNoAtlas()=verify("more","taiga",true,intensity=0,show=false,scope="zero")
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun moreLargeNoAtlas()=verify("more","taiga",true,width=320,height=760,font=2f,show=false,scope="large")
    @Test @Config(qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi",fontScale=1.2f)
    fun moreMediumNoAtlas()=verify("more","taiga",true,font=1.2f,show=false,scope="medium")
    @Test @Config(qualifiers="ru-rRU-sw390dp-w844dp-h390dp-land-mdpi",fontScale=1f)
    fun moreLandscapeNoAtlas()=verify("more","taiga",true,width=844,height=390,show=false,scope="landscape")

    private val photoHashes=mapOf(
        "taiga" to "6fd18749cdd1153ca7a4ed63e51b6602bcacd222db904a4e9f22c90b39beac17",
        "marble" to "de1abb785a1d197b89935d7e86d913cd3d66e2c5cd4ecf1eb6f7d1f9fc20c9e3",
        "aurora" to "f2b6d488f39185143018a19c4fe7fe83f630f4ecbb24cdab572cb42660202925",
        "graphite" to "a0ca4be099d627db259bab5e42acfc29337747c13897c11aac0a1283298736bb",
        "wood" to "55ee63d5daa167473af3a4ef430747b515569323321aff358409006e6822189a",
        "lake" to "0b235bbae5ae121d1d3f9fe46384a7b4524a961fc14d6b77c4ab68242c02c965",
        "stone" to "a0c3298529584aa557602aad968bd24826fb745604a7b88420ea7a8a2804afe4"
    )

    private fun verify(slug:String,name:String,dark:Boolean,glass:AppearanceGlassMode=AppearanceGlassMode.FROST,
        intensity:Int=65,legacy:Boolean=false,width:Int=390,height:Int=844,font:Float=1f,show:Boolean=true,scope:String=name){
        val context=compose.activity.applicationContext
        val path="images/dalveter/themes-v2/$name.webp"
        val bytes=context.assets.open(path).use{it.readBytes()}
        val sha=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){ "%02x".format(it.toInt() and 255) }
        assertEquals(photoHashes.getValue(name),sha)
        val raw="5|$name-v2|default|outline|frost|65|rounded|compact|inherit|system|flat"
        val recipe=AppearanceCodec.decode(raw)
        assertEquals(raw,AppearanceCodec.encode(recipe))
        val appearance=if(legacy)recipe.copy(basePalette=AppearanceBasePalette.PEARL,glassMode=glass,glassIntensity=intensity)
            else recipe.copy(glassMode=glass,glassIntensity=intensity)
        val root="dalveter-hub-$slug"
        val title=when(slug){"outing"->"Выезд";"tools"->"Инструменты";else->"Ещё"}
        val subtitle=when(slug){
            "outing"->"Подготовка, работа в поле и история поездок"
            "tools"->"Навигация, условия и полезные помощники"
            else->"Личные разделы, знания и управление приложением"
        }
        val destination=when(slug){"outing"->"Мои планы";"tools"->"Карта и места";else->"Все разделы"}
        val callback=when(slug){"outing"->"planner";"tools"->"places";else->"catalog"}
        val pairBase=if(slug=="more")"dalveter-hub-section-1-action-" else "dalveter-hub-section-0-action-"
        val pairLabels=when(slug){
            "outing"->listOf("Мои планы","Планировщик и чек-листы","Создать план","Подготовка следующей поездки")
            "tools"->listOf("Карта и места","Точки и маршруты","Офлайн-карты","Пакеты территорий и состояние данных")
            else->listOf("Справочник","Природа и полезные знания","Поиск по приложению","Найти материалы и личные записи")
        }
        val key=DikoraAssetBitmapCache.key(path,384)
        DikoraAssetBitmapCache.drop(key)
        var actualWidth=0;var actualHeight=0;var actualFont=0f;var actualDensity=0f;var surface=0
        try{
            compose.setContent {
                val configuration=LocalConfiguration.current;val density=LocalDensity.current
                SideEffect{
                    actualWidth=configuration.screenWidthDp;actualHeight=configuration.screenHeightDp
                    actualFont=density.fontScale;actualDensity=density.density
                }
                DikoraAppearanceTheme(darkTheme=dark,appearance=appearance){
                    val colors=MaterialTheme.colorScheme;SideEffect{surface=colors.surface.toArgb()}
                    Box(Modifier.size(width.dp,height.dp)){
                        when(slug){
                            "outing"->OutingHubScreen(action("diary"),action("outing-create"),action("planner"),action("plan-create"),
                                action("field"),action("gear"),action("safety"),action("weather"))
                            "tools"->ToolsHubScreen(action("catalog"),action("knowledge"),action("ai"),action("gear"),
                                action("safety"),action("weather"),action("offline"),onOpenFieldMode=action("field"),onOpenPlaces=action("places"))
                            else->MoreHubScreen(action("profile"),action("search"),action("community"),action("center"),
                                action("offline"),action("backup"),action("catalog"),onOpenKnowledge=action("knowledge"))
                        }
                    }
                }
            }
            compose.runOnIdle{
                assertEquals(width,actualWidth);assertEquals(height,actualHeight)
                assertEquals(font,actualFont,0f);assertEquals(1f,actualDensity,0f);assertTrue(invoked.isEmpty())
            }
            complete(title,font);complete(subtitle,font)
            val heading=compose.onNodeWithText(title,useUnmergedTree=true).performScrollTo().assertIsDisplayed()
            val control=if(slug=="outing")compose.onNodeWithTag("dalveter-outing-segment-planned").assertIsSelected()
                else compose.onNodeWithTag("$root-search").assertIsEnabled()
            control.performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            val a=card(pairBase+"0").performScrollTo().assertIsDisplayed()
            val l=a.getUnclippedBoundsInRoot()
            complete(pairLabels[0],font);complete(pairLabels[1],font)
            val b=card(pairBase+"1").performScrollTo().assertIsDisplayed()
            val r=b.getUnclippedBoundsInRoot()
            complete(pairLabels[2],font);complete(pairLabels[3],font)
            // Actual two-column policy accounts for scaled 148dp minimum cells.
            val twoColumns=font<1.3f && (minOf(760f,width-32f)+6f)/(148f*maxOf(font,1f)+6f)>=2f
            if(twoColumns){
                // Reacquire both peers after scroll; compare actual same-row bounds.
                a.performScrollTo().assertIsDisplayed();b.assertIsDisplayed()
                val left=a.getUnclippedBoundsInRoot();val right=b.getUnclippedBoundsInRoot()
                assertEquals((left.right-left.left).value,(right.right-right.left).value,1f)
                assertEquals((left.bottom-left.top).value,(right.bottom-right.top).value,1f)
                assertEquals(left.top.value,right.top.value,1f)
                assertEquals(6f,(right.left-left.right).value,1f)
            }else{
                assertEquals(l.left.value,r.left.value,1f);assertEquals(l.right.value,r.right.value,1f)
            }
            compose.onNode(hasText(destination) and hasClickAction() and
                SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.Button)).performScrollTo()
                .assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
                .performTouchInput{click(center)}
            compose.runOnIdle{assertEquals(listOf(callback),invoked)}
            heading.performScrollTo().assertIsDisplayed()
            println("HUB_THEME_ATLAS_CONTROLS_OK case=$slug scope=$scope expected=${if(show)1 else 0}")
            val slotMatcher=hasTestTag("$root-v3-atlas") and hasAnyAncestor(hasTestTag(root))
            val count=compose.onAllNodes(slotMatcher,useUnmergedTree=true).fetchSemanticsNodes().size
            assertEquals("HUB_THEME_ATLAS_REQUIRED case=$slug scope=$scope actual=$count",if(show)1 else 0,count)
            if(!show){
                for(tag in listOf("$root-v3-atlas","dv_v2_theme_artwork","dv_v2_theme_photo","dv_v2_theme_pattern","dv_v2_theme_icon_well"))
                    compose.onNodeWithTag(tag,useUnmergedTree=true).assertDoesNotExist()
                assertNull(DikoraAssetBitmapCache.get(key))
                val old=compose.onNodeWithTag("$root-v2-art",useUnmergedTree=true)
                if(scope=="medium"||scope=="landscape"){
                    old.assertExists().assertWidthIsEqualTo(64.dp).assertHeightIsEqualTo(36.dp)
                    compose.onNodeWithTag("$root-v2-motif",useUnmergedTree=true).assertExists()
                }else{
                    old.assertDoesNotExist()
                    compose.onNodeWithTag("$root-v2-motif",useUnmergedTree=true).assertDoesNotExist()
                }
                println("HUB_THEME_ATLAS_PASS case=$slug scope=$scope expected=0")
                return
            }
            compose.waitUntil(20_000){DikoraAssetBitmapCache.get(key)?.let{!it.isRecycled && it.width==384 && it.height==384}==true}
            val slot=compose.onNode(slotMatcher,useUnmergedTree=true).assertIsDisplayed().assertHasNoClickAction()
            val photo=compose.onNode(hasTestTag("dv_v2_theme_photo") and hasAnyAncestor(slotMatcher),useUnmergedTree=true)
                .assertIsDisplayed().assertHasNoClickAction().assertWidthIsEqualTo(88.dp).assertHeightIsEqualTo(88.dp)
                .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription).not())
            val motif=compose.onNode(hasTestTag("dv_v2_theme_pattern") and hasAnyAncestor(slotMatcher),useUnmergedTree=true)
                .assertIsDisplayed().assertHasNoClickAction().assertWidthIsEqualTo(88.dp).assertHeightIsEqualTo(12.dp)
                .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription).not())
            compose.onAllNodesWithTag("dv_v2_theme_photo",useUnmergedTree=true).assertCountEquals(1)
            compose.onAllNodesWithTag("dv_v2_theme_pattern",useUnmergedTree=true).assertCountEquals(1)
            compose.onNodeWithTag("dv_v2_theme_icon_well",useUnmergedTree=true).assertDoesNotExist()
            compose.onNodeWithTag("$root-v2-art",useUnmergedTree=true).assertDoesNotExist()
            compose.onNodeWithTag("$root-v2-motif",useUnmergedTree=true).assertDoesNotExist()
            val whole=slot.getUnclippedBoundsInRoot()
            val p=photo.getUnclippedBoundsInRoot(); val m=motif.getUnclippedBoundsInRoot()
            val h=heading.getUnclippedBoundsInRoot()
            val sub=compose.onNodeWithText(subtitle,useUnmergedTree=true).getUnclippedBoundsInRoot()
            val c=control.getUnclippedBoundsInRoot()
            assertTrue(h.right<=whole.left && sub.right<=whole.left && p.bottom<=m.top && whole.bottom<=c.top)
            for(node in listOf(slot,photo,motif)){
                val full=node.getUnclippedBoundsInRoot();val visible=node.getBoundsInRoot()
                assertEquals(full.left.value,visible.left.value,1f);assertEquals(full.top.value,visible.top.value,1f)
                assertEquals(full.right.value,visible.right.value,1f);assertEquals(full.bottom.value,visible.bottom.value,1f)
            }
            assertPhotoPixels(photo,key,name)
            val motifPixels=crop(motif,88,12)
            val changed=motifPixels.count{distance(it,surface)>1}
            assertTrue("Actual theme ornament strokes",changed>=8 && changed<motifPixels.size/2)
            println("HUB_THEME_ATLAS_NATIVE_PIXELS_OK case=$slug scope=$scope")
            println("HUB_THEME_ATLAS_PASS case=$slug scope=$scope expected=1")
        }finally{DikoraAssetBitmapCache.drop(key)}
    }

    private fun card(tag:String)=compose.onNodeWithTag(tag).assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
    private fun complete(text:String,font:Float){
        val node=compose.onNode(hasText(text) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true)
            .performScrollTo().assertIsDisplayed()
        val result=mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(result))}
        val layout=result.single()
        assertEquals(text,layout.layoutInput.text.text);assertEquals(font,layout.layoutInput.density.fontScale,0f)
        assertFalse(layout.didOverflowHeight || layout.didOverflowWidth || layout.multiParagraph.didExceedMaxLines ||
            (0 until layout.lineCount).any(layout::isLineEllipsized))
        assertEquals(text.length,layout.getLineEnd(layout.lineCount-1,visibleEnd=true))
    }
    private fun distance(a:Int,b:Int)=maxOf(abs(Color.red(a)-Color.red(b)),abs(Color.green(a)-Color.green(b)),abs(Color.blue(a)-Color.blue(b)))
    private fun crop(node:SemanticsNodeInteraction,width:Int,height:Int):IntArray{
        compose.waitForIdle()
        val b=node.fetchSemanticsNode().boundsInWindow
        assertEquals(width.toFloat(),b.width,1f);assertEquals(height.toFloat(),b.height,1f)
        return compose.runOnIdle{
            val view=compose.activity.window.decorView
            assertTrue(view.isAttachedToWindow && view.isLaidOut && view.width==390 && view.height==844)
            val origin=IntArray(2);view.getLocationInWindow(origin)
            val left=(b.left-origin[0]).roundToInt();val top=(b.top-origin[1]).roundToInt()
            assertTrue(left>=0 && top>=0 && left+width<=view.width && top+height<=view.height)
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try{
                view.draw(Canvas(frame))
                IntArray(width*height).also{pixels->
                    frame.getPixels(pixels,0,width,left,top,width,height)
                    assertTrue(pixels.all{Color.alpha(it)==255})
                }
            }finally{frame.recycle()}
        }
    }
    /** Shared helper's stable native pixel algorithm, on real Hubs hierarchy. */
    private fun assertPhotoPixels(node:SemanticsNodeInteraction,key:String,name:String){
        val pixels=crop(node,88,88);val bitmap=requireNotNull(DikoraAssetBitmapCache.get(key))
        assertFalse(bitmap.isRecycled);assertEquals(384,bitmap.width);assertEquals(384,bitmap.height)
        val samples=mutableListOf<Triple<Int,Int,Int>>();val bins=mutableSetOf<Int>()
        fun bin(c:Int)=(Color.red(c)/32)*64+(Color.green(c)/32)*8+Color.blue(c)/32
        for(y in 10 until 78 step 3)for(x in 10 until 78 step 3){
            val sx=((x+0.5f)*384f/88f-0.5f).roundToInt();val sy=((y+0.5f)*384f/88f-0.5f).roundToInt()
            val p=bitmap.getPixel(sx,sy)
            if(Color.alpha(p)!=255 || (-2..2).any{dy->(-2..2).any{dx->distance(p,bitmap.getPixel(sx+dx,sy+dy))>25}})continue
            samples.add(Triple(x,y,p));bins.add(bin(p))
        }
        var best=0;var actualBins=0
        for(dy in -1..1)for(dx in -1..1){
            val matched=samples.mapNotNull{(x,y,p)->
                val observed=pixels[(y+dy)*88+x+dx]
                if(distance(observed,p)<=30) observed else null
            }
            if(matched.size>best){best=matched.size;actualBins=matched.map(::bin).toSet().size}
        }
        assertTrue("Native theme $name actually matches source",samples.size>=60 && bins.size>=10 && best*100>=samples.size*75 && actualBins>=8)
    }
}
