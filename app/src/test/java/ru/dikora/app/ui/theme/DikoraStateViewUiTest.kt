package ru.dikora.app.ui.theme

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** dv-state-views: functional coverage for the shared state family. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DikoraStateViewUiTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun loadingStateShowsProgressAndAnnouncesPolitely() {
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                DikoraStateView(
                    kind = DikoraStateKind.LOADING,
                    title = "Данные мест ещё не подтверждены",
                    detail = "Читаем локальное хранилище",
                )
            }
        }
        compose.onNodeWithText("Данные мест ещё не подтверждены").assertIsDisplayed()
        compose.onNodeWithText("Читаем локальное хранилище").assertIsDisplayed()
        compose.onNode(
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
        ).assertExists()
        // Loading uses a determinate-free progress indicator, not a static icon.
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
            .assertExists()
    }

    @Test
    fun emptyStateActionFiresCallback() {
        var clicked = false
        compose.setContent {
            DikoraTheme(darkTheme = true) {
                DikoraStateView(
                    kind = DikoraStateKind.EMPTY,
                    title = "Нет сохранённых мест",
                    detail = "Сохранённые точки появятся здесь",
                    actionText = "Открыть карту",
                    onAction = { clicked = true },
                )
            }
        }
        compose.onNodeWithText("Нет сохранённых мест").assertIsDisplayed()
        compose.onNodeWithText("Открыть карту").performClick()
        assertTrue("action callback must fire", clicked)
    }

    @Test
    @Config(qualifiers = "w320dp-h470dp-mdpi")
    fun narrowScreenKeepsTextVisibleAtDoubleFontScale() {
        compose.setContent {
            val density = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides
                    androidx.compose.ui.unit.Density(density.density, 2f)
            ) {
                DikoraTheme(darkTheme = false) {
                    DikoraStateView(
                        kind = DikoraStateKind.ERROR,
                        title = "Не удалось прочитать данные",
                        detail = "Повтори попытку позже",
                    )
                }
            }
        }
        compose.onNodeWithText("Не удалось прочитать данные").assertIsDisplayed()
        compose.onNodeWithText("Повтори попытку позже").assertIsDisplayed()
        compose.onNode(
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
        ).assertExists()
    }

    @Test
    fun stackedLayoutThresholdMatchesDensityContract() {
        assertEquals(true, preferStackedStateView(widthDp = 320, fontScale = 1f))
        assertEquals(false, preferStackedStateView(widthDp = 412, fontScale = 1f))
        assertEquals(true, preferStackedStateView(widthDp = 412, fontScale = 1.5f))
        // 359 is below the 360dp threshold => stacked; 360 is exactly at it => row.
        assertEquals(true, preferStackedStateView(widthDp = 359, fontScale = 1f))
        assertEquals(false, preferStackedStateView(widthDp = 360, fontScale = 1f))
    }
}
