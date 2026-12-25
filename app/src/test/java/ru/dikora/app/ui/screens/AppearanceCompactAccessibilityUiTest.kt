package ru.dikora.app.ui.screens

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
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
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.theme.DarkColors
import ru.dikora.app.ui.theme.DikoraTheme
import ru.dikora.app.ui.theme.LightColors
import ru.dikora.app.ui.theme.VioletDarkColors
import ru.dikora.app.ui.theme.VioletLightColors
import ru.dikora.app.ui.theme.appearanceColorScheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w320dp-h480dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppearanceCompactAccessibilityUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun hueIsNamedAdjustableInDegreesAndDoesNotSaveOnProgressAction() {
        val submitted = mutableListOf<AppearanceSettings>()
        render(submitted)
        val hue = compose.onNodeWithTag("appearance-hue").performScrollTo()
            .assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            .assert(hasContentDescription("Оттенок цвета"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "250°"))
        hue.performSemanticsAction(SemanticsActions.SetProgress) { action -> assertTrue(action(180f)) }
        hue.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "180°"))
        compose.onNodeWithText("Оттенок для выбора: 180°").assertIsDisplayed()
        compose.runOnIdle { assertTrue(submitted.isEmpty()) }
    }

    @Test fun compactConfirmationBodyScrollsAtDoubleFontAndBothActionsRemainReachable() {
        val submitted = mutableListOf<AppearanceSettings>()
        render(submitted)
        compose.onNodeWithTag("appearance-accent-ocean").performScrollTo().performClick()
        val apply = compose.onNodeWithTag("appearance-apply")
        apply.performScrollTo().assertIsEnabled().performClick()

        val body = compose.onNodeWithTag("appearance-confirm-body")
        body.assert(hasScrollAction())
        val explanation = compose.onNodeWithText(
            "Изменятся только оформление и набор значков интерфейса. Данные и содержимое карты останутся без изменений."
        )
        explanation.performScrollTo().assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        explanation.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action -> assertTrue(action(layouts)) }
        val layout = layouts.single()
        assertEquals(2f, layout.layoutInput.density.fontScale, 0f)
        assertTrue("The dialog scrolls rather than truncating its explanation", !layout.hasVisualOverflow)

        val confirm = compose.onNodeWithTag("appearance-confirm")
        val cancel = compose.onNodeWithTag("appearance-cancel-confirm")
        confirm.assertIsDisplayed().assertTextEquals("Подтвердить").assertHeightIsAtLeast(48.dp)
        cancel.assertIsDisplayed().assertTextEquals("Отмена").assertHeightIsAtLeast(48.dp).performClick()
        compose.runOnIdle { assertTrue(submitted.isEmpty()) }

        apply.performScrollTo().performClick()
        confirm.assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(listOf(AppearanceSettings("#246BD6")), submitted) }
    }

    private fun render(submitted: MutableList<AppearanceSettings>) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                DikoraTheme(darkTheme = false) {
                    Box(Modifier.fillMaxSize()) {
                        AppearanceScreen(
                            current = AppearanceSettings(),
                            previewScheme = { settings, dark ->
                                val base = if (settings.basePalette == AppearanceBasePalette.VIOLET) {
                                    if (dark) VioletDarkColors else VioletLightColors
                                } else if (dark) DarkColors else LightColors
                                appearanceColorScheme(base, settings.accentHex, dark)
                            },
                            onApply = { submitted += it },
                            onBack = {},
                        )
                    }
                }
            }
        }
    }
}
