package ru.dikora.app.ui.screens

import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.Context
import android.location.LocationManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.RouteStop
import ru.dikora.app.data.map.SavedRoute
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RouteGpsManualRetentionUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun disabledGpsDoesNotEraseManualCoordinatesOrTheirProjection() {
        openWithGpsDisabled()
        fill("Широта, °", "55,75")
        fill("Долгота, °", "37,61")
        waitFor("Отклонение:", substring = true)
        requestGps()
        compose.onNodeWithText("55,75").assertExists()
        compose.onNodeWithText("37,61").assertExists()
        compose.onNodeWithText("Ручные координаты · точность не подтверждена.").assertExists()
        waitFor("Отклонение:", substring = true)
    }

    @Test fun disabledGpsWithoutManualInputDoesNotInventAProjection() {
        openWithGpsDisabled()
        requestGps()
        compose.onNodeWithText("Для расчёта нужны корректные координаты и полный маршрут.").assertExists()
        compose.onNodeWithText("Отклонение:", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Разовый GPS-фикс", substring = true).assertDoesNotExist()
    }

    private fun openWithGpsDisabled() {
        val locationManager = compose.activity.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        shadowOf(compose.activity.application).grantPermissions(ACCESS_FINE_LOCATION)
        shadowOf(locationManager).setProviderEnabled(LocationManager.GPS_PROVIDER, false)
        assertFalse(locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER))
        val route = SavedRoute("fixed-route", "Маршрут", listOf(
            RouteStop("a", "Старт", PlaceCoordinates(55.75, 37.55)),
            RouteStop("b", "Финиш", PlaceCoordinates(55.75, 37.70))
        ))
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                Column(Modifier.verticalScroll(rememberScrollState())) { RouteNavigationPanel(route) }
            }
        }
        compose.onNodeWithText("Отклонение от маршрута").performClick()
    }

    private fun fill(label: String, text: String) {
        compose.onNode(hasSetTextAction() and hasText(label)).performScrollTo().performTextReplacement(text)
    }

    private fun requestGps() {
        compose.onNodeWithText("Получить координаты GPS").performScrollTo().performClick()
        waitFor("Включи GPS в настройках устройства и повтори попытку.")
    }

    private fun waitFor(text: String, substring: Boolean = false) {
        compose.waitUntil(timeoutMillis = 15_000) {
            compose.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
