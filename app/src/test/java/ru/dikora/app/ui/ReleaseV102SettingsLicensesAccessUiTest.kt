package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.BuildConfig
import ru.dikora.app.DikoraApp

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "ru-rRU-w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV102SettingsLicensesAccessUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun openReadAndReturn() {
        assertTrue("This test requires the active NEXT shell", BuildConfig.DALVETER_RELEASE_NEXT)
        val raw = compose.activity.assets
            .open("licenses/natural-earth-physical-world-110m-v1.json")
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        assertTrue(raw.contains("Made with Natural Earth."))
        assertTrue(raw.contains("Public domain (Natural Earth source data)"))
        assertTrue(raw.contains("https://www.naturalearthdata.com/about/terms-of-use/"))
        assertTrue(raw.contains("General world physical overview only; not for navigation or legal/safety/location decisions."))
        assertTrue(raw.contains("single fixed z0 image only"))

        compose.setContent { DikoraApp() }
        compose.onNodeWithTag("release-v102-shell").assertExists()
        compose.onNodeWithTag("release-v102-tab-SETTINGS").assertIsDisplayed().performClick().assertIsSelected()
        compose.onNodeWithTag("v102-settings-screen").assertExists()
        val entry = compose.onNodeWithTag("v102-settings-licenses")
        entry.performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            .assertHasClickAction().performClick()

        compose.onNodeWithText("Лицензии и авторство").assertExists()
        val label = "Natural Earth 1:110m — обзорная карта и авторство"
        fun openGroup(name: String) {
            compose.onNodeWithTag("credits-$name").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        }
        fun findEntry(text: String) {
            // The grouped credits are read on Dispatchers.IO. Wait for the actual list,
            // not merely the dialog composition, before testing scroll reachability.
            compose.waitUntil(20_000) {
                compose.onAllNodesWithTag("credit-list").fetchSemanticsNodes().isNotEmpty() &&
                    compose.onAllNodesWithText("Читаем локальные ресурсы…").fetchSemanticsNodes().isEmpty()
            }
            compose.onAllNodesWithText("Не удалось прочитать часть источников.").assertCountEquals(0)
            compose.onNodeWithTag("credit-list").performScrollToNode(hasText(text))
            compose.onNodeWithText(text).assertExists()
        }
        openGroup("FORECAST")
        findEntry("MET Norway · Locationforecast 2.0")
        findEntry("Лицензия · creativecommons.org")
        compose.onNodeWithText("Лицензия · creativecommons.org").assertHasClickAction()
        compose.onNodeWithText("Назад").performClick()
        openGroup("TYPE")
        findEntry("Manrope")
        compose.onNodeWithText("Назад").performClick()
        openGroup("MAPS")
        findEntry(label)
        compose.onNodeWithText(label).performScrollTo().assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp).assertHasClickAction().performClick()

        compose.waitUntil(20_000) {
            compose.onAllNodesWithText(raw).fetchSemanticsNodes().size == 1
        }
        // Compare the entire original notice, not a subset of selected JSON fields.
        compose.onNodeWithText(raw).assertIsDisplayed().assertTextEquals(raw)
        compose.onNodeWithText("К списку").assertIsDisplayed().performClick()
        findEntry(label)
        compose.onNodeWithText("Назад").performClick()
        compose.onNodeWithText("Лицензии и авторство").assertExists()
        compose.onNodeWithText("Закрыть").assertIsDisplayed().performClick()

        compose.onNodeWithText("Лицензии и авторство").assertDoesNotExist()
        compose.onNodeWithTag("release-v102-tab-SETTINGS").assertIsSelected()
        entry.performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithText("Лицензии и авторство").assertExists()
        compose.onNodeWithText("Закрыть").performClick()
        compose.onNodeWithTag("v102-settings-screen").assertIsDisplayed()
    }

    @Test fun settingsOpensNaturalEarthRawNoticeAndReturns() {
        openReadAndReturn()
    }

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h640dp-mdpi", fontScale = 2.0f)
    fun compactSettingsLicenseRouteUsesActual320dpAnd200PercentConfiguration() {
        val configuration = compose.activity.resources.configuration
        assertEquals(320, configuration.screenWidthDp)
        assertEquals(2.0f, configuration.fontScale, 0.001f)
        openReadAndReturn()
    }
}
