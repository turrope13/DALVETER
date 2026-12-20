package ru.dikora.app.ui.components

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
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
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w320dp-h720dp-port-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OfflineReadinessCardTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun staticStatusHasHeadingAndTextButNoClickTarget() {
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                OfflineReadinessCard(
                    title = "Перед выездом",
                    status = OfflineReadinessStatus.READY,
                    statusLabel = "Готово офлайн",
                    detail = "Список снаряжения сохранён на устройстве."
                )
            }
        }

        compose.onNode(hasText("Перед выездом") and
            SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)).assertIsDisplayed()
        compose.onNodeWithText("Готово офлайн").assertIsDisplayed()
        compose.onNodeWithText("Список снаряжения сохранён на устройстве.").assertIsDisplayed()
        compose.onAllNodes(hasClickAction()).assertCountEquals(0)
    }

    @Test
    fun largeTextDarkThemeKeepsOneVisibleMinimumSizeAction() {
        var opens = 0
        val label = "Проверить список снаряжения"
        compose.setContent {
            val display = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(display.density, fontScale = 2f)) {
                DikoraTheme(darkTheme = true) {
                    OfflineReadinessCard(
                        title = "Перед выездом",
                        status = OfflineReadinessStatus.ATTENTION,
                        statusLabel = "Нужно проверить",
                        detail = "Не всё проверено для работы без интернета.",
                        action = OfflineReadinessAction(label) { opens++ }
                    )
                }
            }
        }

        compose.onNodeWithText("Нужно проверить").assertIsDisplayed()
        compose.onAllNodes(hasClickAction()).assertCountEquals(1)
        val buttonRole = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        compose.onNode(hasText(label) and hasClickAction() and buttonRole).assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(label, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action ->
                assertTrue(action(layouts))
            }
        assertTrue("The full action label must fit at 200%", layouts.isNotEmpty() &&
            layouts.none { it.hasVisualOverflow })
        compose.runOnIdle { assertEquals(1, opens) }
    }
}
