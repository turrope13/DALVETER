package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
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
import androidx.compose.ui.unit.dp
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.pow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PreferenceWriteResult
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache

/** Actual production DikoraApp fresh Welcome first viewport with synthetic appearance only.
 * Generic disposable Application, no sign-in, region selection, Continue, permissions, Home,
 * map, files, personal records or network action. Not a real phone or splash timing test. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterWelcomePremiumRootCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun welcomeRootPearlLight() = render(false, "redesign-premium-welcome-root-light")
    @Test fun welcomeRootNatureDark() = render(true, "redesign-premium-welcome-root-dark")

    private fun render(dark: Boolean, name: String) {
        val desired = AppearanceSettings(
            basePalette = if (dark) AppearanceBasePalette.NATURE else AppearanceBasePalette.PEARL,
            iconStyle = AppearanceIconStyle.ROUNDED, glassMode = AppearanceGlassMode.FROST,
            glassIntensity = 75, cardShape = AppearanceCardShape.ROUNDED,
            density = AppearanceDensity.COMPACT, motion = AppearanceMotion.OFF)
        val expectedRaw = "4|${if (dark) "nature" else "pearl"}|default|rounded|frost|75|rounded|compact|inherit|off|flat"
        val context = compose.activity.applicationContext
        val store = LocalStore(context)
        val localPrefs = context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)
        val appearancePrefs = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val appearanceKey = AppearancePreferences.DOCUMENT_KEY
        // The only test writes are the two synthetic visual settings. A non-fresh host is
        // rejected rather than clearing or reading any private documents to force eligibility.
        assertFalse("Fresh appearance document must be absent", appearancePrefs.contains(appearanceKey))
        assertFalse("Fresh dark theme document must be absent", localPrefs.contains("dark_theme"))
        assertFreshWelcomeFixture(context)
        try {
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(dark))
            assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.save(context, desired))
            assertEquals(expectedRaw, appearancePrefs.getString(appearanceKey, null))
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
            // Let the real app's normal splash delay complete. Never advance onboarding.
            compose.waitUntil(20_000) {
                compose.onAllNodesWithTag("dv_welcome_scroll").fetchSemanticsNodes().size == 1 &&
                    compose.onAllNodesWithTag("dv_welcome_guest").fetchSemanticsNodes().size == 1
            }
            // The real Welcome hero decodes a bundled public illustration asynchronously.
            // Wait for that existing production cache entry; never load or inject a bitmap here.
            compose.waitUntil(20_000) {
                DikoraAssetBitmapCache.get("960:images/map_landscape.jpg")?.let { bitmap ->
                    !bitmap.isRecycled && bitmap.width > 0 && bitmap.height > 0
                } == true
            }
            compose.waitForIdle()
            compose.runOnIdle {
                assertEquals(390, width)
                assertEquals(844, height)
                assertEquals(1f, density, 0f)
                assertEquals(1f, font, 0f)
                assertEquals(dark, store.isDarkTheme)
                assertEquals(expectedRaw, appearancePrefs.getString(appearanceKey, null))
                assertEquals(desired, AppearancePreferences.read(context))
            }
            val welcome = compose.onNodeWithTag("dv_welcome_scroll", useUnmergedTree = true)
                .assertIsDisplayed().assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            val viewport = welcome.getBoundsInRoot()
            assertEquals(390f, (viewport.right - viewport.left).value, 1f)
            compose.onNodeWithText("DALVETER").assertIsDisplayed()
            val regionLabel = compose.onNodeWithText("Мой регион").assertIsDisplayed().assertHasNoClickAction()
            assertUnclipped(regionLabel, "Region label")
            val picker = compose.onNodeWithTag("home-region-picker").assertIsDisplayed().assertIsEnabled().assertHasClickAction()
                .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).assertTextContains("Выбрать регион")
            assertUnclipped(picker, "Region picker")
            compose.onNodeWithText("Можно указать позже в профиле. Геолокация не нужна.").assertIsDisplayed()
            compose.onNodeWithText("КАРТЫ  /  ДНЕВНИК  /  ПЛАНЫ").assertIsDisplayed()
            compose.onNodeWithText("Всё для выезда").assertIsDisplayed()
            compose.onNodeWithText("Подготовьтесь к пути").assertIsDisplayed()
            compose.onNodeWithText("Сохраните места, соберите снаряжение и импортируйте карту заранее. Дневник и справочник работают без связи.").assertExists()
            // The real guest control may be below the fold. Capture the original viewport,
            // not a scrolled/stitched image and never activate the control.
            compose.onNodeWithTag("dv_welcome_guest").assertExists().assertIsEnabled().assertHasClickAction()
                .assertTextContains("Продолжить как гость")
            compose.onNodeWithText("Без регистрации. Онлайн-карты и сетевые функции могут передавать данные поставщикам.").assertExists()
            assertWelcomeStillShown()
            assertFreshWelcomeFixture(context)
            capture(name, regionLabel)
            assertWelcomeStillShown()
            assertFreshWelcomeFixture(context)
            compose.runOnIdle {
                assertEquals(dark, store.isDarkTheme)
                assertEquals(expectedRaw, appearancePrefs.getString(appearanceKey, null))
                assertEquals(desired, AppearancePreferences.read(context))
            }
        } finally {
            // The precondition proved these synthetic settings originally absent.
            assertTrue(appearancePrefs.edit().remove(appearanceKey).commit())
            assertTrue(localPrefs.edit().remove("dark_theme").commit())
            assertFalse(appearancePrefs.contains(appearanceKey))
            assertFalse(localPrefs.contains("dark_theme"))
            assertFreshWelcomeFixture(context)
        }
    }

    private fun assertWelcomeStillShown() {
        compose.onNodeWithTag("dv_welcome_scroll").assertIsDisplayed()
        compose.onNodeWithTag("dv_nav_glass_surface", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("home-journal-CREATE", useUnmergedTree = true).assertDoesNotExist()
        compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).assertCountEquals(0)
        compose.onNodeWithText("Выберите свой регион").assertDoesNotExist()
        compose.onNodeWithText("Туда, где начинается свобода.").assertDoesNotExist()
    }

    private fun assertFreshWelcomeFixture(context: Context) {
        // Presence-only guards; no raw private document is fetched or printed. No teardown
        // deletes domain documents. The appearance keys above are the sole test mutations.
        PRIVATE_DOCUMENTS.forEach { (namespace, key) ->
            assertFalse("Unexpected document in fresh Welcome fixture",
                context.getSharedPreferences(namespace, Context.MODE_PRIVATE).contains(key))
        }
        assertFalse("No dynamic place-visit document", File(context.applicationInfo.dataDir, "shared_prefs/dikora_place_visits.xml").exists())
        assertFalse("No model directory", File(context.filesDir, "ai_models").exists())
        // Some actual root repository constructors may create empty local media directories.
        // This is not a permission to read, copy, delete or create a media file.
        listOf("journal_photos", "places/photos", "gear_photos", "weather/photos", "community_media").forEach { path ->
            val media = File(context.filesDir, path)
            assertTrue("Only absent or empty media directories allowed", !media.exists() ||
                (media.isDirectory && media.list()?.isEmpty() == true))
        }
        assertEmptyJournal(context)
    }

    /** The root constructs repositories before Welcome, but no actual Home query is mounted.
     * Permit an absent database; if it exists, inspect only fixed aggregate counts in read-only
     * SQLite without Room callbacks, record materialization or repairs. Fail on orphan sidecars. */
    private fun assertEmptyJournal(context: Context) {
        val empty = runBlocking {
            withContext(Dispatchers.IO) {
                val file = context.getDatabasePath("dikora_journal.db")
                if (!file.exists()) {
                    return@withContext listOf("-wal", "-shm", "-journal").none { suffix ->
                        File(file.path + suffix).exists()
                    }
                }
                if (!file.isFile) return@withContext false
                runCatching {
                    SQLiteDatabase.openDatabase(file.absolutePath, null,
                        SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS).use { db ->
                        db.isReadOnly && listOf("journal_outings", "journal_events", "journal_photos").all { table ->
                            db.rawQuery("SELECT COUNT(*) FROM $table", null).use { cursor ->
                                cursor.moveToFirst() && cursor.getLong(0) == 0L && !cursor.moveToNext()
                            }
                        }
                    }
                }.getOrDefault(false)
            }
        }
        assertTrue("Absent or empty read-only synthetic journal required", empty)
    }

    private fun assertUnclipped(node: SemanticsNodeInteraction, label: String) {
        val visible = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        assertEquals("$label clipped width", (full.right - full.left).value, (visible.right - visible.left).value, 1f)
        assertEquals("$label clipped height", (full.bottom - full.top).value, (visible.bottom - visible.top).value, 1f)
    }

    private fun capture(name: String, regionLabel: SemanticsNodeInteraction) {
        check(name in setOf("redesign-premium-welcome-root-light", "redesign-premium-welcome-root-dark"))
        val directory = System.getProperty("dalveter.previewDir")?.let { File(it) }
        if (directory != null) check(directory.isDirectory)
        compose.waitForIdle()
        val bounds = regionLabel.fetchSemanticsNode().boundsInWindow
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            check(view.width == 390 && view.height == 844)
            val origin = IntArray(2)
            view.getLocationInWindow(origin)
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                assertRegionLabelContrast(bitmap,
                    floor(bounds.left - origin[0]).toInt(), floor(bounds.top - origin[1]).toInt(),
                    ceil(bounds.right - origin[0]).toInt(), ceil(bounds.bottom - origin[1]).toInt())
                if (directory != null) {
                    val colors = mutableSetOf<Int>()
                    for (y in 20 until bitmap.height step 20) for (x in 20 until bitmap.width step 20) colors.add(bitmap.getPixel(x, y))
                    check(colors.size >= 6)
                    Files.newOutputStream(File(directory, "$name.png").toPath(),
                        StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).use {
                        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                    }
                }
            } finally { bitmap.recycle() }
        }
    }

    /** Evaluate real text pixels in the label's own semantic bounds, on the same
     * native decor bitmap saved by capture(). No assumed palette/background or fake ink. */
    private fun assertRegionLabelContrast(bitmap: Bitmap, left: Int, top: Int, right: Int, bottom: Int) {
        assertTrue("Region label bounds must be visible", left >= 0 && top >= 0 &&
            right <= bitmap.width && bottom <= bitmap.height && right > left && bottom > top)
        val histogram = mutableMapOf<Int, Int>()
        for (y in top until bottom) for (x in left until right) {
            val color = bitmap.getPixel(x, y)
            histogram[color] = (histogram[color] ?: 0) + 1
        }
        val total = (right - left) * (bottom - top)
        val background = histogram.maxByOrNull { it.value } ?: error("Empty region label bounds")
        assertTrue("Region label must have a dominant actual solid background", background.value * 2 > total)
        assertEquals(255, android.graphics.Color.alpha(background.key))
        val ink = total - background.value
        assertTrue("Region label must contain visible ink", ink >= 16)
        val readableInk = histogram.entries.sumOf { (color, count) ->
            if (color != background.key && contrastRatio(color, background.key) >= 4.5) count else 0
        }
        assertTrue("Region label needs readable ink at least 4.5:1; readable=$readableInk of $ink", readableInk >= maxOf(16, ink / 10))
    }

    private fun contrastRatio(first: Int, second: Int): Double {
        fun luminance(color: Int): Double {
            fun linear(channel: Int): Double {
                val value = channel / 255.0
                return if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
            }
            return 0.2126 * linear(android.graphics.Color.red(color)) +
                0.7152 * linear(android.graphics.Color.green(color)) +
                0.0722 * linear(android.graphics.Color.blue(color))
        }
        val a = luminance(first)
        val b = luminance(second)
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    private companion object {
        val PRIVATE_DOCUMENTS = listOf(
            "dikora_local" to "welcome_complete",
            "dikora_local" to "home_region_id_v1",
            "dikora_local" to "journal_entries",
            "dikora_local" to "saved_places",
            "map_network" to "enabled",
            "dikora_planner" to "plans_v1",
            "dikora_gear" to "snapshot_v1",
            "dikora_gear" to "favorite_item_ids_v1",
            "dikora_gear_maintenance" to "events_v1",
            "dikora_weather" to "weather_v1",
            "dalveter_met_city_pilot" to "weather_v1",
            "dikora_safety" to "safety_v1",
            "dikora_community" to "community_v1",
            "dikora_ai" to "ai_snapshot_v1",
            "dikora_planner_gear_prep" to "item_states_v1",
            "dikora_planner_favorites" to "favorite_plan_ids_v1",
            "dikora_planner_trip_links" to "trip_links_v1",
            "dikora_journal_gear" to "outing_gear_v1",
            "dikora_journal_preferences" to "favorite_outing_ids_v1",
            // Home automatically initializes the bundled cache; its absence is an additional
            // non-mount guard, independent of the visible Welcome/absent navigation assertions.
            "dikora_knowledge_catalog" to "catalog_v1",
            "dikora_knowledge_personal" to "personal_v1",
            "dikora_knowledge_collections" to "collections_v1",
            "dikora_knowledge_search" to "queries_v1",
            "dikora_knowledge_preferences" to "reader_text_scale_percent",
        )
    }
}
