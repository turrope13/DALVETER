package ru.dikora.app.ui

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.weather.*
import ru.dikora.app.ui.screens.WeatherScreen
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w480dp-h1100dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherAstronomyMapFreshnessTest {
    @get:Rule val compose = createComposeRule()

    private val place = PlaceEntry("map-fixture", "Синтетическое место", "", 1L, latitude = 0.0, longitude = 20.0)
    private val weather = WeatherLocation(id = "weather-fixture", name = place.name, mapPlaceId = place.id,
        latitude = place.latitude, longitude = place.longitude)
    private val maps = mutableStateOf(listOf(place))

    @Test fun solarTimesDisappearWhenMapCoordinatesMove() {
        showWeather()
        await(hasText("Восход:", substring = true))
        compose.runOnIdle { maps.value = listOf(place.copy(latitude = 55.0)) }
        await(hasText("Связанная точка недоступна или её координаты изменились.", substring = true))
        compose.onNodeWithText("Восход:", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Гражданский рассвет", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Фаза Луны:", substring = true).assertExists()

        compose.runOnIdle { maps.value = listOf(place) }
        await(hasText("Восход:", substring = true))
    }

    @Test fun solarTimesAreAbsentWhenMapOwnerCannotBeRead() {
        maps.value = emptyList()
        showWeather()
        await(hasText("Связанная точка недоступна или её координаты изменились.", substring = true))
        compose.onNodeWithText("Восход:", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Световой день", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Фаза Луны:", substring = true).assertExists()
    }

    private fun await(matcher: SemanticsMatcher) {
        compose.waitUntil(timeoutMillis = 10_000L) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun showWeather() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = object : WeatherStorage {
            override fun load() = WeatherLoadResult.Success(listOf(weather), emptyList(), emptyList())
            override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult =
                error("Display must not change the saved coordinates")
        }
        val repository = WeatherRepository(storage, WeatherPhotoStore(context))
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                WeatherScreen(repository, maps.value, null, emptyList(), emptyList(),
                    onOpenMapPlace = {}, onBack = {})
            }
        }
    }
}
