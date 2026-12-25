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
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
import ru.dikora.app.data.appearance.AppearanceBadgeStyle
import ru.dikora.app.data.appearance.AppearanceCodec
import ru.dikora.app.ui.screens.dalveterReadyAppearanceSettings
import ru.dikora.app.data.appearance.AppearancePreferences
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.data.journal.JournalDatabase

/** Actual app-root Home screenshots for every ready appearance recipe in both themes.
 * Uses the same pure production collection as the real Appearance picker (never a
 * duplicated settings guess). Synthetic empty guest preferences only; no map, GPS,
 * refresh, route or physical-device claim. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomePremiumReliefCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun premiumReliefLightHome() = renderRecipe("pearl", false, "redesign-home-premium-relief-light")
    @Test fun premiumReliefDarkHome() = renderRecipe("pearl", true, "redesign-home-premium-relief-dark")
    @Test fun forestLightHome() = renderRecipe("forest", false, "redesign-home-style-forest-light")
    @Test fun forestDarkHome() = renderRecipe("forest", true, "redesign-home-style-forest-dark")
    @Test fun taigaLightHome() = renderRecipe("taiga", false, "redesign-home-style-taiga-light")
    @Test fun taigaDarkHome() = renderRecipe("taiga", true, "redesign-home-style-taiga-dark")
    @Test fun marbleLightHome() = renderRecipe("marble", false, "redesign-home-style-marble-light")
    @Test fun marbleDarkHome() = renderRecipe("marble", true, "redesign-home-style-marble-dark")
    @Test fun woodLightHome() = renderRecipe("wood", false, "redesign-home-style-wood-light")
    @Test fun woodDarkHome() = renderRecipe("wood", true, "redesign-home-style-wood-dark")
    @Test fun auroraLightHome() = renderRecipe("aurora", false, "redesign-home-style-aurora-light")
    @Test fun auroraDarkHome() = renderRecipe("aurora", true, "redesign-home-style-aurora-dark")
    @Test fun lakeLightHome() = renderRecipe("lake", false, "redesign-home-style-lake-light")
    @Test fun lakeDarkHome() = renderRecipe("lake", true, "redesign-home-style-lake-dark")
    @Test fun sunriseLightHome() = renderRecipe("sunrise", false, "redesign-home-style-sunrise-light")
    @Test fun sunriseDarkHome() = renderRecipe("sunrise", true, "redesign-home-style-sunrise-dark")
    @Test fun graphiteLightHome() = renderRecipe("graphite", false, "redesign-home-style-graphite-light")
    @Test fun graphiteDarkHome() = renderRecipe("graphite", true, "redesign-home-style-graphite-dark")
    @Test fun violetLightHome() = renderRecipe("violet", false, "redesign-home-style-violet-light")
    @Test fun violetDarkHome() = renderRecipe("violet", true, "redesign-home-style-violet-dark")

    private fun renderRecipe(key: String, dark: Boolean, name: String) {
        val recipes = dalveterReadyAppearanceSettings()
        assertEquals(READY_KEYS, recipes.map { it.first })
        assertEquals("Every visible ready style must be a distinct actual settings recipe", READY_KEYS.size,
            recipes.map { it.second }.distinct().size)
        val desired = recipes.toMap().getValue(key)
        val raw = requireNotNull(AppearanceCodec.encode(desired))
        assertEquals(desired, AppearanceCodec.decode(raw))
        if (key == "pearl") assertEquals(PREMIUM_RAW, raw)
        // Numeric identity of the exact approved recipe; never print any fixture values.
        val caseBits = READY_KEYS.indexOf(key).toString(2).padStart(4, '0')
        render(dark, desired, raw, name, caseBits)
    }

    private fun render(dark: Boolean, desired: AppearanceSettings, raw: String, name: String, caseBits: String) {
        val context = compose.activity.applicationContext
        val store = LocalStore(context)
        val prefs = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val key = AppearancePreferences.DOCUMENT_KEY
        val oldRaw = prefs.getString(key, null)
        val oldAppearancePresent = prefs.contains(key)
        val localPrefs = context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)
        val oldWelcome = if (localPrefs.contains("welcome_complete")) localPrefs.getBoolean("welcome_complete", false) else null
        val oldDark = if (localPrefs.contains("dark_theme")) localPrefs.getBoolean("dark_theme", false) else null
        val legacy = localPrefs.getString("journal_entries", null)
        val legacyPresent = localPrefs.contains("journal_entries")
        val savedPlaces = localPrefs.getString("saved_places", null)
        val placesPresent = localPrefs.contains("saved_places")
        val mapNetwork = context.getSharedPreferences("map_network", Context.MODE_PRIVATE)
        val mapConsentPresent = mapNetwork.contains("enabled")
        // Fail closed before entering root. No raw trip, place or region value in errors.
        assertTrue("Only absent or empty synthetic legacy input", legacy == null || legacy == "[]")
        assertTrue("Only absent or empty synthetic saved places", savedPlaces == null || savedPlaces == "[]")
        assertTrue("Only a synthetic guest without a home region",
            store.homeRegionId == null && localPrefs.getString("home_region_id_v1", null) == null &&
                !localPrefs.contains("home_region_id_v1"))
        assertFalse("No map network consent", mapNetwork.getBoolean("enabled", false))
        val initialJournalFile = assertEmptyJournal(context, JournalGuardPhase.BEFORE_ROOT,
            rootReadWitness = false, caseBits = caseBits, night = dark)
        var rootReadWitness = false
        fun assertPrivateFixtureUnchanged() {
            assertTrue("Home region must remain absent",
                store.homeRegionId == null && localPrefs.getString("home_region_id_v1", null) == null &&
                    !localPrefs.contains("home_region_id_v1"))
            assertFalse("Map consent remains false", mapNetwork.getBoolean("enabled", false))
            assertTrue("Map consent presence unchanged", mapNetwork.contains("enabled") == mapConsentPresent)
            assertTrue("Legacy journal raw and presence unchanged",
                localPrefs.getString("journal_entries", null) == legacy && localPrefs.contains("journal_entries") == legacyPresent)
            assertTrue("Saved places raw and presence unchanged",
                localPrefs.getString("saved_places", null) == savedPlaces && localPrefs.contains("saved_places") == placesPresent)
        }
        var primaryFailure: Throwable? = null
        try {
            // No content fixture is loaded. Synthetic sandbox preferences are the only changes.
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(true))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(dark))
            assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.save(context, desired))
            assertEquals(raw, prefs.getString(key, null))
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
            await(tab("Главная")).assertIsDisplayed().assertIsSelected()
            compose.runOnIdle {
                assertEquals(390, width)
                assertEquals(844, height)
                assertEquals(1f, density, 0f)
                assertEquals(1f, font, 0f)
                assertEquals(dark, store.isDarkTheme)
            }
            // Confirm the real stored selection and actual relief children below. The
            // old root appearance-route/confirmation/save/reopen tests remain unchanged.
            assertEquals(desired, AppearancePreferences.read(context))
            // Await genuine empty-store load states. No scrolling the Home list is allowed:
            // all three cards and their actions must fit in the captured first viewport.
            compose.waitUntil(20_000) {
                compose.onAllNodesWithTag("home-journal-CREATE").fetchSemanticsNodes().size == 1 &&
                    compose.onAllNodesWithText("Нет сохранённых данных").fetchSemanticsNodes().size == 1 &&
                    compose.onAllNodesWithText("Нет локальных черновиков").fetchSemanticsNodes().size == 1 &&
                    compose.onAllNodesWithTag("home-cta-outing").fetchSemanticsNodes().size == 1
            }
            compose.waitForIdle()
            assertFirstViewport(desired.badgeStyle)
            // The complete actual Home first viewport and genuine loaded state now
            // witness the singleton opened by DikoraApp, but are not enough alone.
            // Require zero aggregate rows on that same already-open Room handle.
            rootReadWitness = true
            assertEmptyJournal(context, JournalGuardPhase.ROOT_READY, rootReadWitness, caseBits, dark, initialJournalFile)
            compose.runOnIdle {
                assertEquals(dark, store.isDarkTheme)
                assertEquals(raw, prefs.getString(key, null))
                assertEquals(desired, AppearancePreferences.read(context))
                assertPrivateFixtureUnchanged()
            }
            capture(name)
        } catch (failure: Throwable) {
            primaryFailure = failure
            throw failure
        } finally {
            try {
                // Restore exact prior raw state (including absent/v2) rather than re-encoding it.
                val editor = prefs.edit()
                if (oldRaw == null) editor.remove(key) else editor.putString(key, oldRaw)
                assertTrue(editor.commit())
                assertEquals(oldRaw, prefs.getString(key, null))
                assertEquals(oldAppearancePresent, prefs.contains(key))
                val localEditor = localPrefs.edit()
                if (oldDark == null) localEditor.remove("dark_theme") else localEditor.putBoolean("dark_theme", oldDark)
                if (oldWelcome == null) localEditor.remove("welcome_complete") else localEditor.putBoolean("welcome_complete", oldWelcome)
                assertTrue(localEditor.commit())
                assertEquals(oldDark != null, localPrefs.contains("dark_theme"))
                assertEquals(oldWelcome != null, localPrefs.contains("welcome_complete"))
                assertEquals(oldDark ?: false, store.isDarkTheme)
                assertEquals(oldWelcome ?: false, store.hasCompletedWelcome)
                assertPrivateFixtureUnchanged()
                // On an aborted pre-render test the database may still be absent.
                // Never delete/repair/seed it merely to make a capture eligible.
                assertEmptyJournal(context, JournalGuardPhase.AFTER_CLEANUP, rootReadWitness, caseBits, dark, initialJournalFile)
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

    private enum class JournalGuardPhase { BEFORE_ROOT, ROOT_READY, AFTER_CLEANUP }

    /** Test-only fixed aggregate proof. Never retrieve a journal row, filename,
     * title or coordinate. Counts are not printed even on failure. */
    private fun allJournalCountsZero(query: (String) -> android.database.Cursor): Boolean =
        listOf("journal_outings", "journal_events", "journal_photos").all { table ->
            query("SELECT COUNT(*) FROM $table").use { cursor ->
                cursor.moveToFirst() && cursor.getLong(0) == 0L && !cursor.moveToNext()
            }
        }

    /** Before genuine root readiness, only an absent ordinary expected database
     * with no orphan sidecars, or a separately readable empty database, is allowed.
     * Once DikoraApp has demonstrably loaded Home, verify the already-open exact
     * singleton it used. Room is not asked to open a closed database; its onOpen
     * callback writes guards. No fallback opens, creates, clears, migrates or
     * modifies a database. Do not close the root's existing connection. */
    private fun assertEmptyJournal(
        context: Context,
        phase: JournalGuardPhase,
        rootReadWitness: Boolean,
        caseBits: String,
        night: Boolean,
        initialJournalFile: Boolean? = null,
    ): Boolean {
        check(caseBits in listOf("0000", "0001", "0010", "0011", "0100", "0101", "0110", "0111", "1000", "1001"))
        check((phase == JournalGuardPhase.BEFORE_ROOT) == (initialJournalFile == null))
        check(phase != JournalGuardPhase.BEFORE_ROOT || !rootReadWitness)
        check(phase != JournalGuardPhase.ROOT_READY || rootReadWitness)
        val result = runBlocking {
            withContext(Dispatchers.IO) {
                val file = context.getDatabasePath("dikora_journal.db")
                val exists = file.exists()
                val regular = exists && file.isFile
                val sidecar = listOf("-wal", "-shm", "-journal").any { suffix -> File(file.path + suffix).exists() }
                val orphan = !exists && sidecar
                // A preexisting file disappearing is not an allowable empty fixture.
                val preFile = initialJournalFile ?: exists
                val filesSafe = (!exists || regular) && !orphan && (!preFile || exists)
                var directAttempted = false
                var directReadOnly = false
                var directQueried = false
                var directZero = false
                // Strict independent preexisting-file check before Home opens (or
                // cleanup after an abort before the root witness). After a genuine
                // witness, do not attempt a second SQLite open at all: inspect only
                // the same already-open Room connection below. This avoids flag
                // mismatches, locks, or callbacks from any parallel handle.
                if (filesSafe && regular && !rootReadWitness) {
                    directAttempted = true
                    runCatching {
                        SQLiteDatabase.openDatabase(file.absolutePath, null,
                            SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS).use { db ->
                            directReadOnly = db.isReadOnly
                            if (directReadOnly) {
                                directZero = allJournalCountsZero { sql -> db.rawQuery(sql, null) }
                                directQueried = true
                            }
                        }
                    }
                }
                var roomOpen = false
                var handleOpen = false
                var pathPresent = false
                var pathAbsolute = false
                var pathMemory = false
                var pathMatch = false
                var aggregateQueried = false
                var aggregateZero = false
                if (filesSafe && rootReadWitness) {
                    runCatching {
                        // Exact DikoraApp production source initializes the same
                        // JournalDatabase singleton before Home's successful load.
                        // There is no auto-close configured. Never request the
                        // helper unless the root's Room database is already open.
                        val room = JournalDatabase.get(context)
                        roomOpen = room.isOpen
                        if (roomOpen) {
                            val db = room.openHelper.readableDatabase
                            handleOpen = db.isOpen
                            val actualPath = db.path
                            pathPresent = actualPath != null
                            pathAbsolute = actualPath != null && File(actualPath).isAbsolute
                            pathMemory = actualPath == ":memory:"
                            pathMatch = handleOpen && actualPath != null && File(actualPath).isAbsolute &&
                                File(actualPath).canonicalFile == file.canonicalFile
                            // No acceptance of an undocumented in-memory/other path
                            // even when a physical file is absent in Robolectric.
                            if (pathMatch) {
                                aggregateZero = allJournalCountsZero { sql -> db.query(sql) }
                                aggregateQueried = true
                            }
                        }
                    }
                }
                val accepted = filesSafe && if (rootReadWitness) {
                    roomOpen && handleOpen && pathMatch && aggregateQueried && aggregateZero
                } else {
                    !exists || (directAttempted && directReadOnly && directQueried && directZero)
                }
                fun bit(value: Boolean) = if (value) 1 else 0
                val diagnostic = "JOURNAL_GUARD caseBits=$caseBits night=${bit(night)} phase=${phase.name} rootWitness=${bit(rootReadWitness)} " +
                    "preFile=${bit(preFile)} file=${bit(exists)} regular=${bit(regular)} sidecar=${bit(sidecar)} orphan=${bit(orphan)} " +
                    "roomOpen=${bit(roomOpen)} handleOpen=${bit(handleOpen)} pathPresent=${bit(pathPresent)} pathAbsolute=${bit(pathAbsolute)} " +
                    "pathMemory=${bit(pathMemory)} pathMatch=${bit(pathMatch)} directAttempted=${bit(directAttempted)} " +
                    "directReadOnly=${bit(directReadOnly)} directQueried=${bit(directQueried)} directZero=${bit(directZero)} " +
                    "aggregateQueried=${bit(aggregateQueried)} aggregateZero=${bit(aggregateZero)} accepted=${bit(accepted)}"
                Triple(accepted, diagnostic, exists)
            }
        }
        // One exact, allowlisted bit-only line for every completed phase, including
        // success and before the assertion. This survives a later cleanup failure.
        println(result.second)
        assertTrue(result.second, result.first)
        return result.third
    }

    private fun assertFirstViewport(badgeStyle: AppearanceBadgeStyle) {
        val nav = hasTestTag("dv_nav_glass_surface")
        val navNode = compose.onNode(nav, useUnmergedTree = true).assertIsDisplayed()
        val navBounds = navNode.fetchSemanticsNode().boundsInRoot
        val knownBlocks = SemanticsMatcher("Home block") { node ->
            node.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("home-block-") == true
        }
        compose.onAllNodes(knownBlocks, useUnmergedTree = true).assertCountEquals(3)
        val blocks = listOf(Triple("weather", "Погода", "Подробнее о погоде"),
            Triple("outing", "Выезд", "Начать выезд"), Triple("community", "Сообщество", "Открыть сообщество"))
        val boxes = blocks.map { (key, title, action) ->
            val block = hasTestTag("home-block-$key")
            val card = compose.onNode(block, useUnmergedTree = true).assertIsDisplayed()
                .assertWidthIsEqualTo(354.dp).assertHeightIsEqualTo(198.dp)
            assertUnclipped(card, key)
            val artworkKey = when (key) { "weather" -> "WEATHER"; "outing" -> "NAV_OUTING"; else -> "PROFILE" }
            val slot = compose.onNodeWithTag("home-expressive-icon-$key", useUnmergedTree = true)
                .assertIsDisplayed().assertWidthIsEqualTo(56.dp).assertHeightIsEqualTo(56.dp).assertHasNoClickAction()
            assertUnclipped(slot, "$key badge slot")
            val art = compose.onNodeWithTag("home-relief-art-$artworkKey", useUnmergedTree = true)
            if (badgeStyle == AppearanceBadgeStyle.RELIEF) {
                art.assertIsDisplayed().assertWidthIsEqualTo(56.dp).assertHeightIsEqualTo(56.dp).assertHasNoClickAction()
                assertUnclipped(art, "$key actual relief artwork")
                assertEquals(slot.getBoundsInRoot().left.value, art.getBoundsInRoot().left.value, 1f)
                assertEquals(slot.getBoundsInRoot().top.value, art.getBoundsInRoot().top.value, 1f)
            } else {
                // Graphite/classic Violet keep the actual FLAT semantic icon pack.
                // Independent native badge pixel tests cover the selected flat glyphs.
                art.assertDoesNotExist()
            }
            assertCompleteSingleLine(title, block)
            val cta = compose.onNode(hasTestTag("home-cta-$key") and hasText(action) and hasClickAction())
                .assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            assertUnclipped(cta, "$key action")
            assertCompleteSingleLine(action, hasTestTag("home-cta-$key"))
            val bounds = card.fetchSemanticsNode().boundsInRoot
            val actionBounds = cta.fetchSemanticsNode().boundsInRoot
            assertTrue("Action must be inside visible card", actionBounds.left >= bounds.left - 1f &&
                actionBounds.right <= bounds.right + 1f && actionBounds.top >= bounds.top - 1f &&
                actionBounds.bottom <= bounds.bottom + 1f)
            assertTrue("Navigation covers $key", bounds.bottom <= navBounds.top + 1f)
            assertTrue("$key outside 390px viewport", bounds.left >= 0f && bounds.right <= 390f && bounds.top >= 0f)
            assertEquals("Symmetric card gutters", bounds.left, 390f - bounds.right, 1f)
            bounds
        }
        assertTrue("Home cards missing order or overlap", boxes.zipWithNext().all { (a,b) -> a.bottom <= b.top })
        boxes.zipWithNext().forEach { (a, b) -> assertEquals("Equal compact card gap", 12f, b.top - a.bottom, 1f) }
        boxes.forEach {
            assertEquals("Common left card edge", boxes.first().left, it.left, 1f)
            assertEquals("Common right card edge", boxes.first().right, it.right, 1f)
        }
        compose.onNodeWithTag("home-detailed-overview").assertDoesNotExist()
        val role = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        val labels = listOf("Главная", "Карта", "Выезд", "Инструменты", "Ещё")
        // Home's mounted NavigationDrawerItem also exposes Role.Tab and "Главная".
        // Scope interaction geometry to the actual glass dock, not off-screen drawer roles.
        // Accessible names locate targets; the independent text layout gate below still
        // requires all five visible, full labels and rejects icon-only fallback at 390dp.
        val dockRole = role and hasAnyAncestor(nav)
        val dockCount = compose.onAllNodes(dockRole).fetchSemanticsNodes().size
        assertEquals("NAV_DOCK_ROLE_COUNT count=${dockCount.coerceIn(0, 20)}", 5, dockCount)
        val targets = labels.mapIndexed { index, label ->
            val matcher = dockRole and (hasText(label) or hasContentDescription(label))
            val count = compose.onAllNodes(matcher).fetchSemanticsNodes().size
            assertEquals("NAV_DOCK_TARGET_COUNT index=$index count=${count.coerceIn(0, 20)}", 1, count)
            val target = compose.onNode(matcher)
            target.assertIsDisplayed()
            target.assertHasClickAction()
            target.assertWidthIsAtLeast(48.dp)
            target.assertHeightIsAtLeast(48.dp)
            if (index == 0) target.assertIsSelected() else target.assertIsNotSelected()
            assertUnclipped(target, "nav $index")
            target.fetchSemanticsNode().boundsInRoot
        }
        assertTrue("Five targets must be disjoint", targets.zipWithNext().all { (a,b) -> a.right <= b.left + 1f })
        targets.forEach { assertEquals("Equal navigation cells", targets.first().width, it.width, 1f) }
        val textGeometry = labels.mapIndexed { index, label ->
            val text = hasText(label) and hasAnyAncestor(nav) and
                SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
            val count = compose.onAllNodes(text, useUnmergedTree = true).fetchSemanticsNodes().size
            assertEquals("NAV_DOCK_LABEL_COUNT index=$index count=${count.coerceIn(0, 20)}", 1, count)
            val node = compose.onNode(text, useUnmergedTree = true).assertIsDisplayed()
            val layouts = mutableListOf<TextLayoutResult>()
            node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { get -> assertTrue(get(layouts)) }
            val layout = layouts.single()
            assertEquals(label, layout.layoutInput.text.text)
            assertEquals("Navigation label $index wraps", 1, layout.lineCount)
            assertFalse("Navigation label $index hidden/ellipsized", layout.isLineEllipsized(0))
            assertFalse("Navigation label $index overflows", layout.hasVisualOverflow)
            assertEquals(label.length, layout.getLineEnd(0, visibleEnd = true))
            val position = node.fetchSemanticsNode().positionInRoot
            Triple(position.x + layout.getLineLeft(0), position.x + layout.getLineRight(0), position.y + layout.firstBaseline)
        }
        textGeometry.forEachIndexed { index, (left,right,baseline) ->
            assertEquals("Shared label baseline", textGeometry.first().third, baseline, 1f)
            assertEquals("Label centered in its cell", targets[index].center.x, (left + right) / 2f, 1.5f)
        }
        assertTrue("Navigation labels overlap", textGeometry.zipWithNext().all { (a,b) -> b.first - a.second >= 4f })
        assertTrue("Navigation edge labels clipped", textGeometry.first().first >= targets.first().left &&
            textGeometry.last().second <= targets.last().right)
    }

    private fun assertCompleteSingleLine(label: String, ancestor: SemanticsMatcher) {
        val text = hasText(label) and hasAnyAncestor(ancestor) and
            SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
        val node = compose.onNode(text, useUnmergedTree = true).assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        val layout = layouts.single()
        assertEquals(label, layout.layoutInput.text.text)
        val diagnostic = homeLayoutDiagnostic(layout, label.length)
        assertEquals(diagnostic, 1, layout.lineCount)
        assertEquals(diagnostic, label.length, layout.getLineEnd(0, visibleEnd = true))
        assertFalse(diagnostic, layout.hasVisualOverflow || layout.isLineEllipsized(0))
        assertUnclipped(node, "Home label")
    }

    /** Numeric-only layout receipt. The CI allowlist never exports user or label text. */
    private fun homeLayoutDiagnostic(layout: TextLayoutResult, expectedEnd: Int): String {
        val lines = layout.lineCount
        val end = if (lines > 0) layout.getLineEnd(lines-1, visibleEnd = true) else -1
        val ellipsized = (0 until lines).any(layout::isLineEllipsized)
        val left = (0 until lines).minOfOrNull(layout::getLineLeft) ?: 0f
        val right = (0 until lines).maxOfOrNull(layout::getLineRight) ?: 0f
        val bottom = if (lines > 0) layout.getLineBottom(lines-1) else 0f
        fun px(value: Float) = if (value.isFinite()) kotlin.math.ceil(value).toInt().coerceIn(-1, 99999) else -1
        return "DV_HOME_LAYOUT widthPx=${layout.size.width} heightPx=${layout.size.height} " +
            "paragraphWidthPx=${px(layout.multiParagraph.width)} paragraphHeightPx=${px(layout.multiParagraph.height)} " +
            "overflowWidth=${layout.didOverflowWidth} overflowHeight=${layout.didOverflowHeight} " +
            "lines=$lines lastEnd=$end expectedEnd=$expectedEnd ellipsized=$ellipsized " +
            "leftPx=${px(left)} rightPx=${px(right)} bottomPx=${px(bottom)}"
    }

    private fun assertUnclipped(node: SemanticsNodeInteraction, label: String) {
        val visible = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        assertEquals("$label clipped width", (full.right-full.left).value, (visible.right-visible.left).value, 1f)
        assertEquals("$label clipped height", (full.bottom-full.top).value, (visible.bottom-visible.top).value, 1f)
    }

    private fun tab(label: String): SemanticsMatcher {
        val sibling = if (label == "Ещё") "Главная" else "Ещё"
        return SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and
            (hasText(label) or hasContentDescription(label)) and
            hasAnySibling(hasText(sibling) or hasContentDescription(sibling))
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
            check(view.width == 390 && view.height == 844) { "Expected exact 390x844 host" }
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                // Reject a blank decor frame without mistaking this for visual/device acceptance.
                val sampledColors = mutableSetOf<Int>()
                for (y in 20 until bitmap.height step 20) for (x in 20 until bitmap.width step 20) {
                    sampledColors.add(bitmap.getPixel(x,y))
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
        const val PREMIUM_RAW = "4|pearl|default|rounded|frost|75|rounded|comfortable|inherit|system|relief"
        val READY_KEYS = listOf("pearl", "forest", "taiga", "marble", "wood", "aurora", "lake", "sunrise", "graphite", "violet")
        val CAPTURE_NAMES = setOf("redesign-home-premium-relief-light", "redesign-home-premium-relief-dark") +
            READY_KEYS.drop(1).flatMap { key -> listOf("redesign-home-style-$key-light", "redesign-home-style-$key-dark") }
    }
}
