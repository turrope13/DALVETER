package ru.dikora.app.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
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
class OfflineAstronomyPanelTest {
    @get:Rule val compose = createComposeRule()

    @Test fun selectTimezoneAndDate() {
        val location = WeatherLocation(name = "Москва", latitude = 55.75, longitude = 37.62)
        compose.setContent { DikoraTheme(darkTheme = false) { OfflineAstronomyPanel(location) } }
        compose.onNodeWithText("Часовой пояс · Солнечная дата (время UTC)").performClick()
        compose.onNodeWithText("Москва").performClick()
        compose.onNodeWithText("Часовой пояс · Москва").assertExists()
        compose.onNodeWithText("Световой день", substring = true).assertExists()
        compose.onNodeWithText("Гражданский рассвет", substring = true).assertExists()
        val date = hasText("Дата · ", substring = true)
        val before = compose.onNode(date).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text]
        compose.onNodeWithText("+1 день").performClick()
        compose.onNodeWithText(before.single().text).assertDoesNotExist()
        compose.onNodeWithText("Сегодня").performClick()
        compose.onNodeWithText(before.single().text).assertExists()
    }
}
