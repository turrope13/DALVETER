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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
class WeatherGpsConcurrentFavoriteUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @After fun clearSyntheticWeather() {
        compose.activity.application.deleteSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME)
    }

    @Test
    @Suppress("DEPRECATION")
    fun committedGpsBecomesVisibleWhenUnrelatedFavoriteChangesBeforePublication() {
        val app = compose.activity.application
        val preferencesName = SharedPreferencesWeatherStorage.PREFERENCES_NAME
        app.deleteSharedPreferences(preferencesName)
        val store = SharedPreferencesWeatherStorage(app)
        val gps = shadowOf(app.getSystemService(Context.LOCATION_SERVICE) as LocationManager)
        shadowOf(app).grantPermissions(ACCESS_FINE_LOCATION)
        gps.setLocationEnabled(true)
        gps.setProviderEnabled(GPS_PROVIDER, true)

        val a = WeatherLocation(id = "gps-star-a", name = "Тестовый город А", lastUsedAt = 10L)
        val b = WeatherLocation(id = "gps-star-b", name = "Тестовый город Б", lastUsedAt = 5L)
        val bStarred = b.copy(isFavorite = true)
        val now = 1_700_000_000_000L
        fun cache(row: WeatherLocation, source: String, degrees: Double) = WeatherForecast(
            locationId = row.id, fetchedAt = now - 60_000L, validUntil = now + 60_000L,
            sourceName = source, attribution = "Синтетический тестовый источник",
            current = WeatherForecastPoint(time = now - 30_000L, temperatureC = degrees)
        )
        val caches = listOf(cache(a, "gps-star-cache-a", 7.0), cache(b, "gps-star-cache-b", 12.0))
        assertTrue(store.update { WeatherSnapshot(locations = listOf(a, b), forecasts = caches) }
            is WeatherWriteResult.Updated)
        fun saved() = SharedPreferencesWeatherStorage(app).load() as WeatherLoadResult.Success
        fun isGpsC(row: WeatherLocation) =
            row.mapPlaceId == null && row.latitude == 12.5 && row.longitude == -31.25

        val arm = AtomicBoolean(false)
        val parkedReceipt = AtomicReference<WeatherSnapshot?>(null)
        val releaseReceipt = CountDownLatch(1)
        val receiptReturned = AtomicBoolean(false)
        val controlled = object : WeatherStorage by store {
            override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult {
                val write = store.update(transform)
                if (write is WeatherWriteResult.Updated && Looper.myLooper() != Looper.getMainLooper() &&
                    write.snapshot.locations.firstOrNull()?.let(::isGpsC) == true &&
                    write.snapshot.locations.any { it == b } && arm.compareAndSet(true, false)
                ) {
                    // The real commit/readback returned and released its storage lock before this barrier.
                    parkedReceipt.set(write.snapshot)
                    check(releaseReceipt.await(20, TimeUnit.SECONDS)) { "Fixture did not release its GPS receipt" }
                    receiptReturned.set(true)
                }
                return write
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
            val placeA = hasText(a.name) and hasClickAction()
            val placeB = hasText(b.name) and hasClickAction()
            val cacheA = hasText("gps-star-cache-a", substring = true)

            await(cacheA)
            activate(request)
            await(pending)
            compose.waitUntil(10_000L) { gps.getLocationUpdateListeners(GPS_PROVIDER).size == 1 }
            assertEquals(listOf(a, b), saved().locations)

            arm.set(true)
            gps.simulateLocation(Location(GPS_PROVIDER).apply {
                latitude = 12.5
                longitude = -31.25
                accuracy = 8f
                elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
                time = System.currentTimeMillis()
            })
            shadowOf(Looper.getMainLooper()).idle()
            compose.waitUntil(10_000L) { parkedReceipt.get() != null }
            assertTrue(gps.getLocationUpdateListeners(GPS_PROVIDER).isEmpty())
            val beforeStar = checkNotNull(parkedReceipt.get())
            val c = beforeStar.locations.single(::isGpsC)
            assertEquals(listOf(c, a, b), beforeStar.locations)
            assertEquals(beforeStar.locations, saved().locations)
            assertEquals(caches, saved().forecasts)
            assertFalse(receiptReturned.get())

            val placeC = hasText(c.name) and hasClickAction()
            val bCard = hasAnyAncestor(
                hasAnyDescendant(hasText(b.name)) and
                    !hasAnyDescendant(hasText(a.name)) and !hasAnyDescendant(hasText(c.name))
            )
            val addB = hasText("В избранное") and hasClickAction() and bCard
            val removeB = hasText("Убрать из избранного") and hasClickAction() and bCard
            activate(places)
            await(addB)
            activate(addB)
            await(removeB)
            assertFalse(receiptReturned.get())
            assertEquals(listOf(c, a, bStarred), saved().locations)
            assertEquals(caches, saved().forecasts)
            activate(current)
            await(pending)
            compose.onNode(placeA).assertExists()
            compose.onNode(placeC).assertDoesNotExist()
            assertFalse(receiptReturned.get())

            releaseReceipt.countDown()
            await(request)
            compose.onNode(request).assertIsEnabled()
            assertTrue(receiptReturned.get())
            val visibleChoice = placeA or placeB or placeC
            val liveAfterReceipt = compose.onNode(visibleChoice).fetchSemanticsNode()
                .config[SemanticsProperties.Text].map { it.text }
            assertEquals(listOf(c, a, bStarred), saved().locations)
            assertEquals(caches, saved().forecasts)

            // Preserve the live witness above; reopening must not hide an incorrect current selection.
            compose.runOnIdle { entry.intValue++ }
            await(placeC)
            compose.onNode(visibleChoice).assertTextEquals(c.name)
            activate(places)
            await(removeB)
            activate(current)
            compose.onNode(visibleChoice).assertTextEquals(c.name)
            assertEquals(listOf(c, a, bStarred), saved().locations)
            assertEquals(caches, saved().forecasts)

            if (liveAfterReceipt == listOf(a.name)) throw PromotedGpsMissingFromLiveSelection()
            assertEquals(listOf(c.name), liveAfterReceipt)
        } finally {
            releaseReceipt.countDown()
        }
    }

    private class PromotedGpsMissingFromLiveSelection :
        AssertionError("DALVETER_WEATHER_GPS_PROMOTED_LIVE_STALE_V1")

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
