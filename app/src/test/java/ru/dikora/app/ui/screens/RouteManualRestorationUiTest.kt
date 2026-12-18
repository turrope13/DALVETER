package ru.dikora.app.ui.screens

import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.AnnotatedString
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
@Config(sdk = [34], qualifiers = "w410dp-h890dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RouteManualRestorationUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val lat = "Широта, °"
    private val lon = "Долгота, °"

    private fun render(routeId: () -> String = { "route-a" }): StateRestorationTester =
        StateRestorationTester(compose).also { restoration ->
            restoration.setContent {
                val route = SavedRoute(routeId(), "Маршрут", listOf(
                    RouteStop("a", "Старт", PlaceCoordinates(55.75, 37.55)),
                    RouteStop("b", "Финиш", PlaceCoordinates(55.75, 37.70)),
                ))
                DikoraTheme(darkTheme = false) {
                    Column(Modifier.verticalScroll(rememberScrollState())) { RouteNavigationPanel(route) }
                }
            }
            compose.onNodeWithText("Отклонение от маршрута").performClick()
        }

    @Test fun bothManualAxesAndProjectionSurviveRestoration() {
        val restoration = render()
        enter(lat, "55,75")
        enter(lon, "37,61")
        waitFor("Отклонение:")
        restoration.emulateSavedInstanceStateRestore()
        fieldValue(lat, "55,75", "Missing restored manual latitude")
        fieldValue(lon, "37,61", "Missing restored manual longitude")
        waitFor("Отклонение:")
    }

    @Test fun clearedAxisRemainsEmptyAndAnotherRouteDoesNotInheritInput() {
        val routeId = mutableStateOf("route-a")
        val restoration = render { routeId.value }
        enter(lat, "55.75")
        enter(lon, "37.61")
        enter(lon, "")
        restoration.emulateSavedInstanceStateRestore()
        fieldValue(lat, "55.75", "The other manual axis must remain")
        fieldValue(lon, "", "Cleared axis must stay empty")
        compose.onNodeWithText("Отклонение:", substring = true).assertDoesNotExist()
        compose.runOnIdle { routeId.value = "route-b" }
        compose.onNodeWithText("Отклонение от маршрута").performClick()
        fieldValue(lat, "", "New route must not inherit latitude")
        fieldValue(lon, "", "New route must not inherit longitude")
    }

    @Test fun syntheticGpsFixIsNotRestoredAsManualInput() {
        val manager = compose.activity.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        shadowOf(compose.activity.application).grantPermissions(ACCESS_FINE_LOCATION)
        val shadow = shadowOf(manager)
        shadow.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        val restoration = render()
        enter(lat, "55.74")
        enter(lon, "37.6")
        compose.onNodeWithText("Получить координаты GPS").performScrollTo().performClick()
        waitFor("Получаем координаты")
        val location = Location(LocationManager.GPS_PROVIDER).apply {
            latitude = 55.75
            longitude = 37.61
            accuracy = 8f
            time = System.currentTimeMillis()
            elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
        }
        compose.runOnUiThread { shadow.simulateLocation(location) }
        waitFor("Разовый GPS-фикс")
        fieldValue(lat, "55.75", "Synthetic fix should be visible before restoration")
        fieldValue(lon, "37.61", "Synthetic fix should be visible before restoration")
        restoration.emulateSavedInstanceStateRestore()
        fieldValue(lat, "", "Never restore GPS as manual latitude")
        fieldValue(lon, "", "Never restore GPS as manual longitude")
        compose.onNodeWithText("Разовый GPS-фикс", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Отклонение:", substring = true).assertDoesNotExist()
    }

    private fun enter(label: String, value: String) {
        compose.onNode(hasSetTextAction() and hasText(label)).performScrollTo().performTextReplacement(value)
    }

    private fun fieldValue(label: String, value: String, reason: String) {
        compose.onNode(hasSetTextAction() and hasText(label) and
            SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(value))).assertExists(reason)
    }

    private fun waitFor(text: String) {
        compose.waitUntil(15_000) {
            compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
