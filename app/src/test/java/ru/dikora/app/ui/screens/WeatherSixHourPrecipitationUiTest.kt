package ru.dikora.app.ui.screens

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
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

/** Actual WeatherScreen with fixed synthetic read-only forecast, no provider or coordinates. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherSixHourPrecipitationUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val now=1_700_000_000_000L
    private val hour=3_600_000L
    private val name="Синтетическое место"
    private val source="Тестовый кэш · не реальный прогноз"
    private val writes=AtomicInteger()
    private val requests=AtomicInteger()
    private val mapActions=AtomicInteger()
    private val backs=AtomicInteger()

    @Test fun sixHourOnlyKeepsItsOwnIntervalInNowPreviewAndHourlyCards() {
        val point=WeatherForecastPoint(now, precipitationNext6hMm=1.25)
        render(point)
        assertNull(point.precipitationMm)
        assertNull(point.precipitationProbabilityPercent)
        assertNull(point.temperatureC)
        val full="Осадки за следующие 6 часов: 1,25 мм"
        val previewTag=hasTestTag("weather-swiss-now-hour-0")
        val previewAncestor=hasAnyAncestor(previewTag)
        val detail=visibleIfPresent(hasText(full) and !previewAncestor)
        val preview=visibleIfPresent((hasText("6 ч: 1,25 мм") or hasText(full)) and previewAncestor)
        assertNoInventedValues()
        openHourly()
        val hourly=visibleIfPresent(hasText(full))
        val truthfulEmpty=!present(hasText("Источник не предоставил значений для этой точки времени."))
        assertNoInventedValues()
        assertNoEffects()
        println("WEATHER_SIX_HOUR_ONLY detail=$detail preview=$preview hourly=$hourly truthfulEmpty=$truthfulEmpty writes=0 requests=0 mapActions=0")
        assertTrue("WEATHER_SIX_HOUR_INTERVAL_REQUIRED detail=$detail preview=$preview hourly=$hourly truthfulEmpty=$truthfulEmpty",
            detail&&preview&&hourly&&truthfulEmpty)
    }

    @Test fun legacyOneHourRainKeepsExistingValueAndNoSixHourValueAppears() {
        render(WeatherForecastPoint(now, temperatureC=4.0, precipitationMm=2.0))
        assertTrue(visibleIfPresent(hasText("Осадки: 2 мм")))
        assertTrue(visibleIfPresent(hasText("4 °C") and hasAnyAncestor(hasTestTag("weather-swiss-now-hour-0"))))
        assertNoSixHourValues()
        openHourly()
        assertTrue(visibleIfPresent(hasText("Осадки: 2 мм")))
        assertNoSixHourValues()
        assertNoEffects()
        println("WEATHER_SIX_HOUR_LEGACY_CONTROL_OK writes=0 requests=0 mapActions=0")
    }

    private fun render(point:WeatherForecastPoint) {
        assertNoEffects()
        val location=WeatherLocation(id="synthetic-six-hour",name=name,lastUsedAt=now)
        val forecast=WeatherForecast(location.id,now-hour,now+6*hour,source,
            "Фиксированные тестовые значения · без сети",hourly=listOf(point))
        assertNull(location.latitude);assertNull(location.longitude)
        assertTrue(forecastCacheUsable(forecast,now))
        assertEquals(point,forecast.nearbySample(now)?.point)
        val snapshot=WeatherSnapshot(locations=listOf(location),forecasts=listOf(forecast))
        val storage=object:WeatherStorage{
            override fun load()=WeatherLoadResult.Success(snapshot.locations,snapshot.observations,snapshot.forecasts)
            override fun update(transform:(WeatherSnapshot)->WeatherSnapshot):WeatherWriteResult{
                writes.incrementAndGet();error("Read-only fixture")
            }
        }
        val provider=object:WeatherForecastProvider{
            override suspend fun fetch(location:WeatherLocation):WeatherForecastResult {
                requests.incrementAndGet();error("No provider requests")
            }
        }
        val context=ApplicationProvider.getApplicationContext<Context>()
        val repository=WeatherRepository(storage,WeatherPhotoStore(context),provider){now}
        assertEquals(forecast,repository.cachedForecast(location.id))
        compose.setContent {
            DikoraAppearanceTheme(darkTheme=false,appearance=AppearanceSettings(basePalette=AppearanceBasePalette.SWISS,
                glassMode=AppearanceGlassMode.OFF,glassIntensity=0,motion=AppearanceMotion.OFF)) {
                CompositionLocalProvider(LocalDalveterVisualGrammar provides DalveterVisualGrammar.SWISS) {
                    Box(Modifier.fillMaxSize()){
                        WeatherScreen(repository,emptyList(),null,emptyList(),emptyList(),
                            onOpenMapPlace={mapActions.incrementAndGet();error("No map action")},
                            onBack={backs.incrementAndGet();error("No back action")})
                    }
                }
            }
        }
        compose.waitUntil(20_000){present(hasText(WeatherDataStatus.CURRENT.label))}
        compose.onNodeWithText(WeatherDataStatus.CURRENT.label).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Источник: $source",substring=true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Ближайший почасовой прогноз").performScrollTo().assertIsDisplayed()
        assertNoEffects()
    }

    private fun openHourly() {
        compose.onNodeWithTag("dv_weather_hourly").performScrollTo().assertIsDisplayed().performClick().assertIsSelected()
        compose.onNodeWithText("Почасовая погода").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(WeatherDataStatus.CURRENT.label).performScrollTo().assertIsDisplayed()
    }

    private fun present(m:SemanticsMatcher)=compose.onAllNodes(m).fetchSemanticsNodes().isNotEmpty()

    private fun visibleIfPresent(m:SemanticsMatcher):Boolean {
        compose.waitForIdle()
        if(!present(m))return false
        compose.onNode(m).performScrollTo().assertIsDisplayed()
        return true
    }

    private fun assertNoInventedValues() {
        compose.onNodeWithText("Осадки:",substring=true).assertDoesNotExist()
        compose.onNodeWithText("Вероятность осадков:",substring=true).assertDoesNotExist()
        compose.onNodeWithText("0 мм").assertDoesNotExist()
        compose.onNodeWithText("0 °C").assertDoesNotExist()
        compose.onNodeWithText("Для выбранного периода нет значений от источника.").assertDoesNotExist()
    }
    private fun assertNoSixHourValues(){
        compose.onNodeWithText("Осадки за следующие 6 часов:",substring=true).assertDoesNotExist()
        compose.onNodeWithText("6 ч:",substring=true).assertDoesNotExist()
    }
    private fun assertNoEffects() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        assertTrue(context.javaClass==Application::class.java&&context===RuntimeEnvironment.getApplication())
        assertNull(LocalStore(context).homeRegionId)
        assertFalse(context.getSharedPreferences("dikora_local",Context.MODE_PRIVATE).contains("home_region_id_v1"))
        assertFalse(context.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME,Context.MODE_PRIVATE).contains("weather_v1"))
        assertFalse(context.getSharedPreferences("dalveter_met_city_pilot",Context.MODE_PRIVATE).contains("weather_v1"))
        assertEquals(0,writes.get());assertEquals(0,requests.get());assertEquals(0,mapActions.get());assertEquals(0,backs.get())
    }
}
