package ru.dikora.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.layout.fillMaxWidth
import ru.dikora.app.R
import ru.dikora.app.ui.screens.HomeDashboardShortcut
import ru.dikora.app.ui.theme.resolveDalveterSwissPresentation
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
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
import ru.dikora.app.ui.screens.HomeDashboardBlock
import ru.dikora.app.ui.screens.HomeDashboardInfoPanel
import ru.dikora.app.ui.theme.DalveterIconKey
import ru.dikora.app.ui.theme.DalveterVisualGrammar
import ru.dikora.app.ui.theme.LocalDalveterVisualGrammar
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache
import ru.dikora.app.ui.theme.DikoraAppearanceTheme

/** Actual Home presentation and controls, synthetic public fixture only:
 * no real forecast/location/outings/posts or personal stores. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=Application::class,qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeSwissPresentationUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val tags=listOf("weather","outing","community")
    private val titles=listOf("Погода","Выезд","Сообщество")
    private val descriptions=listOf("Нет сохранённых данных","Подготовка, планирование и запись","Мои материалы")
    private val bodyText=listOf("Прогноз и журнал наблюдений","План · Снаряжение · Дневник","Нет локальных черновиков")
    private val actions=listOf("Подробнее о погоде","Начать выезд","Открыть сообщество")
    private val icons=listOf(DalveterIconKey.WEATHER,DalveterIconKey.NAV_OUTING,DalveterIconKey.PROFILE)
    private val clicked=IntArray(3)
    private var shortcutClicks=0
    private val outingEnabled=mutableStateOf(true)
    private val resumeOuting=mutableStateOf(false)
    private var panelArgb=0
    private var actionArgb=0
    private val appearance=mutableStateOf(AppearanceSettings(glassMode=AppearanceGlassMode.FROST,
        glassIntensity=65,density=AppearanceDensity.COMPACT,cardShape=AppearanceCardShape.ROUNDED,motion=AppearanceMotion.OFF))
    private val scale=mutableStateOf(1f)
    @Test fun canonicalSwissRetainsExactOriginalControlsAndRealArt()=verify(AppearanceBasePalette.SWISS,false)
    @Test fun swissTaigaRetainsExactOriginalControlsAndRealArt()=verify(AppearanceBasePalette.TAIGA_V2,true)
    @Test fun swissMarbleRetainsExactOriginalControlsAndRealArt()=verify(AppearanceBasePalette.MARBLE_V2,false)
    @Test fun swissAuroraRetainsExactOriginalControlsAndRealArt()=verify(AppearanceBasePalette.AURORA_V2,true)
    @Test fun swissGraphiteRetainsExactOriginalControlsAndRealArt()=verify(AppearanceBasePalette.GRAPHITE_V2,true)
    @Test fun swissWoodRetainsExactOriginalControlsAndRealArt()=verify(AppearanceBasePalette.WOOD_V2,true)
    @Test fun swissLakeRetainsExactOriginalControlsAndRealArt()=verify(AppearanceBasePalette.LAKE_V2,true)
    @Test fun swissStoneRetainsExactOriginalControlsAndRealArt()=verify(AppearanceBasePalette.STONE_V2,true)

    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun swiss320AndDoubleFontKeepsActualControlsWithoutDecorativeArt() {
        appearance.value=appearance.value.copy(basePalette=AppearanceBasePalette.SWISS,glassMode=AppearanceGlassMode.OFF)
        scale.value=2f
        host(false)
        for(i in tags.indices) {
            val card=hasTestTag("home-block-${tags[i]}")
            complete(titles[i],card,ignoreCase=true)
            complete(descriptions[i],card)
            complete(bodyText[i],card)
            val action=compose.onNodeWithTag("home-cta-${tags[i]}").performScrollTo().assertIsDisplayed()
                .assertIsEnabled().assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            complete(actions[i],hasTestTag("home-cta-${tags[i]}"))
            action.performTouchInput { click(center) }
            compose.runOnIdle { assertEquals(1,clicked[i]) }
            compose.onNodeWithTag("home-swiss-photo-${tags[i]}",useUnmergedTree=true).assertDoesNotExist()
        }
        verifyOutingControlStates()
        println("HOME_SWISS_CONTROLS_OK scope=large")
        assertEquals("HOME_SWISS_LAYOUT_REQUIRED scope=large actual=0",1,
            compose.onAllNodesWithTag("home-swiss-weather",useUnmergedTree=true).fetchSemanticsNodes().size)
        println("HOME_SWISS_PASS scope=large")
    }

    private fun host(dark:Boolean) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f,scale.value),
                LocalDalveterVisualGrammar provides DalveterVisualGrammar.SWISS) {
                DikoraAppearanceTheme(dark,appearance.value) {
                    val tokens=resolveDalveterSwissPresentation(MaterialTheme.colorScheme,appearance.value)
                    SideEffect { panelArgb=tokens.panel.toArgb(); actionArgb=tokens.actionFill.toArgb() }
                    Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background) {
                        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=18.dp),
                            verticalArrangement=Arrangement.spacedBy(12.dp)) {
                            tags.forEachIndexed { i,tag ->
                                HomeDashboardBlock(tag,titles[i],icons[i],
                                    if(i==1 && resumeOuting.value) "Продолжить выезд" else actions[i],{clicked[i]++},
                                    primary=i==1,actionEnabled=i!=1 || outingEnabled.value,subtitle=descriptions[i]) {
                                    HomeDashboardInfoPanel { Text(bodyText[i],style=MaterialTheme.typography.bodySmall) }
                                    if(i==1) HomeDashboardShortcut("План","plan",R.drawable.dv_rework_checklist,
                                        { shortcutClicks++ },Modifier.fillMaxWidth(),stacked=true,iconKey=DalveterIconKey.CALENDAR)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun verify(palette:AppearanceBasePalette,dark:Boolean) {
        val scope=palette.name.lowercase()
        appearance.value=appearance.value.copy(basePalette=palette,
            glassMode=if(palette==AppearanceBasePalette.SWISS) AppearanceGlassMode.OFF else AppearanceGlassMode.FROST)
        val canonical=palette==AppearanceBasePalette.SWISS
        val paths=listOf(
            if(canonical) "images/dalveter/swiss/weather_panorama.webp" else "images/dalveter/themes-v2/${palette.name.removeSuffix("_V2").lowercase(Locale.ROOT)}.webp",
            if(canonical) "images/dalveter/swiss/community_hikers.webp" else "images/community_hero.jpg")
        val context=compose.activity.applicationContext
        val decoded=runBlocking { withContext(Dispatchers.IO) {
            paths.mapIndexed { i,path -> requireNotNull(DikoraAssetBitmapCache.prefetch(context,path,if(i==0 && !canonical)384 else 640)) }
        } }
        try {
        host(dark)
        // Establish exact real display/action contract before asking for a
        // new visual feature, so a baseline RED is not an unrelated failure.
        for(i in tags.indices) {
            val card=hasTestTag("home-block-${tags[i]}")
            compose.onNode(card,useUnmergedTree=true).performScrollTo().assertIsDisplayed()
                .assertWidthIsEqualTo(354.dp).assertHasNoClickAction()
            complete(titles[i],card,ignoreCase=true)
            complete(descriptions[i],card)
            complete(bodyText[i],card)
            val action=compose.onNodeWithTag("home-cta-${tags[i]}").performScrollTo().assertIsDisplayed()
                .assertIsEnabled().assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            complete(actions[i],hasTestTag("home-cta-${tags[i]}"))
            action.performTouchInput { click(center) }
            compose.runOnIdle { assertEquals(1,clicked[i]) }
        }
        verifyOutingControlStates()
        // No real weather value/fact is invented from the editorial mockup.
        compose.onNodeWithText("+4°").assertDoesNotExist()
        compose.onNodeWithText("В горах").assertDoesNotExist()
        println("HOME_SWISS_CONTROLS_OK scope=$scope")
        val count=compose.onAllNodesWithTag("home-swiss-weather",useUnmergedTree=true).fetchSemanticsNodes().size
        assertEquals("HOME_SWISS_LAYOUT_REQUIRED scope=$scope actual=$count",1,count)
        // Real flat panel structure; each CTA remains a single target and
        // weather/community art has separate actual geometry, never under text.
        for(i in tags.indices) {
            val card=hasTestTag("home-block-${tags[i]}")
            val layout=compose.onNodeWithTag("home-swiss-${tags[i]}",useUnmergedTree=true)
                .performScrollTo().assertIsDisplayed().assertHasNoClickAction()
            layout.assert(hasAnyAncestor(card))
            val action=compose.onNodeWithTag("home-cta-${tags[i]}").performScrollTo().assertIsDisplayed()
                .assertIsEnabled().assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(56.dp)
            complete(actions[i],hasTestTag("home-cta-${tags[i]}"))
            if(i==1) {
                val arrow=compose.onNodeWithTag("home-forward-chevron-outing",useUnmergedTree=true)
                    .assertIsDisplayed().assertHasNoClickAction()
                assertTrue(arrow.getUnclippedBoundsInRoot().right<=action.getUnclippedBoundsInRoot().right)
                if(canonical) assertNativeActionWedge(action)
            } else {
                val photoTag="home-swiss-photo-${tags[i]}"
                compose.waitUntil(20_000) { compose.onAllNodesWithTag(photoTag,useUnmergedTree=true).fetchSemanticsNodes().size==1 }
                val art=compose.onNodeWithTag(photoTag,useUnmergedTree=true)
                    .performScrollTo().assertIsDisplayed().assertHasNoClickAction()
                if(i==0) art.assertWidthIsEqualTo(354.dp).assertHeightIsAtLeast(168.dp)
                else art.assertWidthIsAtLeast(180.dp).assertHeightIsAtLeast(130.dp)
                val image=art.getUnclippedBoundsInRoot()
                val title=compose.onNode(hasText(titles[i].uppercase(Locale.ROOT)) and hasAnyAncestor(card),useUnmergedTree=true).getUnclippedBoundsInRoot()
                val subtitle=compose.onNode(hasText(descriptions[i]) and hasAnyAncestor(card),useUnmergedTree=true).getUnclippedBoundsInRoot()
                if(i==0) assertTrue(image.bottom<=title.top && image.bottom<=subtitle.top)
                else assertTrue(title.right<=image.left && subtitle.right<=image.left)
                assertNativePhotoMatches(art,decoded[if(i==0)0 else 1],canonical && i==2)
                println("HOME_SWISS_PHOTO_PIXELS_OK scope=$scope card=${tags[i]}")
            }
        }
        compose.runOnIdle { appearance.value=appearance.value.copy(glassMode=AppearanceGlassMode.OFF);scale.value=2f }
        for(i in tags.indices) {
            val card=hasTestTag("home-block-${tags[i]}")
            compose.onNodeWithTag("home-swiss-photo-${tags[i]}",useUnmergedTree=true).assertDoesNotExist()
            complete(titles[i],card,ignoreCase=true)
            complete(descriptions[i],card)
            compose.onNodeWithTag("home-cta-${tags[i]}").performScrollTo().assertIsDisplayed().assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            complete(actions[i],hasTestTag("home-cta-${tags[i]}"))
        }
        println("HOME_SWISS_PASS scope=$scope")
        } finally { paths.forEachIndexed { i,path -> DikoraAssetBitmapCache.drop(DikoraAssetBitmapCache.key(path,if(i==0 && !canonical)384 else 640)) } }
    }

    private fun verifyOutingControlStates() {
        val shortcut=compose.onNodeWithTag("home-outing-shortcut-plan").performScrollTo()
            .assertIsDisplayed().assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        shortcut.performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1,shortcutClicks); outingEnabled.value=false; resumeOuting.value=true }
        val action=compose.onNodeWithTag("home-cta-outing").performScrollTo().assertIsDisplayed()
            .assertIsNotEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        complete("Продолжить выезд",hasTestTag("home-cta-outing"))
        action.performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1,clicked[1]); outingEnabled.value=true }
        action.assertIsEnabled().performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(2,clicked[1]); resumeOuting.value=false }
        action.assertIsEnabled()
        complete(actions[1],hasTestTag("home-cta-outing"))
    }

    private fun complete(label:String,ancestor:SemanticsMatcher,ignoreCase:Boolean=false) {
        val node=compose.onNode(hasText(label,ignoreCase=ignoreCase) and hasAnyAncestor(ancestor) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true)
            .performScrollTo().assertIsDisplayed()
        val out=mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(out))}
        val text=out.single()
        assertTrue(label.equals(text.layoutInput.text.text,ignoreCase=ignoreCase))
        assertEquals(label.length,text.getLineEnd(text.lineCount-1,visibleEnd=true))
        assertFalse(text.didOverflowHeight || text.multiParagraph.didExceedMaxLines || (0 until text.lineCount).any(text::isLineEllipsized))
        val width=node.fetchSemanticsNode().boundsInWindow.width
        val height=node.fetchSemanticsNode().boundsInWindow.height
        // Explicit measured line and non-space glyph extents, not didOverflowWidth's
        // intrinsic paragraph-width false positive. Actual laid out node is authoritative.
        for(line in 0 until text.lineCount) {
            assertTrue("Actual line contained",text.getLineLeft(line)>=-1f && text.getLineRight(line)<=width+1f &&
                text.getLineTop(line)>=-1f && text.getLineBottom(line)<=height+1f)
        }
        text.layoutInput.text.text.forEachIndexed { index,c ->
            if(!c.isWhitespace()) {
                val glyph=text.getBoundingBox(index)
                assertTrue("Actual glyph contained index=$index",glyph.left>=-1f && glyph.right<=width+1f &&
                    glyph.top>=-1f && glyph.bottom<=height+1f)
            }
        }
    }

    private fun distance(a:Int,b:Int)=listOf(16,8,0).sumOf { shift -> abs(((a shr shift) and 255)-((b shr shift) and 255)) }

    private fun assertNativeActionWedge(action:SemanticsNodeInteraction) {
        val bounds=action.fetchSemanticsNode().boundsInWindow
        compose.runOnIdle {
            val view=compose.activity.window.decorView
            val origin=IntArray(2);view.getLocationInWindow(origin)
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                fun pixel(u:Float,v:Float):Int {
                    val x=(bounds.left+bounds.width*u-origin[0]).toInt()
                    val y=(bounds.top+bounds.height*v-origin[1]).toInt()
                    assertTrue(x in 0 until frame.width && y in 0 until frame.height)
                    return frame.getPixel(x,y)
                }
                // Away from glyphs and antialias edges: real red fill and cut bottom-right
                // reveal the original opaque panel, not a red rectangular fallback.
                assertTrue("Native CTA inner fill",distance(pixel(.25f,.12f),actionArgb)<=15)
                assertTrue("Native CTA diagonal exterior",distance(pixel(.98f,.90f),panelArgb)<=15)
                assertTrue("Native CTA upper right remains fill",distance(pixel(.96f,.12f),actionArgb)<=15)
            } finally {frame.recycle()}
        }
    }

    private fun assertNativePhotoMatches(photo:SemanticsNodeInteraction, reference:Bitmap,masked:Boolean) {
        val bounds=photo.fetchSemanticsNode().boundsInWindow
        compose.runOnIdle {
            val view=compose.activity.window.decorView
            val origin=IntArray(2);view.getLocationInWindow(origin)
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                val colors=mutableSetOf<Int>();var matching=0;var compared=0;var exterior=0
                val distances=mutableListOf<Int>()
                val pixelCenterDistances=mutableListOf<Int>()
                val bilinearDistances=mutableListOf<Int>()
                val exteriorDistances=mutableListOf<Int>()
                val scale=if(masked)minOf(bounds.width/reference.width,bounds.height/reference.height)
                    else maxOf(bounds.width/reference.width,bounds.height/reference.height)
                val cropWidth=bounds.width/scale;val cropHeight=bounds.height/scale
                val left=(reference.width-cropWidth)/2f;val top=(reference.height-cropHeight)/2f
                // Diagnostic-only comparison from the center of the actual rendered
                // device pixel, including center-aligned FIT/CROP and texel centers.
                // Neither alternate mapping feeds the original acceptance predicate.
                fun bilinear(sx:Float,sy:Float):Int {
                    val x=sx.coerceIn(0f,(reference.width-1).toFloat())
                    val y=sy.coerceIn(0f,(reference.height-1).toFloat())
                    val x0=kotlin.math.floor(x).toInt(); val y0=kotlin.math.floor(y).toInt()
                    val x1=(x0+1).coerceAtMost(reference.width-1)
                    val y1=(y0+1).coerceAtMost(reference.height-1)
                    val fx=x-x0; val fy=y-y0
                    val p00=reference.getPixel(x0,y0); val p10=reference.getPixel(x1,y0)
                    val p01=reference.getPixel(x0,y1); val p11=reference.getPixel(x1,y1)
                    var result=0
                    for(shift in listOf(24,16,8,0)) {
                        val a=((p00 shr shift) and 255)*(1-fx)+((p10 shr shift) and 255)*fx
                        val b=((p01 shr shift) and 255)*(1-fx)+((p11 shr shift) and 255)*fx
                        val channel=(a*(1-fy)+b*fy+.5f).toInt().coerceIn(0,255)
                        result=result or (channel shl shift)
                    }
                    return result
                }
                for(u in listOf(.08f,.18f,.3f,.43f,.56f,.68f,.8f,.9f)) for(v in listOf(.12f,.25f,.4f,.55f,.7f,.85f)) {
                    val x=(bounds.left+bounds.width*u-origin[0]).toInt()
                    val y=(bounds.top+bounds.height*v-origin[1]).toInt()
                    assertTrue(x in 0 until frame.width && y in 0 until frame.height)
                    val value=frame.getPixel(x,y)
                    assertEquals(255,android.graphics.Color.alpha(value))
                    val expected=reference.getPixel((left+cropWidth*u).toInt().coerceIn(0,reference.width-1),
                        (top+cropHeight*v).toInt().coerceIn(0,reference.height-1))
                    val alpha=android.graphics.Color.alpha(expected)
                    if(masked && alpha<=5) {
                        exterior++
                        exteriorDistances.add(distance(value,panelArgb))
                        assertTrue("Transparent approved photo exterior reveals native panel",distance(value,panelArgb)<=15)
                        continue
                    }
                    if(alpha<250 || (!masked && u<.18f)) continue
                    colors.add(value);compared++
                    val originalDistance=distance(value,expected)
                    distances.add(originalDistance)
                    if(originalDistance<=72)matching++
                    val sx=left+(x+.5f+origin[0]-bounds.left)/scale-.5f
                    val sy=top+(y+.5f+origin[1]-bounds.top)/scale-.5f
                    val nearest=reference.getPixel((sx+.5f).toInt().coerceIn(0,reference.width-1),
                        (sy+.5f).toInt().coerceIn(0,reference.height-1))
                    pixelCenterDistances.add(distance(value,nearest))
                    bilinearDistances.add(distance(value,bilinear(sx,sy)))
                }
                fun stats(d:List<Int>):String {
                    val sorted=d.sorted()
                    return if(sorted.isEmpty()) "-1,-1,-1,0" else
                        "${sorted.first()},${sorted[sorted.size/2]},${sorted.last()},${sorted.count { it<=72 }}"
                }
                fun fixed(v:Float)=if(v.isFinite()) (v*1000f).toInt() else Int.MIN_VALUE
                println("HOME_SWISS_PHOTO_DIAGNOSTIC masked=${if(masked)1 else 0}" +
                    " box=${fixed(bounds.width)}x${fixed(bounds.height)}" +
                    " ref=${reference.width}x${reference.height} scale=${fixed(scale)}" +
                    " crop=${fixed(cropWidth)}x${fixed(cropHeight)} offset=${fixed(left)},${fixed(top)}" +
                    " compared=$compared matching=$matching exterior=$exterior distinct=${colors.size}" +
                    " nearest=${stats(distances)} center=${stats(pixelCenterDistances)}" +
                    " bilinear=${stats(bilinearDistances)} exteriorStats=${stats(exteriorDistances)}")
                assertTrue("Real native photo is not a flat or blank fallback",colors.size>=12 && compared>=18)
                assertTrue("Actual opaque Swiss photo matches approved source colors",matching>=18 && matching*5>=compared*4)
                if(masked) assertTrue("Real diagonal transparent exterior sampled",exterior>=3)
            } finally {frame.recycle()}
        }
    }
}
