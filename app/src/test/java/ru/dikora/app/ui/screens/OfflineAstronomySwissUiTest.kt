package ru.dikora.app.ui.screens

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.data.weather.*
import ru.dikora.app.ui.theme.*

/** Actual offline panel, explicit synthetic data only. No GPS, network, map or storage. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=Application::class,qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi",fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OfflineAstronomySwissUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val date=LocalDate.of(2026,3,20)
    private val place=WeatherLocation(name="Синтетическое место",latitude=0.0,longitude=0.0)
    private val day=requireNotNull(estimateSolarDay(date,0.0,0.0))
    private val sunrise=requireNotNull(day.sunrise)
    private val sunset=requireNotNull(day.sunset)
    private val now=sunrise.plusMillis(Duration.between(sunrise,sunset).toMillis()/2)
    private var accent=0

    @Test fun canonicalOffExactAuroraAndComputedTimeline() =
        positive(AppearanceBasePalette.SWISS,"aurora",AppearanceGlassMode.OFF,0,interact=true)
    @Test fun canonicalZeroStillShowsCorePhoto()=positive(AppearanceBasePalette.SWISS,"aurora",AppearanceGlassMode.FROST,0)
    @Test fun taigaUsesOwnPhoto()=positive(AppearanceBasePalette.TAIGA_V2,"taiga")
    @Test fun marbleUsesOwnPhoto()=positive(AppearanceBasePalette.MARBLE_V2,"marble")
    @Test fun auroraUsesOwnPhoto()=positive(AppearanceBasePalette.AURORA_V2,"aurora")
    @Test fun graphiteUsesOwnPhoto()=positive(AppearanceBasePalette.GRAPHITE_V2,"graphite")
    @Test fun woodUsesOwnPhoto()=positive(AppearanceBasePalette.WOOD_V2,"wood")
    @Test fun lakeUsesOwnPhoto()=positive(AppearanceBasePalette.LAKE_V2,"lake")
    @Test fun stoneUsesOwnPhoto()=positive(AppearanceBasePalette.STONE_V2,"stone")

    @Test fun missingCoordinatesDoNotInventSunriseOrArc() {
        render(AppearanceBasePalette.SWISS,AppearanceGlassMode.OFF,0,location=null,tick=now)
        visible("Для восхода и заката нужны координаты сохранённого места (широта до 89°).")
        noSunrise()
        visible("Фаза Луны: ${estimateMoonPhase(now)?.label ?: "не рассчитана"}")
        showAccuracy()
        println("ASTRONOMY_SWISS_MISSING_CONTROLS_OK")
    }

    @Test fun polarDayDoesNotInventSunriseOrArc() {
        val tick=Instant.parse("2026-06-21T12:00:00Z")
        render(AppearanceBasePalette.SWISS,AppearanceGlassMode.OFF,0,
            location=WeatherLocation(name="Синтетическое полярное место",latitude=89.0,longitude=0.0),tick=tick)
        visible("Расчёт: непрерывный день");noSunrise()
        visible("Фаза Луны: ${estimateMoonPhase(tick)?.label ?: "не рассчитана"}")
        println("ASTRONOMY_SWISS_POLAR_CONTROLS_OK")
    }
    @Test fun legacyGrammarNoSwissArt()=fallback("legacyGrammarNoSwissArt",AppearanceBasePalette.AURORA_V2,grammar=DalveterVisualGrammar.LEGACY)
    @Test fun legacyPaletteNoSwissArt()=fallback("legacyPaletteNoSwissArt",AppearanceBasePalette.PEARL)
    @Test fun olderV2OffNoSwissArt()=fallback("olderV2OffNoSwissArt",AppearanceBasePalette.AURORA_V2,glass=AppearanceGlassMode.OFF)
    @Test fun olderV2ZeroNoSwissArt()=fallback("olderV2ZeroNoSwissArt",AppearanceBasePalette.AURORA_V2,intensity=0)
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun enlargedCanonicalNoArtButActualControlsRemain()=fallback("enlargedCanonicalNoArtButActualControlsRemain",AppearanceBasePalette.SWISS,glass=AppearanceGlassMode.OFF,intensity=0)
    @Test @Config(qualifiers="ru-rRU-sw390dp-w844dp-h390dp-land-mdpi",fontScale=1f)
    fun landscapeCanonicalNoArtButActualControlsRemain()=fallback("landscapeCanonicalNoArtButActualControlsRemain",AppearanceBasePalette.SWISS,glass=AppearanceGlassMode.OFF,intensity=0)

    private fun render(palette:AppearanceBasePalette,glass:AppearanceGlassMode,intensity:Int,
        grammar:DalveterVisualGrammar=DalveterVisualGrammar.SWISS,location:WeatherLocation?=place,tick:Instant=now) {
        compose.setContent {
            DikoraAppearanceTheme(darkTheme=false,appearance=AppearanceSettings(basePalette=palette,glassMode=glass,
                glassIntensity=intensity,motion=AppearanceMotion.OFF)) {
                CompositionLocalProvider(LocalDalveterVisualGrammar provides grammar) {
                    val tokens=resolveDalveterSwissPresentation(MaterialTheme.colorScheme,LocalDalveterAppearanceSettings.current)
                    SideEffect { accent=tokens.accent.toArgb() }
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=18.dp)) {
                        OfflineAstronomyPanel(location) { tick }
                    }
                }
            }
        }
    }

    private fun originalControls() {
        val fmt=DateTimeFormatter.ofPattern("dd.MM HH:mm XXX",Locale.ROOT).withZone(ZoneId.of("UTC"))
        visible("Солнце и Луна · офлайн")
        assertEnabledTouchTarget(visible("Часовой пояс · Солнечная дата (время UTC)"))
        visible("Солнечная дата · $date")
        for(text in listOf("−1 день","Сегодня","+1 день"))assertEnabledTouchTarget(visible(text))
        // Check the actual date actions under their enabled touch bounds, not only visual min height.
        visible("+1 день").performTouchInput{click(center)}
        visible("Солнечная дата · ${date.plusDays(1)}")
        visible("Сегодня").performTouchInput{click(center)}
        visible("Солнечная дата · $date")
        visible("Восход: ${fmt.format(sunrise)}")
        visible("Закат: ${fmt.format(sunset)}")
        visible("Фаза Луны: ${estimateMoonPhase(now)?.label ?: "не рассчитана"}")
        estimateMoonIlluminatedFraction(now)?.let{visible("Освещённость диска · около ${(it*100.0).toInt()} %")}
    }

    private fun assertEnabledTouchTarget(target: SemanticsNodeInteraction) {
        target.assertIsDisplayed().assertIsEnabled().assertHasClickAction()
        val node=target.fetchSemanticsNode()
        val bounds=node.touchBoundsInRoot
        val minimum=with(node.layoutInfo.density){48.dp.toPx()}
        assertTrue("ASTRONOMY_TOUCH_WIDTH_REQUIRED",bounds.width>=minimum)
        assertTrue("ASTRONOMY_TOUCH_HEIGHT_REQUIRED",bounds.height>=minimum)
    }

    private fun positive(palette:AppearanceBasePalette,name:String,glass:AppearanceGlassMode=AppearanceGlassMode.FROST,
        intensity:Int=65,interact:Boolean=false) {
        val path="images/dalveter/themes-v2/$name.webp";val key=DikoraAssetBitmapCache.key(path,384)
        DikoraAssetBitmapCache.drop(key)
        try {
            // Use the already verified Stage A application-context pattern. Do not query
            // ActivityScenario from the background prefetch coroutine.
            val appContext=ApplicationProvider.getApplicationContext<Context>()
            println("ASTRONOMY_SWISS_FIXTURE_BEGIN palette=${palette.name} glass=${glass.name} intensity=$intensity theme=$name")
            val ref=runBlocking { withContext(Dispatchers.IO) {
                requireNotNull(DikoraAssetBitmapCache.prefetch(appContext,path,384))
            } }
            assertEquals(384,ref.width);assertEquals(384,ref.height)
            println("ASTRONOMY_SWISS_FIXTURE_READY palette=${palette.name} glass=${glass.name} intensity=$intensity theme=$name")
            render(palette,glass,intensity)
            originalControls()
            if(interact) {
                visible("+1 день").performTouchInput{click(center)}
                visible("Солнечная дата · ${date.plusDays(1)}")
                visible("Сегодня").performTouchInput{click(center)}
                visible("Часовой пояс · Солнечная дата (время UTC)").performTouchInput{click(center)}
                visible("Москва").performTouchInput{click(center)}
                visible("Часовой пояс · Москва")
                val msk=DateTimeFormatter.ofPattern("dd.MM HH:mm XXX",Locale.ROOT).withZone(ZoneId.of("Europe/Moscow"))
                visible("Восход: ${msk.format(sunrise)}");visible("Закат: ${msk.format(sunset)}")
                visible("Часовой пояс · Москва").performTouchInput{click(center)}
                visible("Солнечная дата (время UTC)").performTouchInput{click(center)}
                originalControls()
                println("ASTRONOMY_SWISS_ORIGINAL_DATE_ZONE_OK")
            }
            println("ASTRONOMY_SWISS_ORIGINAL_CONTROLS_OK palette=${palette.name} glass=${glass.name} intensity=$intensity theme=$name")
            val count=compose.onAllNodesWithTag("astronomy-swiss-photo",useUnmergedTree=true).fetchSemanticsNodes().size
            assertEquals("ASTRONOMY_SWISS_PHOTO_REQUIRED theme=$name",1,count)
            val photo=compose.onNodeWithTag("astronomy-swiss-photo",useUnmergedTree=true)
                .performScrollTo().assertIsDisplayed().assertHasNoClickAction().assertHeightIsEqualTo(182.dp).assertWidthIsAtLeast(300.dp)
            assertActualPhoto(photo,ref,name)
            visible("Иллюстрация · не наблюдение неба")
            val short=DateTimeFormatter.ofPattern("HH:mm",Locale.ROOT).withZone(ZoneId.of("UTC"))
            for((tag,time) in listOf("astronomy-swiss-sunrise-time" to sunrise,"astronomy-swiss-sunset-time" to sunset)) {
                val n=compose.onNodeWithTag(tag,useUnmergedTree=true).performScrollTo().assertIsDisplayed().assertTextEquals(short.format(time))
                val layouts=mutableListOf<TextLayoutResult>()
                n.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(layouts))}
                val l=layouts.single();assertEquals(36.sp,l.layoutInput.style.fontSize);assertEquals(FontWeight.Black,l.layoutInput.style.fontWeight)
                assertFalse(l.didOverflowHeight);assertEquals(short.format(time).length,l.getLineEnd(l.lineCount-1,visibleEnd=true))
            }
            val arc=compose.onNodeWithTag("astronomy-swiss-solar-arc",useUnmergedTree=true)
                .performScrollTo().assertIsDisplayed().assertHasNoClickAction().assertHeightIsEqualTo(92.dp)
            val drawn=crop(arc)
            // Midpoint is actual synthetic time between computed rise/set, not a mock position.
            var dots=0
            for(y in 6..10)for(x in drawn.w/2-2..drawn.w/2+2)if(distance(drawn[x,y],accent)<=3)dots++
            assertTrue("ASTRONOMY_SWISS_ACTUAL_MIDPOINT_MARKER",dots>=20)
            visible("Схема времени · не высота Солнца")
            if(interact) {
                visible("+1 день").performTouchInput{click(center)}
                visible("Солнечная дата · ${date.plusDays(1)}")
                val future=compose.onNodeWithTag("astronomy-swiss-solar-arc",useUnmergedTree=true).performScrollTo().assertIsDisplayed()
                assertEquals("No false current sun marker for future day",0,crop(future).pixels.count{distance(it,accent)<=3})
                visible("Сегодня").performTouchInput{click(center)}
                visible("Солнечная дата · $date")
                visible("Часовой пояс · Солнечная дата (время UTC)").performTouchInput{click(center)}
                visible("Москва").performTouchInput{click(center)}
                visible("Часовой пояс · Москва")
                val msk=DateTimeFormatter.ofPattern("dd.MM HH:mm XXX",Locale.ROOT).withZone(ZoneId.of("Europe/Moscow"))
                visible("Восход: ${msk.format(sunrise)}");visible("Закат: ${msk.format(sunset)}")
                showAccuracy()
                println("ASTRONOMY_SWISS_DATE_ZONE_SAFETY_OK")
            }
            println("ASTRONOMY_SWISS_NATIVE_OK theme=$name actualMarker=true")
        } finally { DikoraAssetBitmapCache.drop(key) }
    }

    private fun fallback(case:String,palette:AppearanceBasePalette,glass:AppearanceGlassMode=AppearanceGlassMode.FROST,intensity:Int=65,
        grammar:DalveterVisualGrammar=DalveterVisualGrammar.SWISS) {
        val key=DikoraAssetBitmapCache.key("images/dalveter/themes-v2/aurora.webp",384)
        DikoraAssetBitmapCache.drop(key)
        try {
            render(palette,glass,intensity,grammar);originalControls()
            compose.onNodeWithTag("astronomy-swiss-photo",useUnmergedTree=true).assertDoesNotExist()
            compose.onNodeWithTag("astronomy-swiss-solar-arc",useUnmergedTree=true).assertDoesNotExist()
            assertNull(DikoraAssetBitmapCache.get(key))
            println("ASTRONOMY_SWISS_FALLBACK_OK case=$case palette=${palette.name} glass=${glass.name} intensity=$intensity grammar=${grammar.name}")
        } finally { DikoraAssetBitmapCache.drop(key) }
    }

    private fun noSunrise() {
        compose.onNodeWithText("Восход:",substring=true).assertDoesNotExist()
        compose.onNodeWithText("Закат:",substring=true).assertDoesNotExist()
        compose.onNodeWithTag("astronomy-swiss-sunrise-time",useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithTag("astronomy-swiss-solar-arc",useUnmergedTree=true).assertDoesNotExist()
    }
    private fun showAccuracy() {
        visible("О точности расчёта (NOAA)").assertHasClickAction().performTouchInput{click(center)}
        compose.onNodeWithText("Не используйте для решений о безопасности",substring=true).performScrollTo().assertIsDisplayed()
    }
    private fun visible(text:String)=compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()

    private data class Crop(val w:Int,val h:Int,val pixels:IntArray) { operator fun get(x:Int,y:Int)=pixels[y*w+x] }
    private fun distance(a:Int,b:Int)=maxOf(abs(Color.red(a)-Color.red(b)),abs(Color.green(a)-Color.green(b)),abs(Color.blue(a)-Color.blue(b)))
    private fun crop(node:SemanticsNodeInteraction):Crop {
        compose.waitForIdle()
        val bounds=node.fetchSemanticsNode().boundsInWindow
        val full=node.getUnclippedBoundsInRoot();val visible=node.getBoundsInRoot()
        assertEquals((full.right-full.left).value,(visible.right-visible.left).value,1f)
        assertEquals((full.bottom-full.top).value,(visible.bottom-visible.top).value,1f)
        return compose.runOnIdle {
            val view=compose.activity.window.decorView
            assertTrue(view.isAttachedToWindow && view.isLaidOut && view.width==390 && view.height==844)
            val origin=IntArray(2);view.getLocationInWindow(origin)
            val left=(bounds.left-origin[0]).roundToInt();val top=(bounds.top-origin[1]).roundToInt()
            val w=bounds.width.roundToInt();val h=bounds.height.roundToInt()
            assertTrue(left>=0 && top>=0 && left+w<=view.width && top+h<=view.height)
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame));val pixels=IntArray(w*h)
                frame.getPixels(pixels,0,w,left,top,w,h)
                assertTrue(pixels.all{Color.alpha(it)==255});Crop(w,h,pixels)
            } finally { frame.recycle() }
        }
    }

    private fun assertActualPhoto(node:SemanticsNodeInteraction,ref:Bitmap,name:String) {
        val actual=crop(node);assertTrue(actual.w>=300 && actual.h==182)
        val scale=maxOf(actual.w/ref.width.toFloat(),actual.h/ref.height.toFloat())
        val dx=(actual.w-ref.width*scale)/2f;val dy=(actual.h-ref.height*scale)/2f
        val samples=mutableListOf<Triple<Int,Int,Int>>();val bins=mutableSetOf<Int>()
        fun bin(q:Int)=(Color.red(q)/32)*64+(Color.green(q)/32)*8+Color.blue(q)/32
        for(y in 10 until actual.h-10 step 4) for(x in 10 until actual.w-10 step 4) {
            val sx=((x+0.5f-dx)/scale-0.5f).roundToInt();val sy=((y+0.5f-dy)/scale-0.5f).roundToInt()
            if(sx !in 2..ref.width-3 || sy !in 2..ref.height-3)continue
            val q=ref.getPixel(sx,sy)
            if(Color.alpha(q)!=255 || (-2..2).any{yy->(-2..2).any{xx->distance(q,ref.getPixel(sx+xx,sy+yy))>25}})continue
            samples.add(Triple(x,y,q));bins.add(bin(q))
        }
        var best=0;var actualBins=0
        for(oy in -1..1)for(ox in -1..1) {
            val matches=samples.mapNotNull{(x,y,p)->actual[x+ox,y+oy].takeIf{distance(it,p)<=30}}
            if(matches.size>best){best=matches.size;actualBins=matches.map(::bin).toSet().size}
        }
        assertTrue("ASTRONOMY_SWISS_NATIVE_PHOTO samples=${samples.size} bins=${bins.size} matched=$best actualBins=$actualBins",
            samples.size>=100 && bins.size>=10 && best*100>=samples.size*75 && actualBins>=8)
        println("ASTRONOMY_SWISS_NATIVE_PHOTO_OK theme=$name samples=${samples.size} bins=${bins.size} matched=$best actualBins=$actualBins")
    }
}
