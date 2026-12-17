package ru.dikora.app.data.weather

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WeatherPlaceDiaryCountTest {
    @Test fun uniqueNamedPlaceTotalMatchesDiaryAfterStorageReopenAcrossMonthBoundary() {
        val place = place("named", "Учебный сектор")
        val map = place("map", "Связанный сектор", "stable-map")
        val snapshot = WeatherSnapshot(listOf(place, map), listOf(
            row("jan-local", "Учебный сектор", "2026-01-31T20:00:00Z", comment = "Синтетическая отметка"),
            row("feb-local", "учебный сектор", "2026-01-31T21:30:00Z", comment = "Штиль"),
            row("mapped", "Учебный сектор", "2026-02-01T08:00:00Z", "stable-map", "Штиль")
        ))
        withRestored(snapshot) { loaded ->
            val allAtNamed = diary(loaded, "named")
            assertEquals(listOf("feb-local", "jan-local"), allAtNamed)
            val localMonthStart = LocalDate.of(2026, 2, 1)
            assertEquals(listOf("feb-local"), diary(loaded, "named", "штиль", localMonthStart))
            assertEquals(mapOf("named" to 2, "map" to 1), weatherDiaryLocationCounts(loaded.observations, loaded.locations))
        }
    }

    @Test fun ambiguousManualLabelsAndGpsOnlyPlaceStayUnassignedWhileMapIdMatches() {
        val a = place("name-a", "Повтор")
        val b = place("name-b", "повтор")
        val mapped = place("map", "Повтор", "id-owner")
        val gps = place("gps", "Место с координатами").copy(latitude = 0.0, longitude = 0.0)
        val snapshot = WeatherSnapshot(listOf(a, b, mapped, gps), listOf(
            row("label-only", "Повтор", "2026-02-01T10:00:00Z"),
            row("exact-owner", "Другое название", "2026-02-01T11:00:00Z", "id-owner"),
            row("gps-label-only", "Место с координатами", "2026-02-01T12:00:00Z")
        ))
        withRestored(snapshot) { loaded ->
            assertEquals(mapOf("name-a" to 0, "name-b" to 0, "map" to 1, "gps" to 0),
                weatherDiaryLocationCounts(loaded.observations, loaded.locations))
            assertEquals(listOf("exact-owner"), diary(loaded, "map"))
            assertEquals(listOf("gps-label-only", "exact-owner", "label-only"), diary(loaded, null))
        }
    }

    private fun diary(snapshot: WeatherSnapshot, id: String?, query: String = "", date: LocalDate? = null) =
        filterWeatherDiary(snapshot.observations, snapshot.locations, query, id, date, date, false,
            ZoneOffset.ofHours(3)).map { it.id }

    private fun withRestored(snapshot: WeatherSnapshot, check: (WeatherSnapshot) -> Unit) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = SharedPreferencesWeatherStorage(context)
        assertEquals(WeatherWriteResult.Updated(snapshot), storage.update { snapshot })
        val reopened = SharedPreferencesWeatherStorage(context)
        val loaded = reopened.load() as WeatherLoadResult.Success
        val observed = WeatherSnapshot(loaded.locations, loaded.observations, loaded.forecasts)
        assertEquals(snapshot, observed)
        check(observed)
        assertEquals(loaded, reopened.load())
    }

    private fun place(id: String, name: String, mapId: String? = null) =
        WeatherLocation(id = id, name = name, mapPlaceId = mapId, lastUsedAt = 10L)

    private fun row(id: String, location: String, date: String, mapId: String? = null, comment: String = "") =
        WeatherObservation(id = id, locationName = location, observedAt = Instant.parse(date).toEpochMilli(),
            mapPlaceId = mapId, comment = comment, createdAt = 20L, updatedAt = 20L)
}
