package ru.dikora.app.ui

import android.app.Application
import android.content.Context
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
import ru.dikora.app.data.weather.*

/** Model precision stays in storage; phone display rounds to readable tenths like the detail charts. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-w390dp-h844dp-notnight-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V298GfsHomePrecisionUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Test fun realGfsHomeUsesReadableTenthsWithoutChangingStoredPrecision() {
        val now=1798769430143L
        val region="RU-KIR"
        val center=requireNotNull(MetRegionCenters.find(region))
        val raw=requireNotNull(javaClass.getResourceAsStream("/v273/gfs-kirov-horizon-envelope-v3.json")).bufferedReader(Charsets.UTF_8).use { it.readText() }
        val forecast=GfsGatewayDecoder.decode(region,raw,now)
        val sample=requireNotNull(forecast.nearbySample(now))
        assertEquals(-7.84375,sample.point.temperatureC!!,0.0)
        val app=compose.activity.application
        val local=LocalStore(app)
        local.saveHomeRegion(region)
        assertTrue(app.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME,Context.MODE_PRIVATE).edit().clear().commit())
        val storage=SharedPreferencesWeatherStorage(app)
        assertTrue(storage.update { WeatherSnapshot(locations=listOf(center.location()),forecasts=listOf(forecast)) } is WeatherWriteResult.Updated)
        compose.setContent { ReleaseV102App(app,local,weatherNowOverride=now) }
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("release-v2-weather-metrics").fetchSemanticsNodes().isNotEmpty() }
        try {
            compose.onNodeWithTag("release-v2-weather-status").assertTextEquals("-7,8 °C")
        } catch (failure:AssertionError) {
            throw AssertionError("V298_GFS_HOME_READABLE_PRECISION",failure)
        }
        assertTrue(compose.onAllNodesWithText("3,3 м/с",substring=true).fetchSemanticsNodes().isNotEmpty())
        assertEquals(-7.84375,requireNotNull((storage.load() as WeatherLoadResult.Success).forecasts.single().nearbySample(now)).point.temperatureC!!,0.0)
    }
}
