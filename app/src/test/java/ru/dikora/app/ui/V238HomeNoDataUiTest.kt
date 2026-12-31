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
import ru.dikora.app.BuildConfig
import ru.dikora.app.ReleaseV102App
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.weather.MetRegionCenters
import ru.dikora.app.data.weather.SharedPreferencesWeatherStorage

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V238HomeNoDataUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()

    @Test fun chosenRegionWithoutForecastShowsNoDataAndRealReason() {
        assertTrue(BuildConfig.DALVETER_WEATHER_GATEWAY_HOST.isBlank())
        val app=compose.activity.applicationContext
        val region="RU-MOS"
        val center=requireNotNull(MetRegionCenters.find(region))
        val local=LocalStore(app)
        local.saveHomeRegion(region)
        assertTrue(app.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME,Context.MODE_PRIVATE).edit().clear().commit())
        compose.setContent { ReleaseV102App(app,local,weatherNowOverride=1798710054975L) }
        compose.waitUntil(20_000){
            compose.onAllNodesWithTag("release-v2-weather-loading").fetchSemanticsNodes().isEmpty() &&
            compose.onAllNodesWithTag("release-v2-weather-status").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("release-v2-weather-region").performScrollTo().assertIsDisplayed().assertTextEquals(center.label)
        compose.onNodeWithTag("release-v2-weather-source").assertDoesNotExist()
        compose.onNodeWithTag("release-v2-weather-receipt").assertDoesNotExist()
        compose.onNodeWithTag("release-v2-weather-metrics").assertDoesNotExist()
        try {
            compose.onNodeWithTag("release-v2-weather-status").performScrollTo().assertIsDisplayed().assertTextEquals("Пока нет данных")
        } catch(e:AssertionError) {
            throw AssertionError("V238_HOME_REGION_REQUIRES_CLEAR_NO_DATA",e)
        }
        // No repeated long status text in the Home card. Exact reason is one tap away.
        compose.onAllNodesWithText("Источник прогноза не подключён",substring=true).assertCountEquals(0)
        compose.onNodeWithTag("release-v2-weather-status-info").performScrollTo().performClick()
        compose.onNodeWithText("Источник прогноза не подключён",substring=true).assertIsDisplayed()
        compose.onNodeWithText("Закрыть").performClick()
        compose.onNodeWithTag("v105-open-weather").performScrollTo().assertIsDisplayed()
    }
}
