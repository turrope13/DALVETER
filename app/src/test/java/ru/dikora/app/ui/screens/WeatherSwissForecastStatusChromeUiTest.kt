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

/** Actual cached WeatherScreen, test-only native pixels in memory.
 * No screenshots exported, provider invoked, coordinates fabricated, or writes.
 * Canonical light 390/100 is RED until the same current status chrome used
 * in NOW is also used in FORECAST/HOURLY. 320/200 is intentional legacy fallback.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherSwissForecastStatusChromeUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val now=1_700_000_000_000L
    private val hour=3_600_000L
    private val source="Тестовый кэш · не реальный прогноз"
    private val attribution="Фиксированные тестовые значения · без сети"
    private val readError="Синтетическая ошибка чтения WEATHER"
    private val writes=AtomicInteger()
    private val requests=AtomicInteger()
    private val mapActions=AtomicInteger()
    private val backs=AtomicInteger()
    private val permissions=arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.INTERNET)
    private var fallbackCurrent=0
    private var fallbackStale=0
    private var actualWidth=0
    private var actualHeight=0
    private var actualFont=0f
    private val base=AppearanceSettings(basePalette=AppearanceBasePalette.SWISS,glassMode=AppearanceGlassMode.OFF,
        glassIntensity=0,motion=AppearanceMotion.OFF)
    private val routes=listOf("forecast" to "Прогноз","hourly" to "Почасовая погода")
    private val white=Color.White.toArgb()
    private val hairline=Color(0xFFD8D9DA).toArgb()

    @Test fun canonicalCurrentForecastAndHourlyMatchNowWhiteHairline() {
        render()
        compose.onNodeWithTag("weather-swiss-canonical-shell").assertExists()
        val nowPanel=measure("now",WeatherDataStatus.CURRENT,white)
        assertTrue("Existing NOW white/hairline control",nowPanel.fill>=10&&nowPanel.border>=5)
        println("WEATHER_STATUS_NOW_CONTROL_OK fill=${nowPanel.fill} border=${nowPanel.border} truth=1")
        var whites=0;var borders=0
        for((section,title) in routes){
            open(section,title)
            val actual=measure(section,WeatherDataStatus.CURRENT,white)
            if(actual.fill>=10)whites++
            if(actual.border>=5)borders++
        }
        noEffects()
        println("WEATHER_STATUS_CANONICAL_REQUIRED routes=2 white=$whites hairline=$borders now=1 truth=2 writes=0 requests=0 mapActions=0")
        assertTrue("WEATHER_STATUS_CANONICAL_REQUIRED white=$whites hairline=$borders",whites==2&&borders==2)
    }

    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun largeTextUsesExistingFallbackAndCompleteReadings() = fallback("large",base,false,320,760,2f)

    @Test fun darkUsesExistingStatusColorAndReadings() = fallback("dark",base,true,390,844,1f)
    @Test fun customAccentUsesExistingStatusColorAndReadings() = fallback("custom",base.copy(accentHex="#336699"),false,390,844,1f)
    @Test fun legacyPaletteUsesExistingStatusColorAndReadings() = fallback("legacy",base.copy(basePalette=AppearanceBasePalette.NEUTRAL),false,390,844,1f)

    @Test fun staleRetainsExistingWarningAndNotCurrent() {
        render(stale=true)
        compose.onNodeWithTag("weather-swiss-canonical-shell").assertExists()
        for((section,title) in routes){
            open(section,title)
            val actual=measure(section,WeatherDataStatus.STALE,fallbackStale)
            assertTrue("Existing stale surface",actual.fill>=10)
            compose.onNodeWithText(WeatherDataStatus.CURRENT.label).assertDoesNotExist()
        }
        noEffects()
        println("WEATHER_STATUS_CONTROL_OK case=stale routes=2 truth=1 writes=0 requests=0 mapActions=0")
    }

    @Test fun readErrorRemainsTruthfulOnBothRoutes() {
        render(readFailure=true)
        for((section,_) in routes){
            val node=compose.onNodeWithTag("dv_weather_$section").performScrollTo().assertIsDisplayed()
                .assertIsEnabled().assertHasClickAction().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            node.performClick().assertIsSelected()
            await(hasText(readError)).assertIsDisplayed()
            compose.onNodeWithText(WeatherDataStatus.CURRENT.label).assertDoesNotExist()
            compose.onNodeWithText("4 °C").assertDoesNotExist()
        }
        noEffects()
        println("WEATHER_STATUS_CONTROL_OK case=readError routes=2 truth=1 writes=0 requests=0 mapActions=0")
    }

    private fun fallback(case:String,appearance:AppearanceSettings,dark:Boolean,width:Int,height:Int,font:Float){
        render(appearance,dark,width,height,font)
        compose.onNodeWithTag("weather-swiss-canonical-shell").assertDoesNotExist()
        for((section,title) in routes){
            open(section,title)
            val actual=measure(section,WeatherDataStatus.CURRENT,fallbackCurrent)
            assertTrue("Existing fallback status fill",actual.fill>=10)
        }
        noEffects()
        println("WEATHER_STATUS_CONTROL_OK case=$case routes=2 truth=1 writes=0 requests=0 mapActions=0")
    }

    private fun open(section:String,title:String){
        compose.onNodeWithTag("dv_weather_$section").performScrollTo().assertIsDisplayed().assertIsEnabled()
            .assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick().assertIsSelected()
        val heading=hasText(title) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
        compose.waitUntil(20_000){compose.onAllNodes(heading,useUnmergedTree=true).fetchSemanticsNodes().size==1}
        compose.onNode(heading,useUnmergedTree=true).performScrollTo().assertIsDisplayed()
    }

    private data class Pixels(val fill:Int,val border:Int)
    private fun measure(section:String,status:WeatherDataStatus,expectedFill:Int):Pixels {
        val headline=await(hasText(status.label)).performScrollTo().assertIsDisplayed()
        assertComplete(status.label)
        val detail=await(hasText("Источник: $source",substring=true)).performScrollTo().assertIsDisplayed()
        val label=detail.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].single().text
        assertTrue(label.contains("Локальный кэш"));assertTrue(label.contains("Источник: $source"))
        assertTrue(label.contains("получено"));assertTrue(label.contains(attribution))
        if(status==WeatherDataStatus.CURRENT)assertTrue(label.contains("действует до"))
        assertComplete(label)
        val b=detail.fetchSemanticsNode().boundsInWindow
        val top=headline.fetchSemanticsNode().boundsInWindow.top
        assertTrue(b.top>=top&&b.height>=12f)
        // StatusCard has exact 15dp content padding and fills the symmetric route gutter.
        // Sample only the two vertical edge interiors, safely away from text/icons/corners.
        val result=compose.runOnIdle {
            val view=compose.activity.window.decorView
            assertEquals(actualWidth,view.width);assertEquals(actualHeight,view.height)
            val orig=IntArray(2);view.getLocationInWindow(orig)
            val left=(b.left-orig[0]-15f).roundToInt();val right=view.width-left-1
            assertTrue(left in 12..24 && right>left+100)
            val y0=(b.top-orig[1]).roundToInt();val y1=(b.bottom-orig[1]).roundToInt()
            val ys=listOf(y0+(y1-y0)/4,(y0+y1)/2,y1-(y1-y0)/4)
            assertTrue(ys.all{it in 0 until view.height})
            val bitmap=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                fun matches(actual:Int,expected:Int):Boolean =
                    android.graphics.Color.alpha(actual)==255&&maxOf(abs(android.graphics.Color.red(actual)-android.graphics.Color.red(expected)),
                        abs(android.graphics.Color.green(actual)-android.graphics.Color.green(expected)),abs(android.graphics.Color.blue(actual)-android.graphics.Color.blue(expected)))<=4
                val fill=ys.sumOf{y->listOf(left+5,left+8,right-5,right-8).count{x->matches(bitmap.getPixel(x,y),expectedFill)}}
                val border=ys.sumOf{y->listOf(left,right).count{x->matches(bitmap.getPixel(x,y),hairline)}}
                Pixels(fill,border)
            }finally{bitmap.recycle()}
        }
        println("WEATHER_STATUS_NATIVE section=$section status=${status.name} width=$actualWidth font100=${(actualFont*100).roundToInt()} fill=${result.fill}/12 hairline=${result.border}/6")
        noEffects()
        return result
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

    private fun render(appearance:AppearanceSettings=base,dark:Boolean=false,width:Int=390,height:Int=844,font:Float=1f,stale:Boolean=false,readFailure:Boolean=false){
        shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(*permissions)
        noEffects()
        val location=WeatherLocation(id="synthetic-current-cache",name="Синтетическое место",lastUsedAt=now)
        val current=WeatherForecastPoint(now,temperatureC=4.0,precipitationNext6hMm=1.25)
        val forecast=WeatherForecast(location.id,now-hour,if(stale) now-1 else now+6*hour,source,attribution,
            current=current,hourly=listOf(current,WeatherForecastPoint(now+hour,temperatureC=5.0)),
            daily=listOf(WeatherForecastPoint(now+24*hour,temperatureC=3.0)))
        assertNull(location.latitude);assertNull(location.longitude)
        assertTrue(forecastCacheUsable(forecast,now))
        assertEquals(if(stale) WeatherDataStatus.STALE else WeatherDataStatus.CURRENT,forecast.status(now))
        val storage=object:WeatherStorage{
            override fun load():WeatherLoadResult=if(readFailure) WeatherLoadResult.Failure(readError)
                else WeatherLoadResult.Success(listOf(location),emptyList(),listOf(forecast))
            override fun update(transform:(WeatherSnapshot)->WeatherSnapshot):WeatherWriteResult{
                writes.incrementAndGet();error("Fixture must never write")
            }
        }
        val provider=object:WeatherForecastProvider{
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
                    fallbackCurrent=colors.secondaryContainer.toArgb();fallbackStale=colors.tertiaryContainer.toArgb()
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
        if(readFailure)await(hasText(readError)).assertIsDisplayed()
        else await(hasText(if(stale) WeatherDataStatus.STALE.label else WeatherDataStatus.CURRENT.label)).performScrollTo().assertIsDisplayed()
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
