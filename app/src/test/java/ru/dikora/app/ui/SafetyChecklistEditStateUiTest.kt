package ru.dikora.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.safety.*
import ru.dikora.app.ui.screens.rememberSafetyChecklistDraftText
import ru.dikora.app.ui.screens.rememberSafetyChecklistEditSelection

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SafetyChecklistEditStateUiTest {
    @get:Rule val compose = createComposeRule()

    private val kind = SafetyChecklistKind.EQUIPMENT
    private val initial = SafetyChecklistItem("fixture-item", "Упаковать карту", checked = false)
    private val storage = FixtureStorage()
    private val repository = SafetyRepository(storage)
    private val failure = mutableStateOf<String?>(null)

    @Test fun failedLocalSaveRestoresEditorAndOriginalBaselineWithoutSubmittingAndCancelDropsDraft() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            val selection = rememberSafetyChecklistEditSelection(repository)
            Column {
                TextButton(onClick = { selection.value = kind to storage.item }) { BasicText("Редактировать") }
                selection.value?.let { (group, original) ->
                    val text = rememberSafetyChecklistDraftText("Изменить пункт", original.title)
                    BasicTextField(text.value, { text.value = it }, Modifier.testTag("checklist-note"))
                    TextButton(onClick = {
                        val result = repository.updateChecklistItem(group, original.id, text.value, original)
                        if (result.isSuccess) selection.value = null
                        failure.value = result.exceptionOrNull()?.message
                    }) { BasicText("Сохранить") }
                    TextButton(onClick = { selection.value = null }) { BasicText("Отмена") }
                    failure.value?.let { BasicText(it) }
                }
            }
        }
        compose.onNodeWithText("Редактировать").performClick()
        compose.onNodeWithTag("checklist-note").performTextReplacement("Положить бумажную карту")
        compose.onNodeWithText("Сохранить").performClick()
        compose.onNodeWithText("Синтетическая ошибка записи").assertExists()
        compose.runOnIdle {
            assertEquals(initial, storage.item)
            storage.reject = false
            storage.item = initial.copy(checked = true)
        }
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("checklist-note").assertTextEquals("Положить бумажную карту")
        compose.runOnIdle { assertEquals(1, storage.attempts) }
        compose.onNodeWithText("Сохранить").performClick()
        compose.onNodeWithText("Пункт изменился.", substring = true).assertExists()
        compose.runOnIdle {
            assertEquals(initial.copy(checked = true), storage.item)
            assertEquals(2, storage.attempts)
        }
        compose.onNodeWithText("Отмена").performClick()
        compose.onNodeWithTag("checklist-note").assertDoesNotExist()
        compose.onNodeWithText("Редактировать").performClick()
        compose.onNodeWithTag("checklist-note").assertTextEquals(initial.title)
    }

    private inner class FixtureStorage : SafetyStorage {
        var item = initial
        var reject = true
        var attempts = 0
        private fun snapshot() = SafetySnapshot(checklists = listOf(SafetyChecklistGroup(kind, listOf(item))))
        override fun load() = SafetyLoadResult.Success(snapshot())
        override fun update(transform: (SafetySnapshot) -> SafetySnapshot): SafetyWriteResult {
            attempts++
            if (reject) return SafetyWriteResult.Failure("Синтетическая ошибка записи")
            return try {
                val result = transform(snapshot())
                item = result.checklists.single().items.single()
                SafetyWriteResult.Success(result)
            } catch (failed: IllegalArgumentException) {
                SafetyWriteResult.Failure(failed.message.orEmpty())
            }
        }
    }
}
