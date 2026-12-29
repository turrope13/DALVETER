package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.BuildConfig
import ru.dikora.app.DikoraApp

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w390dp-h844dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherHubEntryUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun homeOpensActualOfflineWeatherAndReturnsWithoutNewBottomTab() {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        compose.setContent { DikoraApp() }
        compose.onNodeWithTag("v105-open-weather").assertIsDisplayed()
            .assertHasClickAction().assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithTag("weather-hub-screen").assertExists()
        compose.onNodeWithTag("weather-hub-back").assertHasClickAction().performClick()
        compose.onNodeWithTag("v104-editorial-weather-hero").assertIsDisplayed()
        for (tab in listOf("HOME", "MAP", "COMMUNITY", "REFERENCE", "SETTINGS")) {
            compose.onNodeWithTag("release-v102-tab-$tab").assertExists()
        }
        compose.onNodeWithTag("release-v102-tab-WEATHER").assertDoesNotExist()
        println("WEATHER_HUB_ENTRY_OK offline_only five_bottom_tabs")
    }
}
