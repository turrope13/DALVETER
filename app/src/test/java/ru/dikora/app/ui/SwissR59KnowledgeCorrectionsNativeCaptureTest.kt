package ru.dikora.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.Manifest
import android.content.pm.PackageManager
import org.robolectric.Shadows.shadowOf
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.geometry.Rect
import kotlin.math.roundToInt
import kotlin.math.abs
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.File
import java.lang.reflect.Field
import java.lang.reflect.Modifier
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardOpenOption
import java.security.MessageDigest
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
import ru.dikora.app.ui.theme.resolveDalveterSwissPresentation
import ru.dikora.app.ui.theme.resolveDalveterAppearanceScheme
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache
import ru.dikora.app.ui.theme.KNOWLEDGE_THUMBNAIL_EDGE
import ru.dikora.app.data.knowledge.AssetKnowledgeCatalogProvider
import ru.dikora.app.data.knowledge.BundledKnowledgePhotoCredits
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgeCatalogStorage
import ru.dikora.app.data.knowledge.KnowledgeCatalogLoadResult
import ru.dikora.app.data.knowledge.KnowledgeEntry
import ru.dikora.app.data.knowledge.KnowledgePersonalRecord
import ru.dikora.app.data.knowledge.knowledgeBrowseScope
import ru.dikora.app.data.knowledge.domainQuickFiltersFor
import ru.dikora.app.data.knowledge.matchesDomainQuickFilter
import ru.dikora.app.ui.screens.knowledgeResultCountLabel
import ru.dikora.app.ui.screens.KnowledgeBrowseSection
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage

