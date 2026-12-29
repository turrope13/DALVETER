package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
@Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 2f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseWeatherMoonTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun moonFromHomeReturnsToWeatherThenHome() {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        compose.setContent { DikoraApp() }

        fun systemBack() = compose.runOnIdle {
            assertTrue(compose.activity.onBackPressedDispatcher.hasEnabledCallbacks())
            compose.activity.onBackPressedDispatcher.onBackPressed()
        }
        fun openWeather() {
            compose.onNodeWithTag("v105-open-weather").performScrollTo().assertIsDisplayed()
                .assertHasClickAction().assertHeightIsAtLeast(48.dp).performTouchInput { click(center) }
            compose.onNodeWithTag("weather-hub-screen").assertIsDisplayed()
            compose.onNodeWithTag("weather-hub-tab-now").assertIsSelected()
            compose.onNodeWithTag("weather-hub-moon-screen").assertDoesNotExist()
        }
        fun shownDate(): LocalDate {
            val text = compose.onNodeWithText("Дата · ", substring = true).performScrollTo().assertIsDisplayed()
                .fetchSemanticsNode().config[SemanticsProperties.Text].single { it.text.startsWith("Дата · ") }.text
            return LocalDate.parse(text.removePrefix("Дата · "))
        }
        fun assertWeatherReturned() {
            compose.onNodeWithTag("weather-hub-moon-screen").assertDoesNotExist()
            compose.onNodeWithTag("weather-hub-screen").assertIsDisplayed()
            compose.onNodeWithTag("weather-hub-tab-now").assertIsSelected()
            compose.onNodeWithTag("weather-hub-moon-open").performScrollTo().assertIsDisplayed()
        }
        fun assertHomeReturned() {
            compose.onNodeWithTag("weather-hub-screen").assertDoesNotExist()
            compose.onNodeWithTag("weather-hub-moon-screen").assertDoesNotExist()
            compose.onNodeWithTag("release-v102-tab-HOME").assertIsSelected()
            listOf("HOME", "MAP", "COMMUNITY", "REFERENCE", "SETTINGS").forEach {
                compose.onNodeWithTag("release-v102-tab-$it").assertExists()
            }
            compose.onNodeWithTag("release-v102-tab-WEATHER").assertDoesNotExist()
            compose.onNodeWithTag("release-v102-tab-MOON").assertDoesNotExist()
        }

        openWeather()
        repeat(2) { pass ->
            compose.onNodeWithTag("weather-hub-moon-open").performScrollTo().assertIsDisplayed()
                .assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
                .performTouchInput { click(center) }
            compose.onNodeWithTag("weather-hub-screen").assertDoesNotExist()
            compose.onNodeWithTag("weather-hub-moon-screen").assertIsDisplayed()
            compose.onNodeWithText("Луна · офлайн").assertExists()
            val today = shownDate()
            compose.onNodeWithText("+1 день").performScrollTo().assertIsDisplayed()
                .assertHeightIsAtLeast(48.dp).performTouchInput { click(center) }
            assertEquals(today.plusDays(1), shownDate())
            compose.onNodeWithText("Фаза Луны:", substring = true).performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Освещённость диска", substring = true).performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("О точности расчёта").performScrollTo().assertIsDisplayed().performClick()
            compose.onNodeWithText("не эфемерида", substring = true).performScrollTo().assertIsDisplayed()
            if (pass == 0) systemBack()
            else compose.onNodeWithTag("weather-hub-moon-back").performScrollTo().assertIsDisplayed()
                .assertHasClickAction().assertHeightIsAtLeast(48.dp).performTouchInput { click(center) }
            assertWeatherReturned()
        }
        systemBack()
        assertHomeReturned()
        openWeather()
        compose.onNodeWithTag("weather-hub-back").assertIsDisplayed().assertHasClickAction().performTouchInput { click(center) }
        assertHomeReturned()
        println("V109_MOON_DIRECT_OK realRoot=1 font200=1 dateShift=1 caveat=1 moonSystemBack=1 moonVisibleBack=1 parentSystemBack=1 parentVisibleBack=1 dock5=1")
    }
}
