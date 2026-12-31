package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.ui.screens.ReleaseV2HomeScreen

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V192NewsRegionSwitchUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()

    @Test fun changingProfileRefreshesNewsIndependentlyOfWeatherRegion() {
        val profile = mutableStateOf<String?>("RU-AST")
        compose.setContent {
            MaterialTheme { ReleaseV2HomeScreen(weatherRegionId="RU-TA", newsRegionId=profile.value) }
        }
        compose.onNodeWithTag("v145-news-row-digital-atlas").assertExists()
        compose.onNodeWithTag("v145-news-row-astrakhan-checks").assertExists()
        compose.onNodeWithTag("v145-news-row-hunt-legal-education").assertDoesNotExist()
        compose.runOnIdle { profile.value = "RU-MOS" }
        compose.onNodeWithTag("v145-news-row-astrakhan-checks").assertDoesNotExist()
        compose.onNodeWithTag("v145-news-row-moscow-oblast-waterways").assertExists()
        compose.runOnIdle { profile.value = "RU-MOW" }
        compose.onNodeWithTag("v145-news-row-moscow-oblast-waterways").assertDoesNotExist()
        compose.onNodeWithTag("v190-regional-news-empty").assertExists()
        compose.onNodeWithTag("v145-news-row-digital-atlas").assertExists()
    }
}
