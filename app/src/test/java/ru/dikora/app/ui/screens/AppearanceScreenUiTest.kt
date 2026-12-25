package ru.dikora.app.ui.screens

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceIconStyle
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.theme.DarkColors
import ru.dikora.app.ui.theme.DikoraTheme
import ru.dikora.app.ui.theme.LightColors
import ru.dikora.app.ui.theme.VioletLightColors
import ru.dikora.app.ui.theme.VioletDarkColors
import ru.dikora.app.ui.theme.appearanceColorScheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppearanceScreenUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun invalidColourCannotApplyAndValidColourAndPackNeedConfirmationAtDoubleFont() {
        val submitted = mutableListOf<AppearanceSettings>()
        render(AppearanceSettings(), submitted)
        val field = compose.onNodeWithTag("appearance-hex")
        val apply = compose.onNodeWithTag("appearance-apply")
        field.performScrollTo().performTextReplacement("not-hex")
        apply.assertIsNotEnabled()
        field.performScrollTo().performTextReplacement("12ab34")
        compose.onNodeWithTag("appearance-base-VIOLET").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithTag("appearance-pack-ROUNDED").performScrollTo()
            .assertHeightIsAtLeast(48.dp).performClick().assertIsSelected()
        compose.runOnIdle { assertTrue(submitted.isEmpty()) }
        apply.performScrollTo().assertIsEnabled().assertHeightIsAtLeast(48.dp).performClick()
        compose.runOnIdle { assertTrue(submitted.isEmpty()) }
        compose.onNodeWithTag("appearance-confirm").assertIsDisplayed().performClick()
        compose.runOnIdle {
            assertEquals(listOf(AppearanceSettings("#12AB34", AppearanceIconStyle.ROUNDED, AppearanceBasePalette.VIOLET)), submitted)
        }
    }

    @Test fun resettingDraftDoesNotApplyUntilExplicitConfirmation() {
        val submitted = mutableListOf<AppearanceSettings>()
        render(AppearanceSettings("#13845A", AppearanceIconStyle.ROUNDED, AppearanceBasePalette.VIOLET), submitted)
        compose.onNodeWithTag("appearance-reset").performScrollTo().performClick()
        compose.onNodeWithTag("appearance-base-NEUTRAL").performScrollTo().assertIsSelected()
        compose.onNodeWithTag("appearance-accent-default").performScrollTo().assertIsSelected()
        compose.onNodeWithTag("appearance-pack-OUTLINE").performScrollTo().assertIsSelected()
        compose.runOnIdle { assertTrue(submitted.isEmpty()) }
        compose.onNodeWithTag("appearance-apply").performScrollTo().performClick()
        compose.onNodeWithTag("appearance-cancel-confirm").performClick()
        compose.runOnIdle { assertTrue(submitted.isEmpty()) }
        compose.onNodeWithTag("appearance-apply").performScrollTo().performClick()
        compose.onNodeWithTag("appearance-confirm").performClick()
        compose.runOnIdle { assertEquals(listOf(AppearanceSettings()), submitted) }
    }

    @Test fun hueChoosesCanonicalSeedAndDoesNotSaveItAutomatically() {
        val submitted = mutableListOf<AppearanceSettings>()
        render(AppearanceSettings(), submitted)
        compose.onNodeWithTag("appearance-hue").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { action -> assertTrue(action(180f)) }
        compose.runOnIdle { assertTrue(submitted.isEmpty()) }
        compose.onNodeWithTag("appearance-apply").performScrollTo().performClick()
        compose.onNodeWithTag("appearance-confirm").performClick()
        compose.runOnIdle {
            assertEquals(listOf(AppearanceSettings("#4FD1D1", AppearanceIconStyle.OUTLINE)), submitted)
        }
    }

    @Test fun pendingSaveDisablesRepeatAndExternalFailureRemainsVisibleWithoutPretendingSuccess() {
        val pending = mutableStateOf(false)
        val problem = mutableStateOf<String?>(null)
        val submitted = mutableListOf<AppearanceSettings>()
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                DikoraTheme(darkTheme = false) {
                    Box(Modifier.size(320.dp, 700.dp)) {
                        AppearanceScreen(
                            current = AppearanceSettings(),
                            previewScheme = { settings, dark -> testPreviewScheme(settings, dark) },
                            onApply = { submitted += it; problem.value = null; pending.value = true },
                            onBack = {},
                            saving = pending.value,
                            applyError = problem.value,
                        )
                    }
                }
            }
        }
        val apply = compose.onNodeWithTag("appearance-apply")
        val problemText = compose.onNodeWithText("Синтетическая ошибка записи")
        // Without an error and with no changed settings, submission remains disabled.
        apply.performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("appearance-accent-ocean").performScrollTo().performClick()
        apply.performScrollTo().performClick()
        compose.onNodeWithTag("appearance-confirm").performClick()
        apply.assertIsNotEnabled()
        compose.runOnIdle { pending.value = false; problem.value = "Синтетическая ошибка записи" }
        problemText.performScrollTo().assertIsDisplayed()
        apply.assertIsEnabled()
        compose.runOnIdle { assertEquals(listOf(AppearanceSettings("#246BD6")), submitted) }

        // The failure must not make an invalid draft writable. Returning to the current
        // confirmed draft is nevertheless a valid explicit reconciliation after the error.
        compose.onNodeWithTag("appearance-hex").performScrollTo().performTextReplacement("not-hex")
        apply.performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("appearance-reset").performScrollTo().performClick()
        compose.onNodeWithTag("appearance-base-NEUTRAL").performScrollTo().assertIsSelected()
        compose.onNodeWithTag("appearance-accent-default").performScrollTo().assertIsSelected()
        compose.onNodeWithTag("appearance-pack-OUTLINE").performScrollTo().assertIsSelected()
        problemText.performScrollTo().assertIsDisplayed()
        compose.runOnIdle { assertEquals(1, submitted.size) }
        apply.performScrollTo().assertIsEnabled().performClick()
        compose.onNodeWithTag("appearance-cancel-confirm").performClick()
        problemText.performScrollTo().assertIsDisplayed()
        compose.runOnIdle { assertEquals(1, submitted.size) }
        apply.performScrollTo().assertIsEnabled().performClick()
        compose.onNodeWithTag("appearance-confirm").performClick()
        compose.runOnIdle {
            assertEquals(listOf(AppearanceSettings("#246BD6"), AppearanceSettings()), submitted)
        }
        apply.assertIsNotEnabled()
        problemText.assertDoesNotExist()
        compose.runOnIdle { pending.value = false }
        // After the explicit attempt is confirmed and the error cleared, unchanged is
        // once more disabled. No hidden or automatic next submission is allowed.
        apply.assertIsNotEnabled()
        compose.runOnIdle { assertEquals(2, submitted.size) }
    }

    private fun testPreviewScheme(settings: AppearanceSettings, dark: Boolean): androidx.compose.material3.ColorScheme {
        val base = if (settings.basePalette == AppearanceBasePalette.VIOLET) {
            if (dark) VioletDarkColors else VioletLightColors
        } else if (dark) DarkColors else LightColors
        return appearanceColorScheme(base, settings.accentHex, dark)
    }

    private fun render(current: AppearanceSettings, submitted: MutableList<AppearanceSettings>) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                DikoraTheme(darkTheme = false) {
                    Box(Modifier.size(320.dp, 700.dp)) {
                        AppearanceScreen(
                            current = current,
                            previewScheme = { settings, dark -> testPreviewScheme(settings, dark) },
                            onApply = { submitted += it },
                            onBack = {},
                        )
                    }
                }
            }
        }
    }
}
