package ru.dikora.app.ui

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import kotlinx.coroutines.launch
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.gear.*
import ru.dikora.app.ui.screens.GEAR_KIT_NEW_DRAFT_KEY
import ru.dikora.app.ui.screens.gearKitEditDraftKey
import ru.dikora.app.ui.screens.rememberGearKitDraftRetention
import ru.dikora.app.ui.screens.rememberGearKitEditorDraft
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GearKitDraftRetentionUiTest {
    @get:Rule val compose = createComposeRule()

    private val first = gearItem("a", "Карта")
    private val second = gearItem("b", "Фонарь")
    private val original = GearKit("fixture-kit", "Исходный комплект", listOf(first.id), false)
    private val storage = FixtureStorage()
    private val repository = GearRepository(storage, object : GearPhotoStorage {
        override suspend fun copyFrom(uri: Uri): String = error("Kit editor must not read media")
        override fun delete(fileName: String): Boolean = error("Kit editor must not delete media")
        override fun file(fileName: String): File = error("Kit editor must not resolve media")
        override fun totalBytes() = 0L
    })
    private val catalog = mutableStateOf<GearSnapshot?>(storage.snapshot)
    private val mode = mutableStateOf<String?>(original.id)
    private val feedback = mutableStateOf("")
    private val restoration = StateRestorationTester(compose)

    @Test fun reloadFailureDoesNotDiscardTextSelectedIdsOrOriginalTokenAfterRecreation() {
        show()
        compose.onNodeWithTag("kit-name").performTextReplacement("Полевой комплект")
        compose.onNodeWithText("Выбрать фонарь").performClick()
        compose.onNodeWithText("Сохранить").performClick()
        waitText("Синтетическая запись не подтверждена")
        compose.onNodeWithTag("kit-name").assertDoesNotExist()
        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle {
            assertEquals(1, storage.writeAttempts)
            assertEquals(original, storage.snapshot.kits.single())
            storage.reject = false
            storage.unreadable = false
            storage.snapshot = storage.snapshot.copy(kits = listOf(original.copy(name = "Правка из другого окна")))
            catalog.value = (repository.load() as GearLoadResult.Success).snapshot
        }
        compose.onNodeWithTag("kit-name").assertTextEquals("Полевой комплект")
        compose.onNodeWithText("Предметы: a,b").assertExists()
        compose.onNodeWithText("Сохранить").performClick()
        waitText("Комплект изменился", contains = true)
        compose.runOnIdle {
            assertEquals(1, storage.writeAttempts)
            assertEquals("Правка из другого окна", storage.snapshot.kits.single().name)
        }
        compose.onNodeWithText("Отмена").performClick()
        compose.onNodeWithTag("kit-name").assertDoesNotExist()
        compose.onNodeWithText("Новый").performClick()
        compose.onNodeWithTag("kit-name").assertTextEquals("")
        compose.onNodeWithText("Предметы: ").assertExists()
        compose.onNodeWithText("Отмена").performClick()
        compose.onNodeWithText("Редактировать").performClick()
        compose.onNodeWithTag("kit-name").assertTextEquals("Правка из другого окна")
    }

    private fun show() {
        restoration.setContent {
            val holder = rememberGearKitDraftRetention()
            val scope = rememberCoroutineScope()
            Column {
                TextButton(onClick = { mode.value = "" }) { BasicText("Новый") }
                TextButton(onClick = { mode.value = original.id }) { BasicText("Редактировать") }
                mode.value?.let { id ->
                    val kit = catalog.value?.kits?.singleOrNull { it.id == id }
                    val draftKey = if (id.isEmpty()) GEAR_KIT_NEW_DRAFT_KEY else gearKitEditDraftKey(id)
                    holder.Content(draftKey, catalog.value != null && (id.isEmpty() || kit != null)) {
                        val fields = rememberGearKitEditorDraft(kit)
                        BasicTextField(fields.name.value, { fields.name.value = it }, Modifier.testTag("kit-name"))
                        BasicText("Предметы: " + fields.selectedItemIds.value.sorted().joinToString(","))
                        TextButton(onClick = { fields.selectedItemIds.value += second.id }) { BasicText("Выбрать фонарь") }
                        TextButton(onClick = {
                            val draft = GearKitDraft(kit?.id, fields.name.value, fields.selectedItemIds.value, fields.expectedToken)
                            scope.launch {
                                val result = repository.saveKit(draft)
                                catalog.value = (repository.load() as? GearLoadResult.Success)?.snapshot
                                if (result.isSuccess) { holder.discard(draftKey); mode.value = null }
                                feedback.value = result.exceptionOrNull()?.message.orEmpty()
                            }
                        }) { BasicText("Сохранить") }
                        TextButton(onClick = { holder.discard(draftKey); mode.value = null }) { BasicText("Отмена") }
                    }
                }
                BasicText(feedback.value)
            }
        }
    }

    private fun waitText(value: String, contains: Boolean = false) {
        compose.waitUntil(timeoutMillis = 10_000L) { compose.onAllNodesWithText(value, substring = contains).fetchSemanticsNodes().size == 1 }
    }

    private inner class FixtureStorage : GearStorage {
        var snapshot = GearSnapshot(listOf(first, second), listOf(original))
        var reject = true
        var unreadable = false
        var writeAttempts = 0
        override fun load(): GearLoadResult =
            if (unreadable) GearLoadResult.Failure("Каталог временно не прочитан") else GearLoadResult.Success(snapshot)
        override fun update(transform: (GearSnapshot) -> GearSnapshot): GearUpdateResult {
            writeAttempts++
            if (reject) {
                unreadable = true
                return GearUpdateResult.WriteFailed("Синтетическая запись не подтверждена")
            }
            snapshot = transform(snapshot)
            return GearUpdateResult.Updated(snapshot)
        }
    }

    private fun gearItem(id: String, name: String) = GearItem(id, name, GearCategory.CAMPING, GearDirection.UNIVERSAL,
        null, null, null, null, GearCondition.GOOD, null, 1, "", "", 1L, 1L)
}
