package ru.dikora.app.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import java.time.Instant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.weather.WeatherLocation
import ru.dikora.app.ui.screens.OfflineAstronomyPanel
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OfflineAstronomyDateModeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun explicitUtcUsesCalendarDateWhileDefaultKeepsSolarDate() {
        show(0.0, 179.0, Instant.parse("2026-03-20T23:30:00Z"))
        compose.onNodeWithText("Солнечная дата · 2026-03-21").assertExists()
        compose.onNodeWithText("Часовой пояс · ", substring = true).performClick()
        compose.onNodeWithText("UTC").performScrollTo().performClick()
        compose.onNodeWithText("Дата · 2026-03-20").assertExists()
        compose.onNodeWithText("Солнечная дата · 2026-03-21").assertDoesNotExist()
        compose.onNodeWithText("+1 день").performClick()
        compose.onNodeWithText("Дата · 2026-03-21").assertExists()
        compose.onNodeWithText("Сегодня").performClick()
        compose.onNodeWithText("Дата · 2026-03-20").assertExists()
    }

    @Test fun polarUnknownTimeStillHasNoNumericSunriseAndMoonRemainsAvailable() {
        show(89.0, 0.0, Instant.parse("2026-06-21T12:00:00Z"))
        compose.onNodeWithText("Расчёт: непрерывный день").assertExists()
        compose.onNodeWithText("Восход:", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Фаза Луны:", substring = true).assertExists()
    }

    private fun show(latitude: Double, longitude: Double, tick: Instant) {
        val location = WeatherLocation(name = "Синтетическое место", latitude = latitude, longitude = longitude)
        compose.setContent { DikoraTheme(darkTheme = false) { OfflineAstronomyPanel(location) { tick } } }
    }
}
