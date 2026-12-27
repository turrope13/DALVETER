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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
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

/** Real mounted WeatherScreen native in-memory evidence. Synthetic cache only.
 * One terminal visual expectation; data, labels, gap and fallback controls stay independent.
 * Never exports screenshots or requests real weather. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherSwissAnalysisPanelChromeUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val now=1_700_000_000_000L
    private val hour=3_600_000L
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

    @Test fun canonicalChartAndEmptyWindUseWhiteHairlineWithoutInventingValues() {
        render()
        compose.onNodeWithTag("weather-swiss-canonical-shell").assertExists()
        var whites=0;var borders=0
        for((section,title) in routes){
            open(section,title)
            val actual=measurePanels("canonical",section,white,hairline)
            for(p in actual){if(p.fill>=10)whites++;if(p.border>=5)borders++}
        }
        noEffects()
        println("WEATHER_ANALYSIS_CANONICAL_REQUIRED panels=4 white=$whites hairline=$borders routes=2 truth=2 gaps=2 writes=0 requests=0 mapActions=0")
        assertTrue("WEATHER_ANALYSIS_CANONICAL_REQUIRED white=$whites hairline=$borders",whites==4&&borders==4)
    }

    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun largeTextUsesExistingAnalysisPanelsAndCompleteReadings() = fallback("large",base,false,320,760,2f)

    @Test fun darkUsesExistingAnalysisPanelsAndCompleteReadings() = fallback("dark",base,true,390,844,1f)
    @Test fun customAccentUsesExistingAnalysisPanelsAndCompleteReadings() = fallback("custom",base.copy(accentHex="#336699"),false,390,844,1f)
    @Test fun legacyPaletteUsesExistingAnalysisPanelsAndCompleteReadings() = fallback("legacy",base.copy(basePalette=AppearanceBasePalette.NEUTRAL),false,390,844,1f)

    @Test fun actualWindStillHasDirectionSpeedGustAndChartGap() {
        render(realWind=true)
        for((section,title) in routes){
            open(section,title)
            assertChart(section,"wind")
            assertComplete("Ветер с В (90°), ${"%.1f".format(3.5)} м/с, порывы до ${"%.1f".format(7.5)} м/с")
            assertComplete("Стрелка — направление движения; румб — откуда дует.")
            assertComplete("Ветер: 3.5 м/с · 90°")
            assertComplete("Порывы: 7.5 м/с")
            compose.onNodeWithText(missingWind).assertDoesNotExist()
            compose.onNodeWithText("0 °C").assertDoesNotExist()
        }
        noEffects()
        println("WEATHER_ANALYSIS_CONTROL_OK case=wind routes=2 truth=1 gaps=2 writes=0 requests=0 mapActions=0")
    }

    @Test fun noSourceNeverCreatesChartOrWindReadings() {
        render(empty=true)
        for((section,title) in routes){
            open(section,title)
            await(hasText("Иллюстрация · не прогноз")).performScrollTo().assertIsDisplayed()
            compose.onAllNodes(hasContentDescription("График температуры:",substring=true),useUnmergedTree=true).assertCountEquals(0)
            compose.onNodeWithText(missingWind).assertDoesNotExist()
            compose.onNodeWithText("Ветер",substring=false).assertDoesNotExist()
            compose.onNodeWithText("0 °C").assertDoesNotExist()
            compose.onAllNodesWithTag("weather-swiss-real-point",useUnmergedTree=true).assertCountEquals(0)
        }
        noEffects()
        println("WEATHER_ANALYSIS_CONTROL_OK case=noSource routes=2 truth=1 gaps=0 writes=0 requests=0 mapActions=0")
    }

    private fun fallback(case:String,appearance:AppearanceSettings,dark:Boolean,width:Int,height:Int,font:Float){
        render(appearance,dark,width,height,font)
        compose.onNodeWithTag("weather-swiss-canonical-shell").assertDoesNotExist()
        for((section,title) in routes){
            open(section,title)
            val actual=measurePanels(case,section,fallbackFill,fallbackRim)
            assertTrue("Existing $case $section shell fill and rim",actual.all{it.fill>=10&&it.border>=2})
        }
        noEffects()
        println("WEATHER_ANALYSIS_CONTROL_OK case=$case routes=2 truth=1 gaps=2 writes=0 requests=0 mapActions=0")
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
                    Box(Modifier.fillMaxSize().background(colors.background)){
                        WeatherScreen(repository,emptyList(),null,emptyList(),emptyList(),
                            onOpenMapPlace={mapActions.incrementAndGet();error("No map action")},
                            onBack={backs.incrementAndGet();error("No back action")})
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
}
