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
class WeatherSwissCurrentFixtureCaptureTest {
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

    @Test fun actualEmptyCurrentGuest() {
        render(false)
        val pilot=metCityPilotEnabled()
        println("WEATHER_NOW_EMPTY_PHASE pilot=$pilot initial=true")
        await(hasText("Выбрать место")).performScrollTo().assertIsDisplayed()
        println("WEATHER_NOW_EMPTY_PHASE choosePlace=true")
        if(pilot) {
            // The exact debug acceptancepilot branch deliberately exits before any
            // provider when a guest has no home region. It does NOT show the generic
            // disconnected status in NOW; the ordinary forecast tab still does.
            await(hasText("Выбери регион в настройках.")).performScrollTo().assertIsDisplayed()
            assertNoEffects()
            compose.onNodeWithTag("dv_weather_forecast").performScrollTo().assertIsDisplayed()
                .assertIsEnabled().performClick().assertIsSelected()
            await(hasText(WeatherDataStatus.NOT_CONFIGURED.label)).performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("dv_weather_now").performScrollTo().assertIsDisplayed()
                .assertIsEnabled().performClick().assertIsSelected()
            await(hasText("Выбери регион в настройках.")).performScrollTo().assertIsDisplayed()
            println("WEATHER_NOW_EMPTY_STATUS_OK pilot=true regionAbsent=true ordinaryDisconnected=true")
        } else {
            await(hasText(WeatherDataStatus.NOT_CONFIGURED.label)).performScrollTo().assertIsDisplayed()
            println("WEATHER_NOW_EMPTY_STATUS_OK pilot=false ordinaryDisconnected=true")
        }
        compose.onNodeWithTag("dv_weather_now").assertIsSelected()
        compose.onNodeWithText(WeatherDataStatus.CURRENT.label).assertDoesNotExist()
        compose.onNodeWithText("4 °C").assertDoesNotExist()
        compose.onNodeWithText("Проверить обновление прогноза").assertDoesNotExist()
        compose.onNodeWithText("Получить прогноз").assertDoesNotExist()
        compose.onNodeWithTag("dv_weather_v2_forecast_photo",useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithText(banner).assertDoesNotExist()
        assertNoEffects()
        capture("swiss-weather-now-empty")
        assertNoEffects()
        println("WEATHER_NOW_CAPTURE_EMPTY_OK writes=0 requests=0 mapActions=0 noHomeRegion=true")
    }

    @Test fun actualCurrentWithExplicitSyntheticReadOnlyCache() {
        render(true)
        await(hasText(syntheticName)).performScrollTo().assertIsDisplayed()
        await(hasText(WeatherDataStatus.CURRENT.label)).performScrollTo().assertIsDisplayed()
        val source=await(hasText("Источник: $syntheticSource",substring=true))
        source.performScrollTo().assertIsDisplayed()
        await(hasText("Расчёт на указанное время")).performScrollTo().assertIsDisplayed()
        val temp=await(hasText("4 °C")).performScrollTo().assertIsDisplayed()
        source.assertIsDisplayed()
        assertUnclipped(source);assertUnclipped(temp)
        compose.onNodeWithTag("dv_weather_now").assertIsSelected()
        compose.onNodeWithText(banner).assertIsDisplayed()
        compose.onNodeWithText("Последние сохранённые значения · не текущая погода").assertDoesNotExist()
        compose.onNodeWithTag("dv_weather_v2_forecast_photo",useUnmergedTree=true).assertDoesNotExist()
        assertNoEffects()
        capture("swiss-weather-now-synthetic-source")
        val metricLabels=listOf("Ветер: 3 м/с","Влажность: 72%","Давление: 1003 гПа","Облачность: 60%")
        // Deliberately move the actual vertical content, even if all four metrics
        // happened to fit already. This is a distinct details view, not a duplicate.
        val scroll=compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and
            hasAnyDescendant(hasText(metricLabels.last())))
        val axis=scroll.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        val before=compose.runOnIdle{axis.value()}
        scroll.performSemanticsAction(SemanticsActions.ScrollBy){assertTrue(it(0f,120f))}
        compose.waitForIdle()
        assertTrue("Actual details viewport moved",compose.runOnIdle{axis.value()>before})
        await(hasText(metricLabels.last())).performScrollTo().assertIsDisplayed()
        for(label in metricLabels) {
            val node=compose.onNodeWithText(label).assertIsDisplayed()
            assertUnclipped(node)
        }
        compose.onNodeWithText(banner).assertIsDisplayed()
        compose.onNodeWithText("Облачно с прояснениями").assertDoesNotExist() // Not a modeled source field.
        compose.onNodeWithText("Получить прогноз").assertDoesNotExist()
        assertNoEffects()
        capture("swiss-weather-now-synthetic-metrics")
        assertNoEffects()
        println("WEATHER_NOW_CAPTURE_SYNTHETIC_OK source=true current=true metrics=4 banner=true writes=0 requests=0 mapActions=0 noHomeRegion=true")
    }

    private fun render(seed:Boolean) {
        assertNoEffects()
        val location=WeatherLocation(id="synthetic-current-cache",name=syntheticName,lastUsedAt=now)
        val current=WeatherForecastPoint(now,temperatureC=4.0,windSpeedMps=3.0,humidityPercent=72,
            pressureHpa=1003.0,cloudCoverPercent=60)
        val forecast=WeatherForecast(location.id,now-hour,now+6*hour,syntheticSource,
            "Фиксированные тестовые значения · без сети",
            current=current,
            hourly=listOf(4.0,5.0,2.0,0.0,-2.0).mapIndexed{i,t->WeatherForecastPoint(now+i*3*hour,temperatureC=t)},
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

    private fun capture(name:String) {
        check(name in setOf("swiss-weather-now-empty","swiss-weather-now-synthetic-source","swiss-weather-now-synthetic-metrics"))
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
    }
}
