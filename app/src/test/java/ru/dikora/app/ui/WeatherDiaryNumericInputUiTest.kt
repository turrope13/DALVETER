package ru.dikora.app.ui

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.weather.*
import ru.dikora.app.ui.screens.WeatherScreen
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherDiaryNumericInputUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun malformedPasteNeverWritesAndCorrectedCommaValueSaves() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = object : WeatherStorage {
            @Volatile var saved = WeatherSnapshot()
            override fun load() = WeatherLoadResult.Success(saved.locations, saved.observations, saved.forecasts)
            override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult {
                saved = transform(saved)
                return WeatherWriteResult.Updated(saved)
            }
        }
        val repository = WeatherRepository(storage, WeatherPhotoStore(context))
        compose.setContent { DikoraTheme(darkTheme = false) {
            WeatherScreen(repository, emptyList(), null, emptyList(), emptyList(), onOpenMapPlace = {}, onBack = {})
        } }
        compose.onNodeWithText("Дневник").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(10_000L) { compose.onAllNodesWithText("Записать наблюдение").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Записать наблюдение").performSemanticsAction(SemanticsActions.OnClick)
        val field = compose.onNodeWithText("Температура, °C")
        field.performTextInput("1x2")
        compose.onNodeWithText("Сохранить").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals("invalid paste must not create an observation", 0, storage.saved.observations.size)
        compose.onNodeWithText("Поле «Температура» должно быть числом.").assertExists()
        field.performTextReplacement("0".repeat(80) + "7x")
        compose.onNodeWithText("Сохранить").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals("overlong paste must not create a truncated measurement", 0, storage.saved.observations.size)
        field.performTextReplacement("-1,25")
        compose.onNodeWithText("Сохранить").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(-1.25, storage.saved.observations.single().temperatureC)
    }
}
