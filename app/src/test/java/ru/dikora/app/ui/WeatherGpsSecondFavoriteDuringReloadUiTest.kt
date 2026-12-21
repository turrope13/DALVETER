package ru.dikora.app.ui

import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.location.LocationManager.GPS_PROVIDER
import android.os.Looper
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.weather.*
import ru.dikora.app.ui.screens.WeatherScreen
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherGpsSecondFavoriteDuringReloadUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @After fun clearSyntheticWeather() {
        compose.activity.application.deleteSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME)
    }

    @Test
    @Suppress("DEPRECATION")
    fun committedGpsBecomesVisibleWhenSecondUnrelatedFavoriteChangesDuringReload() {
        val app = compose.activity.application
        app.deleteSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME)
        val store = SharedPreferencesWeatherStorage(app)
        val gps = shadowOf(app.getSystemService(Context.LOCATION_SERVICE) as LocationManager)
        shadowOf(app).grantPermissions(ACCESS_FINE_LOCATION)
        gps.setLocationEnabled(true)
        gps.setProviderEnabled(GPS_PROVIDER, true)

        val a = WeatherLocation(id = "gps-read-a", name = "Тестовый город А", lastUsedAt = 10L)
        val b = WeatherLocation(id = "gps-read-b", name = "Тестовый город Б", lastUsedAt = 5L)
        val d = WeatherLocation(id = "gps-read-d", name = "Тестовый город Д", lastUsedAt = 3L)
        val bStarred = b.copy(isFavorite = true)
        val dStarred = d.copy(isFavorite = true)
        val now = 1_700_000_000_000L
        fun cache(row: WeatherLocation, source: String, degrees: Double) = WeatherForecast(
            locationId = row.id, fetchedAt = now - 60_000L, validUntil = now + 60_000L,
            sourceName = source, attribution = "Синтетический тестовый источник",
            current = WeatherForecastPoint(time = now - 30_000L, temperatureC = degrees)
        )
        val caches = listOf(cache(a, "gps-read-cache-a", 7.0), cache(b, "gps-read-cache-b", 12.0),
            cache(d, "gps-read-cache-d", 5.0))
        assertTrue(store.update { WeatherSnapshot(locations = listOf(a, b, d), forecasts = caches) }
            is WeatherWriteResult.Updated)
        fun saved() = store.load() as WeatherLoadResult.Success
        fun isGpsC(row: WeatherLocation) =
            row.mapPlaceId == null && row.latitude == 12.5 && row.longitude == -31.25

        val armWriteReceipt = AtomicBoolean(false)
        val parkWriteReceipt = AtomicReference<WeatherSnapshot?>(null)
        val releaseWriteReceipt = CountDownLatch(1)
        val writeReturned = AtomicBoolean(false)
        val armRead = AtomicBoolean(false)
        val parkRead = AtomicReference<WeatherLoadResult.Success?>(null)
        val releaseRead = CountDownLatch(1)
        val readReturned = AtomicBoolean(false)
        val controlled = object : WeatherStorage by store {
            override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult {
                val write = store.update(transform)
                if (write is WeatherWriteResult.Updated && Looper.myLooper() != Looper.getMainLooper() &&
                    write.snapshot.locations.firstOrNull()?.let(::isGpsC) == true &&
                    write.snapshot.locations.drop(1) == listOf(a, b, d) && armWriteReceipt.compareAndSet(true, false)
                ) {
                    // The lock and real confirmed write finish before the test holds the receipt.
                    parkWriteReceipt.set(write.snapshot)
                    check(releaseWriteReceipt.await(20, TimeUnit.SECONDS)) { "Fixture did not release its GPS receipt" }
                    writeReturned.set(true)
                }
                return write
            }

            override fun load(): WeatherLoadResult {
                val read = store.load()
                val c = parkWriteReceipt.get()?.locations?.firstOrNull()
                if (read is WeatherLoadResult.Success && c != null && writeReturned.get() &&
                    Looper.myLooper() != Looper.getMainLooper() &&
                    read.locations == listOf(c, a, bStarred, d) && armRead.compareAndSet(true, false)
                ) {
                    // Not a forecast read. The first real reload finishes taking its snapshot and
                    // releases the store lock, but its result waits for the second actual star action.
                    check(Thread.currentThread().stackTrace.any {
                        it.className == WeatherRepository::class.java.name && it.methodName == "load"
                    })
                    parkRead.set(read)
                    check(releaseRead.await(20, TimeUnit.SECONDS)) { "Fixture did not release its captured reload" }
                    readReturned.set(true)
                }
                return read
            }
        }

        try {
            val entry = mutableIntStateOf(0)
            compose.setContent {
                val index = entry.intValue
                key(index) {
                    val repository = remember {
                        val storage = if (index == 0) controlled else SharedPreferencesWeatherStorage(app)
                        WeatherRepository(storage, WeatherPhotoStore(app), forecastClock = { now })
                    }
                    DikoraTheme(darkTheme = false) {
                        WeatherScreen(repository, emptyList(), null, emptyList(), emptyList(), onOpenMapPlace = {}, onBack = {})
                    }
                }
            }

            val request = hasText("Определить место по GPS один раз") and hasClickAction()
            val pending = hasText("Получаем свежую GPS-позицию…")
            val places = hasText("Места") and hasClickAction()
            val current = hasText("Сейчас") and hasClickAction()
            fun place(row: WeatherLocation) = hasText(row.name) and hasClickAction()
            val cacheA = hasText("gps-read-cache-a", substring = true)

            await(cacheA)
            activate(request)
            await(pending)
            compose.waitUntil(10_000L) { gps.getLocationUpdateListeners(GPS_PROVIDER).size == 1 }
            assertEquals(listOf(a, b, d), saved().locations)

            armWriteReceipt.set(true)
            gps.simulateLocation(Location(GPS_PROVIDER).apply {
                latitude = 12.5
                longitude = -31.25
                accuracy = 8f
                elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
                time = System.currentTimeMillis()
            })
            shadowOf(Looper.getMainLooper()).idle()
            compose.waitUntil(10_000L) { parkWriteReceipt.get() != null }
            assertTrue(gps.getLocationUpdateListeners(GPS_PROVIDER).isEmpty())
            val c = checkNotNull(parkWriteReceipt.get()).locations.single(::isGpsC)
            assertEquals(listOf(c, a, b, d), saved().locations)
            assertEquals(caches, saved().forecasts)
            assertFalse(writeReturned.get())

            fun starAction(row: WeatherLocation, text: String): SemanticsMatcher {
                val otherRows = listOf(a, b, c, d).filter { it.id != row.id }
                val card = otherRows.fold(hasAnyDescendant(hasText(row.name))) { matcher, other ->
                    matcher and !hasAnyDescendant(hasText(other.name))
                }
                return hasText(text) and hasClickAction() and hasAnyAncestor(card)
            }
            val removeB = starAction(b, "Убрать из избранного")
            val removeD = starAction(d, "Убрать из избранного")
            activate(places)
            activate(starAction(b, "В избранное"))
            await(removeB)
            assertEquals(listOf(c, a, bStarred, d), saved().locations)
            assertFalse(writeReturned.get())

            // Stay in Places until the reload is captured, so no forecast effect can take the latch.
            armRead.set(true)
            releaseWriteReceipt.countDown()
            compose.waitUntil(10_000L) { parkRead.get() != null }
            assertTrue(writeReturned.get())
            val captured = checkNotNull(parkRead.get())
            assertEquals(listOf(c, a, bStarred, d), captured.locations)
            assertEquals(caches, captured.forecasts)
            assertFalse(readReturned.get())

            activate(starAction(d, "В избранное"))
            await(removeB)
            await(removeD)
            val bothStarred = listOf(c, a, bStarred, dStarred)
            assertEquals(bothStarred, saved().locations)
            assertEquals(caches, saved().forecasts)
            assertFalse(readReturned.get())
            activate(current)
            await(pending)
            compose.onNode(place(a)).assertExists()
            compose.onNode(place(c)).assertDoesNotExist()
            assertFalse(readReturned.get())

            releaseRead.countDown()
            await(request)
            compose.onNode(request).assertIsEnabled()
            assertTrue(readReturned.get())
            val visibleChoice = place(a) or place(b) or place(c) or place(d)
            val liveAfterRead = compose.onNode(visibleChoice).fetchSemanticsNode()
                .config[SemanticsProperties.Text].map { it.text }
            assertEquals(bothStarred, saved().locations)
            assertEquals(caches, saved().forecasts)
            activate(places)
            await(removeB)
            await(removeD)

            // Reopening isolates persistence; it cannot erase a wrong live choice captured above.
            compose.runOnIdle { entry.intValue++ }
            await(place(c))
            compose.onNode(visibleChoice).assertTextEquals(c.name)
            activate(places)
            await(removeB)
            await(removeD)
            assertEquals(bothStarred, saved().locations)
            assertEquals(caches, saved().forecasts)

            if (liveAfterRead == listOf(a.name)) throw PromotedGpsMissingAfterSupersededRead()
            assertEquals(listOf(c.name), liveAfterRead)
        } finally {
            releaseWriteReceipt.countDown()
            releaseRead.countDown()
        }
    }

    private class PromotedGpsMissingAfterSupersededRead :
        AssertionError("DALVETER_WEATHER_GPS_PROMOTED_LIVE_STALE_DURING_READ_V1")

    private fun activate(matcher: SemanticsMatcher) {
        compose.onAllNodes(matcher).assertCountEquals(1)
        var handled = false
        compose.onNode(matcher).performScrollTo().assertIsDisplayed().assertIsEnabled()
            .performSemanticsAction(SemanticsActions.OnClick) { handled = it() }
        assertTrue("The intended Weather control must handle its own action", handled)
    }

    private fun await(matcher: SemanticsMatcher) {
        compose.waitUntil(10_000L) { compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
    }
}
