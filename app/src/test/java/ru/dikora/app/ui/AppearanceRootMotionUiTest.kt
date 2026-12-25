package ru.dikora.app.ui

import android.content.Context
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PreferenceWriteResult
import ru.dikora.app.data.appearance.AppearanceMotion
import ru.dikora.app.data.appearance.AppearancePreferences
import ru.dikora.app.data.appearance.AppearanceSettings

/** Actual root non-map tab semantics during, not just after, the transition. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 2f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppearanceRootMotionUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun offNeverRetainsPreviousNonMapRouteAtFirstRenderedFrame() = checkRoutes(AppearanceMotion.OFF)
    @Test fun reducedNeverRetainsPreviousNonMapRouteDuringFade() = checkRoutes(AppearanceMotion.REDUCED)

    private fun checkRoutes(motion: AppearanceMotion) {
        val context = compose.activity.applicationContext
        val store = LocalStore(context)
        val oldAppearance = AppearancePreferences.read(context)
        val oldWelcome = store.hasCompletedWelcome
        val oldDark = store.isDarkTheme
        val resolver = context.contentResolver
        val oldScale = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        val appearance = AppearanceSettings(motion = motion)
        // The focused debug suite has the acceptance-pilot application ID. This
        // test never enters Weather or grants a city refresh; a missing region
        // also prevents a named city from being resolved by the pilot. Keep the
        // actual local/no-map-network conditions instead of rejecting the build.
        val mapNetwork = context.getSharedPreferences("map_network", Context.MODE_PRIVATE)
        assertNull("Require a clean synthetic guest without a home region", store.homeRegionId)
        assertFalse(mapNetwork.getBoolean("enabled", false))
        try {
            // Deliberately enable platform animation to exercise the stored OFF/REDUCED mode,
            // rather than accidentally proving the system-wide duration scale of zero.
            Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(true))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(false))
            assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.save(context, appearance))
            val raw = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
                .getString(AppearancePreferences.DOCUMENT_KEY, null)
            val motionToken = if (motion == AppearanceMotion.OFF) "off" else "reduced"
            assertEquals("3|neutral|default|outline|off|50|normal|comfortable|inherit|$motionToken", raw)
            var width = 0
            var font = 0f
            compose.setContent {
                val configuration = LocalConfiguration.current
                val density = LocalDensity.current
                SideEffect { width = configuration.screenWidthDp; font = density.fontScale }
                DikoraApp()
            }
            // Establish the ordinary real Outing hub before pausing the clock.
            val outing = bottomTab("Выезд")
            compose.waitUntil(20_000) { compose.onAllNodes(outing).fetchSemanticsNodes().size == 1 }
            compose.onNode(outing).assertIsDisplayed().assertIsEnabled().performClick()
            compose.waitForIdle()
            assertOnlyHub("Выезд", "outing")
            compose.runOnIdle {
                assertEquals(390, width)
                assertEquals(2f, font, 0f)
                assertEquals(appearance, AppearancePreferences.read(context))
            }
            compose.mainClock.autoAdvance = false

            fun selectMidTransition(label: String, hub: String) {
                val start = compose.mainClock.currentTime
                compose.onNode(bottomTab(label)).assertIsDisplayed().assertIsEnabled().performClick()
                // Two frames allow root recomposition and the transition's first frame,
                // but cannot settle the nominal 120ms REDUCED fade.
                compose.mainClock.advanceTimeByFrame()
                compose.mainClock.advanceTimeByFrame()
                assertTrue("Assert while motion can still be active", compose.mainClock.currentTime - start in 1L..64L)
                assertOnlyHub(label, hub)
            }
            selectMidTransition("Инструменты", "tools")
            // Immediately interrupt the live fade with another real bottom-tab choice.
            selectMidTransition("Ещё", "more")
            compose.mainClock.advanceTimeBy(320)
            assertOnlyHub("Ещё", "more")
            // The mid-animation assertions above measure the tab-transition behavior.
            // Exercise the real Android Back dispatcher separately with its normal
            // Compose auto-advance/idle synchronization (as the root launch tests do).
            // Do not assume its lifecycle/SideEffect callback updates in two frames.
            compose.mainClock.autoAdvance = true
            compose.waitForIdle()
            assertOnlyHub("Ещё", "more")
            compose.runOnIdle {
                val dispatcher = compose.activity.onBackPressedDispatcher
                assertTrue("The root must have an enabled Back callback", dispatcher.hasEnabledCallbacks())
                dispatcher.onBackPressed()
            }
            // Existing history policy requires More -> Tools for this exact route.
            // No retry, direct tab click, or fallback destination is allowed.
            try {
                compose.waitUntil(20_000) {
                    compose.onAllNodes(bottomTab("Инструменты") and isSelected()).fetchSemanticsNodes().size == 1 &&
                        compose.onAllNodes(hasTestTag("dalveter-hub-tools"), useUnmergedTree = true)
                            .fetchSemanticsNodes().size == 1
                }
            } catch (timeout: ComposeTimeoutException) {
                val selected = listOf("Главная", "Карта", "Выезд", "Инструменты", "Ещё").filter { label ->
                    compose.onAllNodes(bottomTab(label) and isSelected()).fetchSemanticsNodes().size == 1
                }
                val hubs = listOf("outing", "tools", "more").associateWith { hub ->
                    compose.onAllNodes(hasTestTag("dalveter-hub-$hub"), useUnmergedTree = true).fetchSemanticsNodes().size
                }
                throw AssertionError("Back must restore Tools once; selected=$selected hubs=$hubs", timeout)
            }
            assertOnlyHub("Инструменты", "tools")
            compose.runOnIdle {
                assertEquals(appearance, AppearancePreferences.read(context))
                assertNull(store.homeRegionId)
                assertFalse(mapNetwork.getBoolean("enabled", false))
            }
        } finally {
            compose.mainClock.autoAdvance = true
            Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, oldScale)
            assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.save(context, oldAppearance))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(oldDark))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(oldWelcome))
        }
    }

    private fun assertOnlyHub(label: String, active: String) {
        compose.onNode(bottomTab(label)).assertIsSelected()
        // This is the exact explicit city-pilot refresh action; no hub may expose it.
        compose.onNodeWithText("Получить прогноз").assertDoesNotExist()
        for (hub in listOf("outing", "tools", "more")) {
            // Unmerged tree is intentional: don't accept an outgoing screen merely
            // because its alpha is zero or an ancestor merges its semantics.
            val node = compose.onNodeWithTag("dalveter-hub-$hub", useUnmergedTree = true)
            if (hub == active) node.assertExists() else node.assertDoesNotExist()
        }
    }

    private fun bottomTab(label: String): SemanticsMatcher {
        val sibling = if (label == "Ещё") "Главная" else "Ещё"
        val role = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        return role and (hasText(label) or hasContentDescription(label)) and
            hasAnySibling(hasText(sibling) or hasContentDescription(sibling))
    }
}
