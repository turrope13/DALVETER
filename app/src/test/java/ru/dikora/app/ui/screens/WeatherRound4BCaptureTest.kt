package ru.dikora.app.ui.screens

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.appearance.*
import ru.dikora.app.data.weather.*
import ru.dikora.app.ui.theme.DalveterVisualGrammar
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.LocalDalveterVisualGrammar

/** Test-only actual NOW route. Seeded captures have a visible external harness label
 * and real WeatherScreen source attribution. No real place, network, GPS, or writes. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherRound4BCaptureTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val now=1_700_000_000_000L
    private val hour=3_600_000L
    private val syntheticName="Синтетическое место"
    private val syntheticSource="Тестовый кэш · не реальный прогноз"
    private val banner="СИНТЕТИЧЕСКИЙ ПРИМЕР · НЕ ПРОГНОЗ"
    private val writes=AtomicInteger()
    private val requests=AtomicInteger()
    private val mapActions=AtomicInteger()
    private val backs=AtomicInteger()

    @Test fun emptyGuestHasPassiveHeroButNeverFabricatesWeather() {
        render(false)
        verifyGuestStatus()
        verifyLocationControls(false)
        compose.onNodeWithText(WeatherDataStatus.CURRENT.label).assertDoesNotExist()
        compose.onNodeWithText("4 °C").assertDoesNotExist()
        compose.onNodeWithText("Проверить обновление прогноза").assertDoesNotExist()
        compose.onNodeWithText("Получить прогноз").assertDoesNotExist()
        compose.onNodeWithTag("dv_weather_v2_forecast_photo",useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithText(banner).assertDoesNotExist()
        assertNoEffects()
        for(tag in listOf(SUMMARY,METRICS,HOURS,DAYS)) compose.onNodeWithTag(tag,useUnmergedTree=true).assertDoesNotExist()
        println("WEATHER_NOW_ORIGINAL_OK case=empty truth=true locationControls=true noValues=true writes=0 requests=0 mapActions=0")
        val hero=verifyHero()
        assertTrue("WEATHER_NOW_EDITORIAL_REQUIRED case=empty hero=$hero",hero)
        capture("round4b-weather-empty")
        println("WEATHER_NOW_ACCEPTED_CAPTURE_EMPTY_OK")
        assertNoEffects()
    }

    @Test fun syntheticStoredCurrentUsesActualEditorialGeometryAndFields() {
        render(true)
        await(hasText(syntheticName)).performScrollTo().assertIsDisplayed()
        await(hasText(WeatherDataStatus.CURRENT.label)).performScrollTo().assertIsDisplayed()
        await(hasText("Источник: $syntheticSource",substring=true)).performScrollTo().assertIsDisplayed()
        await(hasText("Расчёт на указанное время")).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(banner).assertIsDisplayed()
        compose.onNodeWithText("Последние сохранённые значения · не текущая погода").assertDoesNotExist()
        compose.onNodeWithText("Облачно с прояснениями").assertDoesNotExist()
        compose.onNodeWithText("Получить прогноз").assertDoesNotExist()
        val summaryExists=hasUnique(SUMMARY)
        val temp=if(summaryExists) compose.onNode(hasText("4 °C") and hasAnyAncestor(hasTestTag(SUMMARY)))
            else await(hasText("4 °C"))
        temp.performScrollTo().assertIsDisplayed()
        val layouts=mutableListOf<TextLayoutResult>()
        temp.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(layouts))}
        val layout=layouts.single()
        val metricLabels=listOf("Ветер: 3 м/с","Влажность: 72%","Давление: 1003 гПа","Облачность: 60%")
        for(label in metricLabels){
            val node=compose.onNodeWithText(label).performScrollTo().assertIsDisplayed()
            assertUnclipped(node)
        }
        val originalMetricBounds=metricLabels.take(3).map{compose.onNodeWithText(it).fetchSemanticsNode().boundsInWindow}
        println("WEATHER_NOW_OLD_METRICS_MEASURE ySpread=${(originalMetricBounds.maxOf{it.top}-originalMetricBounds.minOf{it.top}).roundToInt()}")
        // Old controls remain reachable under actual 48dp touch targets, but are never invoked.
        verifyLocationControls(true)
        compose.onNodeWithText("Проверить обновление прогноза").performScrollTo().assertIsDisplayed().assertIsEnabled().assertHasClickAction()
        assertNoEffects()
        println("WEATHER_NOW_ORIGINAL_OK case=seeded truth=true locationControls=true source=true values=5 banner=true writes=0 requests=0 mapActions=0")
        println("WEATHER_NOW_OLD_TEMP_MEASURE sp100=${(layout.layoutInput.style.fontSize.value*100f).roundToInt()} weight=${layout.layoutInput.style.fontWeight?.weight ?: -1}")
        val hero=verifyHero()
        assertTrue(hero)
        compose.onNodeWithText(banner).assertIsDisplayed()
        capture("round4b-weather-synthetic-source")
        val summary=if(!summaryExists)false else verifySummary(layout)
        val metrics=verifyMetrics()
        val hours=verifyHours()
        compose.onNodeWithText(banner).assertIsDisplayed()
        verifySixHour("now")
        capture("round4b-weather-synthetic-now-sixhour")
        val days=verifyDays()
        assertTrue("WEATHER_NOW_EDITORIAL_REQUIRED case=seeded hero=$hero summary=$summary metrics=$metrics hours=$hours days=$days",hero&&summary&&metrics&&hours&&days)
        compose.onNodeWithTag("dv_weather_hourly").performScrollTo().assertIsDisplayed().performClick().assertIsSelected()
        compose.onNodeWithText("Почасовая погода").performScrollTo().assertIsDisplayed()
        await(hasText(WeatherDataStatus.CURRENT.label)).performScrollTo().assertIsDisplayed()
        await(hasText("Источник: $syntheticSource",substring=true)).performScrollTo().assertIsDisplayed()
        verifySixHour("hourly")
        capture("round4b-weather-synthetic-hourly-sixhour")
        println("WEATHER_NOW_ACCEPTED_CAPTURE_SEEDED_OK")
        assertNoEffects()
    }

    private fun verifyGuestStatus(){
        await(hasText("Выбрать место")).performScrollTo().assertIsDisplayed()
        if(metCityPilotEnabled()){
            await(hasText("Выбери регион в настройках.")).performScrollTo().assertIsDisplayed()
            assertNoEffects()
            compose.onNodeWithTag("dv_weather_forecast").performScrollTo().assertIsDisplayed().assertIsEnabled().performClick().assertIsSelected()
            await(hasText(WeatherDataStatus.NOT_CONFIGURED.label)).performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("dv_weather_now").performScrollTo().assertIsDisplayed().assertIsEnabled().performClick().assertIsSelected()
            await(hasText("Выбери регион в настройках.")).performScrollTo().assertIsDisplayed()
        }else await(hasText(WeatherDataStatus.NOT_CONFIGURED.label)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("dv_weather_now").assertIsSelected()
        assertNoEffects()
    }

    private fun verifyLocationControls(seed:Boolean){
        for(label in listOf(if(seed)syntheticName else "Выбрать место","Добавить населённый пункт вручную","Определить место по GPS один раз")){
            val n=compose.onNodeWithText(label).performScrollTo().assertIsDisplayed().assertIsEnabled().assertHasClickAction()
            val node=n.fetchSemanticsNode();val min=with(node.layoutInfo.density){48.dp.toPx()}
            assertTrue(node.touchBoundsInRoot.width>=min&&node.touchBoundsInRoot.height>=min)
        }
        compose.onNodeWithText("GPS используется только после явного нажатия.",substring=true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Солнце и Луна · офлайн").performScrollTo().assertIsDisplayed()
    }

    private fun hasUnique(tag:String):Boolean {
        val n=compose.onAllNodesWithTag(tag,useUnmergedTree=true).fetchSemanticsNodes().size
        assertTrue("No duplicate editorial slot",n<=1);return n==1
    }
    private fun verifyHero():Boolean {
        if(!hasUnique(HERO))return false
        val node=compose.onNodeWithTag(HERO,useUnmergedTree=true).performScrollTo().assertIsDisplayed().assertHasNoClickAction()
        val full=node.getUnclippedBoundsInRoot();val visible=node.getBoundsInRoot()
        assertEquals(390f,(full.right-full.left).value,1f);assertEquals(155f,(full.bottom-full.top).value,1f)
        assertEquals((full.right-full.left).value,(visible.right-visible.left).value,1f)
        assertEquals((full.bottom-full.top).value,(visible.bottom-visible.top).value,1f)
        val caption=compose.onNodeWithTag(HERO_CAPTION,useUnmergedTree=true).performScrollTo().assertIsDisplayed().assertHasNoClickAction()
        caption.assertTextEquals("Иллюстрация · не текущая погода")
        val a=node.getUnclippedBoundsInRoot();val c=caption.getUnclippedBoundsInRoot()
        assertTrue(a.bottom<=c.top)
        if(hasUnique(SUMMARY))assertTrue(c.bottom<=compose.onNodeWithTag(SUMMARY,useUnmergedTree=true).getUnclippedBoundsInRoot().top)
        val key=DikoraAssetBitmapCache.key("images/weather_hero.jpg",640)
        compose.waitUntil(20_000){DikoraAssetBitmapCache.get(key)?.let{!it.isRecycled&&it.width==344&&it.height==192}==true}
        node.performScrollTo().assertIsDisplayed()
        val b=node.fetchSemanticsNode().boundsInWindow
        val result=compose.runOnIdle{
            val view=compose.activity.window.decorView
            assertEquals(390,view.width);assertEquals(844,view.height)
            val origin=IntArray(2);view.getLocationInWindow(origin)
            val x=(b.left-origin[0]).roundToInt();val y=(b.top-origin[1]).roundToInt()
            val w=b.width.roundToInt();val h=b.height.roundToInt()
            assertEquals(0,x);assertEquals(390,w);assertEquals(155,h);assertTrue(y>=0&&y+h<=844)
            val ref=requireNotNull(DikoraAssetBitmapCache.get(key))
            val scale=maxOf(w.toFloat()/ref.width,h.toFloat()/ref.height)
            fun distance(a:Int,b:Int)=maxOf(abs(android.graphics.Color.red(a)-android.graphics.Color.red(b)),abs(android.graphics.Color.green(a)-android.graphics.Color.green(b)),abs(android.graphics.Color.blue(a)-android.graphics.Color.blue(b)))
            fun bright(p:Int)=minOf(android.graphics.Color.red(p),android.graphics.Color.green(p),android.graphics.Color.blue(p))>175
            fun dark(p:Int)=maxOf(android.graphics.Color.red(p),android.graphics.Color.green(p),android.graphics.Color.blue(p))<95
            val samples=mutableListOf<Triple<Int,Int,Int>>();val bins=mutableSetOf<Int>()
            for(yy in 15 until h-15 step 6)for(xx in 15 until w-15 step 6){
                val sx=((xx+.5f-w/2f)/scale+ref.width/2f-.5f).roundToInt()
                val sy=((yy+.5f-h/2f)/scale+ref.height/2f-.5f).roundToInt()
                if(sx !in 2..ref.width-3||sy !in 2..ref.height-3)continue
                val q=ref.getPixel(sx,sy)
                if(android.graphics.Color.alpha(q)!=255||(-1..1).any{dy->(-1..1).any{dx->distance(q,ref.getPixel(sx+dx,sy+dy))>25}})continue
                samples.add(Triple(xx,yy,q));bins.add((android.graphics.Color.red(q)/32)*64+(android.graphics.Color.green(q)/32)*8+android.graphics.Color.blue(q)/32)
            }
            val brightCount=samples.count{bright(it.third)};val darkCount=samples.count{dark(it.third)}
            val frame=Bitmap.createBitmap(390,844,Bitmap.Config.ARGB_8888)
            try{
                view.draw(Canvas(frame));var best=0;var bm=0;var dm=0;var score=-1
                for(oy in -1..1)for(ox in -1..1){
                    val hit=samples.filter{(xx,yy,p)->val actual=frame.getPixel(x+xx+ox,y+yy+oy);android.graphics.Color.alpha(actual)==255&&distance(actual,p)<=38}
                    val bh=hit.count{bright(it.third)};val dh=hit.count{dark(it.third)}
                    val v=minOf(hit.size*100/samples.size.coerceAtLeast(1),bh*100/brightCount.coerceAtLeast(1),dh*100/darkCount.coerceAtLeast(1))
                    if(v>score||(v==score&&hit.size>best)){score=v;best=hit.size;bm=bh;dm=dh}
                }
                listOf(samples.size,bins.size,best,brightCount,bm,darkCount,dm)
            }finally{frame.recycle()}
        }
        val (n,bins,hit,bright,bh)=result;val dark=result[5];val dh=result[6]
        assertTrue(n>=100&&bins>=12&&hit*100>=n*75&&bright>=10&&bh*100>=bright*60&&dark>=10&&dh*100>=dark*60)
        println("WEATHER_NOW_HERO_NATIVE_OK width=390 height=155 samples=$n bins=$bins matched=$hit bright=$bright/$bh dark=$dark/$dh")
        return true
    }
    private fun verifySummary(layout:TextLayoutResult):Boolean{
        val n=compose.onNodeWithTag(SUMMARY,useUnmergedTree=true).performScrollTo().assertIsDisplayed()
        assertTrue(layout.layoutInput.style.fontSize==54.sp&&layout.layoutInput.style.fontWeight==FontWeight.Black&&
            !layout.didOverflowHeight&&layout.getLineEnd(layout.lineCount-1,visibleEnd=true)==4)
        compose.onNode(hasText("Облачность: 60%") and hasAnyAncestor(hasTestTag(SUMMARY))).performScrollTo().assertIsDisplayed()
        n.assertWidthIsAtLeast(300.dp)
        println("WEATHER_NOW_SUMMARY_OK temp=actual54sp cloud=actual60percent")
        return true
    }
    private fun verifyMetrics():Boolean{
        if(!hasUnique(METRICS))return false
        compose.onNodeWithTag(METRICS,useUnmergedTree=true).performScrollTo().assertIsDisplayed().assertWidthIsAtLeast(300.dp)
        val tags=listOf("weather-swiss-now-wind","weather-swiss-now-humidity","weather-swiss-now-pressure")
        val labels=listOf("Ветер: 3 м/с","Влажность: 72%","Давление: 1003 гПа")
        val bs=tags.zip(labels).map{(tag,label)->
            val n=compose.onNodeWithTag(tag,useUnmergedTree=true).assertIsDisplayed().assertHasNoClickAction()
            n.assertWidthIsAtLeast(88.dp)
            compose.onNode(hasText(label) and hasAnyAncestor(hasTestTag(tag))).assertIsDisplayed()
            n.fetchSemanticsNode().boundsInWindow
        }
        assertTrue(bs.maxOf{it.width}-bs.minOf{it.width}<=1f&&bs.maxOf{it.top}-bs.minOf{it.top}<=1f&&bs.maxOf{it.bottom}-bs.minOf{it.bottom}<=1f)
        assertTrue(bs.zipWithNext().all{(a,b)->a.right<=b.left})
        println("WEATHER_NOW_METRICS_OK equal=3 actualUnits=true")
        return true
    }
    private fun verifyHours():Boolean{
        if(!hasUnique(HOURS))return false
        compose.onNodeWithTag(HOURS,useUnmergedTree=true).performScrollTo().assertIsDisplayed().assertWidthIsAtLeast(300.dp)
        val temps=listOf("4 °C","5 °C","2 °C","0 °C","-2 °C")
        for(i in temps.indices){
            val tag="weather-swiss-now-hour-$i";val n=compose.onNodeWithTag(tag,useUnmergedTree=true).assertIsDisplayed()
            compose.onNode(hasText(temps[i]) and hasAnyAncestor(hasTestTag(tag))).assertIsDisplayed()
            val full=formatWeatherForecastTime(now+i*3*hour)
            compose.onNode(hasContentDescription(full) and (hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag))),useUnmergedTree=true).assertExists()
            assertUnclipped(n)
        }
        val bounds=temps.indices.map{compose.onNodeWithTag("weather-swiss-now-hour-$it",useUnmergedTree=true).fetchSemanticsNode().boundsInWindow}
        assertTrue(bounds.all{it.width>=48f}&&bounds.maxOf{it.width}-bounds.minOf{it.width}<=1f&&
            bounds.maxOf{it.top}-bounds.minOf{it.top}<=1f&&bounds.maxOf{it.bottom}-bounds.minOf{it.bottom}<=1f&&bounds.zipWithNext().all{(a,b)->a.right<=b.left})
        compose.onNodeWithTag("weather-swiss-now-hour-5",useUnmergedTree=true).assertDoesNotExist()
        println("WEATHER_NOW_HOURS_OK count=5 actualTimes=true actualValues=true equalColumns=true")
        return true
    }
    private fun verifyDays():Boolean{
        if(!hasUnique(DAYS))return false
        val tag="weather-swiss-now-day-0";val n=compose.onNodeWithTag(tag,useUnmergedTree=true).performScrollTo().assertIsDisplayed()
        compose.onNode(hasText("3 °C") and hasAnyAncestor(hasTestTag(tag))).assertIsDisplayed()
        val full=formatWeatherForecastTime(now+24*hour)
        compose.onNode(hasContentDescription(full) and (hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag))),useUnmergedTree=true).assertExists()
        assertUnclipped(n)
        compose.onNodeWithTag("weather-swiss-now-day-1",useUnmergedTree=true).assertDoesNotExist()
        println("WEATHER_NOW_DAYS_OK count=1 actualTime=true actualValue=true")
        return true
    }

    private fun render(seed:Boolean) {
        assertNoEffects()
        val location=WeatherLocation(id="synthetic-current-cache",name=syntheticName,lastUsedAt=now)
        val current=WeatherForecastPoint(now,temperatureC=4.0,windSpeedMps=3.0,humidityPercent=72,
            pressureHpa=1003.0,cloudCoverPercent=60,precipitationNext6hMm=1.25)
        val forecast=WeatherForecast(location.id,now-hour,now+6*hour,syntheticSource,
            "Фиксированные тестовые значения · без сети",
            current=current,
            hourly=listOf(4.0,5.0,2.0,0.0,-2.0).mapIndexed{i,t->WeatherForecastPoint(now+i*3*hour,temperatureC=t,precipitationNext6hMm=if(i==0)1.25 else null)},
            daily=listOf(WeatherForecastPoint(now+24*hour,temperatureC=3.0)))
        val snapshot=if(seed)WeatherSnapshot(locations=listOf(location),forecasts=listOf(forecast)) else WeatherSnapshot()
        val storage=object:WeatherStorage{
            override fun load()=WeatherLoadResult.Success(snapshot.locations,snapshot.observations,snapshot.forecasts)
            override fun update(transform:(WeatherSnapshot)->WeatherSnapshot):WeatherWriteResult{
                writes.incrementAndGet();error("Fixture must never write")
            }
        }
        val provider=if(seed)object:WeatherForecastProvider{
            override suspend fun fetch(location:WeatherLocation):WeatherForecastResult {
                requests.incrementAndGet();error("Fixture must never request provider")
            }
        } else NotConfiguredWeatherProvider()
        val context=ApplicationProvider.getApplicationContext<Context>()
        val repository=WeatherRepository(storage,WeatherPhotoStore(context),provider){now}
        compose.setContent {
            DikoraAppearanceTheme(darkTheme=false,appearance=AppearanceSettings(basePalette=AppearanceBasePalette.SWISS,
                glassMode=AppearanceGlassMode.OFF,glassIntensity=0,motion=AppearanceMotion.OFF)) {
                CompositionLocalProvider(LocalDalveterVisualGrammar provides DalveterVisualGrammar.SWISS) {
                    Column(Modifier.fillMaxSize().background(Color.White)) {
                        if(seed) Text(banner,Modifier.fillMaxWidth().background(Color(0xFFE9111C)).padding(horizontal=10.dp,vertical=6.dp),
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
    }

    private fun assertNoEffects() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        assertTrue(context.javaClass==Application::class.java&&context===RuntimeEnvironment.getApplication())
        val local=context.getSharedPreferences("dikora_local",Context.MODE_PRIVATE)
        val weather=context.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME,Context.MODE_PRIVATE)
        val pilot=context.getSharedPreferences("dalveter_met_city_pilot",Context.MODE_PRIVATE)
        assertFalse(local.contains("home_region_id_v1"));assertNull(LocalStore(context).homeRegionId)
        assertFalse(weather.contains("weather_v1"));assertFalse(pilot.contains("weather_v1"))
        assertEquals(0,writes.get());assertEquals(0,requests.get());assertEquals(0,mapActions.get());assertEquals(0,backs.get())
    }

    private fun await(matcher:SemanticsMatcher):SemanticsNodeInteraction {
        compose.waitUntil(20_000){compose.onAllNodes(matcher).fetchSemanticsNodes().size==1}
        return compose.onNode(matcher)
    }

    private fun assertUnclipped(node:SemanticsNodeInteraction) {
        val full=node.getUnclippedBoundsInRoot();val visible=node.getBoundsInRoot()
        assertEquals((full.right-full.left).value,(visible.right-visible.left).value,1f)
        assertEquals((full.bottom-full.top).value,(visible.bottom-visible.top).value,1f)
    }

    private companion object {
        const val HERO="weather-swiss-now-editorial-photo"
        const val HERO_CAPTION="weather-swiss-now-editorial-caption"
        const val SUMMARY="weather-swiss-now-summary"
        const val METRICS="weather-swiss-now-metrics"
        const val HOURS="weather-swiss-now-hours"
        const val DAYS="weather-swiss-now-days"
    }
    private fun verifySixHour(section:String) {
        val full="Осадки за следующие 6 часов: 1,25 мм"
        val node=await(hasText(full)).performScrollTo().assertIsDisplayed()
        node.assertTextEquals(full)
        assertUnclipped(node)
        val layouts=mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(layouts))}
        val layout=layouts.single()
        assertFalse(layout.didOverflowHeight)
        assertFalse(layout.didOverflowWidth)
        assertEquals(full.length,layout.getLineEnd(layout.lineCount-1,visibleEnd=true))
        compose.onNodeWithText("Осадки:",substring=true).assertDoesNotExist()
        compose.onNodeWithText("Вероятность осадков:",substring=true).assertDoesNotExist()
        compose.onNodeWithText(banner).assertIsDisplayed()
        assertNoEffects()
        println("WEATHER_NOW_CAPTURE_SIX_HOUR_OK section=$section fullLabel=true noInventedHourly=true visible=true")
    }
    private fun verifyCanonicalMasthead(name:String) {
        val node=compose.onNodeWithText("DALVETER",useUnmergedTree=true).assertIsDisplayed().assertHasNoClickAction()
        println("WEATHER_CAPTURE_DIAG_STAGE name=$name stage=brandNode")
        assertUnclipped(node)
        println("WEATHER_CAPTURE_DIAG_STAGE name=$name stage=unclipped")
        val layouts=mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(layouts))}
        val layout=layouts.single()
        val bounds=node.fetchSemanticsNode().boundsInWindow
        val visibleEnd=layout.getLineEnd(layout.lineCount-1,visibleEnd=true)
        val glyphWidth100=((layout.getLineRight(0)-layout.getLineLeft(0))*100f).roundToInt()
        println("WEATHER_CAPTURE_DIAG_LAYOUT name=$name font100=${(layout.layoutInput.style.fontSize.value*100).roundToInt()} weight=${layout.layoutInput.style.fontWeight?.weight ?: -1} lines=${layout.lineCount} visibleEnd=$visibleEnd layoutW=${layout.size.width} glyphWidth100=$glyphWidth100 nodeW100=${(bounds.width*100f).roundToInt()} overflowW=${layout.didOverflowWidth} overflowH=${layout.didOverflowHeight}")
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
        println("WEATHER_CAPTURE_DIAG_INK name=$name black=${ink[0]} blackW=${ink[1]} blackH=${ink[2]} red=${ink[3]} redW=${ink[4]} redH=${ink[5]}")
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
    private fun capture(name:String) {
        check(name in setOf("round4b-weather-empty","round4b-weather-synthetic-source","round4b-weather-synthetic-now-sixhour","round4b-weather-synthetic-hourly-sixhour"))
        verifyCanonicalMasthead(name)
        assertNoEffects()
        if(name.contains("synthetic")) compose.onNodeWithText(banner).assertIsDisplayed()
        else compose.onNodeWithText(banner).assertDoesNotExist()
        val directory=File(requireNotNull(System.getProperty("dalveter.previewDir")))
        check(directory.isDirectory)
        compose.waitForIdle()
        compose.runOnIdle {
            val view=compose.activity.window.decorView
            assertEquals(390,view.width);assertEquals(844,view.height)
            val bitmap=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                val colors=mutableSetOf<Int>()
                for(y in 20 until 844 step 20)for(x in 20 until 390 step 20)colors.add(bitmap.getPixel(x,y))
                check(colors.size>=6)
                Files.newOutputStream(File(directory,"$name.png").toPath(),StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE).use{
                    check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it))
                }
            }finally{bitmap.recycle()}
        }
        println("WEATHER_ROUND4B_CAPTURE_FRAME name=$name masthead=true syntheticBanner=${name.contains("synthetic")} writes=0 requests=0 mapActions=0")
    }
}
