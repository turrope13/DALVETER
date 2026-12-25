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
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.io.File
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
import ru.dikora.app.data.appearance.AppearancePreferences
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.weather.WeatherDataStatus
import ru.dikora.app.ui.screens.metCityPilotEnabled

/**
 * Actual module screens navigated through the production DALVETER app root.
 * The 390x844 mdpi Robolectric host is a synthetic guest with empty local records,
 * the default graphite/outline appearance and bundled knowledge. No map, GPS,
 * refresh, new record, model or external network action is invoked.
 * Semantics navigation is visual evidence only, not a physical-device test.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterModuleCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun graphiteLightModules() = captureModules(dark = false)

    @Test fun graphiteDarkModules() = captureModules(dark = true)

    private fun captureModules(dark: Boolean) {
        // Fail closed on a regional/pilot build before entering any actual app screen.
        assertFalse("Module screenshots require the ordinary offline weather build", metCityPilotEnabled())
        val context = compose.activity.applicationContext
        val store = LocalStore(context)
        val oldWelcome = store.hasCompletedWelcome
        val oldDark = store.isDarkTheme
        val oldAppearance = AppearancePreferences.read(context)
        val mapNetwork = context.getSharedPreferences("map_network", Context.MODE_PRIVATE)
        val appearancePrefs = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val appearanceKey = AppearancePreferences.DOCUMENT_KEY
        val defaultRaw = "2|neutral|default|outline"
        val defaults = AppearanceSettings()
        val suffix = if (dark) "dark" else "light"
        assertNull("Only a clean synthetic guest without a home region may be captured", store.homeRegionId)
        assertFalse("The synthetic guest may not have network map consent", mapNetwork.getBoolean("enabled", false))
        // Room onCreate normally imports legacy trips. Refuse any non-empty/unknown
        // legacy fixture before opening the database rather than importing or clearing it.
        val legacyJournal = context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)
            .getString("journal_entries", null)
        assertTrue("Only absent or empty synthetic legacy journal input may be opened",
            legacyJournal == null || legacyJournal == "[]")
        assertEmptyJournal(context)
        try {
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(true))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(dark))
            assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.save(context, defaults))
            assertEquals(defaultRaw, appearancePrefs.getString(appearanceKey, null))
            // Match the production MainActivity's system-window configuration.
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

            val home = bottomTab("Главная")
            val tools = bottomTab("Инструменты")
            val outing = bottomTab("Выезд")
            val homeList = hasTestTag("home-journal-CREATE")
            val toolsHub = hasTestTag("dalveter-hub-tools")
            val outingHub = hasTestTag("dalveter-hub-outing")
            await(home).assertIsDisplayed().assertIsSelected()
            compose.runOnIdle {
                assertEquals(390, width)
                assertEquals(844, height)
                assertEquals(1f, density, 0f)
                assertEquals(1f, font, 0f)
                assertEquals(dark, store.isDarkTheme)
                assertEquals(defaults, AppearancePreferences.read(context))
            }

            // WEATHER: use the real Home primary action; do not activate any online/GPS action.
            await(homeList).assertExists()
            await(hasText("Нет сохранённых данных")).assertExists()
            val weatherAction = hasTestTag("home-cta-weather") and hasText("Подробнее о погоде") and hasClickAction()
            compose.onNode(homeList).performScrollToNode(weatherAction)
            await(weatherAction).performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
            await(hasText("Погода и личные наблюдения · локально")).assertIsDisplayed()
            await(hasText(WeatherDataStatus.NOT_CONFIGURED.label)).assertIsDisplayed()
            await(hasText("Онлайн-прогноз не подключён. Погодный дневник работает без интернета.")).assertIsDisplayed()
            compose.onNodeWithTag("dv_weather_now").assertIsSelected()
            compose.onNodeWithText("Проверить обновление прогноза").assertDoesNotExist()
            compose.onNodeWithText(WeatherDataStatus.CURRENT.label).assertDoesNotExist()
            capture("redesign-module-weather-$suffix")
            backTo("Главная")
            await(homeList).assertExists()

            // GEAR: ordinary empty inventory, not loading/error or a synthetic visual mock.
            await(tools).assertIsDisplayed().performClick().assertIsSelected()
            await(toolsHub).assertIsDisplayed()
            hubAction(toolsHub, "Снаряжение").performClick()
            await(hasText("Личный каталог снаряжения")).assertIsDisplayed()
            await(hasText("Локальный каталог")).assertIsDisplayed()
            await(hasText("Мой инвентарь")).assertIsDisplayed()
            await(hasText("Позиций: 0 · Единиц: 0")).assertIsDisplayed()
            compose.onNodeWithTag("dv_gear_inventory").assertIsSelected()
            capture("redesign-module-gear-$suffix")
            backTo("Инструменты")
            await(toolsHub).assertIsDisplayed()

            // KNOWLEDGE: bundled real library, with actual positive article/offline counts.
            hubAction(toolsHub, "Справочник").performClick()
            await(hasText("База знаний")).assertIsDisplayed()
            val bundledSummary = SemanticsMatcher("Non-empty bundled offline catalogue summary") { node ->
                node.config.getOrNull(SemanticsProperties.Text)?.any {
                    Regex("[1-9][0-9]* материалов · [1-9][0-9]* офлайн").matches(it.text)
                } == true
            }
            await(bundledSummary).assertIsDisplayed()
            await(hasText("Статус проверки указан в каждой статье.")).assertIsDisplayed()
            await(tools).assertIsSelected()
            capture("redesign-module-knowledge-$suffix")
            backTo("Инструменты")
            await(toolsHub).assertIsDisplayed()

            // PLANNER: all plans (real empty prepared data), no plan creation or editing.
            await(outing).assertIsDisplayed().performClick().assertIsSelected()
            await(outingHub).assertIsDisplayed()
            await(hasTestTag("dalveter-outing-segment-planned")).assertIsSelected()
            hubAction(outingHub, "Мои планы").performClick()
            await(hasText("Путешествия и подготовка к выездам")).assertIsDisplayed()
            await(hasTestTag("planner-section-trigger") and hasText("Раздел: Все планы · 0")).assertIsDisplayed()
            await(hasText("Найдено: 0")).assertIsDisplayed()
            await(hasText("Мои путешествия")).assertIsDisplayed()
            await(hasText("Планов пока нет")).assertExists()
            await(hasText("Создать план") and hasClickAction()).assertIsEnabled()
            capture("redesign-module-planner-$suffix")
            backTo("Выезд")
            await(outingHub).assertIsDisplayed()

            // JOURNAL: enter the actual Diary, verify genuinely empty history, then restore first fold.
            await(hasTestTag("dalveter-outing-segment-active")).performScrollTo()
                .assertIsDisplayed().performClick().assertIsSelected()
            hubAction(outingHub, "Дневник выезда").performClick()
            await(hasText("Выезды, наблюдения и воспоминания")).assertIsDisplayed()
            val journalList = await(hasScrollToIndexAction())
            journalList.performScrollToNode(hasText("Записей выездов пока нет"))
            await(hasText("Записей выездов пока нет")).performScrollTo().assertIsDisplayed()
            journalList.performScrollToIndex(0)
            await(hasText("Выезды, наблюдения и воспоминания")).assertIsDisplayed()
            await(hasText("Начать выезд") and hasClickAction()).assertIsDisplayed().assertIsEnabled()
            // This label is enabled only after the actual favorites store has loaded
            // successfully; it is not shown while its async read is pending or failed.
            // The final chip may be horizontally offscreen; do not scroll the first fold.
            val loadedFavorites = hasText("Избранное") and hasClickAction() and isEnabled() and
                hasAnyAncestor(hasScrollToIndexAction())
            await(loadedFavorites).assertIsEnabled().assertIsNotSelected()
            // Room flow uses an initial emptyList()/null, so UI emptiness alone is
            // not evidence of empty data. Read the exact same DB used by DikoraApp.
            assertEmptyJournal(context)
            await(outing).assertIsSelected()
            capture("redesign-module-journal-$suffix")
            backTo("Выезд")
            await(outingHub).assertIsDisplayed()

            compose.runOnIdle {
                assertEquals(defaults, AppearancePreferences.read(context))
                assertEquals(defaultRaw, appearancePrefs.getString(appearanceKey, null))
                assertEquals(dark, store.isDarkTheme)
                assertNull(store.homeRegionId)
                assertFalse(mapNetwork.getBoolean("enabled", false))
            }
        } finally {
            assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.save(context, oldAppearance))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(oldDark))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(oldWelcome))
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
        // Do not include any actual row values or IDs in a failure receipt.
        assertTrue("Only genuinely empty synthetic Room journal data may be captured", empty)
    }

    private fun bottomTab(label: String): SemanticsMatcher {
        // Exclude the permanently composed closed drawer; select only the real bottom bar.
        val sibling = if (label == "Ещё") "Главная" else "Ещё"
        val role = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        return role and (hasText(label) or hasContentDescription(label)) and
            hasAnySibling(hasText(sibling) or hasContentDescription(sibling))
    }

    private fun hubAction(hub: SemanticsMatcher, label: String): SemanticsNodeInteraction {
        val action = hasText(label) and hasClickAction() and hasAnyAncestor(hub)
        await(hub).performScrollToNode(action)
        return await(action).performScrollTo().assertIsDisplayed().assertIsEnabled()
    }

    private fun backTo(label: String) {
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        await(bottomTab(label)).assertIsDisplayed().assertIsSelected()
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
            // Preserve actual rendered dimensions, not a scaled image or device claim.
            check(view.width == 390 && view.height in 750..900) { "Unexpected capture host dimensions" }
            val target = File(directory, "$name.png")
            check(!target.exists()) { "Duplicate capture: $name" }
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                target.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            } finally { bitmap.recycle() }
        }
    }

    private companion object {
        val CAPTURE_NAMES = setOf(
            "redesign-module-gear-dark",
            "redesign-module-gear-light",
            "redesign-module-journal-dark",
            "redesign-module-journal-light",
            "redesign-module-knowledge-dark",
            "redesign-module-knowledge-light",
            "redesign-module-planner-dark",
            "redesign-module-planner-light",
            "redesign-module-weather-dark",
            "redesign-module-weather-light",
        )
    }
}