/** Capture-only actual R59 corrected grammar and Swiss domain-filter selection. Synthetic guest, public bundled
 * catalogue only; no article open (would write recent history), no submitted search/history,
 * no external source links, no map/provider actions, no physical-device or rights assertion. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwissR59KnowledgeCorrectionsNativeCaptureTest {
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

    private val dock = hasTestTag("dv_nav_swiss_surface")
    private val tab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
    private val button = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    @Test fun actualCorrectedFishCategoryAndSearchNativeFrames() = render()

    private fun render() {
        val label="Инструменты"; val slug="tools"; val caseBits="11001"
        val dark = false
        // Intentionally OFF: editorial reference photography is not a glass effect.
        val expectedRaw = "4|swiss|default|outline|off|50|normal|comfortable|inherit|system|flat"
        val appearance = AppearanceCodec.decode(expectedRaw)
        assertEquals(AppearanceBasePalette.SWISS, appearance.basePalette)
        assertEquals(expectedRaw, AppearanceCodec.encode(appearance))
        val colors = resolveDalveterAppearanceScheme(appearance, dark)
        val swiss = resolveDalveterSwissPresentation(colors, appearance)
        assertEquals(Color.White, swiss.canvas)
        assertEquals(Color(0xFFE9111C), swiss.actionFill)
        fun contrast(a: Color, b: Color): Float {
            val x=a.luminance(); val y=b.luminance()
            return (maxOf(x,y)+.05f)/(minOf(x,y)+.05f)
        }
        assertTrue(contrast(swiss.ink,swiss.panel)>=4.5f)
        assertTrue(contrast(swiss.accentText,swiss.panel)>=4.5f)
        assertTrue(contrast(swiss.actionInk,swiss.actionFill)>=4.5f)
        val context = compose.activity.applicationContext
        val permissions=arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.INTERNET,Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(*permissions)
        // The acceptance-pilot test variant can enable the feature flag; no region means
        // MetCityPilotForecast returns before center/cache/transport. Denied INTERNET and
        // explicit no-click checks below are kept for either actual build variant.
        val pilotEnabled=ru.dikora.app.ui.screens.metCityPilotEnabled()
        val store = LocalStore(context)
        val prefs = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val key = AppearancePreferences.DOCUMENT_KEY
        val oldRaw = prefs.getString(key, null)
        val oldAppearancePresent = prefs.contains(key)
        val local = context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)
        val oldWelcome = if (local.contains("welcome_complete")) local.getBoolean("welcome_complete", false) else null
        val oldDark = if (local.contains("dark_theme")) local.getBoolean("dark_theme", false) else null
        val mapNetwork = context.getSharedPreferences("map_network", Context.MODE_PRIVATE)
        val mapConsentPresent = mapNetwork.contains("enabled")
        val legacy = local.getString("journal_entries", null)
        val legacyPresent = local.contains("journal_entries")
        val places = local.getString("saved_places", null)
        val placesPresent = local.contains("saved_places")
        assertTrue("Only absent or empty synthetic legacy data", legacy == null || legacy == "[]")
        assertTrue("Only absent or empty synthetic places", places == null || places == "[]")
        // These data namespaces must be empty before and after the real UI journey; no
        // private values or IDs are returned in a failure message. The Room schema
        // may initialize in a test sandbox, but its actual rows must stay empty.
        val emptyNamespaces = listOf("dikora_planner", "dikora_planner_favorites", "dikora_planner_gear_prep",
            "dikora_planner_trip_links", "dikora_journal_preferences", "dikora_journal_gear", "dikora_gear", "dikora_place_visits",
            "dikora_weather", "dalveter_met_city_pilot", "dikora_safety", "dikora_knowledge_personal", "dikora_knowledge_search", "dikora_knowledge_collections")
        fun assertRawUnchanged() {
            for(permission in permissions) assertEquals(PackageManager.PERMISSION_DENIED,context.checkSelfPermission(permission))
            assertFalse("No synthetic pilot retry files",Files.exists(context.filesDir.resolve("met-city-pilot").toPath(),LinkOption.NOFOLLOW_LINKS))
            assertTrue("Only synthetic guest with no region", store.homeRegionId == null &&
                !local.contains("home_region_id_v1") && local.getString("home_region_id_v1", null) == null)
            assertFalse("No map consent", mapNetwork.getBoolean("enabled", false))
            assertEquals(mapConsentPresent, mapNetwork.contains("enabled"))
            assertTrue("Legacy journal unchanged", local.getString("journal_entries", null) == legacy &&
                local.contains("journal_entries") == legacyPresent)
            assertTrue("Saved places unchanged", local.getString("saved_places", null) == places &&
                local.contains("saved_places") == placesPresent)
            for (name in emptyNamespaces) assertTrue("Only empty synthetic domain namespaces",
                context.getSharedPreferences(name, Context.MODE_PRIVATE).all.isEmpty())
        }
        assertRawUnchanged()
        assertEmptyPlanner(context)
        // All stronger raw/privacy guards must pass before any fresh synthetic schema is created.
        val journal = prepareFreshJournal(context, caseBits, dark)
        assertEmptyJournal(context, journal, JournalGuardPhase.BEFORE_ROOT, rootReadWitness = false)
        var rootReadWitness = false
        fun assertReadyGuest(phase: JournalGuardPhase = JournalGuardPhase.ROOT_READY) {
            assertRawUnchanged()
            assertEmptyPlanner(context)
            assertEmptyJournal(context, journal, phase, rootReadWitness)
            assertEquals(expectedRaw, prefs.getString(key, null))
            assertEquals(appearance, AppearancePreferences.read(context))
            assertEquals(dark, store.isDarkTheme)
        }
        var primaryFailure: Throwable? = null
        try {
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(true))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(dark))
            assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.save(context, appearance))
            assertReadyGuest(JournalGuardPhase.PREPARED_BEFORE_ROOT)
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
                    width = configuration.screenWidthDp; height = configuration.screenHeightDp
                    density = localDensity.density; font = localDensity.fontScale
                    rootContextMatches = rootContext === context
                }
                DikoraApp()
            }
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60)
            await(bottomTab("Главная"), deadline).assertIsDisplayed().assertIsSelected()
            compose.runOnIdle {
                assertEquals(390, width); assertEquals(844, height)
                assertEquals(1f, density, 0f); assertEquals(1f, font, 0f)
                assertTrue("Actual root uses the isolated Application", rootContextMatches)
            }
            await(hasTestTag("home-swiss-masthead"), deadline).assertIsDisplayed()
            val home = await(hasTestTag("home-journal-CREATE"), deadline).assertIsDisplayed()
            // Swiss has large editorial photos: its LazyColumn may virtualize lower blocks.
            // Scroll only that synthetic Home list, never a data/module/map action.
            home.performScrollToNode(hasText("Нет сохранённых данных"))
            await(hasText("Нет сохранённых данных"), deadline).assertIsDisplayed()
            home.performScrollToNode(hasTestTag("home-cta-outing"))
            await(hasTestTag("home-cta-outing") and hasClickAction(), deadline)
                .performScrollTo().assertIsDisplayed().assertIsEnabled()
            home.performScrollToNode(hasText("Нет локальных черновиков"))
            await(hasText("Нет локальных черновиков"), deadline).assertIsDisplayed()
            rootReadWitness = true
            assertReadyGuest()
            // Same actual root and safe window checks as the accepted capture, but no
            // drawing, image output, preview directory, or artifact.
            fun assertRootWindow() {
                assertEquals(1,compose.onAllNodes(dock).fetchSemanticsNodes().size)
                compose.onNode(dock).assertIsDisplayed()
                assertRawUnchanged()
                compose.waitForIdle()
                compose.runOnIdle {
                    assertRawUnchanged()
                    val view=compose.activity.window.decorView
                    check(view.isAttachedToWindow && view.isLaidOut && view.width==390 && view.height==844 &&
                        view.resources.displayMetrics.densityDpi==160)
                }
            }
            val target = File(requireNotNull(System.getProperty("dalveter.previewDir")))
            assertTrue("Fresh dedicated screenshot directory only", target.isDirectory &&
                !Files.isSymbolicLink(target.toPath()) && target.listFiles()?.isEmpty() == true)
            fun captureCorrection(route:String) {
                assertRootWindow()
                compose.waitForIdle()
                compose.runOnIdle {
                    assertRawUnchanged()
                    val view=compose.activity.window.decorView
                    val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
                    try {
                        view.draw(Canvas(frame))
                        val colors=mutableSetOf<Int>()
                        for(y in 0 until frame.height step 7) for(x in 0 until frame.width step 7) {
                            val pixel=frame.getPixel(x,y)
                            assertEquals(255,android.graphics.Color.alpha(pixel));colors.add(pixel)
                        }
                        assertTrue(colors.size>=8)
                        Files.newOutputStream(File(target,"swiss-r59-corrected-$route-guest.png").toPath(),
                            StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE).use { check(frame.compress(Bitmap.CompressFormat.PNG,100,it)) }
                        println("R59_CORRECTION_NATIVE route=$route width=390 height=844 dock=1 colors=${colors.size}")
                    } finally { frame.recycle() }
                    assertRawUnchanged()
                }
            }
            // Actual root route, no direct-screen injection or fake catalogue.
            val publicCatalogue = AssetKnowledgeCatalogProvider(context).load().getOrThrow()
            assertEquals(59, publicCatalogue.revision)
            assertEquals(1000, publicCatalogue.articles.map { it.id }.toSet().size)
            assertEquals(999, publicCatalogue.articles.count { !it.isArchived })
            assertEquals(999, publicCatalogue.articles.count { !it.isArchived && it.isOfflineAvailable })
            val fish = publicCatalogue.articles.single { it.id == "fish-roach" }
            val fishPath = requireNotNull(fish.imageAssetPath)
            assertEquals("knowledge/photos/efd8f6f221523b6c6a20aecbffcf941fe1b9405d4f745cd1f4370f203e7a0f03.webp", fishPath)
            val gallery = BundledKnowledgePhotoCredits.gallery(context, fish.id, fishPath)
            assertEquals(0, gallery.omittedCount)
            val credit = gallery.photos.single()
            assertEquals(fishPath, credit.path)
            assertEquals("CC-BY-SA-3.0", credit.license)
            assertTrue(credit.author.isNotBlank())
            val fishSha = MessageDigest.getInstance("SHA-256").digest(context.assets.open(fishPath).use { it.readBytes() })
                .joinToString("") { "%02x".format(it) }
            assertEquals("efd8f6f221523b6c6a20aecbffcf941fe1b9405d4f745cd1f4370f203e7a0f03", fishSha)
            val hubTag="dalveter-hub-tools"
            fun routeDeadline()=System.nanoTime()+TimeUnit.SECONDS.toNanos(60)
            await(bottomTab("Инструменты"),routeDeadline()).assertIsDisplayed().assertHasClickAction().performTouchInput { click(center) }
            await(bottomTab("Инструменты"),routeDeadline()).assertIsSelected()
            await(hasTestTag(hubTag),routeDeadline()).assertIsDisplayed()
            await(hasTestTag("$hubTag-swiss"),routeDeadline()).assertIsDisplayed()
            val nature=await(button and hasText("Природа") and hasClickAction() and hasAnyAncestor(hasTestTag(hubTag)),routeDeadline())
                .performScrollTo().assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            assertUnclipped(nature,"Nature entry")
            nature.performTouchInput { click(center) }
            val listTag="knowledge-catalogue-list"
            val list=await(hasTestTag(listTag),routeDeadline()).assertIsDisplayed()
            await(bottomTab("Инструменты"),routeDeadline()).assertIsSelected()
            compose.onNode(bottomTab("Карта")).assertIsNotSelected()
            compose.onNodeWithTag(hubTag).assertDoesNotExist()
            await(hasText("Энциклопедия") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading),routeDeadline()).assertIsDisplayed()
            val count=await(hasTestTag("knowledge-catalogue-count") and hasText("999 материалов · 999 офлайн"),routeDeadline()).assertIsDisplayed()
            assertUnclipped(count,"R59 actual catalogue count")
            val persisted=(SharedPreferencesKnowledgeCatalogStorage(context).load() as KnowledgeCatalogLoadResult.Success).catalog
            assertEquals(publicCatalogue,persisted)
            assertReadyGuest()
            assertRootWindow()
            println("R59_KNOWLEDGE_CATALOGUE_OK revision=59 total=1000 active=999 offline=999 actualRoot=1")

            // Select the real category rather than generating a preview list.
            val fishRow=hasTestTag("knowledge-swiss-section-FISHES") and hasClickAction()
            list.performScrollToNode(fishRow)
            val fishControl=await(fishRow,routeDeadline()).assertIsDisplayed().assertIsEnabled()
                .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            fishControl.performTouchInput { click(center) }
            val fishHeading=hasText("Рыбы") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
            val listAncestor=hasAnyAncestor(hasTestTag(listTag))
            // The real category screen intentionally has a module heading AND a results heading.
            // Scope the original strict unique-node predicate to each distinct structural role.
            list.performScrollToIndex(0)
            await(fishHeading and listAncestor,routeDeadline()).assertIsDisplayed()
            await(fishHeading and listAncestor.not(),routeDeadline()).assertIsDisplayed()
            val allFishHeadings=compose.onAllNodes(fishHeading).fetchSemanticsNodes().size
            val listFishHeadings=compose.onAllNodes(fishHeading and listAncestor).fetchSemanticsNodes().size
            assertEquals(2,allFishHeadings)
            assertEquals(1,listFishHeadings)
            println("R59_KNOWLEDGE_CATEGORY_HEADINGS_OK total=$allFishHeadings list=$listFishHeadings outer=1")
            await(hasText("Каталог v59"),routeDeadline()).assertIsDisplayed()
            // The same LiveRegion result count, accepting only known noun forms during
            // readiness. The grammar itself is asserted once, terminally, after ALL controls.
            val liveCount=hasText("материал",substring=true) and
                SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion) and listAncestor
            val countPattern=Regex("([0-9]{1,3}) материал(?:а|ов)?")
            fun countLabel(node:SemanticsNodeInteraction):Pair<Int,String> {
                val label=node.fetchSemanticsNode().config[SemanticsProperties.Text].map{it.text}.single()
                val parsed=requireNotNull(countPattern.matchEntire(label)){"Unexpected result count format"}
                return parsed.groupValues[1].toInt() to label
            }
            val categoryCount=await(liveCount and hasText("71 материал",substring=true),routeDeadline()).assertIsDisplayed()
            val (categoryNumber,categoryLabel)=countLabel(categoryCount)
            assertEquals(71,categoryNumber)
            assertEquals("71 материал",categoryLabel)
            assertReadyGuest()
            assertRootWindow()
            println("R59_KNOWLEDGE_CATEGORY_OK fish=71")

            // Public domain filters only; no favorite/history/detail or private actions.
            val allChip=hasText("Все") and hasClickAction() and listAncestor
            val predatorChip=hasText("Хищные") and hasClickAction() and listAncestor
            fun chip(matcher:SemanticsMatcher)=await(matcher,routeDeadline()).assertIsDisplayed()
                .assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            fun selectedFill(matcher:SemanticsMatcher):Int {
                val node=chip(matcher).assertIsSelected()
                val visible=node.getBoundsInRoot()
                val full=node.getUnclippedBoundsInRoot()
                assertEquals(full.left.value,visible.left.value,1f)
                assertEquals(full.top.value,visible.top.value,1f)
                assertEquals(full.right.value,visible.right.value,1f)
                assertEquals(full.bottom.value,visible.bottom.value,1f)
                // At mdpi, sample the flat interior on the left of the centered label,
                // away from corners, border and text. No screenshot is persisted.
                val x=(visible.left.value+9).roundToInt()
                val y=((visible.top.value+visible.bottom.value)/2).roundToInt()
                assertTrue(x>=5 && x+5<390 && y>=5 && y+5<777)
                var dominant=0
                compose.runOnIdle {
                    assertRawUnchanged()
                    val view=compose.activity.window.decorView
                    assertEquals(390,view.width);assertEquals(844,view.height)
                    val bitmap=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
                    try {
                        view.draw(Canvas(bitmap))
                        val frequency=mutableMapOf<Int,Int>()
                        for (dy in -3..3) for (dx in -2..2) {
                            val color=bitmap.getPixel(x+dx,y+dy)
                            assertEquals(255,android.graphics.Color.alpha(color))
                            frequency[color]=(frequency[color]?:0)+1
                        }
                        val mode=frequency.maxByOrNull{it.value}!!
                        assertTrue("Selected-chip interior must have a stable flat fill",mode.value>=28)
                        dominant=mode.key
                    } finally { bitmap.recycle() }
                    assertRawUnchanged()
                }
                return dominant
            }
            chip(allChip).assertIsSelected()
            chip(predatorChip).assertIsNotSelected()
            val beforeFill=selectedFill(allChip)
            val actualScope=knowledgeBrowseScope(
                entries=publicCatalogue.articles.map { KnowledgeEntry(it,KnowledgePersonalRecord(it.id)) },
                categories=KnowledgeBrowseSection.FISHES.categories,archiveOnly=false,includePersonalHistory=false,availableOfflineOnly=false)
            assertEquals(71,actualScope.size)
            assertEquals(fish.category,KnowledgeBrowseSection.FISHES.categories.single())
            val predatorFilter=domainQuickFiltersFor(fish.category).single { it.label=="Хищные" }
            val expectedPredators=actualScope.count { matchesDomainQuickFilter(it,predatorFilter) }
            assertTrue(expectedPredators in 1..70)
            chip(predatorChip).performTouchInput { click(center) }
            await(predatorChip and SemanticsMatcher.expectValue(SemanticsProperties.Selected,true),routeDeadline()).assertIsDisplayed()
            chip(allChip).assertIsNotSelected()
            val filtered=await(liveCount and hasText(knowledgeResultCountLabel(expectedPredators)),routeDeadline()).assertIsDisplayed()
            assertEquals(expectedPredators,countLabel(filtered).first)
            val filteredFill=selectedFill(predatorChip)
            chip(allChip).performTouchInput { click(center) }
            await(allChip and SemanticsMatcher.expectValue(SemanticsProperties.Selected,true),routeDeadline()).assertIsDisplayed()
            chip(predatorChip).assertIsNotSelected()
            val returned=await(liveCount and hasText("71 материал"),routeDeadline()).assertIsDisplayed()
            assertEquals(71,countLabel(returned).first)
            val returnedFill=selectedFill(allChip)
            println("R59_SWISS_DOMAIN_ROUTE_OK initial=71 filtered=$expectedPredators restored=71 selectedStates=1")
            await(hasText("71 материал") and liveCount,routeDeadline()).assertIsDisplayed()
            chip(allChip).assertIsSelected()
            assertEquals(swiss.actionFill.toArgb(),returnedFill)
            captureCorrection("fish-category")

            // The input's onValueChange only updates local UI state. Do NOT press search submit,
            // open article/detail, favorite, save or external link: these can write private records.
            val search=await(hasTestTag("knowledge-search-field"),routeDeadline()).assertIsDisplayed()
            search.performTextReplacement("Rutilus rutilus")
            list.performScrollToIndex(0)
            await(hasText("Результаты поиска по всей энциклопедии") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading),routeDeadline()).assertIsDisplayed()
            await(hasText("Каталог v59"),routeDeadline()).assertIsDisplayed()
            // The heading is synchronous but the actual search is debounced. Its current
            // searchKey alone permits the LiveRegion count; pending/error branches do not.
            // Verify the exact input and reject the previous category's 71-count explicitly.
            search.assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText,AnnotatedString("Rutilus rutilus")))
            val previousCount=hasText("71 материал",substring=true) and liveCount
            val pending=hasText("Поиск материалов…") and listAncestor
            val failed=(hasText("Не удалось выполнить поиск по каталогу.") or
                hasText("Сократи запрос или фильтр до 512 символов.")) and listAncestor
            println("R59_KNOWLEDGE_SEARCH_STAGE awaitingCurrentCount")
            val resolved=await(liveCount and previousCount.not(),routeDeadline()).assertIsDisplayed()
            search.assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText,AnnotatedString("Rutilus rutilus")))
            compose.onNode(previousCount).assertDoesNotExist()
            compose.onNode(pending).assertDoesNotExist()
            compose.onNode(failed).assertDoesNotExist()
            val (foundCount,searchLabel)=countLabel(resolved)
            assertEquals("Exact accepted synthetic query count",1,foundCount)
            println("R59_KNOWLEDGE_SEARCH_SETTLED_OK currentCount=$foundCount previousCountAbsent=1 queryExact=1 pending=0 error=0")
            // performScrollToNode is already list-scoped; use a child matcher there,
            // then retain the original independent ancestor-scoped uniqueness check.
            val fishLocal=hasText("Плотва") and hasClickAction()
            val fishResult=fishLocal and listAncestor
            println("R59_KNOWLEDGE_SEARCH_STAGE scrollingFish")
            list.performScrollToNode(fishLocal)
            await(fishResult,routeDeadline()).assertIsDisplayed()
            println("R59_KNOWLEDGE_SEARCH_STAGE fishDisplayed")
            val fishKey=DikoraAssetBitmapCache.key(fishPath,KNOWLEDGE_THUMBNAIL_EDGE)
            compose.waitUntil(20_000){DikoraAssetBitmapCache.get(fishKey)?.let{!it.isRecycled && it.width>0 && it.height>0}==true}
            assertReadyGuest()
            assertRootWindow()
            println("R59_KNOWLEDGE_SEARCH_OK querySynthetic=1 fishRoach=1 galleryMetadata=1 imageCacheReady=1 detailNotOpened=1 historyNotSubmitted=1")
            assertReadyGuest()
            assertEquals("1 материал",searchLabel)
            await(hasText("1 материал") and liveCount,routeDeadline()).assertIsDisplayed()
            chip(allChip).assertIsSelected()
            assertEquals(swiss.actionFill.toArgb(),selectedFill(allChip))
            captureCorrection("fish-search")
            println("R59_SWISS_DOMAIN_CONTROLS_OK actualRoot=1 categoryCount=71 searchCount=1 liveRegion=1 fishCache=1 privateStoresEmpty=1")
            fun hex(color:Int)="%08X".format(color)
            val observedFills=listOf(beforeFill,filteredFill,returnedFill)
            val expectedFill=swiss.actionFill.toArgb()
            println("R59_SWISS_DOMAIN_FILL_OBSERVED expected=${hex(expectedFill)} initial=${hex(beforeFill)} filtered=${hex(filteredFill)} restored=${hex(returnedFill)}")
            assertEquals("R59_SWISS_DOMAIN_SELECTED_FILL_ONLY",List(3){expectedFill},observedFills)
            val expectedFrames=setOf("swiss-r59-corrected-fish-category-guest.png","swiss-r59-corrected-fish-search-guest.png")
            assertEquals(expectedFrames,target.listFiles()?.map{it.name}?.toSet())
            assertTrue(target.listFiles()?.all{it.isFile&&!Files.isSymbolicLink(it.toPath())}==true)
            println("R59_CORRECTION_CAPTURE_VERIFIED files=2 actualRoot=1 native=1 category=71 search=1 swissSelectedFill=FFE9111C privateStoresEmpty=1 physical=0 rightsVerified=0")
        } catch (failure: Throwable) {
            primaryFailure = failure
            throw failure
        } finally {
            try {
                val editor = prefs.edit()
                if (oldRaw == null) editor.remove(key) else editor.putString(key, oldRaw)
                assertTrue(editor.commit())
                assertTrue("Appearance fixture restored exactly", prefs.getString(key, null) == oldRaw && prefs.contains(key) == oldAppearancePresent)
                val localEditor = local.edit()
                if (oldDark == null) localEditor.remove("dark_theme") else localEditor.putBoolean("dark_theme", oldDark)
                if (oldWelcome == null) localEditor.remove("welcome_complete") else localEditor.putBoolean("welcome_complete", oldWelcome)
                assertTrue(localEditor.commit())
                assertEquals(oldDark != null, local.contains("dark_theme")); assertEquals(oldWelcome != null, local.contains("welcome_complete"))
                if (oldDark != null) assertEquals(oldDark, local.getBoolean("dark_theme", false))
                if (oldWelcome != null) assertEquals(oldWelcome, local.getBoolean("welcome_complete", false))
                assertRawUnchanged()
                assertEmptyPlanner(context)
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

    /** The caller requires the complete raw Planner namespace to be empty first.
     * Retain the independent read-only empty-Plan result proof; never accept load failure. */
    private fun assertEmptyPlanner(context: Context) {
        val empty = runBlocking {
            withContext(Dispatchers.IO) {
                val plan = SharedPreferencesPlannerStorage(context).load()
                plan is PlannerLoadResult.Success && plan.plans.isEmpty()
            }
        }
        assertTrue("Only empty readable synthetic Planner data may be captured", empty)
    }

    private enum class JournalGuardPhase { BEFORE_ROOT, PREPARED_BEFORE_ROOT, ROOT_READY, AFTER_CLEANUP }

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
        check(caseBits in V2_CASE_BITS)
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
                val diagnostic = "STAGE2_JOURNAL_FIXTURE caseBits=$caseBits night=${bit(night)} context=${bit(contextExact)} " +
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
        check(phase != JournalGuardPhase.PREPARED_BEFORE_ROOT || !rootReadWitness)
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
                val diagnostic = "STAGE2_JOURNAL_GUARD caseBits=${fixture.caseBits} night=${bit(fixture.night)} phase=${phase.name} rootWitness=${bit(rootReadWitness)} " +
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
                val diagnostic = "STAGE2_JOURNAL_FIXTURE_RELEASE caseBits=${fixture.caseBits} night=${bit(fixture.night)} " +
                    "installed=${bit(fixture.installed)} staticSame=${bit(staticSame)} restored=${bit(restored)} " +
                    "closed=${bit(closed)} accepted=${bit(accepted)}"
                accepted to diagnostic
            }
        }
        ownedJournal = null
        println(result.second)
        assertTrue(result.second, result.first)
    }

    private fun bottomTab(label: String) = tab and (hasText(label) or hasContentDescription(label)) and hasAnyAncestor(dock)

    private fun await(matcher: SemanticsMatcher, deadline: Long): SemanticsNodeInteraction {
        val remaining = deadline - System.nanoTime()
        check(remaining > 0) { "Outing segment readiness budget exceeded" }
        compose.waitUntil(minOf(20_000L, TimeUnit.NANOSECONDS.toMillis(remaining).coerceAtLeast(1L))) {
            compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1
        }
        return compose.onNode(matcher)
    }

    private fun assertUnclipped(node: SemanticsNodeInteraction, label: String) {
        val visible = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        assertEquals("$label clipped width", (full.right - full.left).value, (visible.right - visible.left).value, 1f)
        assertEquals("$label clipped height", (full.bottom - full.top).value, (visible.bottom - visible.top).value, 1f)
    }

    private fun completeText(hubTag:String,label:String) {
        val text=compose.onNode(hasText(label) and hasAnyAncestor(hasTestTag(hubTag)) and
            SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true).assertIsDisplayed()
        assertUnclipped(text,label)
        val result=mutableListOf<TextLayoutResult>()
        text.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(result))}
        val l=result.single()
        val bounds=text.fetchSemanticsNode().boundsInWindow
        assertEquals(label,l.layoutInput.text.text)
        assertEquals(label.length,l.getLineEnd(l.lineCount-1,visibleEnd=true))
        assertFalse(l.didOverflowHeight || l.multiParagraph.didExceedMaxLines || (0 until l.lineCount).any(l::isLineEllipsized))
        for(line in 0 until l.lineCount) assertTrue(l.getLineLeft(line)>=-1f && l.getLineRight(line)<=bounds.width+1f &&
            l.getLineTop(line)>=-1f && l.getLineBottom(line)<=bounds.height+1f)
        label.forEachIndexed { index,c -> if(!c.isWhitespace()) {
            val g=l.getBoundingBox(index)
            assertTrue(g.left>=-1f && g.right<=bounds.width+1f && g.top>=-1f && g.bottom<=bounds.height+1f)
        } }
    }

    private companion object {
        val V2_CASE_BITS=listOf("11001")
    }
}
