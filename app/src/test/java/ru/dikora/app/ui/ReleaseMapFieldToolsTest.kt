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
import ru.dikora.app.ui.screens.ReleaseV102Tab

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 2f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseMapFieldToolsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun tab(name: String) = compose.onNodeWithTag("release-v102-tab-$name")
    private fun tools(name: String) = compose.onNodeWithTag("map-tools-$name")
    private fun back() = compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun openMap() {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        compose.setContent { DikoraApp() }
        check(ReleaseV102Tab.entries.size == 5)
        ReleaseV102Tab.entries.forEach { tab(it.name).assertExists() }
        tab("MAP").performClick().assertIsSelected()
        compose.onNodeWithContentDescription("Обзор Северной Евразии").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Выбрать хозяйство или угодье").performScrollTo().performClick()
        compose.onNodeWithText("Угодья и хозяйства").assertExists()
        tools("open").assertDoesNotExist()
        back()
        tab("MAP").assertIsSelected()
        tools("open").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
    }

    @Test fun noSensorsAndBothBackPaths() {
        openMap()
        tools("COMPASS").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithText("Датчик ориентации недоступен", substring = true)
            .performScrollTo().assertIsDisplayed()
        back()
        tools("PRESSURE").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithText("Получить показание барометра").performScrollTo().performClick()
        compose.onNodeWithText("Барометр не обнаружен.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Последний замер", substring = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Опорное давление на уровне моря, гПа").performScrollTo().assertIsDisplayed().assert(hasSetTextAction())
        tools("back").performScrollTo().performClick()
        tools("COORDINATES").assertExists()
        back()
        tools("open").performScrollTo().assertIsDisplayed()
        tab("MAP").assertIsSelected()
    }

    @Test fun manualConversionAndTabReset() {
        openMap()
        tools("COORDINATES").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        val lat = compose.onNodeWithContentDescription("Широта, десятичные градусы")
        val lon = compose.onNodeWithContentDescription("Долгота, десятичные градусы")
        lat.performScrollTo().performTextInput("91")
        lon.performScrollTo().performTextInput("-180")
        compose.onNodeWithText("Широта: от", substring = true).performScrollTo().assertIsDisplayed()
        lat.performScrollTo().performTextReplacement("90")
        compose.onNodeWithText("90.000000° N, 180.000000° W").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Копировать: Градусы, минуты, секунды").performScrollTo().assertIsDisplayed()
        tab("MAP").performClick()
        tools("open").performScrollTo().assertIsDisplayed().performClick()
        tools("COORDINATES").performScrollTo().performClick()
        compose.onNodeWithText("Введите обе координаты", substring = true).assertExists()
        tab("HOME").performClick()
        tab("MAP").performClick()
        tools("open").performScrollTo().assertIsDisplayed().performClick()
        tools("back").performScrollTo().performClick()
        tools("open").performScrollTo().assertIsDisplayed()
    }
}
