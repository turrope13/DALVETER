package ru.dikora.app.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.journal.JournalEventDraft
import ru.dikora.app.data.journal.JournalEventEntity
import ru.dikora.app.data.journal.JournalEventType
import ru.dikora.app.data.journal.OutingKind
import ru.dikora.app.ui.screens.EventEditorDialog
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h760dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class JournalFishMeasurementEditorTest {
    @get:Rule val compose = createComposeRule()

    private val saved = mutableListOf<JournalEventDraft>()
    private val stored = JournalEventEntity(
        id = "fish-fixture", outingId = "outing-fixture", type = JournalEventType.FISHING_RESULT,
        title = "", occurredAt = 10L, fishCount = Int.MAX_VALUE, fishWeight = 1e-11, fishLength = 0.0
    )

    @Test fun malformedCountCannotBecomeAnotherCatch() {
        show()
        field("Количество").performTextReplacement("1,5")
        val save = compose.onNodeWithText("Сохранить")
        save.assertIsNotEnabled()
        compose.runOnIdle { assertTrue(saved.isEmpty()) }
        field("Количество").performTextReplacement("2147483648")
        save.assertIsNotEnabled()
        field("Количество").performTextReplacement("0")
        save.assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(0, saved.single().fishCount) }
    }

    @Test fun signedOrBrokenMeasurementsCannotBecomePositiveOrMissing() {
        show()
        val save = compose.onNodeWithText("Сохранить")
        field("Вес, кг").performTextReplacement("−2,5")
        save.assertIsNotEnabled()
        field("Вес, кг").performTextReplacement("2,5")
        field("Длина, см").performTextReplacement("1,2.3")
        save.assertIsNotEnabled()
        field("Длина, см").performTextReplacement("40.25")
        save.assertIsEnabled().performClick()
        compose.runOnIdle {
            assertEquals(2.5, saved.single().fishWeight)
            assertEquals(40.25, saved.single().fishLength)
        }
    }

    @Test fun untouchedStoredPrecisionAndOptionalBlankSurviveEditing() {
        show()
        field("Длина, см").performTextReplacement("")
        compose.onNodeWithText("Сохранить").assertIsEnabled().performClick()
        compose.runOnIdle {
            val result = saved.single()
            assertEquals(Int.MAX_VALUE, result.fishCount)
            assertEquals(1e-11, result.fishWeight)
            assertNull(result.fishLength)
        }
    }

    private fun field(label: String) =
        compose.onNode(hasSetTextAction() and hasText(label)).performScrollTo()

    private fun show() = compose.setContent {
        DikoraTheme(darkTheme = false) {
            EventEditorDialog(OutingKind.FISHING, stored, 0, {}, { draft, _ -> saved += draft })
        }
    }
}
