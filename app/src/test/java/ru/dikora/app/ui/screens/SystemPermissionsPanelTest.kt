package ru.dikora.app.ui.screens

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SystemPermissionsPanelTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun snapshotRefreshesOnReturnAndStillSupportsManualRefresh() {
        val app = shadowOf(compose.activity.application)
        app.denyPermissions(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION)
        compose.setContent { DikoraTheme(darkTheme = false) { SystemPermissionsPanel() } }
        compose.onNodeWithText("Местоположение: Не разрешено").assertExists()

        // ActivityScenario recreates the lifecycle transition without launching Android Settings.
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        app.grantPermissions(ACCESS_COARSE_LOCATION)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.onNodeWithText("Местоположение: Приблизительное местоположение").assertExists()
        compose.onNodeWithText("Местоположение: Не разрешено").assertDoesNotExist()

        app.grantPermissions(ACCESS_FINE_LOCATION)
        compose.onNodeWithText("Обновить разрешения").performClick()
        compose.onNodeWithText("Местоположение: Разрешено").assertExists()
    }

    @Test
    fun headingAndSinglePoliteRegionExposeStatusWithoutDuplicatingActions() {
        compose.setContent { DikoraTheme(darkTheme = false) { SystemPermissionsPanel() } }
        compose.onNode(
            hasText("Разрешения Android") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
        ).assertExists()
        val status = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
        compose.onNode(
            status and hasText("Местоположение:", substring = true) and hasText("Уведомления:", substring = true)
        ).assertExists()
        compose.onNode(status and hasText("Открыть настройки Android")).assertDoesNotExist()
        compose.onNode(status and hasText("Обновить разрешения")).assertDoesNotExist()
    }
}
