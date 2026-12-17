package ru.dikora.app.ui

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.ui.screens.WorkspaceShortcutPanel
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h720dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WorkspaceShortcutRecoveryTest {
    @get:Rule val compose = createComposeRule()

    @Test fun changedSavedSettingsRequireReviewWithoutLosingDraftOrOverwritingAnotherChange() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("dikora_workspace_v1", Context.MODE_PRIVATE)
        fun save(order: String, density: String) {
            assertTrue(prefs.edit().putString("shortcuts", order).putString("density", density).commit())
        }
        fun awaitText(text: String) {
            compose.waitUntil(20_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        }
        val confirm = compose.onNodeWithText("Сохранить")
        val problem = "Настройки изменились. Ваш черновик сохранён."
        save("PLANNER,FIELD", "STANDARD")
        try {
            compose.setContent {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                    DikoraTheme(darkTheme = false) {
                        Column(Modifier.verticalScroll(rememberScrollState())) { WorkspaceShortcutPanel {} }
                    }
                }
            }
            awaitText("Настроить инструменты")
            compose.waitUntil(20_000) {
                compose.onAllNodes(hasText("Настроить инструменты") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Настроить инструменты").performScrollTo().performClick()
            compose.onNodeWithText("Компактный").performScrollTo().performClick()
            compose.onNodeWithText("Путешествие").performScrollTo().performClick()
            compose.runOnIdle { save("GEAR,SAFETY", "COMFORT") }

            confirm.performClick()
            val oldError = "Не удалось подтвердить сохранение. Возможно, настройки изменились. Обновите их перед повторной правкой."
            compose.waitUntil(20_000) {
                compose.onAllNodesWithText(problem).fetchSemanticsNodes().isNotEmpty() ||
                    compose.onAllNodesWithText(oldError).fetchSemanticsNodes().isNotEmpty()
            }
            confirm.assertIsNotEnabled()
            compose.onNode(hasText(problem) and SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
                .performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Сохранённый порядок: Снаряжение → Безопасность").performScrollTo().assertIsDisplayed()
            assertEquals("GEAR,SAFETY", prefs.getString("shortcuts", null))
            compose.onNodeWithText("Оставить мой черновик").performScrollTo().performClick()
            assertEquals("GEAR,SAFETY", prefs.getString("shortcuts", null))
            confirm.assertIsEnabled()
            compose.runOnIdle { save("AI,OFFLINE", "STANDARD") }

            confirm.performClick()
            awaitText("Сохранённый порядок: Помощник ИИ → Офлайн-центр")
            confirm.assertIsNotEnabled()
            assertEquals("AI,OFFLINE", prefs.getString("shortcuts", null))
            compose.onNodeWithText("Оставить мой черновик").performScrollTo().performClick()
            confirm.performClick()
            compose.waitUntil(20_000) { prefs.getString("shortcuts", null) == "MAP,PLANNER,OFFLINE,WEATHER,SAFETY" }
            assertEquals("COMPACT", prefs.getString("density", null))
        } finally {
            prefs.edit().clear().commit()
        }
    }
}
