package ru.dikora.app.ui

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.knowledge.KnowledgeQueuePhase
import ru.dikora.app.ui.screens.KnowledgeQueueFeedback
import ru.dikora.app.ui.screens.rememberKnowledgeQueueSession
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h720dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class KnowledgeQueueRecoveryUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun smallQueueStateHolderKeepsFiltersAndAnnouncesFailureAtDoubleTextSize() {
        val restore = StateRestorationTester(compose)
        val message = "Не удалось открыть выбранный материал. Запрос и фильтры сохранены."
        val expected = "Запрос: синица; регион: да; открывали: да; страница: 3"
        restore.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                DikoraTheme(darkTheme = false) {
                    var session by rememberKnowledgeQueueSession()
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        when (session.phase) {
                            KnowledgeQueuePhase.CLOSED -> TextButton(onClick = { session = session.show(true) }) { Text("К чтению") }
                            KnowledgeQueuePhase.QUEUE -> {
                                Text("Запрос: ${session.query}; регион: ${if (session.regionalOnly) "да" else "нет"}; открывали: ${if (session.revisit) "да" else "нет"}; страница: ${session.page + 1}")
                                TextButton(onClick = { session = session.editQuery("синица").chooseRevisit(true).changePage(2) }) { Text("Настроить фильтры") }
                                TextButton(onClick = { session = session.articleOpened(false) }) { Text("Проверить ошибку открытия") }
                                TextButton(onClick = { session = session.articleOpened(true) }) { Text("Открыть статью") }
                                if (session.articleFailure) KnowledgeQueueFeedback(message, enabled = true,
                                    onClearQuery = { session = session.editQuery("") })
                                TextButton(onClick = { session = session.close() }) { Text("Закрыть список") }
                            }
                            KnowledgeQueuePhase.READER -> TextButton(onClick = { session = session.returnFromReader() }) { Text("Назад из статьи") }
                        }
                    }
                }
            }
        }

        tap("К чтению")
        tap("Настроить фильтры")
        compose.onNodeWithText(expected).assertExists()
        tap("Открыть статью")
        compose.onNodeWithText(expected).assertDoesNotExist()
        restore.emulateSavedInstanceStateRestore()
        tap("Назад из статьи")
        compose.onNodeWithText(expected).performScrollTo().assertIsDisplayed()

        tap("Проверить ошибку открытия")
        compose.onNode(hasText(message) and SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
            .performScrollTo().assertIsDisplayed()
        tap("Очистить запрос")
        compose.onNodeWithText(message).assertDoesNotExist()
        compose.onNodeWithText("Запрос: ; регион: да; открывали: да; страница: 1").performScrollTo().assertIsDisplayed()
        tap("Закрыть список")
        tap("К чтению")
        compose.onNodeWithText("Запрос: ; регион: да; открывали: нет; страница: 1").assertExists()
    }

    private fun tap(text: String) {
        compose.onNodeWithText(text).performScrollTo().performClick()
    }
}
