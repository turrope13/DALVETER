package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.data.weather.*
import ru.dikora.app.ui.screens.WeatherHubScreen
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V248ReferenceTemperatureAxisUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()

    @Test fun smallTemperatureRangeHasDistinctReadableAxisLabels() {
        val now = Instant.parse("2026-12-29T12:00:00Z").toEpochMilli()
        val center = MetRegionCenters.find("RU-TA")!!
        val place = center.location()
        val key = requireNotNull(place.metCoordinates())
        val point = WeatherForecastPoint(time=now, temperatureC=1.1, windSpeedMps=3.0,
            cloudCoverPercent=100, precipitationMm=0.0)
        val forecast = WeatherForecast(locationId=place.id, fetchedAt=now-60_000L, validUntil=now+3_600_000L,
            sourceName=MET_SOURCE_NAME, attribution=MetForecastAdapter.CREDIT,
            hourly=listOf(1.1,1.2,1.3,1.1).mapIndexed { i,t -> point.copy(time=now+i*3_600_000L,temperatureC=t) },
            metCache=MetCacheMetadata(key.first,key.second,null))
        compose.setContent {
            DikoraAppearanceTheme(darkTheme=false,appearance=AppearanceSettings()) {
                WeatherHubScreen(uiState=WeatherUiState.ValidCache(center,forecast,ForecastSample(point,true)),
                    selectedRegionId=center.regionId,consentGranted=false,nowMs=now,
                    onSelectRegion={},onToggleConsent={},onRefresh={},onBack={})
            }
        }
        compose.onNodeWithTag("v155-now-temp-chart").assertExists()
        val axisDescendants = hasAnyAncestor(hasTestTag("v155-now-temp-chart"))
        for (label in listOf("1,1°","1,3°")) {
            assertEquals("Required temperature bound: $label",1,
                compose.onAllNodes(axisDescendants and hasText(label),useUnmergedTree=true).fetchSemanticsNodes().size)
        }
        assertEquals("V248_TICK_LABELS_DISTINCT",1,
            compose.onAllNodes(axisDescendants and hasText("1,2°"),useUnmergedTree=true).fetchSemanticsNodes().size)
    }
}
