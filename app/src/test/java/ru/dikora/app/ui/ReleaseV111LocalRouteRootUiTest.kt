package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.BuildConfig
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.RouteStore
import ru.dikora.app.data.map.RouteStop
import ru.dikora.app.data.map.SavedRoute

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 2f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV111LocalRouteRootUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun localRouteCreateRenameAppendKeepsExistingCoordinatesIdsAndPlanLink() {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        val app = RuntimeEnvironment.getApplication()
        val prefs = app.getSharedPreferences("dikora_routes_v1", Context.MODE_PRIVATE)
        val oldLibrary = prefs.getString("routes", null)
        val oldLink = prefs.getString("plan_route:fixture-plan", null)
        assertTrue(prefs.edit().remove("routes").remove("plan_route:fixture-plan").commit())
        val firstStop = RouteStop("fixture-stop", "Старая точка", PlaceCoordinates(10.0, 20.0))
        val original = SavedRoute("fixture-route", "Старый маршрут", listOf(firstStop), returnToStart = true)
        val separate = SavedRoute("fixture-other", "Другой маршрут", listOf(RouteStop("fixture-other-stop", "Другая точка", null)))
        fun read() = RouteStore(app).load().getOrThrow()
        try {
            RouteStore(app).save(original).getOrThrow()
            RouteStore(app).save(separate).getOrThrow()
            RouteStore(app).linkPlan("fixture-plan", original.id).getOrThrow()
            assertEquals(original.id, prefs.getString("plan_route:fixture-plan", null))
            compose.setContent { DikoraApp() }
            compose.onNodeWithTag("release-v102-tab-MAP").assertIsDisplayed().performClick()
            compose.onNodeWithContentDescription("Обзор Северной Евразии").assertExists()
            compose.onNodeWithTag("v111-route-open").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
            compose.waitUntil(20_000) { compose.onAllNodesWithTag("v111-route-add").fetchSemanticsNodes().size == 1 }
            val list = compose.onNodeWithTag("v111-route-list")
            list.performScrollToNode(hasTestTag("v111-route-add"))
            compose.onNodeWithTag("v111-route-add").assertIsDisplayed().performClick()
            compose.onNodeWithTag("v111-route-title").performScrollTo().performTextReplacement("Новый маршрут")
            compose.onNodeWithTag("v111-route-stop-name").performScrollTo().performTextReplacement("Новая точка")
            compose.onNodeWithTag("v111-route-add-stop").performScrollTo().performClick()
            compose.onNodeWithTag("v111-route-save").performScrollTo().performClick()
            compose.waitUntil(20_000) { read().any { it.title == "Новый маршрут" } }
            compose.waitUntil(20_000) { compose.onAllNodesWithTag("v111-route-title").fetchSemanticsNodes().isEmpty() }
            val added = read().single { it.title == "Новый маршрут" }
            assertEquals("Новая точка", added.stops.single().title)
            assertNull(added.stops.single().coordinates)
            assertNotEquals(original.id, added.id)
            assertEquals(original, read().single { it.id == original.id })
            assertEquals(separate, read().single { it.id == separate.id })
            list.performScrollToNode(hasTestTag("v111-route-item-fixture-route"))
            compose.onNodeWithTag("v111-route-item-fixture-route").performClick()
            compose.onNodeWithTag("v111-route-title").performScrollTo().performTextReplacement("Маршрут обновлён")
            compose.onNodeWithTag("v111-route-stop-name").performScrollTo().performTextReplacement("Дополнительная точка")
            compose.onNodeWithTag("v111-route-add-stop").performScrollTo().performClick()
            compose.onNodeWithTag("v111-route-save").performScrollTo().performClick()
            compose.waitUntil(20_000) { read().any { it.id == original.id && it.title == "Маршрут обновлён" && it.stops.size == 2 } }
            compose.waitUntil(20_000) { compose.onAllNodesWithTag("v111-route-title").fetchSemanticsNodes().isEmpty() }
            val after = read()
            val edited = after.single { it.id == original.id }
            assertEquals(firstStop, edited.stops.first())
            assertEquals("Дополнительная точка", edited.stops.last().title)
            assertNull(edited.stops.last().coordinates)
            assertTrue(edited.returnToStart)
            assertEquals(separate, after.single { it.id == separate.id })
            assertEquals(added, after.single { it.id == added.id })
            assertEquals(original.id, RouteStore(app).linkedRouteId("fixture-plan").getOrThrow())
            compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
            compose.onNodeWithContentDescription("Обзор Северной Евразии").assertExists()
            for (tab in listOf("HOME", "MAP", "COMMUNITY", "REFERENCE", "SETTINGS")) {
                compose.onNodeWithTag("release-v102-tab-$tab").assertExists()
            }
        } finally {
            assertTrue(prefs.edit().apply {
                if (oldLibrary == null) remove("routes") else putString("routes", oldLibrary)
                if (oldLink == null) remove("plan_route:fixture-plan") else putString("plan_route:fixture-plan", oldLink)
            }.commit())
        }
    }
}
