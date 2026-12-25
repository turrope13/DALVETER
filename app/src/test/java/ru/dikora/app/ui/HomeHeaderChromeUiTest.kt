package ru.dikora.app.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearancePreferences
import ru.dikora.app.data.appearance.AppearanceSettings

/** Synthetic guest Home only: real center taps open and dismiss existing local panels. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeHeaderChromeUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun opaqueHeaderKeepsFullTargetsAndExistingRoutes() = verify(390, 1f, false, AppearanceGlassMode.OFF)

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f)
    fun frostHeaderKeepsFullTargetsAndExistingRoutesAtDoubleFont() = verify(320, 2f, true, AppearanceGlassMode.FROST)

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f)
    fun clearHeaderKeepsFullTargetsAndExistingRoutesAtDoubleFont() = verify(320, 2f, false, AppearanceGlassMode.CLEAR)

    private fun verify(width: Int, font: Float, dark: Boolean, glass: AppearanceGlassMode) {
        val context = compose.activity.applicationContext
        val store = LocalStore(context)
        val prefs = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val key = AppearancePreferences.DOCUMENT_KEY
        val oldRaw = prefs.getString(key, null)
        val localPrefs = context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)
        val oldWelcome = if (localPrefs.contains("welcome_complete")) localPrefs.getBoolean("welcome_complete", false) else null
        val oldDark = if (localPrefs.contains("dark_theme")) localPrefs.getBoolean("dark_theme", false) else null
        val mapNetwork = context.getSharedPreferences("map_network", Context.MODE_PRIVATE)
        val legacy = localPrefs.getString("journal_entries", null)
        // Fail closed on non-empty legacy data before root Room can import it.
        assertTrue("Only absent or empty synthetic legacy input", legacy == null || legacy == "[]")
        assertTrue("Only a synthetic guest without a home region", store.homeRegionId == null)
        assertFalse("No map network consent in this fixture", mapNetwork.getBoolean("enabled", false))
        val appearance = AppearanceSettings(glassMode = glass, glassIntensity = 100)
        var androidWidth = 0
        var androidFont = 0f
        var composeDensity = 0f
        var composeFont = 0f
        try {
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(true))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(dark))
            assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.save(context, appearance))
            compose.setContent {
                val configuration = LocalContext.current.resources.configuration
                val density = LocalDensity.current
                SideEffect {
                    androidWidth = configuration.screenWidthDp
                    androidFont = configuration.fontScale
                    composeDensity = density.density
                    composeFont = density.fontScale
                }
                DikoraApp()
            }
            val home = hasTestTag("home-journal-CREATE")
            compose.waitUntil(15_000) { compose.onAllNodes(home).fetchSemanticsNodes().size == 1 }
            compose.runOnIdle {
                assertEquals(width, androidWidth)
                assertEquals(font, androidFont, 0f)
                assertEquals(1f, composeDensity, 0f)
                assertEquals(font, composeFont, 0f)
            }
            val header = compose.onNodeWithTag("home-header-chrome").assertIsDisplayed()
                .assertWidthIsEqualTo((width - 36).dp).assertHeightIsAtLeast(48.dp)
            if (font == 1f) header.assertHeightIsEqualTo(48.dp)
            val menu = target("menu", "Открыть меню")
            val overview = target("overview", "Уведомления и обзор")
            val title = compose.onNodeWithTag("home-header-title", useUnmergedTree = true).assertIsDisplayed()
            val left = menu.fetchSemanticsNode().boundsInRoot
            val right = overview.fetchSemanticsNode().boundsInRoot
            val brand = title.fetchSemanticsNode().boundsInRoot
            assertEquals("Brand centered between equal touch targets", (left.left + right.right) / 2f, brand.center.x, 1f)
            assertTrue("No target overlaps the title", left.right <= brand.left && brand.right <= right.left)
            val layouts = mutableListOf<TextLayoutResult>()
            title.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
            val layout = layouts.single()
            assertEquals("DALVETER", layout.layoutInput.text.text)
            assertEquals(font, layout.layoutInput.density.fontScale, 0f)
            assertTrue(layout.lineCount > 0)
            assertFalse(layout.didOverflowHeight || layout.multiParagraph.width > layout.layoutInput.constraints.maxWidth ||
                (0 until layout.lineCount).any(layout::isLineEllipsized))
            assertEquals("DALVETER".length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))

            val closeDrawer = compose.onNodeWithContentDescription("Закрыть меню")
            closeDrawer.assertIsNotDisplayed()
            menu.performTouchInput { click(center) }
            closeDrawer.assertIsDisplayed()
            compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
            closeDrawer.assertIsNotDisplayed()
            menu.assertIsDisplayed()

            overview.performTouchInput { click(center) }
            val detailed = hasTestTag("home-detailed-overview")
            compose.waitUntil(15_000) { compose.onAllNodes(detailed).fetchSemanticsNodes().size == 1 }
            compose.onNode(detailed).assertIsDisplayed()
            compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
            compose.waitUntil(15_000) { compose.onAllNodes(home).fetchSemanticsNodes().size == 1 }
            compose.onNode(detailed).assertDoesNotExist()
            target("menu", "Открыть меню").assertIsDisplayed()
            target("overview", "Уведомления и обзор").assertIsDisplayed()
            compose.runOnIdle {
                assertEquals(appearance, AppearancePreferences.read(context))
                assertTrue("Home region must remain unset", store.homeRegionId == null)
                assertFalse("No map consent may be enabled", mapNetwork.getBoolean("enabled", false))
                assertTrue("Legacy journal must remain unchanged", localPrefs.getString("journal_entries", null) == legacy)
            }
        } finally {
            // Restore the exact previous raw synthetic settings, including absent
            // keys and legacy appearance documents. No migration on test cleanup.
            val editor = prefs.edit()
            if (oldRaw == null) editor.remove(key) else editor.putString(key, oldRaw)
            assertTrue(editor.commit())
            assertTrue("Appearance fixture cleanup", prefs.getString(key, null) == oldRaw)
            val localEditor = localPrefs.edit()
            if (oldDark == null) localEditor.remove("dark_theme") else localEditor.putBoolean("dark_theme", oldDark)
            if (oldWelcome == null) localEditor.remove("welcome_complete") else localEditor.putBoolean("welcome_complete", oldWelcome)
            assertTrue(localEditor.commit())
            assertEquals(oldDark != null, localPrefs.contains("dark_theme"))
            assertEquals(oldWelcome != null, localPrefs.contains("welcome_complete"))
            assertEquals(oldDark ?: false, store.isDarkTheme)
            assertEquals(oldWelcome ?: false, store.hasCompletedWelcome)
        }
    }

    private fun target(key: String, description: String): SemanticsNodeInteraction {
        val role = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        val button = compose.onNode(hasTestTag("home-header-$key") and hasContentDescription(description) and role)
            .assertIsDisplayed().assertIsEnabled().assertHasClickAction()
            .assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp)
        val circle = compose.onNodeWithTag("home-header-glass-$key", useUnmergedTree = true).assertIsDisplayed()
            .assertWidthIsEqualTo(42.dp).assertHeightIsEqualTo(42.dp)
        circle.assert(hasClickAction().not())
        val touch = button.fetchSemanticsNode().boundsInRoot
        val visual = circle.fetchSemanticsNode().boundsInRoot
        assertTrue("Visual circle fits inside touch target", visual.left >= touch.left && visual.right <= touch.right &&
            visual.top >= touch.top && visual.bottom <= touch.bottom)
        assertEquals(touch.center.x, visual.center.x, 1f)
        assertEquals(touch.center.y, visual.center.y, 1f)
        return button
    }
}
