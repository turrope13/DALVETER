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
@Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 2f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class M001FieldToolsUiTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    private fun open(tag: String) {
        val target = ui.onNodeWithTag(tag)
        if (tag != "map-tools-back" || !target.isDisplayed()) target.performScrollTo()
        target.assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
    }

    private fun journey() {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        ui.setContent { DikoraApp() }
        ui.onNodeWithTag("release-v102-tab-MAP").performClick()
        ui.onNodeWithContentDescription("Обзор Северной Евразии").performScrollTo().assertIsDisplayed()
        open("overview-zoom-in")
        open("map-tools-open")
        open("map-tools-TRACK")
        ui.onNodeWithText("Начать запись GPS").performScrollTo().assertHasClickAction()
        ui.onNodeWithText("Остановить запись").assertDoesNotExist()
        open("map-tools-back")
        open("map-tools-GPX")
        ui.onNodeWithText("Предпросмотр геометрии", substring = true).performScrollTo().assertIsDisplayed()
        open("map-tools-back")
        open("map-tools-PLACES")
        ui.onNodeWithText("Включить подробную онлайн-карту").assertDoesNotExist()
        open("map-tools-back")
        open("map-tools-back")
        ui.onNodeWithTag("overview-scale").performScrollTo().assertTextContains("×2", substring = true)
    }

    @Test fun smallScreen() = journey()

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-night-mdpi", fontScale = 2f)
    fun smallScreenNight() = journey()
}
