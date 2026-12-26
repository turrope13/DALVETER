package ru.dikora.app.ui.screens

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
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
@Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h480dp-mdpi", application = Application::class, fontScale = 2f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppearanceCompactAccessibilityUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun hueIsNamedAdjustableInDegreesAndDoesNotSaveOnProgressAction() {
        val submitted = mutableListOf<AppearanceSettings>()
        render(submitted)
        val hue = compose.onNodeWithTag("appearance-hue").performScrollTo()
        assertCompactTarget(hue, "hue")
        hue.assert(hasContentDescription("Оттенок цвета"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "250°"))
        // A real tap near the top edge of the adjustable control, not a decorative parent.
        hue.performTouchInput { click(Offset(width * 0.25f, 4.dp.toPx())) }
        val tapped = hue.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current
        println("APPEARANCE_COMPACT_HUE_TAP value=$tapped")
        assertTrue("Native slider did not react to an in-bounds touch: $tapped", tapped in 30f..150f)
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
        println("APPEARANCE_COMPACT_DIALOG_TEXT fontScale=${layout.layoutInput.density.fontScale} lines=${layout.lineCount} overflow=${layout.hasVisualOverflow}")
        assertEquals(2f, layout.layoutInput.density.fontScale, 0f)
        assertTrue("The dialog scrolls rather than truncating its explanation", !layout.didOverflowHeight && !layout.multiParagraph.didExceedMaxLines && (0 until layout.lineCount).none(layout::isLineEllipsized))

        val confirm = compose.onNodeWithTag("appearance-confirm")
        val cancel = compose.onNodeWithTag("appearance-cancel-confirm")
        assertCompactTarget(confirm, "confirm")
        assertCompactTarget(cancel, "cancel")
        confirm.assertTextEquals("Подтвердить")
        cancel.assertTextEquals("Отмена").performClick()
        compose.runOnIdle { assertTrue(submitted.isEmpty()) }

        apply.performScrollTo().performClick()
        confirm.assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(listOf(AppearanceSettings("#246BD6")), submitted) }
    }

    private fun assertCompactTarget(target: SemanticsNodeInteraction, label: String) {
        val node = target.fetchSemanticsNode()
        val density = node.layoutInfo.density
        val visible = target.getBoundsInRoot()
        val full = target.getUnclippedBoundsInRoot()
        val touchHeight = with(density) { node.touchBoundsInRoot.height.toDp() }
        val touchWidth = with(density) { node.touchBoundsInRoot.width.toDp() }
        // DpRect exposes edges; derive measured dimensions without depending on newer convenience properties.
        val fullWidth = full.right - full.left
        val fullHeight = full.bottom - full.top
        val visibleWidth = visible.right - visible.left
        val visibleHeight = visible.bottom - visible.top
        val diagnostic = "$label fontScale=${density.fontScale} fullDp=${fullWidth.value}x${fullHeight.value} visibleDp=${visibleWidth.value}x${visibleHeight.value} touchDp=${touchWidth.value}x${touchHeight.value}"
        println("APPEARANCE_COMPACT_TARGET $diagnostic")
        assertEquals(diagnostic, 2f, density.fontScale, 0f)
        target.assertIsDisplayed()
        target.assertHeightIsAtLeast(48.dp)
        target.assertWidthIsAtLeast(48.dp)
        assertTrue(diagnostic, visibleHeight >= 48.dp && visibleWidth >= 48.dp)
        assertTrue(diagnostic, touchHeight >= 48.dp && touchWidth >= 48.dp)
    }

    private fun render(submitted: MutableList<AppearanceSettings>) {
        val configuration = RuntimeEnvironment.getApplication().resources.configuration
        println("APPEARANCE_COMPACT_CONFIG widthDp=${configuration.screenWidthDp} heightDp=${configuration.screenHeightDp} fontScale=${configuration.fontScale}")
        assertEquals(320, configuration.screenWidthDp)
        assertEquals(480, configuration.screenHeightDp)
        assertEquals(2f, configuration.fontScale, 0f)
        compose.setContent {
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
