package ru.dikora.app.ui

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.planner.plannerPreparationNotice
import ru.dikora.app.ui.screens.PlannerPreparationFeedback
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h720dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlannerPreparationFeedbackUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun unknownAndHiddenPlansDoNotLookCompletedAtDoubleTextSize() {
        val count = mutableStateOf<Int?>(null)
        val visible = mutableStateOf(0)
        val filtered = mutableStateOf(true)
        val updating = mutableStateOf(false)
        var openedAll = 0
        var retries = 0
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                DikoraTheme(darkTheme = false) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        PlannerPreparationFeedback(
                            notice = plannerPreparationNotice(visible.value, count.value),
                            canClearFilters = filtered.value,
                            updating = updating.value,
                            canRetry = true,
                            onClearFilters = { filtered.value = false; visible.value = count.value ?: 0 },
                            onRetry = { updating.value = true; retries++ },
                            onAllPlans = { openedAll++ },
                        )
                    }
                }
            }
        }

        val verifiedEmpty = "Незавершённых подготовок нет"
        compose.onNodeWithText(verifiedEmpty).assertDoesNotExist()
        heading("Не удалось оценить подготовку")
        tap("Повторить чтение")
        heading("Читаем сохранённые планы и отметки")
        compose.onNodeWithText("Повторить чтение").assertIsNotEnabled()
        compose.runOnIdle { check(retries == 1); updating.value = false; count.value = 2 }
        heading("Фильтры скрывают планы с незавершённой подготовкой")
        compose.onNodeWithText(verifiedEmpty).assertDoesNotExist()
        tap("Сбросить поиск и фильтры")
        compose.onNodeWithText("Сбросить поиск и фильтры").assertDoesNotExist()
        compose.runOnIdle { check(visible.value == 2); count.value = 0; visible.value = 0 }
        heading(verifiedEmpty)
        tap("Показать все планы")
        compose.runOnIdle { check(openedAll == 1) }
    }

    private fun heading(text: String) {
        compose.onNode(hasText(text) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading) and
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
            .performScrollTo().assertIsDisplayed()
    }

    private fun tap(text: String) {
        compose.onNodeWithText(text).performScrollTo().performClick()
    }
}
