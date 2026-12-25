package ru.dikora.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PreferenceWriteResult
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearanceMotion
import ru.dikora.app.data.appearance.AppearancePreferences
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.weather.SharedPreferencesWeatherStorage
import ru.dikora.app.data.weather.WeatherDataStatus
import ru.dikora.app.data.weather.WeatherLoadResult
import ru.dikora.app.ui.screens.metCityPilotEnabled

/**
 * Actual app-root Weather entry with FROST selected, a clean synthetic guest, and no forecast.
 * Both ordinary and closed-pilot debug builds are supported. With no region, the pilot cannot
 * enter the city provider. The unavailable status stays solid; no chart/live blur is claimed.
 * No network, refresh, permission, GPS, or map action is invoked.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterWeatherGlassCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun frostLightEmptyWeatherFromRealHome() = captureWeather(false)
    @Test fun frostDarkEmptyWeatherFromRealHome() = captureWeather(true)

    private val desired = AppearanceSettings(
        glassMode = AppearanceGlassMode.FROST,
        glassIntensity = 75,
        motion = AppearanceMotion.OFF
    )

    private fun captureWeather(dark: Boolean) {
        val context = compose.activity.applicationContext
        val store = LocalStore(context)
        val prefs = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val key = AppearancePreferences.DOCUMENT_KEY
        val oldRaw = prefs.getString(key, null)
        val mapNetwork = context.getSharedPreferences("map_network", Context.MODE_PRIVATE)
        val local = context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)
        val oldWelcome = if (local.contains("welcome_complete")) local.getBoolean("welcome_complete", false) else null
        val oldDark = if (local.contains("dark_theme")) local.getBoolean("dark_theme", false) else null
        val legacyJournal = local.getString("journal_entries", null)
        val savedPlaces = local.getString("saved_places", null)
        val weatherPrefs = context.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val weatherBefore = weatherPrefs.getString("weather_v1", null)
        val pilotPrefs = context.getSharedPreferences("dalveter_met_city_pilot", Context.MODE_PRIVATE)
        val pilotBefore = pilotPrefs.getString("weather_v1", null)
        assertNull("Only a synthetic guest without a home region may be captured", store.homeRegionId)
        assertFalse("Network-map consent must be absent", mapNetwork.getBoolean("enabled", false))
        assertTrue("Legacy journal must be empty or absent", legacyJournal == null || legacyJournal == "[]")
        assertTrue("Saved places must be empty or absent", savedPlaces == null || savedPlaces == "[]")
        assertEmptyJournal(context)
        assertEmptyWeather(context)
        try {
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(true))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(dark))
            assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.save(context, desired))
            assertEquals(FROST_RAW, prefs.getString(key, null))
            assertEquals(desired, AppearancePreferences.read(context))
            compose.activityRule.scenario.onActivity { it.enableEdgeToEdge() }
            var width = 0
            var height = 0
            var density = 0f
            var font = 0f
            compose.setContent {
                val configuration = LocalConfiguration.current
                val localDensity = LocalDensity.current
                SideEffect {
                    width = configuration.screenWidthDp
                    height = configuration.screenHeightDp
                    density = localDensity.density
                    font = localDensity.fontScale
                }
                DikoraApp()
            }

            val home = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and
                (hasText("Главная") or hasContentDescription("Главная")) and
                hasAnySibling(hasText("Ещё") or hasContentDescription("Ещё"))
            await(home).assertIsDisplayed().assertIsSelected()
            compose.runOnIdle {
                assertEquals(390, width)
                assertEquals(844, height)
                assertEquals(1f, density, 0f)
                assertEquals(1f, font, 0f)
                assertEquals(dark, store.isDarkTheme)
                assertEquals(desired, AppearancePreferences.read(context))
            }

            val homeList = hasTestTag("home-journal-CREATE")
            await(homeList).assertExists()
            await(hasText("Нет сохранённых данных")).assertExists()
            val weatherAction = hasTestTag("home-cta-weather") and hasText("Подробнее о погоде") and hasClickAction()
            compose.onNode(homeList).performScrollToNode(weatherAction)
            await(weatherAction).performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
            await(hasTestTag("dv_weather_now")).assertIsSelected()
            await(hasTestTag("dv_weather_diary") and hasText("Дневник") and hasClickAction()).assertExists()
            if (metCityPilotEnabled()) {
                // In the actual pilot build NOW has no subtitle or ordinary provider status.
                // With no region, this visible message proves the city branch returns before
                // MetCityPilotForCenter and cannot read/use a city center or start a request.
                await(hasText("Выбери регион в настройках.")).assertIsDisplayed()
                // The ordinary forecast still reports its truthful disconnected status.
                // This only switches a local section; no provider/refresh action is clicked.
                await(hasTestTag("dv_weather_forecast")).performScrollTo().assertIsDisplayed().performClick()
                assertDefaultProviderUnavailable()
                await(hasTestTag("dv_weather_now")).performScrollTo().assertIsDisplayed().performClick()
                await(hasText("Выбери регион в настройках.")).assertIsDisplayed()
            } else {
                assertDefaultProviderUnavailable()
            }
            await(hasTestTag("dv_weather_now")).assertIsSelected()
            await(hasText("Выбрать место")).assertIsDisplayed()
            // Exact source exposes either refresh only with a configured location/center.
            compose.onNodeWithText("Проверить обновление прогноза").assertDoesNotExist()
            compose.onNodeWithText("Получить прогноз").assertDoesNotExist()
            compose.onNodeWithText(WeatherDataStatus.CURRENT.label).assertDoesNotExist()
            compose.onNodeWithText("Последние сохранённые значения · не текущая погода").assertDoesNotExist()
            assertEmptyWeather(context)
            assertEmptyJournal(context)
            compose.runOnIdle {
                assertTrue("Legacy journal must remain untouched", legacyJournal == local.getString("journal_entries", null))
                assertTrue("Saved places must remain untouched", savedPlaces == local.getString("saved_places", null))
                assertTrue("Weather storage must remain untouched", weatherBefore == weatherPrefs.getString("weather_v1", null))
                assertTrue("Pilot weather storage must remain untouched", pilotBefore == pilotPrefs.getString("weather_v1", null))
                assertEquals(FROST_RAW, prefs.getString(key, null))
                assertEquals(desired, AppearancePreferences.read(context))
                assertNull(store.homeRegionId)
                assertFalse(mapNetwork.getBoolean("enabled", false))
            }
            capture(if (dark) "redesign-weather-glass-dark" else "redesign-weather-glass-light")
        } finally {
            // Restore the exact previous raw cosmetics value, including absent/v2.
            val editor = prefs.edit()
            if (oldRaw == null) editor.remove(key) else editor.putString(key, oldRaw)
            assertTrue(editor.commit())
            assertTrue(oldRaw == prefs.getString(key, null))
            val localEditor = local.edit()
            if (oldDark == null) localEditor.remove("dark_theme") else localEditor.putBoolean("dark_theme", oldDark)
            if (oldWelcome == null) localEditor.remove("welcome_complete") else localEditor.putBoolean("welcome_complete", oldWelcome)
            assertTrue(localEditor.commit())
            assertEquals(oldDark != null, local.contains("dark_theme"))
            assertEquals(oldWelcome != null, local.contains("welcome_complete"))
            if (oldDark != null) assertEquals(oldDark, local.getBoolean("dark_theme", false))
            if (oldWelcome != null) assertEquals(oldWelcome, local.getBoolean("welcome_complete", false))
        }
    }

    private fun assertDefaultProviderUnavailable() {
        await(hasText("Погода и личные наблюдения · локально")).assertIsDisplayed()
        await(hasText(WeatherDataStatus.NOT_CONFIGURED.label)).assertIsDisplayed()
        await(hasText("Онлайн-прогноз не подключён. Погодный дневник работает без интернета.")).assertIsDisplayed()
    }

    private fun assertEmptyWeather(context: Context) {
        // Failure messages must not disclose raw records, coordinates, or place names.
        for (storage in listOf(SharedPreferencesWeatherStorage(context), SharedPreferencesWeatherStorage.cityPilot(context))) {
            val result = storage.load()
            assertTrue("Only empty synthetic weather data may be captured",
                result is WeatherLoadResult.Success && result.locations.isEmpty() &&
                    result.observations.isEmpty() && result.forecasts.isEmpty())
        }
    }

    private fun assertEmptyJournal(context: Context) {
        val empty = runBlocking {
            withContext(Dispatchers.IO) {
                val dao = JournalDatabase.get(context).journalDao()
                dao.getAllOutingsForBackup().isEmpty() &&
                    dao.getAllEventsForBackup().isEmpty() &&
                    dao.getAllPhotosForBackup().isEmpty()
            }
        }
        assertTrue("Only empty synthetic Room journal data may be captured", empty)
    }

    private fun await(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        compose.waitUntil(20_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
        return compose.onNode(matcher)
    }

    private fun capture(name: String) {
        check(name in CAPTURE_NAMES)
        val output = System.getProperty("dalveter.previewDir") ?: return
        val directory = File(output)
        check(directory.isDirectory)
        compose.waitForIdle()
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            check(view.width == 390 && view.height == 844) { "Expected exact 390x844 synthetic host" }
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                val sampledColors = mutableSetOf<Int>()
                for (y in 20 until bitmap.height step 20) for (x in 20 until bitmap.width step 20) {
                    sampledColors.add(bitmap.getPixel(x, y))
                }
                check(sampledColors.size >= 6) { "Capture has insufficient pixel variation" }
                Files.newOutputStream(File(directory, "$name.png").toPath(),
                    StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            } finally { bitmap.recycle() }
        }
    }

    private companion object {
        const val FROST_RAW = "3|neutral|default|outline|frost|75|normal|comfortable|inherit|off"
        val CAPTURE_NAMES = setOf("redesign-weather-glass-light", "redesign-weather-glass-dark")
    }
}
