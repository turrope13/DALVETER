package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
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
import ru.dikora.app.DikoraApp
import ru.dikora.app.ui.screens.ReleaseV2HomeScreen
import ru.dikora.app.ui.screens.releaseV2OfficialNews

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-w390dp-h844dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V156HomeReferenceUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun weatherPhotoSharesPanelWithStatusInsteadOfSeparateBanner() {
        compose.setContent { MaterialTheme { ReleaseV2HomeScreen(onOpenWeather = {}) } }
        val photo = compose.onNodeWithTag("v103-home-outdoor-photo", useUnmergedTree = true)
        val state = compose.onNodeWithTag("release-v2-weather-status")
        photo.assertExists()
        state.assertTextEquals("Источник прогноза не подключён").assertIsDisplayed()
        val p = photo.getUnclippedBoundsInRoot()
        val t = state.getUnclippedBoundsInRoot()
        assertTrue("Reference: weather photo and status share one vertical band", p.top < t.bottom && p.bottom > t.top)
        compose.onNodeWithTag("release-v2-weather-metrics").assertDoesNotExist()
        compose.onNodeWithTag("v105-open-weather").performScrollTo().assertHeightIsAtLeast(48.dp)
    }
}
