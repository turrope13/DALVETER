package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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
import ru.dikora.app.ReleaseV102App
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.map.RouteStore
import ru.dikora.app.ui.screens.LocalRouteWriter
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 2f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV112RouteDiscardRootUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun dirtyBackCancelRetainsNamedPointAndPendingTextThenExplicitDiscardDoesNotPersist() {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        val app = RuntimeEnvironment.getApplication()
        val raw = app.getSharedPreferences("v112-discard-" + UUID.randomUUID(), Context.MODE_PRIVATE)
        val store = RouteStore(raw)
        val local = LocalStore(app)
        val writer = LocalRouteWriter()
        compose.setContent { ReleaseV102App(app, local, routeStoreOverride = store, routeWriterOverride = writer) }
        compose.onNodeWithTag("release-v102-tab-MAP").performClick()
        compose.onNodeWithTag("v111-route-open").performScrollTo().performClick()
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("v111-route-add").fetchSemanticsNodes().size == 1 }
        compose.onNodeWithTag("v111-route-list").performScrollToNode(hasTestTag("v111-route-add"))
        compose.onNodeWithTag("v111-route-add").performClick()
        compose.onNodeWithTag("v111-route-title").performScrollTo().performTextReplacement("Черновик маршрута")
        compose.onNodeWithTag("v111-route-stop-name").performScrollTo().performTextReplacement("Добавленная точка")
        compose.onNodeWithTag("v111-route-add-stop").performScrollTo().performTouchInput { click() }
        compose.onNodeWithTag("v111-route-stop-name").performScrollTo().performTextReplacement("Несохранённый ввод")
        // A dirty draft may not silently vanish through the explicit back affordance.
        compose.onNodeWithTag("v111-route-editor-back").performScrollTo().performTouchInput { click() }
        compose.onNodeWithTag("v112-route-discard-dialog").assertExists()
        compose.onNodeWithTag("v112-route-discard-cancel").assertIsDisplayed().performTouchInput { click() }
        compose.onNodeWithTag("release-v102-tab-HOME").assertIsNotEnabled()
        compose.onNodeWithTag("v111-route-title").performScrollTo().assertTextContains("Черновик маршрута")
        compose.onNodeWithText("Добавленная точка").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("v111-route-stop-name").performScrollTo().assertTextContains("Несохранённый ввод")
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag("v112-route-discard-dialog").assertExists()
        compose.onNodeWithTag("v112-route-discard-confirm").assertIsDisplayed().performTouchInput { click() }
        compose.onNodeWithTag("v111-route-list").assertExists()
        compose.onNodeWithTag("release-v102-tab-HOME").assertIsEnabled()
        assertTrue(raw.all.isEmpty())
        assertTrue(store.load().getOrThrow().isEmpty())
    }
}
