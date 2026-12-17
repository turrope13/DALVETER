package ru.dikora.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.ui.screens.RouteDialogFeedback
import ru.dikora.app.ui.screens.RouteDialogTitle
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h760dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RouteImportPreviewAccessibilityTest {
    @get:Rule val compose = createComposeRule()

    @Test fun editorTitlesAreHeadingsAtDoubleFont() {
        val title = mutableStateOf("Маршруты")
        render { RouteDialogTitle(title.value, bold = title.value != "Предварительный анализ") }
        val heading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
        for (label in listOf("Маршруты", "Редактор маршрута", "Предварительный анализ")) {
            compose.runOnIdle { title.value = label }
            compose.onNodeWithText(label).assertIsDisplayed().assert(heading)
            compose.onAllNodes(heading).assertCountEquals(1)
        }
    }

    @Test fun rejectionAndUnsavedPreviewExposeOnePoliteStatusAtDoubleFont() {
        val feedback = mutableStateOf<Pair<String, Boolean>?>(null)
        render { feedback.value?.let { RouteDialogFeedback(it.first, isError = it.second) } }
        val polite = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
        compose.onAllNodes(polite).assertCountEquals(0)
        for ((message, rejected) in listOf(
            "Ошибка чтения GPX" to true,
            "Ошибка чтения KML" to true,
            "Из линии KML перенесены координаты в исходном порядке, без высот и иных метаданных. Данные не сохранены до нажатия «Сохранить»." to false,
            "Трек преобразован в плановые точки. Время, высота и другие метаданные не перенесены. Данные не сохранены до нажатия «Сохранить»." to false
        )) {
            compose.runOnIdle { feedback.value = message to rejected }
            compose.onNodeWithText(message).assertIsDisplayed().assert(polite)
            compose.onAllNodes(polite).assertCountEquals(1)
        }
        compose.runOnIdle { feedback.value = null }
        compose.onAllNodes(polite).assertCountEquals(0)
    }

    private fun render(content: @androidx.compose.runtime.Composable () -> Unit) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                DikoraTheme(darkTheme = false) {
                    Column(Modifier.width(280.dp)) { content() }
                }
            }
        }
    }
}
