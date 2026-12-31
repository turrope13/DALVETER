package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.ReleaseV102App
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.weather.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** Cancellation in the actual active root must supersede a pending controlled response. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V149WeatherCancellationUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @Test fun cancelForegroundRequestNeverCommitsLateCapturedForecast() {
        val app = compose.activity.applicationContext
        val local = LocalStore(app)
        local.saveHomeRegion("RU-MOS")
        val prefs = app.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        assertTrue(prefs.edit().clear().commit())
        val captured = requireNotNull(javaClass.getResourceAsStream("/v148/gateway-kolomna-envelope.json")).bufferedReader(Charsets.UTF_8).use { it.readText() }
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val returned = CountDownLatch(1)
        val calls = AtomicInteger()
        compose.setContent {
            ReleaseV102App(app, local, weatherNowOverride = 1798710054975L, weatherGatewayFetchOverride = { _, check ->
                check()
                calls.incrementAndGet()
                entered.countDown()
                try {
                    kotlin.check(release.await(20, TimeUnit.SECONDS))
                    // Even a transport that returns a late response is guarded by the bridge.
                    WeatherGatewayHttpResult.Ok(captured)
                } finally { returned.countDown() }
            })
        }
        try {
            compose.onNodeWithTag("v105-open-weather").performScrollTo().performClick()
            compose.onNodeWithTag("weather-hub-tab-places").performClick()
            compose.onNodeWithTag("weather-consent-switch").performScrollTo().assertIsEnabled().performClick()
            compose.waitUntil(20_000) { entered.count == 0L }
            compose.onNodeWithTag("weather-hub-tab-now").performClick()
            compose.onNodeWithTag("weather-banner-cancel").performScrollTo().assertIsEnabled().performClick()
            release.countDown()
            compose.waitUntil(20_000) { returned.count == 0L }
            compose.waitUntil(20_000) { compose.onAllNodesWithText("Обновление отменено").fetchSemanticsNodes().isNotEmpty() }
            val snapshot = SharedPreferencesWeatherStorage(app).load() as WeatherLoadResult.Success
            assertEquals(1, calls.get())
            assertTrue(snapshot.forecasts.isEmpty())
        } finally { release.countDown() }
    }
}
