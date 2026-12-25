package ru.dikora.app.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.activity.ComponentActivity
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PreferenceWriteResult
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceIconStyle
import ru.dikora.app.data.appearance.AppearancePreferences
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.theme.DarkColors
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.LightColors
import ru.dikora.app.ui.theme.LocalAppearanceIconStyle
import ru.dikora.app.ui.theme.VioletDarkColors
import ru.dikora.app.ui.theme.VioletLightColors

/** Through real app routes, only confirmed cosmetic selections are persisted. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppearanceRootIntegrationUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun openPreviewCancelConfirmAndReadSavedAppearance() {
        val context = compose.activity.applicationContext
        val store = LocalStore(context)
        val oldWelcome = store.hasCompletedWelcome
        val oldAppearance = AppearancePreferences.read(context)
        val defaults = AppearanceSettings()
        val desired = AppearanceSettings(basePalette = AppearanceBasePalette.VIOLET, iconStyle = AppearanceIconStyle.ROUNDED)
        val prefs = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val key = AppearancePreferences.DOCUMENT_KEY
        val changes = CopyOnWriteArrayList<String?>()
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changedKey ->
            changes.add(changedKey)
        }
        try {
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(true))
            assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.save(context, defaults))
            val initialRaw = "3|neutral|default|outline|off|50|normal|comfortable|inherit|system"
            val desiredRaw = "3|violet|default|rounded|off|50|normal|comfortable|inherit|system"
            assertEquals(initialRaw, prefs.getString(key, null))
            // The listener sees changed-key events, not idempotent writes; register after the explicit fixture setup.
            prefs.registerOnSharedPreferenceChangeListener(listener)
            fun assertStored(expected: AppearanceSettings, raw: String, expectedChanges: List<String?>) {
                compose.waitForIdle()
                compose.runOnIdle {
                    assertEquals(expected, AppearancePreferences.read(context))
                    assertEquals(raw, prefs.getString(key, null))
                    assertEquals(expectedChanges, changes.toList())
                }
            }

            compose.setContent { DikoraApp() }
            val tab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
            val more = tab and (hasText("Ещё") or hasContentDescription("Ещё")) and
                hasAnySibling(hasText("Главная") or hasContentDescription("Главная"))
            val appearanceRoute = hasText("Оформление") and hasClickAction()
            val appearanceRoot = hasTestTag("dalveter-appearance")
            val baseChoice = hasTestTag("appearance-base-VIOLET")
            val packChoice = hasTestTag("appearance-pack-ROUNDED")
            val apply = hasTestTag("appearance-apply")
            val back = hasTestTag("appearance-back")
            val enabledBack = back and isEnabled()
            val disabledApply = apply and SemanticsMatcher.keyIsDefined(SemanticsProperties.Disabled)

            await(more).assertIsDisplayed().performTouchInput { click() }
            val hub = hasTestTag("dalveter-hub-more")
            val profile = hasText("Личный профиль") and hasClickAction() and hasAnyAncestor(hub)
            await(hub).performScrollToNode(profile)
            await(profile).performScrollTo().assertIsDisplayed().assertIsEnabled().performTouchInput { click() }
            fun openAppearance() {
                await(appearanceRoute).performScrollTo().assertIsDisplayed().assertIsEnabled().performTouchInput { click() }
                await(appearanceRoot).assertExists()
                compose.onNode(more).assertDoesNotExist()
            }

            openAppearance()
            assertStored(defaults, initialRaw, emptyList())
            compose.onNode(baseChoice).performScrollTo().assertIsDisplayed().assertIsEnabled().performTouchInput { click() }
            compose.onNode(baseChoice).assertIsSelected()
            compose.onNode(packChoice).performScrollTo().assertIsDisplayed().assertIsEnabled().performTouchInput { click() }
            compose.onNode(packChoice).assertIsSelected()
            // These are actual non-interactive preview cards, not fake navigation targets.
            listOf("Светлая тема", "Тёмная тема").forEach { label ->
                compose.onNodeWithText(label).performScrollTo().assertIsDisplayed().assertHasNoClickAction()
            }
            assertStored(defaults, initialRaw, emptyList())

            compose.onNode(apply).performScrollTo().assertIsEnabled().performTouchInput { click() }
            await(hasTestTag("appearance-cancel-confirm")).assertIsDisplayed().performTouchInput { click() }
            assertStored(defaults, initialRaw, emptyList())
            compose.onNode(baseChoice).assertIsSelected()
            compose.onNode(packChoice).assertIsSelected()

            compose.onNode(apply).performScrollTo().assertIsEnabled().performTouchInput { click() }
            await(hasTestTag("appearance-confirm")).assertIsDisplayed().performTouchInput { click() }
            // SharedPreferences can become visible before Compose receives CONFIRMED and releases settingsWriting.
            // Wait for BOTH durable exact readback and the actual confirmed root UI state.
            compose.waitUntil(15_000) {
                AppearancePreferences.read(context) == desired &&
                    prefs.getString(key, null) == desiredRaw &&
                    compose.onAllNodes(enabledBack).fetchSemanticsNodes().size == 1 &&
                    compose.onAllNodes(disabledApply).fetchSemanticsNodes().size == 1 &&
                    changes.toList() == listOf(key)
            }
            assertStored(desired, desiredRaw, listOf(key))
            compose.onNode(back).performScrollTo().assertIsEnabled().assertIsDisplayed().performTouchInput { click() }
            await(more).assertIsSelected()
            compose.onNode(appearanceRoot).assertDoesNotExist()
            assertStored(desired, desiredRaw, listOf(key))

            // Reopen from the retained real Profile screen, not from stale modal composition.
            openAppearance()
            compose.onNode(baseChoice).performScrollTo().assertIsDisplayed().assertIsSelected()
            compose.onNode(packChoice).performScrollTo().assertIsDisplayed().assertIsSelected()
            compose.onNode(apply).performScrollTo().assertIsNotEnabled()
            listOf("Светлая тема", "Тёмная тема").forEach { label ->
                compose.onNodeWithText(label).performScrollTo().assertIsDisplayed().assertHasNoClickAction()
            }
            assertStored(desired, desiredRaw, listOf(key))
            compose.onNode(back).performScrollTo().assertIsDisplayed().assertIsEnabled().performTouchInput { click() }
            await(more).assertIsSelected()
            assertStored(desired, desiredRaw, listOf(key))
        } finally {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
            assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.save(context, oldAppearance))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(oldWelcome))
        }
    }

    /** Exercise the actual composition-local scheme and icon provider used by the app root. */
    @Test fun rootThemeCompositionSelectsExactNeutralAndVioletColorsAndIconPack() {
        val selection = mutableStateOf(AppearanceSettings())
        val dark = mutableStateOf(false)
        var observed: Pair<ColorScheme, AppearanceIconStyle>? = null
        compose.setContent {
            DikoraAppearanceTheme(dark.value, selection.value) {
                val scheme = MaterialTheme.colorScheme
                val pack = LocalAppearanceIconStyle.current
                SideEffect { observed = scheme to pack }
                Text("Синтетическая контрольная палитра")
            }
        }

        fun assertObserved(expected: ColorScheme, pack: AppearanceIconStyle) {
            compose.waitForIdle()
            compose.runOnIdle {
                val (actual, actualPack) = requireNotNull(observed)
                // Independently chosen base objects: don't compare the resolver with itself.
                assertEquals(expected.primary, actual.primary)
                assertEquals(expected.onPrimary, actual.onPrimary)
                assertEquals(expected.primaryContainer, actual.primaryContainer)
                assertEquals(expected.onPrimaryContainer, actual.onPrimaryContainer)
                assertEquals(expected.background, actual.background)
                assertEquals(expected.surface, actual.surface)
                assertEquals(expected.onSurface, actual.onSurface)
                assertEquals(expected.errorContainer, actual.errorContainer)
                assertEquals(pack, actualPack)
            }
        }

        assertNotEquals(LightColors.primary, VioletLightColors.primary)
        assertNotEquals(DarkColors.primary, VioletDarkColors.primary)
        assertObserved(LightColors, AppearanceIconStyle.OUTLINE)
        compose.runOnIdle {
            selection.value = AppearanceSettings(basePalette = AppearanceBasePalette.VIOLET,
                iconStyle = AppearanceIconStyle.ROUNDED)
        }
        assertObserved(VioletLightColors, AppearanceIconStyle.ROUNDED)
        compose.runOnIdle { dark.value = true }
        assertObserved(VioletDarkColors, AppearanceIconStyle.ROUNDED)
        compose.runOnIdle { selection.value = AppearanceSettings() }
        assertObserved(DarkColors, AppearanceIconStyle.OUTLINE)
    }

    private fun await(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        compose.waitUntil(15_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
        return compose.onNode(matcher)
    }
}
