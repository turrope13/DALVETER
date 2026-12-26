package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.File
import java.lang.reflect.Field
import java.lang.reflect.Modifier
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardOpenOption
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runners.model.Statement
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PreferenceWriteResult
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearanceMotion
import ru.dikora.app.data.appearance.AppearancePreferences
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.weather.SharedPreferencesWeatherStorage
import ru.dikora.app.data.weather.WeatherDataStatus
import ru.dikora.app.ui.screens.metCityPilotEnabled
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache

/**
 * Actual app-root, empty synthetic guest Weather screenshots of every section.
 * With no home region or saved location, neither the ordinary nor closed city
 * pilot can request a forecast. The only post-entry actions are scrolling and
 * tapping local section chips. Never click refresh, GPS, place, diary/save,
 * map, permission, or provider controls. These are empty live UI views, not
 * synthetic forecast values or physical device evidence.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterWeatherSectionsPremiumCaptureTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()
    private var ownedJournal: FreshJournalFixture? = null

    // The outer rule runs its finally only AFTER the inner Compose/ActivityScenario
    // rule has disposed the actual root. Closing a live root's Room database would
    // be unsafe. Prior singleton is an opaque reference only, as in BackupArchiveTest.
    @get:Rule val rules: RuleChain = RuleChain.outerRule(TestRule { statement, _ ->
        object : Statement() {
            override fun evaluate() {
                var primary: Throwable? = null
                try {
                    statement.evaluate()
                } catch (failure: Throwable) {
                    primary = failure
                    throw failure
                } finally {
                    try {
                        releaseOwnedJournal()
                    } catch (cleanupFailure: Throwable) {
                        val first = primary
                        if (first == null) throw cleanupFailure
                        if (first !== cleanupFailure) first.addSuppressed(cleanupFailure)
                    }
                }
            }
        }
    }).around(compose)

    @Test fun premiumWeatherSectionsPearlLight() = captureWeather(false, "light")
    @Test fun premiumWeatherSectionsNatureDark() = captureWeather(true, "dark")

    private var deadline = 0L

    private fun captureWeather(dark: Boolean, suffix: String) {
        val desired = AppearanceSettings(
            basePalette = if (dark) AppearanceBasePalette.NATURE else AppearanceBasePalette.PEARL,
            glassMode = AppearanceGlassMode.FROST,
            glassIntensity = 75,
            motion = AppearanceMotion.OFF
        )
        val expectedRaw = "4|${if (dark) "nature" else "pearl"}|default|outline|frost|75|normal|comfortable|inherit|off|flat"
        deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(120)
        val context = compose.activity.applicationContext
        val store = LocalStore(context)
        val prefs = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val key = AppearancePreferences.DOCUMENT_KEY
        val oldRaw = prefs.getString(key, null)
        val oldRawPresent = prefs.contains(key)
        val mapNetwork = context.getSharedPreferences("map_network", Context.MODE_PRIVATE)
        val local = context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)
        val mapConsentPresent = mapNetwork.contains("enabled")
        val oldWelcome = if (local.contains("welcome_complete")) local.getBoolean("welcome_complete", false) else null
        val oldDark = if (local.contains("dark_theme")) local.getBoolean("dark_theme", false) else null
        val legacyJournal = local.getString("journal_entries", null)
        val savedPlaces = local.getString("saved_places", null)
        val legacyPresent = local.contains("journal_entries")
        val placesPresent = local.contains("saved_places")
        val weatherPrefs = context.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val pilotPrefs = context.getSharedPreferences("dalveter_met_city_pilot", Context.MODE_PRIVATE)
        val plannerPrefs = context.getSharedPreferences("dikora_planner", Context.MODE_PRIVATE)
        // The synthetic guard fails closed on any primary weather/planner document.
        // Never deserialize a possibly private weather or plan snapshot in setup.
        assertFalse("Ordinary weather document must be absent", weatherPrefs.contains("weather_v1"))
        assertFalse("Pilot weather document must be absent", pilotPrefs.contains("weather_v1"))
        assertFalse("Planner document must be absent", plannerPrefs.contains("plans_v1"))
        assertFalse("No home region record may exist", local.contains("home_region_id_v1"))
        assertTrue("Only a synthetic guest without a home region may be captured", store.homeRegionId == null)
        assertFalse("Network-map consent must be absent", mapNetwork.getBoolean("enabled", false))
        assertTrue("Legacy journal must be empty or absent", legacyJournal == null || legacyJournal == "[]")
        assertTrue("Saved places must be empty or absent", savedPlaces == null || savedPlaces == "[]")
        // All existing raw/presence guest guards above must pass before any
        // current synthetic journal can be created. Never open a previous handle.
        val journal = prepareFreshJournal(context, if (dark) "0001" else "0000", dark)
        assertEmptyJournal(context, journal, JournalGuardPhase.BEFORE_ROOT, rootReadWitness = false)
        var rootReadWitness = false

        fun assertPrivateFixtureUnchanged() {
            assertTrue("Legacy journal raw and presence must remain unchanged",
                legacyJournal == local.getString("journal_entries", null) && local.contains("journal_entries") == legacyPresent)
            assertTrue("Saved places raw and presence must remain unchanged",
                savedPlaces == local.getString("saved_places", null) && local.contains("saved_places") == placesPresent)
            assertTrue("Ordinary weather document must remain absent",
                !weatherPrefs.contains("weather_v1") && weatherPrefs.getString("weather_v1", null) == null)
            assertTrue("Pilot weather document must remain absent",
                !pilotPrefs.contains("weather_v1") && pilotPrefs.getString("weather_v1", null) == null)
            assertTrue("Planner document must remain absent",
                !plannerPrefs.contains("plans_v1") && plannerPrefs.getString("plans_v1", null) == null)
            assertTrue("Home region must remain absent",
                !local.contains("home_region_id_v1") && local.getString("home_region_id_v1", null) == null &&
                    store.homeRegionId == null)
            assertFalse("Map consent must remain false", mapNetwork.getBoolean("enabled", false))
            assertEquals(mapConsentPresent, mapNetwork.contains("enabled"))
        }
        var primaryFailure: Throwable? = null
        try {
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(true))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(dark))
            assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.save(context, desired))
            assertEquals(expectedRaw, prefs.getString(key, null))
            assertEquals(desired, AppearancePreferences.read(context))
            compose.activityRule.scenario.onActivity { it.enableEdgeToEdge() }
            var width = 0
            var height = 0
            var density = 0f
            var font = 0f
            var rootContextMatches = false
            compose.setContent {
                val configuration = LocalConfiguration.current
                val localDensity = LocalDensity.current
                val rootContext = LocalContext.current.applicationContext
                SideEffect {
                    width = configuration.screenWidthDp
                    height = configuration.screenHeightDp
                    density = localDensity.density
                    font = localDensity.fontScale
                    rootContextMatches = rootContext === context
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
                assertTrue("Actual root uses the isolated Application", rootContextMatches)
                assertEquals(dark, store.isDarkTheme)
                assertEquals(desired, AppearancePreferences.read(context))
            }

            // Actual Home Ready is a witness to the singleton used by DikoraApp,
            // not by itself proof of empty journal tables. Inspect the same
            // already-open DB before entering Weather, then before each frame.
            val homeList = hasTestTag("home-journal-CREATE")
            await(homeList).assertIsDisplayed()
            await(hasText("Нет сохранённых данных")).assertIsDisplayed()
            await(hasText("Нет локальных черновиков")).assertIsDisplayed()
            await(hasTestTag("home-cta-outing")).assertIsDisplayed().assertIsEnabled()
            compose.runOnIdle { assertPrivateFixtureUnchanged() }
            rootReadWitness = true
            assertEmptyJournal(context, journal, JournalGuardPhase.ROOT_READY, rootReadWitness)
            val weatherAction = hasTestTag("home-cta-weather") and hasText("Подробнее о погоде") and hasClickAction()
            compose.onNode(homeList).performScrollToNode(weatherAction)
            await(weatherAction).performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
            await(hasTestTag("dv_weather_now")).assertIsSelected()

            // The real selected chip and actual content identify every view;
            // headings alone cannot pass a stale/change-ignored chip click.
            for (section in sections) {
                val chip = await(hasTestTag("dv_weather_${section.slug}") and hasText(section.label) and hasClickAction())
                chip.performScrollTo().assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp)
                if (section.slug == "diary") {
                    // This is the first section using the decorative empty-state artwork.
                    // Enforce a cold production decode, never preload or insert a test bitmap.
                    DikoraAssetBitmapCache.drop(DikoraAssetBitmapCache.key(WEATHER_ART, 1600))
                }
                if (section.slug != "now") chip.performClick()
                chip.assertIsSelected()
                for (other in sections.filter { it.slug != section.slug }) {
                    compose.onNodeWithTag("dv_weather_${other.slug}").assertIsNotSelected()
                }
                when (section.slug) {
                    "now" -> {
                        if (metCityPilotEnabled()) {
                            await(hasText("Выбери регион в настройках.")).assertIsDisplayed()
                        } else assertDefaultProviderUnavailable()
                        await(hasText("Выбрать место")).assertIsDisplayed()
                    }
                    "forecast", "hourly" -> {
                        assertDefaultProviderUnavailable()
                        await(hasText("Сохранённые наблюдения пользователя не являются прогнозом.")).assertIsDisplayed()
                    }
                    else -> {
                        await(hasText(requireNotNull(section.heading))).assertIsDisplayed()
                        // The empty receipt may be lower than the first viewport
                        // (e.g. diary filters). Prove the actual empty state exists
                        // without scrolling vertically away from its section title.
                        await(hasText(requireNotNull(section.emptyLabel))).assertExists()
                    }
                }
                compose.onNodeWithText("Проверить обновление прогноза").assertDoesNotExist()
                compose.onNodeWithText("Получить прогноз").assertDoesNotExist()
                compose.onNodeWithText(WeatherDataStatus.CURRENT.label).assertDoesNotExist()
                compose.onNodeWithText("Последние сохранённые значения · не текущая погода").assertDoesNotExist()
                assertEmptyJournal(context, journal, JournalGuardPhase.ROOT_READY, rootReadWitness)
                compose.runOnIdle {
                    assertPrivateFixtureUnchanged()
                    assertEquals(expectedRaw, prefs.getString(key, null))
                    assertEquals(desired, AppearancePreferences.read(context))
                }
                if (section.slug in listOf("diary", "outings", "places", "history")) {
                    characterizeWeatherArtwork(section.slug, requireNotNull(section.emptyLabel))
                    // Preserve the original first viewport capture position and
                    // subsequent section-heading control; no screenshot export.
                    await(hasText(requireNotNull(section.heading))).performScrollTo().assertIsDisplayed()
                }
                capture("redesign-premium-weather-${section.slug}-$suffix")
            }
        } catch (failure: Throwable) {
            primaryFailure = failure
            throw failure
        } finally {
            try {
                // Restore the exact previous raw cosmetics value, including absent/v2.
                val editor = prefs.edit()
                if (oldRaw == null) editor.remove(key) else editor.putString(key, oldRaw)
                assertTrue(editor.commit())
                assertTrue(oldRaw == prefs.getString(key, null) && oldRawPresent == prefs.contains(key))
                val localEditor = local.edit()
                if (oldDark == null) localEditor.remove("dark_theme") else localEditor.putBoolean("dark_theme", oldDark)
                if (oldWelcome == null) localEditor.remove("welcome_complete") else localEditor.putBoolean("welcome_complete", oldWelcome)
                assertTrue(localEditor.commit())
                assertEquals(oldDark != null, local.contains("dark_theme"))
                assertEquals(oldWelcome != null, local.contains("welcome_complete"))
                if (oldDark != null) assertEquals(oldDark, local.getBoolean("dark_theme", false))
                if (oldWelcome != null) assertEquals(oldWelcome, local.getBoolean("welcome_complete", false))
                assertPrivateFixtureUnchanged()
                assertEmptyJournal(context, journal, JournalGuardPhase.AFTER_CLEANUP, rootReadWitness)
            } catch (cleanupFailure: Throwable) {
                val primary = primaryFailure
                if (primary == null) {
                    throw cleanupFailure
                } else if (primary !== cleanupFailure) {
                    // Keep the first cause. A cleanup failure is still retained
                    // as suppressed evidence, never reported as a successful test.
                    primary.addSuppressed(cleanupFailure)
                }
            }
        }
    }

    /** This is a characterization, not a RED claim: lack of a readiness tag
     * is already known statically in the baseline. Compare the real decoded
     * cache bitmap against actual Activity decor pixels near the empty heading.
     * Never draw the expected bitmap to the actual frame, replace cache content,
     * fake readiness, or publish the frame. Unknown geometry stays unproven. */
    private fun characterizeWeatherArtwork(slug: String, emptyTitle: String) {
        val key = DikoraAssetBitmapCache.key(WEATHER_ART, 1600)
        compose.waitUntil(20_000) {
            val bitmap = DikoraAssetBitmapCache.get(key)
            bitmap != null && !bitmap.isRecycled && bitmap.width == 384 && bitmap.height == 384
        }
        // Baseline Image has no readinessTag API. This is only an observability
        // witness, not evidence that the actual image is absent.
        val readyCount = compose.onAllNodesWithTag("dv_weather_empty_art:ready", useUnmergedTree = true)
            .fetchSemanticsNodes().size
        assertEquals("Baseline has no artwork readiness tag", 0, readyCount)
        val heading = await(hasText(emptyTitle)).performScrollTo().assertIsDisplayed()
        compose.waitForIdle()
        val bounds = heading.fetchSemanticsNode().boundsInWindow
        val result = compose.runOnIdle {
            val view = compose.activity.window.decorView
            val bitmap = DikoraAssetBitmapCache.get(key)
            require(bitmap != null && !bitmap.isRecycled && bitmap.width == 384 && bitmap.height == 384)
            val origin = IntArray(2)
            view.getLocationInWindow(origin)
            // Actual DikoraIllustratedEmptyState: 110dp square Fit art centered
            // in the card, 8dp spacer immediately above the heading. The native
            // fixture is mdpi. Do not search anywhere outside this predicted crop.
            val left = ((bounds.left + bounds.right) / 2f - origin[0] - 55f).roundToInt()
            val top = (bounds.top - origin[1] - 8f - 110f).roundToInt()
            val inFrame = view.isAttachedToWindow && view.isLaidOut &&
                view.width == 390 && view.height == 844 && view.resources.displayMetrics.densityDpi == 160 &&
                listOf(bounds.left,bounds.top,bounds.right,bounds.bottom).all { it.isFinite() } &&
                left >= 1 && top >= 1 && left + 110 < view.width && top + 110 < view.height
            if (!inFrame) return@runOnIdle ArtMatch(false,0,0,0,0,0,0,0)
            val frame = Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                val samples = mutableListOf<Triple<Int,Int,Int>>()
                val bins = mutableSetOf<Int>()
                fun diff(a:Int,b:Int)=maxOf(abs(Color.red(a)-Color.red(b)),
                    abs(Color.green(a)-Color.green(b)),abs(Color.blue(a)-Color.blue(b)))
                // Use every stable, opaque sampled interior point; skip transparent
                // and high-gradient source pixels where resampling is ambiguous.
                for (y in 5 until 105 step 2) for (x in 5 until 105 step 2) {
                    val sx=((x+0.5f)*384f/110f-0.5f).roundToInt()
                    val sy=((y+0.5f)*384f/110f-0.5f).roundToInt()
                    val p=bitmap.getPixel(sx,sy)
                    if (Color.alpha(p)<250) continue
                    if ((-2..2).any { dy -> (-2..2).any { dx ->
                            val q=bitmap.getPixel(sx+dx,sy+dy)
                            Color.alpha(q)<250 || diff(p,q)>20
                        } }) continue
                    samples.add(Triple(x,y,p))
                    bins.add((Color.red(p)/32)*64+(Color.green(p)/32)*8+Color.blue(p)/32)
                }
                // Compare nine fixed offsets only (one-pixel layout rounding).
                // All samples must use a single offset, never independent cherry-picking.
                fun bright(p:Int)=minOf(Color.red(p),Color.green(p),Color.blue(p))>175
                val brightSamples=samples.count { bright(it.third) }
                var matchBest=0; var brightBest=0; var bestScore=-1; var bestX=0; var bestY=0
                for (dy in -1..1) for (dx in -1..1) {
                    val matches=samples.filter { (x,y,p) ->
                        val actual=frame.getPixel(left+x+dx,top+y+dy)
                        Color.alpha(actual)==255 && diff(p,actual)<=38
                    }
                    val count=matches.size
                    val brightCount=matches.count { bright(it.third) }
                    val score=minOf(count*100/samples.size.coerceAtLeast(1),
                        brightCount*100/brightSamples.coerceAtLeast(1))
                    if (score>bestScore || (score==bestScore && count>matchBest)) {
                        bestScore=score; matchBest=count; brightBest=brightCount; bestX=dx; bestY=dy
                    }
                }
                ArtMatch(true,samples.size,bins.size,matchBest,brightSamples,brightBest,bestX,bestY)
            } finally { frame.recycle() }
        }
        val proved = result.geometry && result.samples>=20 && result.bins>=4 &&
            result.matched*100>=result.samples*80 && result.brightSamples>=5 &&
            result.brightMatched*100>=result.brightSamples*60
        println("WEATHER_ART_CHARACTERIZATION section=$slug cache=384x384 witnessAbsent=1 geometry=${bit(result.geometry)} " +
            "samples=${result.samples} bins=${result.bins} matched=${result.matched} brightSamples=${result.brightSamples} brightMatched=${result.brightMatched} dx=${result.dx} dy=${result.dy} " +
            "pixelMatch=${bit(proved)}")
    }

    private data class ArtMatch(val geometry:Boolean,val samples:Int,val bins:Int,val matched:Int,val brightSamples:Int,val brightMatched:Int,val dx:Int,val dy:Int)

    private fun assertDefaultProviderUnavailable() {
        await(hasText("Погода и личные наблюдения · локально")).assertIsDisplayed()
        await(hasText(WeatherDataStatus.NOT_CONFIGURED.label)).assertIsDisplayed()
        await(hasText("Онлайн-прогноз не подключён. Погодный дневник работает без интернета.")).assertIsDisplayed()
    }

    private enum class JournalGuardPhase { BEFORE_ROOT, ROOT_READY, AFTER_CLEANUP }

    /** The old singleton is held only as an opaque reference. Never cast it,
     * inspect its database, query it, or close it. Only this verified fresh named
     * synthetic fixture can be queried/closed. */
    private class FreshJournalFixture(
        val singleton: Field,
        val previous: Any?,
        val database: JournalDatabase,
        val handle: SupportSQLiteDatabase,
        val expectedPath: File,
        val caseBits: String,
        val night: Boolean,
    ) {
        var installed: Boolean = false
    }

    private fun bit(value: Boolean) = if (value) 1 else 0

    /** Fixed scalar checks only. A successful result requires all three tables
     * zero; never materialize an entity or expose a path/row/count value. */
    private fun allJournalCountsZero(query: (String) -> android.database.Cursor): Boolean =
        listOf("journal_outings", "journal_events", "journal_photos").all { table ->
            query("SELECT COUNT(*) FROM $table").use { cursor ->
                cursor.moveToFirst() && cursor.getLong(0) == 0L && !cursor.moveToNext()
            }
        }

    private fun journalPaths(file: File): List<java.nio.file.Path> =
        listOf("", "-wal", "-shm", "-journal").map { suffix -> File(file.path + suffix).toPath() }

    private fun absentJournal(file: File): Boolean = journalPaths(file).all { path ->
        // Unlike !exists, notExists is false for an indeterminate/unreadable path.
        Files.notExists(path, LinkOption.NOFOLLOW_LINKS)
    }

    private fun contained(root: File, child: File): Boolean =
        child != root && child.toPath().startsWith(root.toPath())

    private fun ordinaryCanonicalPath(file: File): Boolean =
        file.isAbsolute && file.toPath().toAbsolutePath().normalize() == file.canonicalFile.toPath()

    private fun regularJournal(file: File): Boolean =
        ordinaryCanonicalPath(file) && Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS) &&
            journalPaths(file).drop(1).all { path -> Files.notExists(path, LinkOption.NOFOLLOW_LINKS) ||
                Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) }

    /** Robolectric gives each method a new TempDirectory, but may reuse the
     * classloader containing JournalDatabase.instance. Existing BackupArchiveTest
     * documents exactly this behavior and installs a fresh named Room fixture.
     * Reproduce that project pattern only after the current generic Application,
     * current test sandbox, exact canonical name, and absence are proved. Do not
     * query/open the previous singleton. Creating schema/guards is permitted only
     * in this new, empty, current synthetic database. */
    private fun prepareFreshJournal(context: Context, caseBits: String, night: Boolean): FreshJournalFixture {
        check(caseBits in listOf("0000", "0001", "0010", "0011", "0100", "0101", "0110", "0111", "1000", "1001"))
        check(ownedJournal == null)
        val result = runBlocking {
            withContext(Dispatchers.IO) {
                var contextExact = false
                var sandbox = false
                var expected = false
                var absent = false
                var fieldShape = false
                var freshUnopened = false
                var helperName = false
                var opened = false
                var pathMatch = false
                var regular = false
                var aggregateQueried = false
                var aggregateZero = false
                var installed = false
                val prepared = runCatching {
                    contextExact = context.javaClass == Application::class.java && context === RuntimeEnvironment.getApplication()
                    if (!contextExact) return@runCatching null
                    val sandboxRoot = RuntimeEnvironment.getTempDirectory().basePath.toFile().canonicalFile
                    val appData = context.dataDir.canonicalFile
                    val info = context.applicationInfo
                    // Robolectric 4.16.1 AndroidTestEnvironment creates these
                    // exact credential/device directories under the current temp
                    // root on API24+. Avoid hidden ApplicationInfo fields.
                    val storage = (listOf(appData, File(sandboxRoot, "userDataDir").canonicalFile,
                        File(sandboxRoot, "deviceDataDir").canonicalFile) + listOfNotNull(info.dataDir,
                        info.deviceProtectedDataDir).map { File(it).canonicalFile }).distinct()
                    sandbox = Files.isDirectory(sandboxRoot.toPath(), LinkOption.NOFOLLOW_LINKS) &&
                        storage.all { contained(sandboxRoot, it) && Files.isDirectory(it.toPath(), LinkOption.NOFOLLOW_LINKS) }
                    if (!sandbox) return@runCatching null
                    val file = context.getDatabasePath("dikora_journal.db")
                    val canonical = file.canonicalFile
                    expected = ordinaryCanonicalPath(file) && canonical.name == "dikora_journal.db" &&
                        contained(appData, canonical) && canonical.parentFile == File(appData, "databases").canonicalFile
                    if (!expected) return@runCatching null
                    // Also rule out the named DB/sidecars under the current app's
                    // credential/device/default storage roots; no directory scan or
                    // arbitrary file read. Unknown paths/symlinks fail closed.
                    val candidates = (listOf(canonical) + storage.flatMap { root ->
                        listOf(File(root, "databases/dikora_journal.db"), File(root, "no_backup/dikora_journal.db"))
                    }).distinct()
                    absent = candidates.all { ordinaryCanonicalPath(it) && contained(sandboxRoot, it.canonicalFile) && absentJournal(it) }
                    if (!absent) return@runCatching null
                    val singleton = JournalDatabase::class.java.getDeclaredField("instance")
                    fieldShape = singleton.type == JournalDatabase::class.java && Modifier.isStatic(singleton.modifiers) &&
                        Modifier.isPrivate(singleton.modifiers) && Modifier.isVolatile(singleton.modifiers) && !Modifier.isFinal(singleton.modifiers)
                    if (!fieldShape) return@runCatching null
                    singleton.isAccessible = true
                    // Only save the previous pointer, matching the existing test
                    // precedent. No method is called on this unknown object.
                    synchronized(JournalDatabase.Companion) {
                        val previous = singleton.get(null)
                        val database = JournalDatabase.create(context, "dikora_journal.db")
                        freshUnopened = !database.isOpen
                        helperName = freshUnopened && database.openHelper.databaseName == "dikora_journal.db"
                        if (!helperName || !candidates.all(::absentJournal)) return@synchronized null
                        // First opening is intentionally limited to the proven
                        // absent synthetic current path. It runs only the normal
                        // empty schema/create/open guards, never imports legacy rows.
                        val handle = database.openHelper.readableDatabase
                        opened = database.isOpen && handle.isOpen
                        val actual = handle.path
                        pathMatch = opened && actual != null && File(actual).isAbsolute && File(actual).canonicalFile == canonical &&
                            ordinaryCanonicalPath(File(actual))
                        regular = pathMatch && regularJournal(canonical)
                        if (!regular) return@synchronized null
                        // Ownership becomes eligible for close only after the
                        // open handle is verified as this exact new file.
                        val fixture = FreshJournalFixture(singleton, previous, database, handle, canonical, caseBits, night)
                        ownedJournal = fixture
                        aggregateZero = allJournalCountsZero { sql -> handle.query(sql) }
                        aggregateQueried = true
                        if (!aggregateZero) return@synchronized null
                        singleton.set(null, database)
                        fixture.installed = true
                        installed = singleton.get(null) === database
                        if (installed) fixture else null
                    }
                }.getOrNull()
                val diagnostic = "JOURNAL_FIXTURE caseBits=$caseBits night=${bit(night)} context=${bit(contextExact)} " +
                    "sandbox=${bit(sandbox)} expected=${bit(expected)} absent=${bit(absent)} fieldShape=${bit(fieldShape)} " +
                    "freshUnopened=${bit(freshUnopened)} helperName=${bit(helperName)} opened=${bit(opened)} " +
                    "pathMatch=${bit(pathMatch)} regular=${bit(regular)} aggregateQueried=${bit(aggregateQueried)} " +
                    "aggregateZero=${bit(aggregateZero)} installed=${bit(installed)} accepted=${bit(prepared != null)}"
                prepared to diagnostic
            }
        }
        println(result.second)
        assertTrue(result.second, result.first != null)
        return requireNotNull(result.first)
    }

    /** Before real root and after actual Ready/cleanup, demand the same installed
     * singleton, its same still-open helper/handle and exact current canonical
     * DB path, plus all three scalar zero counts. Never reopen/close here. */
    private fun assertEmptyJournal(context: Context, fixture: FreshJournalFixture, phase: JournalGuardPhase, rootReadWitness: Boolean) {
        check(phase != JournalGuardPhase.BEFORE_ROOT || !rootReadWitness)
        check(phase != JournalGuardPhase.ROOT_READY || rootReadWitness)
        val result = runBlocking {
            withContext(Dispatchers.IO) {
                val file = context.getDatabasePath("dikora_journal.db")
                val exists = Files.exists(file.toPath(), LinkOption.NOFOLLOW_LINKS)
                val regular = exists && regularJournal(file)
                val sidecar = journalPaths(file).drop(1).any { Files.exists(it, LinkOption.NOFOLLOW_LINKS) }
                val orphan = !exists && sidecar
                var roomOpen = false
                var handleOpen = false
                var pathPresent = false
                var pathAbsolute = false
                var pathMemory = false
                var pathMatch = false
                var singletonSame = false
                var handleSame = false
                var helperName = false
                var aggregateQueried = false
                var aggregateZero = false
                if (regular && !orphan && file.canonicalFile == fixture.expectedPath) {
                    runCatching {
                        // Check the raw static reference first, so get() can never
                        // create/retrieve an unexpected replacement object.
                        singletonSame = fixture.installed && fixture.singleton.get(null) === fixture.database &&
                            JournalDatabase.get(context) === fixture.database
                        if (singletonSame) {
                            val room = fixture.database
                            roomOpen = room.isOpen
                            helperName = roomOpen && room.openHelper.databaseName == "dikora_journal.db"
                            // Read the held handle, not a new connection. Root uses
                            // this same singleton and its same cached helper handle.
                            handleOpen = helperName && fixture.handle.isOpen
                            handleSame = handleOpen && room.openHelper.readableDatabase === fixture.handle
                            if (handleSame) {
                                val actualPath = fixture.handle.path
                                pathPresent = actualPath != null
                                pathAbsolute = actualPath != null && File(actualPath).isAbsolute
                                pathMemory = actualPath == ":memory:"
                                pathMatch = actualPath != null && ordinaryCanonicalPath(File(actualPath)) &&
                                    File(actualPath).canonicalFile == fixture.expectedPath
                                if (pathMatch) {
                                    aggregateZero = allJournalCountsZero { sql -> fixture.handle.query(sql) }
                                    aggregateQueried = true
                                }
                            }
                        }
                    }
                }
                val accepted = regular && !orphan && singletonSame && roomOpen && helperName && handleOpen && handleSame &&
                    pathMatch && aggregateQueried && aggregateZero
                val diagnostic = "JOURNAL_GUARD caseBits=${fixture.caseBits} night=${bit(fixture.night)} phase=${phase.name} rootWitness=${bit(rootReadWitness)} " +
                    "preFile=0 file=${bit(exists)} regular=${bit(regular)} sidecar=${bit(sidecar)} orphan=${bit(orphan)} " +
                    "roomOpen=${bit(roomOpen)} handleOpen=${bit(handleOpen)} pathPresent=${bit(pathPresent)} pathAbsolute=${bit(pathAbsolute)} " +
                    "pathMemory=${bit(pathMemory)} pathMatch=${bit(pathMatch)} directAttempted=0 directReadOnly=0 directQueried=0 directZero=0 " +
                    "aggregateQueried=${bit(aggregateQueried)} aggregateZero=${bit(aggregateZero)} singletonSame=${bit(singletonSame)} " +
                    "handleSame=${bit(handleSame)} helperName=${bit(helperName)} accepted=${bit(accepted)}"
                accepted to diagnostic
            }
        }
        println(result.second)
        assertTrue(result.second, result.first)
    }

    /** Called only by the outer JUnit rule after the inner Compose/activity
     * teardown. Restore the exact previous opaque pointer ONLY if this fixture
     * still owns the static slot, and close ONLY the verified new database. */
    private fun releaseOwnedJournal() {
        val fixture = ownedJournal ?: return
        val result = runBlocking {
            withContext(Dispatchers.IO) {
                var staticSame = false
                var restored = false
                var closed = false
                runCatching {
                    synchronized(JournalDatabase.Companion) {
                        staticSame = if (fixture.installed) fixture.singleton.get(null) === fixture.database
                            else fixture.singleton.get(null) === fixture.previous
                        if (staticSame) {
                            if (fixture.installed) fixture.singleton.set(null, fixture.previous)
                            restored = fixture.singleton.get(null) === fixture.previous
                        }
                    }
                }
                runCatching {
                    fixture.database.close()
                    closed = !fixture.database.isOpen
                }
                val accepted = staticSame && restored && closed
                val diagnostic = "JOURNAL_FIXTURE_RELEASE caseBits=${fixture.caseBits} night=${bit(fixture.night)} " +
                    "installed=${bit(fixture.installed)} staticSame=${bit(staticSame)} restored=${bit(restored)} " +
                    "closed=${bit(closed)} accepted=${bit(accepted)}"
                accepted to diagnostic
            }
        }
        ownedJournal = null
        println(result.second)
        assertTrue(result.second, result.first)
    }

    private fun await(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        val remaining = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime()).coerceAtLeast(1L)
        compose.waitUntil(minOf(20_000L, remaining)) { compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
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

    private data class Section(val slug: String, val label: String,
        val heading: String? = null, val emptyLabel: String? = null)

    private companion object {
        const val WEATHER_ART = "visual/dv_state_empty_weather.webp"
        val sections = listOf(
            Section("now", "Сейчас"),
            Section("forecast", "Прогноз"),
            Section("hourly", "Почасовая"),
            Section("diary", "Дневник", "Погодный дневник", "Наблюдений пока нет"),
            Section("outings", "На выездах", "Погода на выездах", "Связанных погодных записей нет"),
            Section("places", "Места", "Избранные и недавние места", "Места не выбраны"),
            Section("history", "История", "История наблюдений", "История пока пуста")
        )
        val CAPTURE_NAMES = sections.flatMap { section ->
            listOf("redesign-premium-weather-${section.slug}-light", "redesign-premium-weather-${section.slug}-dark")
        }.toSet()
    }
}
