package ru.dikora.app.ui

import android.app.Application
import android.content.Context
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
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.RouteStore

/** User-entered synthetic ordinary route stops; no actual GPS, maps network, or guidance. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V359RouteCoordinatesRootUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Test fun activeRouteEditorStoresOptionalCoordinatesAndRejectsPartialOrOutOfRangeInput() {
        assertTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        val app=compose.activity.applicationContext
        val prefs=app.getSharedPreferences("dikora_routes_v1",Context.MODE_PRIVATE)
        val old=prefs.getString("routes",null)
        assertTrue(prefs.edit().remove("routes").commit())
        fun read()=RouteStore(app).load().getOrThrow()
        try {
            compose.setContent { DikoraApp() }
            compose.onNodeWithTag("release-v102-tab-MAP").performClick()
            compose.onNodeWithTag("v111-route-open").performScrollTo().performClick()
            compose.waitUntil(20_000){compose.onAllNodesWithTag("v111-route-add").fetchSemanticsNodes().isNotEmpty()}
            val list=compose.onNodeWithTag("v111-route-list")
            list.performScrollToNode(hasTestTag("v111-route-add"))
            compose.onNodeWithTag("v111-route-add").performClick()
            compose.onNodeWithTag("v111-route-title").performScrollTo().performTextReplacement("Мой маршрут")
            compose.onNodeWithTag("v111-route-stop-name").performScrollTo().performTextReplacement("Стоянка")
            compose.onNodeWithTag("v111-route-coordinates-toggle").assertExists().performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
            compose.onNodeWithTag("v111-route-stop-latitude").performScrollTo().performTextReplacement("55,75")
            compose.onNodeWithTag("v111-route-add-stop").performScrollTo().assertIsNotEnabled()
            compose.onNodeWithTag("v111-route-save").performScrollTo().assertIsNotEnabled()
            assertTrue(read().isEmpty())
            compose.onNodeWithTag("v111-route-stop-longitude").performScrollTo().performTextReplacement("37.62")
            compose.onNodeWithTag("v111-route-add-stop").performScrollTo().assertIsEnabled().performClick()
            compose.onNodeWithTag("v111-route-save").performScrollTo().assertIsEnabled().performClick()
            compose.waitUntil(20_000){read().any{it.title=="Мой маршрут"}}
            compose.waitUntil(20_000){compose.onAllNodesWithTag("v111-route-title").fetchSemanticsNodes().isEmpty()}
            val saved=read().single()
            assertEquals(PlaceCoordinates(55.75,37.62),saved.stops.single().coordinates)
            assertEquals("Стоянка",saved.stops.single().title)
            list.performScrollToNode(hasTestTag("v111-route-item-${saved.id}"))
            compose.onNodeWithTag("v111-route-item-${saved.id}").performClick()
            compose.onNodeWithTag("v111-route-stop-name").performScrollTo().performTextReplacement("Другая точка")
            compose.onNodeWithTag("v111-route-coordinates-toggle").performScrollTo().performClick()
            compose.onNodeWithTag("v111-route-stop-latitude").performScrollTo().performTextReplacement("90.00000000000000001")
            compose.onNodeWithTag("v111-route-stop-longitude").performScrollTo().performTextReplacement("37")
            compose.onNodeWithTag("v111-route-add-stop").performScrollTo().assertIsNotEnabled()
            compose.onNodeWithTag("v111-route-save").performScrollTo().assertIsNotEnabled()
            assertEquals(saved,read().single())
        } finally {
            assertTrue(prefs.edit().apply { if(old==null) remove("routes") else putString("routes",old) }.commit())
        }
    }
}
