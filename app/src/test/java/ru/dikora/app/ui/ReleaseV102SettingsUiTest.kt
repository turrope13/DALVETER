package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.remember
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.screens.*
import ru.dikora.app.ui.theme.DikoraAppearanceTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "ru-rRU-w390dp-h844dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV102SettingsUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @Test fun guestSettingsUseConfirmedLocalStoresAndActualAppearanceEditor() {
        val ctx = compose.activity.applicationContext
        val localPrefs = ctx.getSharedPreferences("v102-settings-ui-test", Context.MODE_PRIVATE)
        val appearancePrefs = ctx.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
        check(localPrefs.edit().clear().commit())
        check(appearancePrefs.edit().clear().commit())
        lateinit var state: ReleaseV102SettingsState
        compose.setContent {
            val store = remember { LocalStore(localPrefs) }
            val settings = rememberReleaseV102SettingsState(ctx, store)
            androidx.compose.runtime.SideEffect { state = settings }
            DikoraAppearanceTheme(settings.darkTheme, settings.appearance) { ReleaseV102SettingsScreen(settings) }
        }
        compose.onNodeWithTag("v102-settings-guest").assertExists()
        compose.onNodeWithTag("v102-settings-dark").performClick()
        compose.waitUntil(20_000) { state.darkTheme && !state.saving }
        assertTrue(LocalStore(localPrefs).isDarkTheme)
        compose.onNodeWithTag("v102-settings-dark").assertIsOn()
        compose.runOnIdle { state.chooseHomeRegion("RU-MOS") }
        compose.waitUntil(20_000) { state.homeRegionId == "RU-MOS" && !state.saving }
        assertEquals("RU-MOS", LocalStore(localPrefs).homeRegionId)
        compose.waitUntil(20_000) { compose.onAllNodesWithText("Московская область").fetchSemanticsNodes().isNotEmpty() }
        // Open the existing real appearance editor rather than building a disconnected preview.
        compose.onNodeWithTag("v102-settings-appearance").performScrollTo().performClick()
        compose.onNodeWithTag("v102-settings-appearance-editor").assertExists()
        val wanted = AppearanceSettings(basePalette = AppearanceBasePalette.STONE_V2, density = AppearanceDensity.COMPACT)
        compose.runOnIdle { state.applyAppearance(wanted) }
        compose.waitUntil(20_000) { AppearancePreferences.readForRoot(ctx) == wanted }
        compose.waitUntil(20_000) { state.appearance == wanted && !state.saving }
        compose.runOnIdle { assertEquals(wanted, state.appearance) }
        assertTrue(LocalStore(localPrefs).isDarkTheme)
        assertEquals("RU-MOS", LocalStore(localPrefs).homeRegionId)
        assertEquals(wanted, AppearancePreferences.readForRoot(ctx))
    }
}
