package ru.dikora.app.ui

import android.content.Context
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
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
@Config(sdk = [34], qualifiers = "w320dp-h640dp-port-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherDiaryCompactActionsUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun observationActionsRemainReachableAtDoubleFontAndKeepRouting() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        clearWeatherRegionFixture(context)
        val time = 1_700_000_000_000L
        val outing = OutingEntity(id = "compact-outing", kind = OutingKind.FISHING, title = "Синтетический выезд", startedAt = time)
        val row = WeatherObservation(
            id = "compact-weather",
            observedAt = time,
            locationName = "Синтетическое место",
            outingId = outing.id,
            kind = WeatherObservationKind.OUTING_ACTUAL,
            windSpeedMps = 3.0
        )
        var writes = 0
        val storage = object : WeatherStorage {
            override fun load() = WeatherLoadResult.Success(emptyList(), listOf(row), emptyList())
            override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult {
                writes++
                error("Visual fixture must not change weather storage")
            }
        }
        val repository = WeatherRepository(storage, WeatherPhotoStore(context)) { time }
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                DikoraTheme(darkTheme = true) {
                    Surface(Modifier.fillMaxSize()) {
                        WeatherScreen(repository, emptyList(), null, listOf(outing), emptyList(),
                            initialObservationId = row.id, onOpenMapPlace = {}, onBack = {})
                    }
                }
            }
        }
        compose.waitUntil(10_000L) {
            compose.onAllNodes(hasText("Связанный выезд") and hasClickAction()).fetchSemanticsNodes().isNotEmpty()
        }
        for (label in listOf("Изменить", "Удалить", "Связанный выезд")) {
            compose.onNode(hasText(label) and hasClickAction()).performScrollTo()
                .assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        }
        compose.onNode(hasText("Связанный выезд") and hasClickAction()).performScrollTo().performClick()
        compose.onNodeWithTag("dv_weather_outings").assertIsSelected()
        compose.onNodeWithText("Выезд: Синтетический выезд").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, writes) }
    }
}
