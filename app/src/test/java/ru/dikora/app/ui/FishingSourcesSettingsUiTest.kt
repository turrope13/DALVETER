package ru.dikora.app.ui

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.ui.screens.HomeRegionField
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h600dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FishingSourcesSettingsUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun noFishingReferenceOnWelcome() {
        compose.setContent {
            DikoraTheme(darkTheme = false) { HomeRegionField(null, true, {}, onboarding = true) }
        }
        compose.onNodeWithText("Официальные источники по рыболовству").assertDoesNotExist()
    }

    @Test fun settingsFallbackOpensOnlyAfterTappingAnOfficialLink() {
        val opened = mutableListOf<String>()
        val record = object : UriHandler {
            override fun openUri(uri: String) { opened.add(uri) }
        }
        compose.setContent {
            CompositionLocalProvider(LocalUriHandler provides record) {
                DikoraTheme(darkTheme = false) { HomeRegionField(null, true, {}) }
            }
        }
        val link = compose.onNodeWithText("Справочник Росрыболовства")
        link.assertDoesNotExist()
        compose.onNodeWithText("Официальные источники по рыболовству").performClick()
        link.assertIsDisplayed()
        compose.runOnIdle { assertEquals(emptyList<String>(), opened) }
        link.performClick()
        compose.runOnIdle {
            assertEquals(listOf("https://fish.gov.ru/dokumenty/spravochnaya-informacziya/"), opened)
        }
    }
}
