package ru.dikora.app.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import ru.dikora.app.data.map.RouteStore
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RouteStudioDraftDismissalUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun cancelEditedDraftCanKeepEditingOrDiscardWithoutSaving() {
        openEditor()
        putTitle("Не потерять план")
        compose.onNodeWithText("Отмена").performClick()
        compose.onNodeWithText("Отменить несохранённые изменения?").assertExists()
        compose.onNodeWithText("Продолжить редактирование").performClick()
        compose.onNodeWithText("Не потерять план").assertExists()
        compose.onNodeWithText("Отмена").performClick()
        compose.onNodeWithText("Отменить изменения").performClick()
        compose.onNodeWithText("Маршруты").assertExists()
        assertTrue(RouteStore(compose.activity).load().getOrThrow().isEmpty())
    }

    @Test fun systemDismissOfEditedDraftRequiresConfirmation() {
        openEditor()
        putTitle("Черновик после возврата")
        compose.runOnIdle { requireNotNull(ShadowDialog.getLatestDialog()).onBackPressed() }
        compose.onNodeWithText("Отменить несохранённые изменения?").assertExists()
        compose.onNodeWithText("Продолжить редактирование").performClick()
        compose.onNodeWithText("Черновик после возврата").assertExists()
        assertTrue(RouteStore(compose.activity).load().getOrThrow().isEmpty())
    }

    @Test fun untouchedDraftKeepsDirectCancel() {
        openEditor()
        compose.onNodeWithText("Отмена").performClick()
        compose.onNodeWithText("Маршруты").assertExists()
        compose.onNodeWithText("Отменить несохранённые изменения?").assertDoesNotExist()
    }

    private fun openEditor() {
        compose.setContent {
            var opened by remember { mutableStateOf(true) }
            DikoraTheme(darkTheme = false) {
                if (opened) RouteStudioDialog(places = emptyList(), onDismiss = { opened = false })
            }
        }
        compose.waitUntil(timeoutMillis = 15_000) {
            compose.onAllNodes(hasText("Новый маршрут") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Новый маршрут").performScrollTo().performClick()
        compose.onNodeWithText("Редактор маршрута").assertExists()
    }

    private fun putTitle(title: String) {
        compose.onNode(hasSetTextAction() and hasText("Название")).performTextReplacement(title)
    }
}
