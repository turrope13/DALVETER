package ru.dikora.app.ui.screens

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableLongStateOf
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

/** Actual canonical Swiss screen, default offline provider, fixed in-memory cache and injected clock. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherSwissOfflineSixHourExpiryUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val now=1_700_000_000_000L
    private val fetchedAt=now-3_600_000L
    private val expiresAt=now+60_000L
    private val clock=mutableLongStateOf(now)
    private val source="Синтетический источник · не реальный прогноз"
    private val full="Осадки за следующие 6 часов: 1,25 мм"
    private val writes=AtomicInteger()
    private val mapActions=AtomicInteger()
    private val backs=AtomicInteger()

    @Test fun mountedDefaultOfflineSixHourCacheExpiresWithoutInventingLiveWeather() {
        render()
        await(hasText(WeatherDataStatus.CURRENT.label)).performScrollTo().assertIsDisplayed()
        assertOfflineAndNoInventedAmounts(nowSection=true)
        assertSource("действует до")
        await(hasText("Ближайший почасовой прогноз")).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Последние сохранённые значения · не текущая погода").assertDoesNotExist()
        val preview=hasAnyAncestor(hasTestTag("weather-swiss-now-hour-0"))
        await(hasText(full) and !preview).performScrollTo().assertIsDisplayed()
        await(hasText("6 ч: 1,25 мм") and preview).performScrollTo().assertIsDisplayed()
        await(hasText(formatWeatherForecastTime(now)) and hasAnyAncestor(hasTestTag("weather-swiss-now-summary"))).performScrollTo().assertIsDisplayed()
        assertNoEffects()
        println("WEATHER_OFFLINE_EXPIRY_CURRENT_OK cache=true source=true receipt=true validUntil=true sixHour=true preview=true provider=NotConfigured writes=0 maps=0")

        compose.runOnIdle { clock.longValue=expiresAt }
        await(hasText(WeatherDataStatus.STALE.label)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(WeatherDataStatus.CURRENT.label).assertDoesNotExist()
        assertSource("срок действия истёк:")
        await(hasText("Последние сохранённые значения · не текущая погода")).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Ближайший почасовой прогноз").assertDoesNotExist()
        compose.onNodeWithTag("weather-swiss-now-summary",useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithTag("weather-swiss-now-hours",useUnmergedTree=true).assertDoesNotExist()
        await(hasText(formatWeatherForecastTime(now))).performScrollTo().assertIsDisplayed()
        await(hasText(full)).performScrollTo().assertIsDisplayed()
        assertOfflineAndNoInventedAmounts(nowSection=true)
        assertNoEffects()
        println("WEATHER_OFFLINE_EXPIRY_STALE_NOW_OK exactExpiry=true historical=true sameTime=true sixHour=true cache=true expiry=true noCurrent=true provider=NotConfigured writes=0 maps=0")

        compose.onNodeWithTag("dv_weather_hourly").performScrollTo().assertIsDisplayed().performClick().assertIsSelected()
        compose.onNodeWithText("Почасовая погода").performScrollTo().assertIsDisplayed()
        await(hasText(WeatherDataStatus.STALE.label)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(WeatherDataStatus.CURRENT.label).assertDoesNotExist()
        assertSource("срок действия истёк:")
        await(hasText(formatWeatherForecastTime(now))).performScrollTo().assertIsDisplayed()
        await(hasText(full)).performScrollTo().assertIsDisplayed()
        assertOfflineAndNoInventedAmounts(nowSection=false)
        assertNoEffects()
        println("WEATHER_OFFLINE_EXPIRY_STALE_HOURLY_OK sameTime=true sixHour=true cache=true expiry=true noCurrent=true provider=NotConfigured writes=0 maps=0")
    }

    private fun render() {
        assertNoEffects()
        val location=WeatherLocation(id="synthetic-offline-expiry",name="Синтетическое место",lastUsedAt=now)
        val point=WeatherForecastPoint(now,precipitationNext6hMm=1.25)
        val forecast=WeatherForecast(location.id,fetchedAt,expiresAt,source,"Фиксированные тестовые данные · без сети",hourly=listOf(point))
        assertNull(location.latitude);assertNull(location.longitude)
        assertNull(point.precipitationMm);assertNull(point.precipitationProbabilityPercent);assertNull(point.temperatureC)
        assertTrue(forecastCacheUsable(forecast,now))
        assertEquals(WeatherDataStatus.CURRENT,forecast.status(now))
        assertEquals(WeatherDataStatus.STALE,forecast.status(expiresAt))
        val snapshot=WeatherSnapshot(locations=listOf(location),forecasts=listOf(forecast))
        val storage=object:WeatherStorage{
            override fun load()=WeatherLoadResult.Success(snapshot.locations,snapshot.observations,snapshot.forecasts)
            override fun update(transform:(WeatherSnapshot)->WeatherSnapshot):WeatherWriteResult{
                writes.incrementAndGet();error("Read-only offline fixture")
            }
        }
        val context=ApplicationProvider.getApplicationContext<Context>()
        val repository=WeatherRepository(storage,WeatherPhotoStore(context),forecastClock={clock.longValue})
        assertTrue(repository.forecastProvider is NotConfiguredWeatherProvider)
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
    }

    private fun assertSource(validity:String) {
        val receipt="Локальный кэш · Источник: $source · получено ${formatWeatherForecastTime(fetchedAt)}"
        await(hasText(receipt,substring=true) and hasText("$validity ${formatWeatherForecastTime(expiresAt)}",substring=true)
            and hasText("Фиксированные тестовые данные · без сети",substring=true)).performScrollTo().assertIsDisplayed()
    }

    private fun assertOfflineAndNoInventedAmounts(nowSection:Boolean) {
        if (nowSection && metCityPilotEnabled()) {
            // Debug acceptancepilot NOW intentionally replaces the generic offline status with an empty pilot-region prompt.
            await(hasText("Выбери регион в настройках.")).performScrollTo().assertIsDisplayed()
            compose.onNodeWithText(WeatherDataStatus.NOT_CONFIGURED.label).assertDoesNotExist()
            compose.onNodeWithText("Онлайн-прогноз не подключён. Погодный дневник работает без интернета.").assertDoesNotExist()
            compose.onNodeWithText("Источник: MET Norway / CC BY 4.0",substring=true).assertDoesNotExist()
            for(tag in listOf("weather-swiss-pilot-now-summary","weather-swiss-pilot-now-hours","weather-swiss-pilot-now-days"))
                compose.onNodeWithTag(tag,useUnmergedTree=true).assertDoesNotExist()
        } else {
            compose.onNodeWithText(WeatherDataStatus.NOT_CONFIGURED.label).assertExists()
            compose.onNodeWithText("Онлайн-прогноз не подключён. Погодный дневник работает без интернета.").assertExists()
        }
        compose.onNodeWithText("Проверить обновление прогноза").assertDoesNotExist()
        compose.onNodeWithText("Получить прогноз").assertDoesNotExist()
        compose.onNodeWithText("Осадки:",substring=true).assertDoesNotExist()
        compose.onNodeWithText("Вероятность осадков:",substring=true).assertDoesNotExist()
        compose.onNodeWithText("0 мм").assertDoesNotExist()
        compose.onNodeWithText("0 °C").assertDoesNotExist()
    }

    private fun await(matcher:SemanticsMatcher):SemanticsNodeInteraction {
        compose.waitUntil(20_000){compose.onAllNodes(matcher).fetchSemanticsNodes().size==1}
        return compose.onNode(matcher)
    }
    private fun assertNoEffects() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        assertTrue(context.javaClass==Application::class.java&&context===RuntimeEnvironment.getApplication())
        assertNull(LocalStore(context).homeRegionId)
        assertFalse(context.getSharedPreferences("dikora_local",Context.MODE_PRIVATE).contains("home_region_id_v1"))
        assertFalse(context.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME,Context.MODE_PRIVATE).contains("weather_v1"))
        assertFalse(context.getSharedPreferences("dalveter_met_city_pilot",Context.MODE_PRIVATE).contains("weather_v1"))
        assertEquals(0,writes.get());assertEquals(0,mapActions.get());assertEquals(0,backs.get())
    }
}
