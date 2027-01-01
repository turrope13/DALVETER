package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.ReleaseV102App
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.data.weather.*
import ru.dikora.app.ui.screens.CreditGroup
import ru.dikora.app.ui.screens.WeatherHubScreen
import ru.dikora.app.ui.screens.loadCredits
import ru.dikora.app.ui.theme.DikoraAppearanceTheme

/** Actual historical public GFS receipt. No network, no user GPS. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-w390dp-h844dp-notnight-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V281GfsPresentationUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val now=1798766465771L
    private val region="RU-KIR"
    private val center get()=requireNotNull(MetRegionCenters.find(region))
    private fun forecast()=GfsGatewayDecoder.decode(region,
        requireNotNull(javaClass.getResourceAsStream("/v273/gfs-kirov-horizon-envelope-v3.json")).bufferedReader(Charsets.UTF_8).use { it.readText() },
        now)

    @Test fun gfsCreditIsCentralAndRealForecastRemainsVisible() {
        val forecast=forecast()
        val app=compose.activity.application
        val local=LocalStore(app)
        local.saveHomeRegion(region)
        val storage=SharedPreferencesWeatherStorage(app)
        assertTrue(storage.update { WeatherSnapshot(locations=listOf(center.location()),forecasts=listOf(forecast)) } is WeatherWriteResult.Updated)
        compose.setContent { ReleaseV102App(app,local,weatherNowOverride=now) }
        compose.waitUntil(20_000) {
            compose.onAllNodes(hasTestTag("release-v2-weather-status") and hasText("-8 °C")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("release-v2-weather-status").assertIsDisplayed()
        assertTrue("V281_GFS_CREDIT_ONLY_SETTINGS_HOME",
            compose.onAllNodesWithTag("release-v2-weather-source").fetchSemanticsNodes().isEmpty())
        compose.onNodeWithTag("v105-open-weather").performScrollTo().performClick()
        compose.onNodeWithTag("weather-hub-screen").assertExists()
        compose.waitUntil(20_000) {
            compose.onAllNodesWithTag("weather-now-caption").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("weather-now-caption").assertExists()
        compose.onNodeWithTag("weather-forecast-credit").assertDoesNotExist()
        compose.onNodeWithTag("weather-forecast-warning").assertExists()
    }

    @Test fun actualGfsAverageCloudIsSelectableNotInstantCloud() {
        val f=forecast()
        val sample=requireNotNull(f.nearbySample(now))
        assertNotNull(sample.point.cloudCoverPreviousIntervalPercent)
        assertNull(sample.point.cloudCoverPercent)
        compose.setContent {
            DikoraAppearanceTheme(darkTheme=false,appearance=AppearanceSettings()) {
                WeatherHubScreen(uiState=WeatherUiState.ValidCache(center,f,sample),
                    selectedRegionId=region,consentGranted=false,nowMs=now,
                    onSelectRegion={},onToggleConsent={},onRefresh={},onBack={})
            }
        }
        compose.onNodeWithTag("weather-hub-tab-hourly").performClick()
        compose.onNodeWithTag("weather-hourly-metric-selector").performScrollTo().performClick()
        assertTrue("V281_GFS_AVERAGE_CLOUD_METRIC",
            compose.onAllNodesWithTag("weather-hourly-metric-cloud_average").fetchSemanticsNodes().size==1)
        compose.onNodeWithTag("weather-hourly-metric-cloud").assertDoesNotExist()
        compose.onNodeWithTag("weather-hourly-metric-cloud_average").performClick()
        compose.onNodeWithTag("weather-temp-chart-label").assertTextContains("Средняя облачность за интервал, %")
    }

    @Test fun centralCreditsIncludeExactGfsAttributionAndLicense() {
        val credits=compose.activity.application.assets.loadCredits(CreditGroup.FORECAST)
        val gfs=credits.singleOrNull { it.url=="https://dynamical.org/catalog/noaa-gfs-forecast/" }
        assertNotNull("V281_GFS_LICENSE_CENTRAL",gfs)
        assertTrue(gfs!!.title.contains("NOAA") && gfs.title.contains("GFS") && gfs.title.contains("dynamical.org"))
        assertEquals("https://creativecommons.org/licenses/by/4.0/",gfs.license)
    }
}
