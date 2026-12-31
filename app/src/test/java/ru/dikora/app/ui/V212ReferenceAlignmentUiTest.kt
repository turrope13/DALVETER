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
class V212ReferenceAlignmentUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val now = Instant.parse("2026-12-29T12:00:00Z").toEpochMilli()
    private fun state(): WeatherUiState.ValidCache {
        val center = MetRegionCenters.find("RU-TA")!!
        val place = center.location()
        val key = requireNotNull(place.metCoordinates())
        val point = WeatherForecastPoint(time=now, temperatureC=-9.2, windSpeedMps=3.7, windDirectionDegrees=159,
            pressureHpa=1032.1, humidityPercent=86, cloudCoverPercent=100, precipitationMm=0.2, precipitationNext6hMm=0.0, feelsLikeC=null, windGustMps=null)
        val forecast = WeatherForecast(locationId=place.id, fetchedAt=now-60_000L, validUntil=now+3_600_000L,
            sourceName=MET_SOURCE_NAME, attribution=MetForecastAdapter.CREDIT,
            hourly=(0..3).map { i -> point.copy(time=now+i*3_600_000L, temperatureC=-9.2+i, cloudCoverPercent=if(i==3) null else 100, windSpeedMps=if(i==3) 2.0 else 3.7) },metCache=MetCacheMetadata(key.first,key.second,null))
        return WeatherUiState.ValidCache(center,forecast,ForecastSample(point,true))
    }
    @Test fun homeDetailActionMatchesReferenceSingleLineWithCredit() {
        var opened = 0
        compose.setContent {
            DikoraAppearanceTheme(darkTheme=false,appearance=AppearanceSettings()) {
                ReleaseV2HomeScreen(onOpenWeather={ opened++ },weatherUiState=state(),weatherRegionId="RU-TA",weatherNowMs=now)
            }
        }
        val label=compose.onNodeWithText("Подробный прогноз",useUnmergedTree=true)
        val results=mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        label.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { check(it(results)) }
        assertTrue("V212_HOME_DETAIL_SINGLE_LINE",results.single().lineCount==1 && !results.single().hasVisualOverflow)
        compose.onNodeWithTag("v105-open-weather").assertHeightIsAtLeast(48.dp).performClick()
        compose.runOnIdle { assertEquals(1,opened) }
        compose.onNodeWithTag("release-v2-weather-source").assertDoesNotExist()
        compose.onNodeWithTag("release-v2-weather-receipt").assertIsDisplayed().assertTextContains("Получено",substring=true)
    }

    private fun showWeather() {
        compose.setContent {
            DikoraAppearanceTheme(darkTheme=false,appearance=AppearanceSettings()) {
                WeatherHubScreen(uiState=state(),selectedRegionId="RU-TA",consentGranted=false,nowMs=now,
                    onSelectRegion={error("Unexpected region")},onToggleConsent={error("Unexpected consent")},onRefresh={},onBack={})
            }
        }
    }
    @Test fun hourlyHeaderAndBothPlotsHaveSharedHorizontalExtent() {
        showWeather()
        val first=compose.onNodeWithTag("v155-now-hourly-row-0").getUnclippedBoundsInRoot()
        val last=compose.onNodeWithTag("v155-now-hourly-row-3").getUnclippedBoundsInRoot()
        val temp=compose.onNodeWithContentDescription("График температуры от",substring=true,useUnmergedTree=true).getUnclippedBoundsInRoot()
        val precip=compose.onNodeWithContentDescription("График осадков",substring=true,useUnmergedTree=true).getUnclippedBoundsInRoot()
        fun near(a: androidx.compose.ui.unit.Dp,b: androidx.compose.ui.unit.Dp)=kotlin.math.abs((a-b).value)<=2f
        assertTrue("V212_HOURLY_SHARED_PLOT_EXTENT",near(first.left,temp.left) && near(last.right,temp.right) &&
            near(first.left,precip.left) && near(last.right,precip.right))
    }
    @Test fun missingGustAndFeelsLikeUseHonestSymmetricSlots() {
        showWeather()
        assertTrue("V212_MISSING_GUST_HAS_EXPLICIT_SLOT",
            compose.onAllNodesWithTag("v146-detail-metric-gust").fetchSemanticsNodes().size==1)
        compose.onNodeWithTag("v146-detail-metric-gust").assertTextContains("нет данных",substring=true)
        compose.onNodeWithText("Ощущается —").assertIsDisplayed()
        val humidity=compose.onNodeWithTag("v146-detail-metric-humidity").getUnclippedBoundsInRoot()
        val gust=compose.onNodeWithTag("v146-detail-metric-gust").getUnclippedBoundsInRoot()
        assertTrue("V212_SYMMETRIC_SECONDARY_ROW",kotlin.math.abs((humidity.right-humidity.left).value-(gust.right-gust.left).value)<=2f && humidity.top==gust.top)
    }
}
