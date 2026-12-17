package ru.dikora.app.ui

import android.app.DatePickerDialog
import android.content.Context
import android.content.DialogInterface
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import ru.dikora.app.data.weather.*
import ru.dikora.app.ui.screens.WeatherScreen
import ru.dikora.app.ui.theme.DikoraTheme
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherDiaryRangeRecoveryUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun invertedDatesExplainNoResultAndSwapPreservesOtherFilters() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val timestamp = LocalDate.of(2026, 7, 15).atTime(12, 0)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val records = listOf(
            WeatherObservation(id = "target", observedAt = timestamp, comment = "Проверка выбранной записи"),
            WeatherObservation(id = "other", observedAt = timestamp, comment = "Другая запись")
        )
        val storage = object : WeatherStorage {
            override fun load() = WeatherLoadResult.Success(emptyList(), records)
            override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult =
                error("Filtering must not modify the diary")
        }
        val repository = WeatherRepository(storage, WeatherPhotoStore(context))
        compose.setContent { DikoraTheme(darkTheme = false) {
            WeatherScreen(repository, emptyList(), null, emptyList(), emptyList(), onOpenMapPlace = {}, onBack = {})
        } }
        compose.onNodeWithText("Дневник").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(10_000L) { compose.onAllNodesWithText("Проверка выбранной записи").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Поиск по месту и заметке").performTextInput("выбранной")
        pick("Дата с", 20)
        pick("Дата по", 10)
        compose.onNodeWithText("Начальная дата позже конечной.").assertExists()
        compose.onNodeWithText("Наблюдения не найдены").assertDoesNotExist()
        compose.onNodeWithText("Поменять даты местами").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText("Проверка выбранной записи").assertExists()
        compose.onNodeWithText("Другая запись").assertDoesNotExist()
    }

    private fun pick(label: String, day: Int) {
        compose.onNodeWithText(label).performSemanticsAction(SemanticsActions.OnClick)
        compose.runOnIdle {
            val picker = ShadowDialog.getLatestDialog() as DatePickerDialog
            picker.datePicker.updateDate(2026, 6, day)
            picker.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        }
    }
}
