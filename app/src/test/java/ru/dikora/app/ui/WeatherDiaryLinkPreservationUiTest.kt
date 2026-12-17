package ru.dikora.app.ui

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.journal.OutingEntity
import ru.dikora.app.data.journal.OutingKind
import ru.dikora.app.data.weather.*
import ru.dikora.app.ui.screens.WeatherScreen
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherDiaryLinkPreservationUiTest {
    @get:Rule val compose = createComposeRule()

    private val original = WeatherObservation(id = "saved-observation", comment = "Сохранённое наблюдение",
        temperatureC = 7.0, observedAt = 1_700_000_000_000L)
    private val place = WeatherLocation(id = "active-weather-place", name = "Синтетическое место", mapPlaceId = "synthetic-map")
    private val outing = OutingEntity(id = "synthetic-outing", kind = OutingKind.FISHING, title = "Синтетический выезд", startedAt = original.observedAt)

    @Test fun editingDoesNotAttachUnlinkedObservationToSelectedMap() {
        val saved = save(edit = true)
        assertEquals(original.id, saved.id)
        assertNull("An existing record must not inherit the selected MAP place", saved.mapPlaceId)
    }

    @Test fun editingDoesNotAttachUnlinkedObservationToSelectedOuting() {
        val saved = save(edit = true)
        assertEquals(original.id, saved.id)
        assertNull("An existing record must not inherit the selected outing", saved.outingId)
        assertEquals(WeatherObservationKind.MANUAL, saved.kind)
    }

    @Test fun newObservationsStillInheritSelectedDefaults() {
        val saved = save(edit = false)
        assertEquals(place.mapPlaceId, saved.mapPlaceId)
        assertEquals(outing.id, saved.outingId)
        assertEquals(WeatherObservationKind.OUTING_ACTUAL, saved.kind)
    }

    private fun save(edit: Boolean): WeatherObservation {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = object : WeatherStorage {
            var current = WeatherSnapshot(locations = listOf(place), observations = listOf(original))
            override fun load() = WeatherLoadResult.Success(current.locations, current.observations, current.forecasts)
            override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult {
                current = transform(current)
                return WeatherWriteResult.Updated(current)
            }
        }
        val repository = WeatherRepository(storage, WeatherPhotoStore(context))
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                WeatherScreen(repository, emptyList(), null, listOf(outing), emptyList(),
                    initialOutingId = outing.id, initialMapPlaceId = place.mapPlaceId,
                    initialObservationId = original.id, onOpenMapPlace = {}, onBack = {})
            }
        }
        val editor = if (edit) "Изменить" else "Записать наблюдение"
        compose.waitUntil(timeoutMillis = 10_000L) {
            compose.onAllNodesWithText(editor).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(editor).performScrollTo().performClick()
        if (!edit) {
            compose.onNodeWithText("Температура, °C").performScrollTo().performTextInput("8")
        }
        compose.onNodeWithText("Сохранить").performClick()
        return storage.current.observations.single { (it.id == original.id) == edit }
    }
}
