package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.data.weather.*
import ru.dikora.app.ui.screens.WeatherHubScreen
import ru.dikora.app.ui.screens.ReleaseV2HomeScreen
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V201HomeButtonUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val now = Instant.parse("2026-12-29T12:00:00Z").toEpochMilli()
    private fun state(): WeatherUiState.ValidCache {
        val center = MetRegionCenters.find("RU-TA")!!
        val place = center.location()
        val key = requireNotNull(place.metCoordinates())
        val point = WeatherForecastPoint(time=now, temperatureC=-9.2, windSpeedMps=3.7, windDirectionDegrees=159,
            pressureHpa=1032.1, humidityPercent=86, cloudCoverPercent=100, precipitationMm=0.0, precipitationNext6hMm=0.0, feelsLikeC=-12.0, windGustMps=7.0)
        val forecast = WeatherForecast(locationId=place.id, fetchedAt=now-60_000L, validUntil=now+3_600_000L,
            sourceName=MET_SOURCE_NAME, attribution=MetForecastAdapter.CREDIT,
            hourly=(0..3).map { i -> point.copy(time=now+i*3_600_000L, temperatureC=-9.2+i, cloudCoverPercent=if(i==3) null else 100, windSpeedMps=if(i==3) 2.0 else 3.7) },metCache=MetCacheMetadata(key.first,key.second,null))
        return WeatherUiState.ValidCache(center,forecast,ForecastSample(point,true))
    }
    @Test fun detailsLabelHasSafeInsetInsideClickableButton() {
        var opened = 0
        compose.setContent {
            DikoraAppearanceTheme(darkTheme=false,appearance=AppearanceSettings()) {
                ReleaseV2HomeScreen(onOpenWeather={ opened++ },weatherUiState=state(),weatherRegionId="RU-TA",weatherNowMs=now)
            }
        }
        val button = compose.onNodeWithTag("v105-open-weather")
        button.performScrollTo().assertHasClickAction().assertHeightIsAtLeast(48.dp)
        val label = compose.onNodeWithText("Подробный прогноз", useUnmergedTree = true)
        label.assertIsDisplayed()
        val b = button.getUnclippedBoundsInRoot()
        val l = label.getUnclippedBoundsInRoot()
        assertTrue("V201_DETAILS_LABEL_SAFE_START_INSET", (l.left - b.left) >= 5.dp)
        assertTrue("V201_DETAILS_LABEL_INSIDE_BUTTON", l.right <= b.right && l.top >= b.top && l.bottom <= b.bottom)
        button.performClick()
        compose.runOnIdle { assertEquals(1, opened) }
        compose.onNodeWithTag("release-v2-weather-source").assertDoesNotExist()
        compose.onNodeWithTag("release-v2-weather-receipt").assertIsDisplayed().assertTextContains("Получено",substring=true)
    }
}
