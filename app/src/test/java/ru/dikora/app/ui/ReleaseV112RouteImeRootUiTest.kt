package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import ru.dikora.app.ReleaseV102App
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.map.RouteStore
import ru.dikora.app.ui.screens.LocalRouteWriter
import java.util.UUID

/** Synthetic inset geometry, real root composition and physical Compose touch dispatch.
 * This is not a system-IME/emulator acceptance result. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 2f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV112RouteImeRootUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun insetKeepsActualAddSaveAndDoneReachableWithoutDiscardingDraftAndRestoresWindowMode() {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        val app = RuntimeEnvironment.getApplication()
        val raw = app.getSharedPreferences("v112-insets-" + UUID.randomUUID(), Context.MODE_PRIVATE)
        val store = RouteStore(raw)
        val local = LocalStore(app)
        val writer = LocalRouteWriter()
        val keyboardHeight = 360
        var forcedIme by mutableStateOf(WindowInsets(0, 0, 0, 0))
        compose.setContent {
            ReleaseV102App(app, local, routeStoreOverride = store, routeWriterOverride = writer,
                routeImeInsetsOverride = forcedIme)
        }
        val originalMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN or
            WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
        compose.runOnIdle { compose.activity.window.setSoftInputMode(originalMode) }
        compose.onNodeWithTag("release-v102-tab-MAP").performClick()
        compose.onNodeWithTag("v111-route-open").performScrollTo().performClick()
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("v111-route-add").fetchSemanticsNodes().size == 1 }
        compose.runOnIdle {
            assertEquals(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN, compose.activity.window.attributes.softInputMode)
        }
        compose.onNodeWithTag("v111-route-list").performScrollToNode(hasTestTag("v111-route-add"))
        compose.onNodeWithTag("v111-route-add").performTouchInput { click() }
        val title = compose.onNodeWithTag("v111-route-title")
        val stop = compose.onNodeWithTag("v111-route-stop-name")
        title.performScrollTo().performTouchInput { click() }
        title.assertIsFocused().performTextReplacement("Маршрут с клавиатурой")
        title.performImeAction()
        title.assertIsNotFocused().assertTextContains("Маршрут с клавиатурой")
        assertTrue(store.load().getOrThrow().isEmpty())
        stop.performScrollTo().performTouchInput { click() }
        stop.assertIsFocused().performTextReplacement("Проверенная точка")
        compose.runOnIdle { forcedIme = WindowInsets(0, 0, 0, keyboardHeight) }
        // System Back reaching Compose while IME occupies space is not permission to discard.
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        stop.assertIsNotFocused().assertTextContains("Проверенная точка")
        compose.onNodeWithTag("v111-route-editor").assertExists()
        compose.onNodeWithTag("v112-route-discard-dialog").assertDoesNotExist()
        val shellBottom = compose.onNodeWithTag("release-v102-shell").getBoundsInRoot().bottom.value
        fun touchAboveIme(tag: String) {
            val control = compose.onNodeWithTag(tag)
            control.performScrollTo().assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp)
            val bounds = control.getUnclippedBoundsInRoot()
            val visible = control.getBoundsInRoot()
            assertTrue("control $tag overlaps synthetic IME: $bounds", bounds.bottom.value <= shellBottom-keyboardHeight+1f)
            assertEquals("control $tag is partially clipped", (bounds.bottom - bounds.top).value, (visible.bottom - visible.top).value, 1f)
            control.performTouchInput { click() }
        }
        touchAboveIme("v111-route-add-stop")
        compose.onNodeWithText("Проверенная точка").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Без координат").performScrollTo().assertIsDisplayed()
        assertTrue(store.load().getOrThrow().isEmpty())
        touchAboveIme("v111-route-save")
        compose.waitUntil(20_000) {
            compose.onAllNodesWithTag("v111-route-add").fetchSemanticsNodes().size == 1
        }
        val saved = store.load().getOrThrow().single()
        assertEquals("Маршрут с клавиатурой", saved.title)
        assertEquals("Проверенная точка", saved.stops.single().title)
        assertNull(saved.stops.single().coordinates)
        assertFalse(saved.returnToStart)
        compose.runOnIdle { forcedIme = WindowInsets(0, 0, 0, 0) }
        compose.onNodeWithTag("v111-route-list").performScrollToNode(hasTestTag("v111-route-item-${saved.id}"))
        compose.onNodeWithTag("v111-route-item-${saved.id}").performTouchInput { click() }
        compose.onNodeWithText("Проверенная точка").performScrollTo().assertIsDisplayed()
        // Clean editor/list Back stays unchanged.
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag("v111-route-list").assertExists()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithContentDescription("Обзор Северной Евразии").assertExists()
        compose.runOnIdle { assertEquals(originalMode, compose.activity.window.attributes.softInputMode) }
        assertEquals(listOf(saved), store.load().getOrThrow())
    }
}
