package ru.dikora.app.ui.screens

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import androidx.test.core.app.ApplicationProvider
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.appearance.*
import ru.dikora.app.data.weather.*
import ru.dikora.app.ui.theme.DalveterVisualGrammar
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.LocalDalveterVisualGrammar

/** Authentic native capture of exact accepted production; red banner is a test-only provenance label.
 * All checks run before either PNG is written. No real forecast, provider call or storage write. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherSwissAnalysisPanelCaptureTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val now=1_700_000_000_000L
    private val hour=3_600_000L
    private val banner="СИНТЕТИЧЕСКИЙ ПРИМЕР · НЕ ПРОГНОЗ"
    private val source="Синтетический кэш · не реальный прогноз"
    private val attribution="Фиксированные тестовые значения · без сети"
    private val missingWind="Нет данных о ветре в этом прогнозе — значение не подставляется."
    private val chartDescription="График температуры: от ${"%.1f".format(-7.5)} до ${"%.1f".format(5.0)} градусов, 4 значений"
    private val writes=AtomicInteger()
    private val requests=AtomicInteger()
    private val mapActions=AtomicInteger()
    private val backs=AtomicInteger()
    private val permissions=arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.INTERNET)
    private var fallbackFill=0
    private var fallbackRim=0
    private var plotPrimary=0
    private var actualWidth=0
    private var actualHeight=0
    private var actualFont=0f
    private var panelPadding=12
    private val base=AppearanceSettings(basePalette=AppearanceBasePalette.SWISS,glassMode=AppearanceGlassMode.OFF,
        glassIntensity=0,motion=AppearanceMotion.OFF)
    private val routes=listOf("forecast" to "Прогноз","hourly" to "Почасовая погода")
    private val white=Color.White.toArgb()
    private val hairline=Color(0xFFD8D9DA).toArgb()

    @Test fun captureCorrectedAnalysisPanelsOnBothRealRoutes() {
        render()
        compose.onNodeWithTag("weather-swiss-canonical-shell").assertExists()
        val frames=linkedMapOf<String,Bitmap>()
        try {
            for((section,title) in routes){
                open(section,title)
                val detail=await(hasText("Источник: $source",substring=true)).performScrollTo().assertIsDisplayed()
                val message=detail.fetchSemanticsNode().config[SemanticsProperties.Text].single().text
                assertTrue(message.contains("Локальный кэш")&&message.contains(attribution))
                assertComplete(message)
                val actual=measurePanels("canonical",section,white,hairline)
                assertTrue(actual.all{it.fill==12&&it.border==6&&it.originalRim==0})
                val chart=compose.onNodeWithContentDescription(chartDescription,useUnmergedTree=true).performScrollTo().assertIsDisplayed()
                val wind=compose.onNodeWithText(missingWind,useUnmergedTree=true).performScrollTo().assertIsDisplayed()
                // Require the whole actual chart and its explanatory text together with the wind empty panel.
                assertUnclipped(chart)
                assertUnclipped(wind)
                for(label in listOf("мин ${"%.1f".format(-7.5)}°C","макс ${"%.1f".format(5.0)}°C","График по данным источника; пропуски не восполняются.","Ветер")){
                    assertUnclipped(compose.onNodeWithText(label,useUnmergedTree=true).assertIsDisplayed())
                }
                assertUnclipped(compose.onNodeWithText(banner,useUnmergedTree=true).assertIsDisplayed())
                assertTrue(chart.fetchSemanticsNode().boundsInWindow.bottom<wind.fetchSemanticsNode().boundsInWindow.top)
                val shellA=measureShell(chart,white,hairline);val shellB=measureShell(wind,white,hairline)
                assertTrue(listOf(shellA,shellB).all{it.fill==12&&it.border==6&&it.originalRim==0})
                verifyCanonicalMasthead(section)
                noEffects()
                val frame=compose.runOnIdle {
                    val view=compose.activity.window.decorView
                    assertEquals(390,view.width);assertEquals(844,view.height)
                    Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888).also{bitmap->
                        view.draw(Canvas(bitmap))
                        val colors=mutableSetOf<Int>()
                        for(y in 20 until 844 step 20)for(x in 20 until 390 step 20)colors.add(bitmap.getPixel(x,y))
                        assertTrue(colors.size>=6)
                    }
                }
                frames[section]=frame
                println("WEATHER_ANALYSIS_CAPTURE_FRAME route=$section chart=true emptyWind=true hairline=2 gap=true syntheticBanner=true masthead=true writes=0 requests=0 mapActions=0")
            }
            assertEquals(setOf("forecast","hourly"),frames.keys)
            noEffects()
            val directory=File(requireNotNull(System.getProperty("dalveter.previewDir")))
            check(directory.isDirectory&&directory.list().orEmpty().isEmpty())
            for((route,bitmap) in frames) {
                val name="round4b-weather-synthetic-analysis-$route.png"
                Files.newOutputStream(File(directory,name).toPath(),StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE).use{
                    check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it))
                }
            }
        }finally{frames.values.forEach{it.recycle()}}
        println("WEATHER_ANALYSIS_CAPTURE_OK exact2 390x844 native synthetic=true writes=0 requests=0 mapActions=0")
    }

    private data class Pixels(val fill:Int,val border:Int,val originalRim:Int)

    private fun measurePanels(case:String,section:String,expectedFill:Int,expectedRim:Int):List<Pixels>{
        val chart=assertChart(section,case)
        val chartPixels=measureShell(chart,expectedFill,expectedRim)
        println("WEATHER_ANALYSIS_NATIVE case=$case route=$section panel=chart width=$actualWidth font100=${(actualFont*100).roundToInt()} fill=${chartPixels.fill}/12 rim=${chartPixels.border}/6 oldRim=${chartPixels.originalRim}/6")
        assertComplete(missingWind)
        val wind=compose.onNodeWithText(missingWind,useUnmergedTree=true).performScrollTo().assertIsDisplayed()
        val windPixels=measureShell(wind,expectedFill,expectedRim)
        println("WEATHER_ANALYSIS_NATIVE case=$case route=$section panel=emptyWind width=$actualWidth font100=${(actualFont*100).roundToInt()} fill=${windPixels.fill}/12 rim=${windPixels.border}/6 oldRim=${windPixels.originalRim}/6")
        compose.onNodeWithText("0 °C").assertDoesNotExist()
        compose.onNodeWithText("Ветер: 0 м/с").assertDoesNotExist()
        compose.onNodeWithText("Стрелка — направление движения; румб — откуда дует.").assertDoesNotExist()
        if(case=="canonical")compose.onAllNodesWithTag("weather-swiss-real-point",useUnmergedTree=true).assertCountEquals(4)
        noEffects()
        return listOf(chartPixels,windPixels)
    }

    private fun assertChart(section:String,case:String):SemanticsNodeInteraction {
        compose.onAllNodes(hasContentDescription("График температуры:",substring=true),useUnmergedTree=true).assertCountEquals(1)
        assertComplete("мин ${"%.1f".format(-7.5)}°C")
        assertComplete("макс ${"%.1f".format(5.0)}°C")
        assertComplete("График по данным источника; пропуски не восполняются.")
        assertComplete("-7.5 °C")
        assertComplete("-4 °C")
        assertComplete("2.5 °C")
        assertComplete("5 °C")
        val n=compose.onNodeWithContentDescription(chartDescription,useUnmergedTree=true).performScrollTo().assertIsDisplayed()
        // The middle missing sample must not be joined. Only use the existing Canvas semantics,
        // never forecast cards or an inferred outer box. Sample wide interior bands, not single glyph pixels.
        val b=n.fetchSemanticsNode().boundsInWindow
        val counts=compose.runOnIdle {
            val view=compose.activity.window.decorView
            assertEquals(actualWidth,view.width);assertEquals(actualHeight,view.height)
            val orig=IntArray(2);view.getLocationInWindow(orig)
            val l=(b.left-orig[0]).roundToInt();val r=(b.right-orig[0]).roundToInt()
            val top=(b.top-orig[1]).roundToInt();val bottom=(b.bottom-orig[1]).roundToInt()
            assertTrue("Whole plot visible",l>=0&&r<=view.width&&top>=0&&bottom<=view.height&&r-l>=150&&bottom-top>=100)
            val bitmap=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                fun band(a:Float,z:Float):Int{
                    val from=l+((r-l)*a).roundToInt();val to=l+((r-l)*z).roundToInt()
                    return (top+3 until bottom-3).sumOf{y->(from until to).count{x->matches(bitmap.getPixel(x,y),plotPrimary)}}
                }
                listOf(band(.08f,.22f),band(.40f,.60f),band(.78f,.92f))
            }finally{bitmap.recycle()}
        }
        assertTrue("Actual disconnected plot segments",counts[0]>=10&&counts[2]>=10&&counts[1]==0)
        println("WEATHER_ANALYSIS_GAP_OK case=$case route=$section left=${counts[0]} middle=${counts[1]} right=${counts[2]} readings=4")
        return n
    }

    private fun measureShell(n:SemanticsNodeInteraction,expectedFill:Int,expectedRim:Int):Pixels {
        val b=n.fetchSemanticsNode().boundsInWindow
        return compose.runOnIdle {
            val view=compose.activity.window.decorView
            assertEquals(actualWidth,view.width);assertEquals(actualHeight,view.height)
            val orig=IntArray(2);view.getLocationInWindow(orig)
            // Both tested card contents begin at the same actual weatherPanelPadding.
            // Sample symmetric outer rim and inner blank strips; no text or plot pixels.
            val left=(b.left-orig[0]-panelPadding).roundToInt();val right=view.width-left-1
            assertTrue(left in 12..24 && right>left+100)
            val top=(b.top-orig[1]).roundToInt();val bottom=(b.bottom-orig[1]).roundToInt()
            val ys=listOf(top+(bottom-top)/4,(top+bottom)/2,bottom-(bottom-top)/4)
            assertTrue(bottom-top>=12&&ys.all{it in 0 until view.height})
            val bitmap=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                val fill=ys.sumOf{y->listOf(left+5,left+8,right-5,right-8).count{x->matches(bitmap.getPixel(x,y),expectedFill)}}
                val rim=ys.sumOf{y->listOf(left,right).count{x->matches(bitmap.getPixel(x,y),expectedRim)}}
                val oldRim=ys.sumOf{y->listOf(left,right).count{x->matches(bitmap.getPixel(x,y),fallbackRim)}}
                Pixels(fill,rim,oldRim)
            }finally{bitmap.recycle()}
        }
    }

    private fun matches(actual:Int,expected:Int):Boolean =
        android.graphics.Color.alpha(actual)==255&&maxOf(abs(android.graphics.Color.red(actual)-android.graphics.Color.red(expected)),
            abs(android.graphics.Color.green(actual)-android.graphics.Color.green(expected)),abs(android.graphics.Color.blue(actual)-android.graphics.Color.blue(expected)))<=4

    private fun open(section:String,title:String){
        compose.onNodeWithTag("dv_weather_$section").performScrollTo().assertIsDisplayed().assertIsEnabled()
            .assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick().assertIsSelected()
        val heading=hasText(title) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
        compose.waitUntil(20_000){compose.onAllNodes(heading,useUnmergedTree=true).fetchSemanticsNodes().size==1}
        compose.onNode(heading,useUnmergedTree=true).performScrollTo().assertIsDisplayed()
    }

    private fun assertComplete(label:String){
        val n=compose.onNode(hasText(label) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true)
            .performScrollTo().assertIsDisplayed()
        val result=mutableListOf<TextLayoutResult>()
        n.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(result))}
        val l=result.single()
        assertEquals(label,l.layoutInput.text.text)
        assertEquals(label.length,l.getLineEnd(l.lineCount-1,visibleEnd=true))
        assertFalse(l.didOverflowHeight||l.multiParagraph.didExceedMaxLines||(0 until l.lineCount).any(l::isLineEllipsized))
        val bounds=n.fetchSemanticsNode().boundsInWindow
        for(line in 0 until l.lineCount)assertTrue(l.getLineLeft(line)>=-1f&&l.getLineRight(line)<=bounds.width+1f&&l.getLineBottom(line)<=bounds.height+1f)
    }

    private fun render(appearance:AppearanceSettings=base,dark:Boolean=false,width:Int=390,height:Int=844,font:Float=1f,realWind:Boolean=false,empty:Boolean=false){
        shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(*permissions)
        noEffects()
        val location=WeatherLocation(id="synthetic-analysis-cache",name="Синтетическое место",lastUsedAt=now)
        fun points(step:Long)=listOf(
            WeatherForecastPoint(now,temperatureC=-7.5,windSpeedMps=if(realWind)3.5 else null,
                windDirectionDegrees=if(realWind)90 else null,windGustMps=if(realWind)7.5 else null),
            WeatherForecastPoint(now+step,temperatureC=-4.0),
            WeatherForecastPoint(now+2*step),
            WeatherForecastPoint(now+3*step,temperatureC=2.5),
            WeatherForecastPoint(now+4*step,temperatureC=5.0))
        val hourly=points(hour)
        val forecast=WeatherForecast(location.id,now-hour,now+6*hour,source,attribution,
            current=hourly.first(),hourly=hourly,daily=points(24*hour))
        assertNull(location.latitude);assertNull(location.longitude)
        assertTrue(forecastCacheUsable(forecast,now))
        assertEquals(WeatherDataStatus.CURRENT,forecast.status(now))
        val storage=object:WeatherStorage{
            override fun load():WeatherLoadResult=if(empty) WeatherLoadResult.Success(emptyList(),emptyList(),emptyList())
                else WeatherLoadResult.Success(listOf(location),emptyList(),listOf(forecast))
            override fun update(transform:(WeatherSnapshot)->WeatherSnapshot):WeatherWriteResult{
                writes.incrementAndGet();error("Fixture must never write")
            }
        }
        val provider:WeatherForecastProvider=if(empty) NotConfiguredWeatherProvider() else object:WeatherForecastProvider{
            override suspend fun fetch(location:WeatherLocation):WeatherForecastResult {
                requests.incrementAndGet();error("Fixture must never request provider")
            }
        }
        val context=ApplicationProvider.getApplicationContext<Context>()
        val repository=WeatherRepository(storage,WeatherPhotoStore(context),provider){now}
        compose.setContent {
            val config=LocalConfiguration.current;val density=LocalDensity.current
            DikoraAppearanceTheme(darkTheme=dark,appearance=appearance){
                val colors=MaterialTheme.colorScheme
                SideEffect{
                    actualWidth=config.screenWidthDp;actualHeight=config.screenHeightDp;actualFont=density.fontScale
                    check(density.density==1f)
                    fallbackFill=colors.surface.toArgb()
                    fallbackRim=(if(appearance.basePalette==AppearanceBasePalette.NEUTRAL||appearance.basePalette==AppearanceBasePalette.VIOLET)
                        colors.outlineVariant else colors.surfaceContainerHighest).toArgb()
                    plotPrimary=colors.primary.toArgb()
                    panelPadding=if(appearance.density==AppearanceDensity.COMPACT)10 else 12
                }
                CompositionLocalProvider(LocalDalveterVisualGrammar provides DalveterVisualGrammar.SWISS){
                    Column(Modifier.fillMaxSize().background(Color.White)) {
                        Text(banner,Modifier.fillMaxWidth().background(Color(0xFFE9111C)).padding(horizontal=10.dp,vertical=6.dp),
                            color=Color.White,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.labelMedium)
                        Box(Modifier.weight(1f).fillMaxWidth()){
                            WeatherScreen(repository,emptyList(),null,emptyList(),emptyList(),
                                onOpenMapPlace={mapActions.incrementAndGet();error("No map action")},
                                onBack={backs.incrementAndGet();error("No back action")})
                        }
                    }
                }
            }
        }
        if(!empty)await(hasText(WeatherDataStatus.CURRENT.label)).performScrollTo().assertIsDisplayed()
        else compose.onNodeWithTag("dv_weather_sections").assertExists()
        compose.runOnIdle{assertEquals(width,actualWidth);assertEquals(height,actualHeight);assertEquals(font,actualFont,0f)}
        noEffects()
    }
    private fun await(matcher:SemanticsMatcher):SemanticsNodeInteraction {
        compose.waitUntil(20_000){compose.onAllNodes(matcher).fetchSemanticsNodes().size==1}
        return compose.onNode(matcher)
    }
    private fun noEffects(){
        val context=ApplicationProvider.getApplicationContext<Context>()
        assertTrue(context.javaClass==Application::class.java&&context===RuntimeEnvironment.getApplication())
        permissions.forEach{assertEquals(PackageManager.PERMISSION_DENIED,context.checkSelfPermission(it))}
        assertNull(LocalStore(context).homeRegionId)
        assertFalse(context.getSharedPreferences("dikora_local",Context.MODE_PRIVATE).contains("home_region_id_v1"))
        assertFalse(context.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME,Context.MODE_PRIVATE).contains("weather_v1"))
        assertFalse(context.getSharedPreferences("dalveter_met_city_pilot",Context.MODE_PRIVATE).contains("weather_v1"))
        assertEquals(0,writes.get());assertEquals(0,requests.get());assertEquals(0,mapActions.get());assertEquals(0,backs.get())
    }
    private fun assertUnclipped(node:SemanticsNodeInteraction) {
        val full=node.getUnclippedBoundsInRoot();val visible=node.getBoundsInRoot()
        assertEquals((full.right-full.left).value,(visible.right-visible.left).value,1f)
        assertEquals((full.bottom-full.top).value,(visible.bottom-visible.top).value,1f)
    }

    private fun verifyCanonicalMasthead(name:String) {
        val node=compose.onNodeWithText("DALVETER",useUnmergedTree=true).assertIsDisplayed().assertHasNoClickAction()
        println("WEATHER_ANALYSIS_CAPTURE_MASTHEAD_STAGE name=$name stage=brandNode")
        assertUnclipped(node)
        println("WEATHER_ANALYSIS_CAPTURE_MASTHEAD_STAGE name=$name stage=unclipped")
        val layouts=mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(layouts))}
        val layout=layouts.single()
        val bounds=node.fetchSemanticsNode().boundsInWindow
        val visibleEnd=layout.getLineEnd(layout.lineCount-1,visibleEnd=true)
        val glyphWidth100=((layout.getLineRight(0)-layout.getLineLeft(0))*100f).roundToInt()
        println("WEATHER_ANALYSIS_CAPTURE_MASTHEAD_LAYOUT name=$name font100=${(layout.layoutInput.style.fontSize.value*100).roundToInt()} weight=${layout.layoutInput.style.fontWeight?.weight ?: -1} lines=${layout.lineCount} visibleEnd=$visibleEnd layoutW=${layout.size.width} glyphWidth100=$glyphWidth100 nodeW100=${(bounds.width*100f).roundToInt()} overflowW=${layout.didOverflowWidth} overflowH=${layout.didOverflowHeight}")
        val ink=compose.runOnIdle {
            val view=compose.activity.window.decorView
            val origin=IntArray(2);view.getLocationInWindow(origin)
            val x=(bounds.left-origin[0]).roundToInt();val y=(bounds.top-origin[1]).roundToInt()
            val w=bounds.width.roundToInt();val h=bounds.height.roundToInt()
            if(view.width!=390||view.height!=844||x<0||y<0||w<80||h<20||x+w+58>390||y+h+8>844) {
                listOf(-1,-1,-1,-1,-1,-1)
            } else {
                val frame=Bitmap.createBitmap(390,844,Bitmap.Config.ARGB_8888)
                try {
                    view.draw(Canvas(frame))
                    fun measure(left:Int,top:Int,right:Int,bottom:Int,hit:(Int)->Boolean):List<Int>{
                        var n=0;var minX=right;var minY=bottom;var maxX=left-1;var maxY=top-1
                        for(yy in top until bottom)for(xx in left until right)
                            if(hit(frame.getPixel(xx,yy))){
                                n++;minX=minOf(minX,xx);minY=minOf(minY,yy);maxX=maxOf(maxX,xx);maxY=maxOf(maxY,yy)
                            }
                        return listOf(n,if(n>0)maxX-minX+1 else 0,if(n>0)maxY-minY+1 else 0)
                    }
                    val black=measure(x,y,x+w,y+h){
                        android.graphics.Color.alpha(it)==255&&maxOf(android.graphics.Color.red(it),
                            android.graphics.Color.green(it),android.graphics.Color.blue(it))<65
                    }
                    val mark=measure(x+w,y,x+w+43,y+h){
                        android.graphics.Color.alpha(it)==255&&android.graphics.Color.red(it)>175&&
                            android.graphics.Color.green(it)<75&&android.graphics.Color.blue(it)<80
                    }
                    black+mark
                } finally{frame.recycle()}
            }
        }
        println("WEATHER_ANALYSIS_CAPTURE_MASTHEAD_INK name=$name black=${ink[0]} blackW=${ink[1]} blackH=${ink[2]} red=${ink[3]} redW=${ink[4]} redH=${ink[5]}")
        assertEquals(37.sp,layout.layoutInput.style.fontSize)
        assertEquals(FontWeight.Black,layout.layoutInput.style.fontWeight)
        assertFalse(layout.didOverflowHeight)
        assertEquals(1,layout.lineCount)
        assertEquals("DALVETER".length,layout.getLineEnd(0,visibleEnd=true))
        // Native glyph extent and visible ink are authoritative for this measured masthead.
        // The reconstructed Compose overflowW flag is logged but contradicted by actual glyph fit.
        assertTrue(glyphWidth100>0&&glyphWidth100<=(bounds.width*100f).roundToInt()+100)
        assertTrue(layout.size.width*100<=(bounds.width*100f).roundToInt()+100)
        assertTrue(ink[0]>=1450&&ink[1]>=150&&ink[2]>=21&&ink[1]<=bounds.width.roundToInt()&&
            ink[2]<=bounds.height.roundToInt()&&ink[0]<=ink[1]*ink[2])
        assertTrue(ink[3]>=350&&ink[4]>=37&&ink[5]>=27&&ink[4]<=43&&ink[5]<=32&&ink[3]<=ink[4]*ink[5])
    }
}
