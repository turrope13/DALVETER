package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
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
import org.junit.Assert.*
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
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache
import ru.dikora.app.data.community.CommunityLoadResult
import ru.dikora.app.data.community.CommunityProfileVisibility
import ru.dikora.app.data.community.CommunitySettings
import ru.dikora.app.data.community.SharedPreferencesCommunityStorage
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearSnapshot
import ru.dikora.app.data.gear.SharedPreferencesGearStorage
import ru.dikora.app.data.knowledge.AssetKnowledgeCatalogProvider
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import ru.dikora.app.data.knowledge.KnowledgeCatalogLoadResult
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgeCatalogStorage
import ru.dikora.app.data.journal.JournalDatabase

/** Actual first viewport of each real module reached from DikoraApp under an empty synthetic guest.
 * No imported/personal records, photos, map/permission routes, create/edit/export or network action.
 * Knowledge is the app-bundled offline catalogue; the standard cache may initialize on Home,
 * Knowledge or Community navigation (which prepares local public catalogue references).
 * Community's existing empty guest initialization is allowed in the disposable test environment. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterPremiumModuleRootCaptureTest {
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

    @Test fun gearRootPearlLight() = render(Module.GEAR, false, "redesign-root-gear-premium-light")
    @Test fun gearRootNatureDark() = render(Module.GEAR, true, "redesign-root-gear-premium-dark")
    @Test fun knowledgeRootPearlLight() = render(Module.KNOWLEDGE, false, "redesign-root-knowledge-premium-light")
    @Test fun knowledgeRootNatureDark() = render(Module.KNOWLEDGE, true, "redesign-root-knowledge-premium-dark")
    @Test fun communityRootPearlLight() = render(Module.COMMUNITY, false, "redesign-root-community-premium-light")
    @Test fun communityRootNatureDark() = render(Module.COMMUNITY, true, "redesign-root-community-premium-dark")

    @Test fun taigaV2ActualCommunity() = render(Module.COMMUNITY, true, "v2-community-01-taiga-dark", "taiga-v2")
    @Test fun marbleV2ActualCommunity() = render(Module.COMMUNITY, false, "v2-community-02-marble-light", "marble-v2")
    @Test fun auroraV2ActualCommunity() = render(Module.COMMUNITY, true, "v2-community-03-aurora-dark", "aurora-v2")
    @Test fun graphiteV2ActualCommunity() = render(Module.COMMUNITY, true, "v2-community-04-graphite-dark", "graphite-v2")
    @Test fun woodV2ActualCommunity() = render(Module.COMMUNITY, true, "v2-community-05-wood-dark", "wood-v2")
    @Test fun lakeV2ActualCommunity() = render(Module.COMMUNITY, true, "v2-community-06-lake-dark", "lake-v2")
    @Test fun stoneV2ActualCommunity() = render(Module.COMMUNITY, true, "v2-community-07-stone-dark", "stone-v2")

    private enum class Module { GEAR, KNOWLEDGE, COMMUNITY }

    private fun render(module: Module, dark: Boolean, name: String, styleV2: String? = null) {
        val desired = if (styleV2 != null) AppearanceCodec.decode("5|$styleV2|default|outline|frost|65|rounded|compact|inherit|system|flat") else AppearanceSettings(basePalette = if (dark) AppearanceBasePalette.NATURE else AppearanceBasePalette.PEARL,
            iconStyle = AppearanceIconStyle.ROUNDED, glassMode = AppearanceGlassMode.FROST,
            glassIntensity = 75, cardShape = AppearanceCardShape.ROUNDED,
            density = AppearanceDensity.COMPACT, motion = AppearanceMotion.OFF)
        val expectedRaw = if (styleV2 != null) "5|$styleV2|default|outline|frost|65|rounded|compact|inherit|system|flat" else "4|${if (dark) "nature" else "pearl"}|default|rounded|frost|75|rounded|compact|inherit|off|flat"
        assertEquals(expectedRaw, AppearanceCodec.encode(desired))
        check(styleV2 == null || module == Module.COMMUNITY)
        val context = compose.activity.applicationContext
        val store = LocalStore(context)
        val appearancePrefs = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val key = AppearancePreferences.DOCUMENT_KEY
        val oldAppearance = appearancePrefs.getString(key, null)
        val oldAppearancePresent = appearancePrefs.contains(key)
        val localPrefs = context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)
        val oldWelcome = if (localPrefs.contains("welcome_complete")) localPrefs.getBoolean("welcome_complete", false) else null
        val oldDark = if (localPrefs.contains("dark_theme")) localPrefs.getBoolean("dark_theme", false) else null
        val legacy = localPrefs.getString("journal_entries", null)
        val savedPlaces = localPrefs.getString("saved_places", null)
        val legacyPresent = localPrefs.contains("journal_entries")
        val placesPresent = localPrefs.contains("saved_places")
        val mapNetwork = context.getSharedPreferences("map_network", Context.MODE_PRIVATE)
        val mapConsentPresent = mapNetwork.contains("enabled")
        // Fail closed on any existing module records, photos or journal database before root accesses them.
        assertTrue("Only absent synthetic guest region", store.homeRegionId == null && !localPrefs.contains("home_region_id_v1"))
        assertTrue("Only absent or empty synthetic legacy input", legacy == null || legacy == "[]")
        assertTrue("Only absent or empty synthetic saved places", savedPlaces == null || savedPlaces == "[]")
        assertFalse("No map network consent", mapNetwork.getBoolean("enabled", false))
        assertPrivateDocumentsAbsent(context, allowDefaultCommunity = false)
        assertFalse("No existing public catalogue cache", context.getSharedPreferences("dikora_knowledge_catalog", Context.MODE_PRIVATE).contains("catalog_v1"))
        assertEmptyMedia(context)
        // All pre-existing private/raw/media/public-cache guards have passed. Only now
        // may the exact core fixture prepare a new proven-absent journal in this sandbox.
        // Case bits are a diagnostic identity within this six-case module test class.
        val caseBits = when (module) {
            Module.GEAR -> "0000"
            Module.KNOWLEDGE -> "0001"
            Module.COMMUNITY -> "0010"
        }
        val journal = prepareFreshJournal(context, caseBits, dark)
        assertEmptyJournal(context, journal, JournalGuardPhase.BEFORE_ROOT, rootReadWitness = false)
        var rootReadWitness = false
        fun assertRawLocalUnchanged() {
            assertTrue("Region remains unset", store.homeRegionId == null && !localPrefs.contains("home_region_id_v1"))
            assertFalse("Map consent remains false", mapNetwork.getBoolean("enabled", false))
            assertTrue("Map consent presence unchanged", mapNetwork.contains("enabled") == mapConsentPresent)
            assertTrue("Legacy journal raw and presence unchanged",
                localPrefs.contains("journal_entries") == legacyPresent && localPrefs.getString("journal_entries", null) == legacy)
            assertTrue("Saved places raw and presence unchanged",
                localPrefs.contains("saved_places") == placesPresent && localPrefs.getString("saved_places", null) == savedPlaces)
        }
        fun assertSafeCaptureState(allowAbsent: Boolean) {
            assertRawLocalUnchanged()
            assertPrivateDocumentsAbsent(context, allowDefaultCommunity = module == Module.COMMUNITY)
            val cachePresent = context.getSharedPreferences("dikora_knowledge_catalog", Context.MODE_PRIVATE).contains("catalog_v1")
            // Home itself can load the bundled offline catalogue before Gear opens. Never create it
            // to make the Gear screenshot eligible; permit absent OR precisely the public bundle.
            if (cachePresent) assertOnlyBundledCatalogueCache(context)
            else assertTrue("Only pre-abort or Gear may not have initialized public cache", allowAbsent || module == Module.GEAR)
            if (module == Module.COMMUNITY) {
                val guest = context.getSharedPreferences("dikora_community", Context.MODE_PRIVATE)
                if (guest.contains("community_v1")) assertOnlyEmptyGuest(context)
                else assertTrue("Community guest initialization must be confirmed before capture", allowAbsent)
            }
            val phase = if (allowAbsent) JournalGuardPhase.AFTER_CLEANUP else JournalGuardPhase.ROOT_READY
            assertEmptyJournal(context, journal, phase, rootReadWitness)
            assertEmptyMedia(context)
        }
        var primaryFailure: Throwable? = null
        try {
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(true))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(dark))
            assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.save(context, desired))
            assertEquals(expectedRaw, appearancePrefs.getString(key, null))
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
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(90)
            await(tab("Главная"), deadline).assertIsDisplayed().assertIsSelected()
            compose.runOnIdle {
                assertEquals(390, width)
                assertEquals(844, height)
                assertEquals(1f, density, 0f)
                assertEquals(1f, font, 0f)
                assertTrue("Actual root uses the isolated Application", rootContextMatches)
                assertEquals(dark, store.isDarkTheme)
            }
            // All three navigation branches must first witness the genuine, loaded empty
            // Home state. Merely seeing its selected dock tab cannot establish that the
            // production Room singleton has actually opened and read its journal.
            val homeRemaining = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime()).coerceAtLeast(1L)
            compose.waitUntil(homeRemaining) {
                compose.onAllNodesWithTag("home-journal-CREATE").fetchSemanticsNodes().size == 1 &&
                    compose.onAllNodesWithText("Нет сохранённых данных").fetchSemanticsNodes().size == 1 &&
                    compose.onAllNodesWithText("Нет локальных черновиков").fetchSemanticsNodes().size == 1 &&
                    compose.onAllNodesWithTag("home-cta-outing").fetchSemanticsNodes().size == 1
            }
            compose.waitForIdle()
            await(hasTestTag("home-journal-CREATE"), deadline).assertIsDisplayed()
            await(hasText("Нет сохранённых данных"), deadline).assertIsDisplayed()
            await(hasText("Нет локальных черновиков"), deadline).assertIsDisplayed()
            await(hasTestTag("home-cta-outing") and hasClickAction(), deadline)
                .assertIsDisplayed().assertIsEnabled().assertTextContains("Начать выезд")
            // No departure before the same already-open canonical Room aggregate is
            // verified, including Knowledge's separate route via the More dock tab.
            rootReadWitness = true
            assertEmptyJournal(context, journal, JournalGuardPhase.ROOT_READY, rootReadWitness)
            // Home only reads the local Community snapshot and may cache the bundled
            // public catalogue. Verify the empty/private fixture again before any module
            // reads it. Only the subsequent Community destination may initialize its guest.
            assertRawLocalUnchanged()
            assertPrivateDocumentsAbsent(context, allowDefaultCommunity = false)
            assertEmptyMedia(context)
            if (context.getSharedPreferences("dikora_knowledge_catalog", Context.MODE_PRIVATE).contains("catalog_v1")) {
                assertOnlyBundledCatalogueCache(context)
            }
            when (module) {
                Module.GEAR -> {
                    openHomeAction("home-outing-shortcut-gear", deadline)
                    verifyGear(context, deadline)
                }
                Module.KNOWLEDGE -> {
                    await(tab("Ещё"), deadline).assertIsDisplayed().performTouchInput { click(center) }
                    val more = hasTestTag("dalveter-hub-more")
                    val knowledge = hasText("Справочник") and hasClickAction() and hasAnyAncestor(more)
                    await(more, deadline).assertIsDisplayed()
                    await(knowledge, deadline).performScrollTo().assertIsDisplayed().assertIsEnabled()
                        .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performTouchInput { click(center) }
                    verifyKnowledge(context, deadline)
                }
                Module.COMMUNITY -> {
                    openHomeAction("home-cta-community", deadline)
                    verifyCommunity(context, deadline)
                    if (styleV2 != null) {
                        verifyV2Art("community-v2-overview-art", "community-v2-overview-motif", "images/dalveter/season_winter.webp", 128, deadline)
                        await(hasText("Мастерская материалов"), deadline).assertIsDisplayed()
                    }
                }
            }
            // No in-module scroll or action after navigation: actual first viewport only.
            compose.runOnIdle {
                assertEquals(expectedRaw, appearancePrefs.getString(key, null))
                assertEquals(desired, AppearancePreferences.read(context))
                assertEquals(dark, store.isDarkTheme)
            }
            // No private data may be materialized in a capture. Only the exact public bundle
            // cached by the real Home/Knowledge/Community and actual empty guest can exist.
            assertSafeCaptureState(allowAbsent = false)
            val communityPrefs = context.getSharedPreferences("dikora_community", Context.MODE_PRIVATE)
            val emptyGuestDocument = if (module == Module.COMMUNITY) communityPrefs.getString("community_v1", null) else null
            capture(name)
            assertSafeCaptureState(allowAbsent = false)
            if (module == Module.COMMUNITY) {
                assertTrue("Only unchanged initialized guest document", emptyGuestDocument != null && communityPrefs.getString("community_v1", null) == emptyGuestDocument)
                if (styleV2 != null) println("V2_MODULE_ROUTE_VERIFIED route=community suffix="+name.removePrefix("v2-community-"))
            }
        } catch (failure: Throwable) {
            primaryFailure = failure
            throw failure
        } finally {
            try {
                val editor = appearancePrefs.edit()
                if (oldAppearancePresent) editor.putString(key, oldAppearance) else editor.remove(key)
                assertTrue(editor.commit())
                assertEquals(oldAppearancePresent, appearancePrefs.contains(key))
                assertEquals(oldAppearance, appearancePrefs.getString(key, null))
                val localEditor = localPrefs.edit()
                if (oldWelcome == null) localEditor.remove("welcome_complete") else localEditor.putBoolean("welcome_complete", oldWelcome)
                if (oldDark == null) localEditor.remove("dark_theme") else localEditor.putBoolean("dark_theme", oldDark)
                assertTrue(localEditor.commit())
                assertEquals(oldWelcome != null, localPrefs.contains("welcome_complete"))
                assertEquals(oldDark != null, localPrefs.contains("dark_theme"))
                assertEquals(oldWelcome ?: false, store.hasCompletedWelcome)
                assertEquals(oldDark ?: false, store.isDarkTheme)
                assertSafeCaptureState(allowAbsent = true)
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

    private fun openHomeAction(tag: String, deadline: Long) {
        val action = hasTestTag(tag) and hasClickAction()
        await(hasTestTag("home-journal-CREATE"), deadline).performScrollToNode(action)
        await(action, deadline).performScrollTo().assertIsDisplayed().assertIsEnabled()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performTouchInput { click(center) }
    }

    private fun verifyGear(context: Context, deadline: Long) {
        val add = await(hasTestTag("dv_gear_add") and hasClickAction() and isEnabled(), deadline)
        await(hasText("Снаряжение"), deadline).assertIsDisplayed()
        await(hasText("Мой инвентарь"), deadline).assertIsDisplayed()
        await(hasText("Локальный каталог"), deadline).assertIsDisplayed()
        await(hasText("Позиций: 0 · Единиц: 0"), deadline).assertIsDisplayed()
        await(hasText("Требуют ремонта: 0 · Изношены: 0"), deadline).assertIsDisplayed()
        val inventory = compose.onNodeWithTag("dv_gear_inventory").assertIsDisplayed().assertIsSelected()
        val kits = compose.onNodeWithTag("dv_gear_kits").assertIsDisplayed().assertIsNotSelected()
        inventory.assertTextContains("Инвентарь · 0")
        kits.assertTextContains("Комплекты · ${GearSnapshot.DEFAULT_KITS.size}")
        listOf(inventory, kits).forEach { it.assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp) }
        add.assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(56.dp)
        val state = SharedPreferencesGearStorage(context).load()
        assertTrue("Synthetic empty gear snapshot available", state is GearLoadResult.Success)
        val snapshot = (state as GearLoadResult.Success).snapshot
        assertTrue("No inventory items", snapshot.items.isEmpty())
        assertEquals(GearSnapshot.DEFAULT_KITS, snapshot.kits)
    }

    private fun verifyKnowledge(context: Context, deadline: Long) {
        val hero = await(hasTestTag("knowledge-catalogue-hero"), deadline).assertIsDisplayed()
        await(hasText("База знаний"), deadline).assertIsDisplayed()
        val bundled = AssetKnowledgeCatalogProvider(context).load().getOrThrow()
        val published = bundled.articles.filter { !it.isArchived && it.sourceStatus != KnowledgeSourceStatus.WITHDRAWN }
        val expectedCount = "${published.size} материалов · ${published.count { it.isOfflineAvailable }} офлайн"
        await(hasText(expectedCount), deadline).assertIsDisplayed()
        await(hasText("Статус проверки указан в каждой статье."), deadline).assertIsDisplayed()
        val identifier = compose.onNodeWithTag("knowledge-catalogue-identifier").assertIsDisplayed().assertIsEnabled()
            .assertHeightIsAtLeast(56.dp).assertHasClickAction()
        assertUnclipped(hero, "Catalogue hero")
        assertUnclipped(identifier, "Identifier CTA")
    }

    private fun verifyCommunity(context: Context, deadline: Long) {
        await(hasText("Мастерская материалов"), deadline).assertIsDisplayed()
        await(hasText("Локальные материалы и подготовка · публикация в интернете не подключена"), deadline).assertIsDisplayed()
        await(hasTestTag("community-create-draft") and isEnabled(), deadline).assertIsDisplayed().assertHeightIsAtLeast(56.dp)
        listOf("drafts" to "0", "prepared" to "0", "unfinished" to "0", "profile" to "0 из 5").forEach { (tag, count) ->
            val card = hasTestTag("community-metric-$tag")
            await(card, deadline).assertIsDisplayed()
            compose.onNode(hasText(count) and hasAnyAncestor(card), useUnmergedTree = true).assertIsDisplayed()
        }
        // The notice may extend below the fold; do not scroll the first-viewport screenshot.
        await(hasText("Подписчики, просмотры и лайки не рассчитываются.", substring = true), deadline).assertExists()
        assertOnlyEmptyGuest(context)
        // Community loads its public reference catalogue asynchronously. Do not draw the initial
        // viewport while this expected local-only cache is still initializing.
        val remaining = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime()).coerceAtLeast(1L)
        compose.waitUntil(remaining) {
            context.getSharedPreferences("dikora_knowledge_catalog", Context.MODE_PRIVATE).contains("catalog_v1")
        }
    }

    private fun assertOnlyEmptyGuest(context: Context) {
        val guestPrefs = context.getSharedPreferences("dikora_community", Context.MODE_PRIVATE)
        assertEquals(setOf("community_v1"), guestPrefs.all.keys)
        val state = SharedPreferencesCommunityStorage(context).load()
        assertTrue("Only a synthetic local guest is present", state is CommunityLoadResult.Success)
        val snapshot = (state as CommunityLoadResult.Success).snapshot
        assertTrue("No local drafts", snapshot.drafts.isEmpty())
        val profile = snapshot.profile
        assertFalse(profile.hasCustomName)
        assertNull(profile.avatarFileName)
        assertTrue(profile.bio.isBlank() && profile.region.isBlank() && profile.interests.isEmpty())
        assertEquals(CommunityProfileVisibility.DEVICE_ONLY, profile.visibility)
        assertEquals(CommunitySettings(), snapshot.settings)
    }

    private fun tab(label: String): SemanticsMatcher {
        val sibling = if (label == "Ещё") "Главная" else "Ещё"
        return SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and
            (hasText(label) or hasContentDescription(label)) and
            hasAnySibling(hasText(sibling) or hasContentDescription(sibling))
    }

    private fun await(matcher: SemanticsMatcher, deadline: Long): SemanticsNodeInteraction {
        val remaining = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime()).coerceAtLeast(1L)
        compose.waitUntil(remaining) { compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
        return compose.onNode(matcher)
    }

    private fun assertOnlyBundledCatalogueCache(context: Context) {
        val bundled = AssetKnowledgeCatalogProvider(context).load().getOrThrow()
        val cachePrefs = context.getSharedPreferences("dikora_knowledge_catalog", Context.MODE_PRIVATE)
        assertEquals(setOf("catalog_v1"), cachePrefs.all.keys)
        val cached = SharedPreferencesKnowledgeCatalogStorage(context).load()
        assertTrue("Only app-bundled catalogue cache allowed", cached is KnowledgeCatalogLoadResult.Success)
        assertTrue("No non-bundled catalogue content", bundled == (cached as KnowledgeCatalogLoadResult.Success).catalog)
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

    private fun assertPrivateDocumentsAbsent(context: Context, allowDefaultCommunity: Boolean) {
        PRIVATE_DOCUMENTS.forEach { (namespace, key) ->
            if (!(allowDefaultCommunity && namespace == "dikora_community")) {
                assertFalse("Synthetic private document unexpectedly present",
                    context.getSharedPreferences(namespace, Context.MODE_PRIVATE).contains(key))
            }
        }
        // Dynamic place-visit keys are not enumerated or materialized; fail closed on a pre-existing store file.
        assertFalse("No local place-visit document", File(context.applicationInfo.dataDir, "shared_prefs/dikora_place_visits.xml").exists())
    }

    private fun assertEmptyMedia(context: Context) {
        listOf("gear_photos", "community_media", "journal_photos", "places/photos", "weather/photos").forEach { directory ->
            val media = File(context.filesDir, directory)
            assertTrue("No local photo files", !media.exists() || (media.isDirectory && media.list()?.isEmpty() == true))
        }
    }

    private fun assertUnclipped(node: SemanticsNodeInteraction, label: String) {
        val visible = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        assertEquals("$label clipped width", (full.right - full.left).value, (visible.right - visible.left).value, 1f)
        assertEquals("$label clipped height", (full.bottom - full.top).value, (visible.bottom - visible.top).value, 1f)
    }

    private fun verifyV2Art(photoTag: String, motifTag: String, asset: String, edge: Int, deadline: Long) {
        val photo = await(hasTestTag(photoTag), deadline).performScrollTo().assertIsDisplayed().assertHasNoClickAction()
        // Several journal sections can have a motif; only the one next to this actual image is relevant.
        val motif = if (motifTag == "journal-v2-motif")
            compose.onAllNodesWithTag(motifTag, useUnmergedTree = true).onFirst()
        else await(hasTestTag(motifTag), deadline)
        motif.assertIsDisplayed().assertHasNoClickAction()
        val p = photo.getUnclippedBoundsInRoot(); val m = motif.getUnclippedBoundsInRoot()
        val pv=photo.getBoundsInRoot();val mv=motif.getBoundsInRoot()
        assertEquals((p.right-p.left).value,(pv.right-pv.left).value,1f);assertEquals((p.bottom-p.top).value,(pv.bottom-pv.top).value,1f)
        assertEquals((m.right-m.left).value,(mv.right-mv.left).value,1f);assertEquals((m.bottom-m.top).value,(mv.bottom-mv.top).value,1f)
        assertTrue(p.right <= m.left || p.bottom <= m.top)
        val cacheKey = DikoraAssetBitmapCache.key(asset, edge)
        val remaining = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime()).coerceAtLeast(1L)
        compose.waitUntil(remaining) { DikoraAssetBitmapCache.get(cacheKey) != null }
        // Native root bitmap must contain a varied real image region, not a placeholder.
        val bounds = photo.fetchSemanticsNode().boundsInWindow
        compose.runOnIdle {
            val view=compose.activity.window.decorView
            val offset=IntArray(2);view.getLocationInWindow(offset)
            val bitmap=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                val colors=mutableSetOf<Int>()
                for (u in listOf(.2f,.35f,.5f,.65f,.8f)) for (v in listOf(.2f,.35f,.5f,.65f,.8f)) {
                    val x=(bounds.left+bounds.width*u-offset[0]).toInt()
                    val y=(bounds.top+bounds.height*v-offset[1]).toInt()
                    check(x in 0 until bitmap.width && y in 0 until bitmap.height)
                    colors.add(bitmap.getPixel(x,y))
                }
                check(colors.size>=8) { "Actual root decorative image did not render varied pixels" }
            } finally { bitmap.recycle() }
        }
        println("V2_MODULE_ART_READY tag=$photoTag")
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
                val sampledColors = mutableSetOf<Int>()
                for (y in 20 until bitmap.height step 20) for (x in 20 until bitmap.width step 20) sampledColors.add(bitmap.getPixel(x, y))
                check(sampledColors.size >= 6) { "Capture has insufficient pixel variation" }
                Files.newOutputStream(File(directory, "$name.png").toPath(),
                    StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            } finally { bitmap.recycle() }
        }
        if (name.startsWith("v2-")) println("V2_MODULE_CAPTURE_VERIFIED name=$name")
    }

    private companion object {
        val PRIVATE_DOCUMENTS = listOf(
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
            "dikora_knowledge_personal" to "personal_v1",
            "dikora_knowledge_collections" to "collections_v1",
            "dikora_knowledge_search" to "queries_v1",
            "dikora_knowledge_preferences" to "reader_text_scale_percent",
        )
        val CAPTURE_NAMES = setOf("redesign-root-gear-premium-light", "redesign-root-gear-premium-dark",
            "redesign-root-knowledge-premium-light", "redesign-root-knowledge-premium-dark",
            "redesign-root-community-premium-light", "redesign-root-community-premium-dark") + setOf("v2-community-01-taiga-dark","v2-community-02-marble-light","v2-community-03-aurora-dark","v2-community-04-graphite-dark","v2-community-05-wood-dark","v2-community-06-lake-dark","v2-community-07-stone-dark")
    }
}
