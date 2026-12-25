package ru.dikora.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardOpenOption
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
import ru.dikora.app.data.appearance.AppearanceCardShape
import ru.dikora.app.data.appearance.AppearanceDensity
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearanceIconStyle
import ru.dikora.app.data.appearance.AppearanceMotion
import ru.dikora.app.data.appearance.AppearancePreferences
import ru.dikora.app.data.appearance.AppearanceSettings

/** Actual guest Profile after navigating from the real app root; synthetic preferences only.
 * These matching light/dark screenshots show one confirmed v3 setting combination. No map,
 * account, backup, network, permission or personal-data operation is activated. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterProfileGlassCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val desired = AppearanceSettings(
        iconStyle = AppearanceIconStyle.ROUNDED,
        glassMode = AppearanceGlassMode.FROST,
        glassIntensity = 75,
        cardShape = AppearanceCardShape.ROUNDED,
        density = AppearanceDensity.COMPACT,
        motion = AppearanceMotion.OFF,
    )

    @Test fun profileGlassLight() = render(false, "redesign-profile-glass-light")
    @Test fun profileGlassDark() = render(true, "redesign-profile-glass-dark")

    private fun render(dark: Boolean, name: String) {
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
        try {
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(true))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(dark))
            assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.save(context, desired))
            assertEquals(PROFILE_RAW, prefs.getString(key, null))
            assertEquals(desired, AppearancePreferences.read(context))
            compose.activityRule.scenario.onActivity { it.enableEdgeToEdge() }
            var width = 0
            var height = 0
            var density = 0f
            var font = 0f
            compose.setContent {
                val configuration = LocalConfiguration.current
                val localDensity = LocalDensity.current
                SideEffect {
                    width = configuration.screenWidthDp
                    height = configuration.screenHeightDp
                    density = localDensity.density
                    font = localDensity.fontScale
                }
                DikoraApp()
            }
            await(tab("Главная")).assertIsDisplayed().assertIsSelected()
            compose.runOnIdle {
                assertEquals(390, width)
                assertEquals(844, height)
                assertEquals(1f, density, 0f)
                assertEquals(1f, font, 0f)
                assertEquals(dark, store.isDarkTheme)
            }
            await(tab("Ещё")).assertIsDisplayed().performClick()
            val moreHub = hasTestTag("dalveter-hub-more")
            val profile = hasText("Личный профиль") and hasClickAction() and hasAnyAncestor(moreHub)
            await(moreHub).performScrollToNode(profile)
            await(profile).performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
            await(tab("Ещё")).assertIsSelected()
            val hero = await(hasTestTag("profile-hero"))
            await(hasText("Профиль") and hasAnyAncestor(hasTestTag("profile-hero"))).assertExists()

            // The first viewport is intentionally captured before any Profile scroll.
            // performScrollTo() after a lower row would align the hero flush to the visible
            // top and conceal its normal 8dp scroll-content inset.
            hero.assertIsDisplayed().assertWidthIsEqualTo(358.dp)
            assertUnclipped(hero, "Initial Profile hero")
            val initialHeroBounds = hero.getBoundsInRoot()
            assertTrue("Initial Profile header must have its normal top inset", initialHeroBounds.top >= 8.dp)
            assertEquals(16f, initialHeroBounds.left.value, 1f)
            assertEquals(374f, initialHeroBounds.right.value, 1f)
            val initialAccount = await(hasTestTag("profile-row-account") and hasText("Мой профиль") and hasClickAction())
                .assertIsDisplayed().assertIsEnabled().assertWidthIsEqualTo(358.dp)
            assertUnclipped(initialAccount, "Initial Profile first row")
            val initialAccountBounds = initialAccount.getBoundsInRoot()
            assertEquals(initialHeroBounds.left.value, initialAccountBounds.left.value, 1f)
            assertEquals(initialHeroBounds.right.value, initialAccountBounds.right.value, 1f)
            val initialBadge = compose.onNodeWithTag("profile-row-badge-account", useUnmergedTree = true)
                .assertIsDisplayed().assertWidthIsEqualTo(44.dp).assertHeightIsEqualTo(44.dp)
            val initialChevron = compose.onNodeWithTag("profile-row-chevron-account", useUnmergedTree = true)
                .assertIsDisplayed().assertWidthIsEqualTo(30.dp).assertHeightIsEqualTo(30.dp)
            assertEquals(initialBadge.fetchSemanticsNode().boundsInRoot.center.y,
                initialChevron.fetchSemanticsNode().boundsInRoot.center.y, 1f)
            compose.runOnIdle {
                assertEquals(dark, store.isDarkTheme)
                assertEquals(PROFILE_RAW, prefs.getString(key, null))
                assertEquals(desired, AppearancePreferences.read(context))
                assertTrue("Home region must remain unset", store.homeRegionId == null)
                assertFalse("No map consent may be enabled", mapNetwork.getBoolean("enabled", false))
                assertTrue("Legacy journal must remain unchanged", localPrefs.getString("journal_entries", null) == legacy)
            }
            capture(name)

            // Confirm all real destinations are reachable without activating account,
            // settings, offline storage, archive or licensing actions.
            listOf("account" to "Мой профиль", "appearance" to "Оформление",
                "control" to "Центр управления", "offline" to "Офлайн-центр",
                "backup" to "Резервное копирование", "licenses" to "Лицензии и авторство").forEach { (tag, text) ->
                assertAction(tag, text)
            }
            compose.onNodeWithTag("profile-theme-toggle").performScrollTo().assertIsDisplayed()
            // The description about archive copies is read only; never produce a backup here.
            await(hasText("Доступность функций без сети и состояние локальных данных можно проверить в офлайн-центре. Архив помогает сохранить копию данных."))
                .performScrollTo().assertIsDisplayed()
            // This existing local disclosure is a read-only dialog, not a permission request.
            assertAction("data-access", "Данные и доступ").performClick()
            await(hasText("На устройстве")).assertExists()
            val warning = hasText("Не вводите личные данные и координаты.", substring = true)
            await(warning).performScrollTo().assertIsDisplayed()
            await(hasText("Закрыть") and hasClickAction()).assertIsDisplayed().performClick()
            compose.waitUntil(20_000) { compose.onAllNodes(warning).fetchSemanticsNodes().isEmpty() }
            // Returning from lower read-only content must still reach the whole hero and cards.
            // This later scroll-aligned state is verified, not used as initial-view evidence.
            hero.performScrollTo().assertIsDisplayed().assertWidthIsEqualTo(358.dp)
            assertUnclipped(hero, "Profile hero")
            compose.onNodeWithTag("profile-hero-badge", useUnmergedTree = true)
                .assertIsDisplayed().assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp)
            val account = await(hasTestTag("profile-row-account") and hasText("Мой профиль") and hasClickAction())
                .assertIsDisplayed().assertIsEnabled()
            assertUnclipped(account, "Profile first row")
            compose.onNodeWithTag("profile-row-badge-account", useUnmergedTree = true)
                .assertIsDisplayed().assertWidthIsEqualTo(44.dp).assertHeightIsEqualTo(44.dp)
            compose.onNodeWithTag("profile-row-chevron-account", useUnmergedTree = true)
                .assertIsDisplayed().assertWidthIsEqualTo(30.dp).assertHeightIsEqualTo(30.dp)
            compose.runOnIdle {
                assertEquals(dark, store.isDarkTheme)
                assertEquals(PROFILE_RAW, prefs.getString(key, null))
                assertEquals(desired, AppearancePreferences.read(context))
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

    private fun assertAction(tag: String, text: String): SemanticsNodeInteraction {
        val action = await(hasTestTag("profile-row-$tag") and hasText(text) and hasClickAction())
            .performScrollTo().assertIsDisplayed().assertIsEnabled()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        assertUnclipped(action, text)
        return action
    }

    private fun tab(label: String): SemanticsMatcher {
        val sibling = if (label == "Ещё") "Главная" else "Ещё"
        return SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and
            (hasText(label) or hasContentDescription(label)) and
            hasAnySibling(hasText(sibling) or hasContentDescription(sibling))
    }

    private fun await(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        compose.waitUntil(20_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
        return compose.onNode(matcher)
    }

    private fun assertUnclipped(node: SemanticsNodeInteraction, label: String) {
        val visible = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        assertEquals("$label clipped width", (full.right - full.left).value, (visible.right - visible.left).value, 1f)
        assertEquals("$label clipped height", (full.bottom - full.top).value, (visible.bottom - visible.top).value, 1f)
    }

    private fun capture(name: String) {
        check(name in CAPTURE_NAMES)
        val output = System.getProperty("dalveter.previewDir") ?: return
        val directory = File(output)
        check(directory.isDirectory)
        compose.waitForIdle()
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            check(view.width == 390 && view.height == 844) { "Expected exact 390x844 host" }
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                val sampledColors = mutableSetOf<Int>()
                for (y in 20 until bitmap.height step 20) for (x in 20 until bitmap.width step 20) {
                    sampledColors.add(bitmap.getPixel(x, y))
                }
                check(sampledColors.size >= 6) { "Capture has insufficient pixel variation" }
                Files.newOutputStream(File(directory, "$name.png").toPath(),
                    StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            } finally { bitmap.recycle() }
        }
    }

    private companion object {
        const val PROFILE_RAW = "3|neutral|default|rounded|frost|75|rounded|compact|inherit|off"
        val CAPTURE_NAMES = setOf("redesign-profile-glass-light", "redesign-profile-glass-dark")
    }
}
