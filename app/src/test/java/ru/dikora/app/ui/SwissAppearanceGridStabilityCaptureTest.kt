package ru.dikora.app.ui

import android.app.Application
import android.Manifest
import android.content.pm.PackageManager
import org.robolectric.Shadows.shadowOf
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import ru.dikora.app.ui.theme.resolveDalveterAppearanceScheme
import ru.dikora.app.ui.theme.resolveDalveterSwissPresentation
import kotlin.math.roundToInt
import kotlin.math.abs
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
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
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage

/** Capture-only actual rooted Swiss Appearance guest; normal complete eight
 * themes and large first four complete cards in genuine native scroll windows.
 * No draft Apply, no private data, no stitched/cropped or physical-device claim. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwissAppearanceGridStabilityCaptureTest {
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

    @Test fun captureAppearanceGridNormal390() = render("normal",390,1f)
    @Config(qualifiers="ru-rRU-sw320dp-w320dp-h844dp-mdpi",fontScale=2f)
    @Test fun captureAppearanceGridLarge320() = render("large",320,2f)

    private fun render(slug:String,expectedWidth:Int,expectedFont:Float) {
        val label="Ещё"; val caseBits="11011"
        val dark=false
        val expectedRaw="4|swiss|default|outline|off|50|normal|comfortable|inherit|system|flat"
        val appearance=AppearanceCodec.decode(expectedRaw)
        assertEquals(appearance,AppearanceCodec.decode(expectedRaw))
        assertEquals(expectedRaw,AppearanceCodec.encode(appearance))
        assertEquals(AppearanceBasePalette.SWISS,appearance.basePalette)
        val context = compose.activity.applicationContext
        val permissions=arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.INTERNET,Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(*permissions)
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
        // These data namespaces must be empty before and after the screenshots; no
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
                assertEquals(expectedWidth, width); assertEquals(844, height)
                assertEquals(1f, density, 0f); assertEquals(expectedFont, font, 0f)
                assertTrue("Actual root uses the isolated Application", rootContextMatches)
            }
            await(hasTestTag("home-block-weather"), deadline).assertExists()
            val home = await(hasTestTag("home-journal-CREATE"), deadline).assertIsDisplayed()
            // The real legacy Home can virtualize its lower blocks.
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
            val hubTag="dalveter-hub-more"
            await(bottomTab(label), deadline).assertIsDisplayed().assertHasClickAction().performTouchInput { click(center) }
            await(bottomTab(label), deadline).assertIsSelected()
            await(hasTestTag(hubTag),deadline).assertIsDisplayed()
            await(hasTestTag("$hubTag-swiss"),deadline).assertIsDisplayed()
            compose.waitForIdle()
            fun deadline()=System.nanoTime()+TimeUnit.SECONDS.toNanos(60)
            listOf("Главная","Карта","Выезд","Инструменты","Ещё").forEach { tabName ->
                await(bottomTab(tabName),deadline()).assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            }
            val profile=await(button and hasText("Личный профиль") and hasClickAction() and hasAnyAncestor(hasTestTag(hubTag)),deadline())
                .performScrollTo().assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            assertUnclipped(profile,"real profile route")
            completeText(hubTag,"Личный профиль")
            assertReadyGuest()
            profile.performTouchInput{click(center)}
            await(hasTestTag("profile-swiss"),deadline()).assertIsDisplayed()
            compose.onNodeWithTag(hubTag).assertDoesNotExist()
            val appearanceRow=await(hasTestTag("profile-row-appearance") and hasText("Оформление") and hasClickAction(),deadline())
                .performScrollTo().assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            assertUnclipped(appearanceRow,"actual appearance route")
            completeText("profile-row-appearance","Оформление")
            assertReadyGuest()
            appearanceRow.performTouchInput{click(center)}
            val appearanceTag="dalveter-appearance"
            await(hasTestTag(appearanceTag),deadline()).assertIsDisplayed()
            await(hasTestTag("appearance-swiss-featured-bases"),deadline()).assertExists()
            compose.onNodeWithTag("profile-swiss").assertDoesNotExist()
            assertReadyGuest()
            val tiles=listOf(
                AppearanceBasePalette.SWISS to "Swiss",
                AppearanceBasePalette.TAIGA_V2 to "Тайга",
                AppearanceBasePalette.MARBLE_V2 to "Мрамор",
                AppearanceBasePalette.WOOD_V2 to "Дерево",
                AppearanceBasePalette.AURORA_V2 to "Сияние",
                AppearanceBasePalette.GRAPHITE_V2 to "Графит",
                AppearanceBasePalette.STONE_V2 to "Камень",
                AppearanceBasePalette.LAKE_V2 to "Озеро")
            val radio=SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.RadioButton)
            fun card(base:AppearanceBasePalette)=await(hasTestTag("appearance-base-"+base.name) and radio and hasClickAction(),deadline())
            fun selected(base:AppearanceBasePalette) {
                val group=compose.onAllNodes(radio and hasAnyAncestor(hasTestTag("appearance-swiss-featured-bases"))).fetchSemanticsNodes()
                assertEquals(8,group.size)
                assertEquals(1,group.count{it.config.getOrNull(SemanticsProperties.Selected)==true})
                for((b,_) in tiles) if(b==base) card(b).assertIsSelected() else card(b).assertIsNotSelected()
            }
            selected(AppearanceBasePalette.SWISS)
            compose.onNodeWithTag("appearance-apply").assertExists().assertIsNotEnabled()
            val initial=linkedMapOf<AppearanceBasePalette,TileGeometry>()
            for((index,item) in tiles.withIndex()) {
                val base=item.first;val title=item.second
                val node=card(base).performScrollTo().assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
                assertUnclipped(node,"real theme radio")
                completeText("appearance-base-"+base.name,title)
                val geometry=measureTile(base,title)
                initial[base]=geometry
                sampleFeaturedArtwork(context,slug,index,base,node.fetchSemanticsNode().boundsInWindow)
                if(index in 0..1) sampleSelectionStripe(slug,"before",index==0,base,node.fetchSemanticsNode().boundsInWindow,appearance)
                println("APPEARANCE_GRID_DIAG_TILE case=$slug index=$index role=1 label=1 touch=1 leftDp=${geometry.left} widthDp=${geometry.width} heightDp=${geometry.height} captionTopDp=${geometry.captionTop} captionHeightDp=${geometry.captionHeight}")
            }
            captureFeaturedGrid(slug,expectedWidth,tiles,appearance)
            assertReadyGuest()
            // Draft icon selection proves a base switch preserves another draft setting.
            val pack=await(hasTestTag("appearance-pack-ROUNDED") and radio and hasClickAction(),deadline())
                .performScrollTo().assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            pack.performTouchInput{click(center)}
            pack.assertIsSelected()
            selected(AppearanceBasePalette.SWISS)
            assertReadyGuest()
            card(AppearanceBasePalette.TAIGA_V2).performScrollTo().assertIsDisplayed().performTouchInput{click(center)}
            compose.waitForIdle()
            await(hasTestTag("appearance-swiss-featured-bases"),deadline()).assertExists()
            selected(AppearanceBasePalette.TAIGA_V2)
            pack.assertIsSelected()
            compose.onNodeWithTag("appearance-apply").assertExists().assertIsEnabled()
            compose.onAllNodesWithTag("appearance-confirm",useUnmergedTree=true).assertCountEquals(0)
            assertReadyGuest()
            val measuredDeltas=linkedMapOf<String,Triple<Int,Int,Int>>()
            for((key,base) in listOf("swiss" to AppearanceBasePalette.SWISS,"taiga" to AppearanceBasePalette.TAIGA_V2,"marble" to AppearanceBasePalette.MARBLE_V2,"wood" to AppearanceBasePalette.WOOD_V2)) {
                val title=tiles.single{it.first==base}.second
                val node=card(base).performScrollTo().assertIsDisplayed()
                assertUnclipped(node,"same tile after real draft switch")
                completeText("appearance-base-"+base.name,title)
                val before=initial.getValue(base);val after=measureTile(base,title)
                assertEquals(before.width,after.width);assertEquals(before.left,after.left)
                measuredDeltas[key]=Triple(after.captionTop-before.captionTop,after.height-before.height,after.captionHeight-before.captionHeight)
                if(key=="swiss"||key=="taiga") sampleSelectionStripe(slug,"after",key=="taiga",base,node.fetchSemanticsNode().boundsInWindow,appearance)
                println("APPEARANCE_GRID_DIAG_DELTA case=$slug tile=$key leftDp=${before.left} widthDp=${before.width} beforeCaptionTopDp=${before.captionTop} afterCaptionTopDp=${after.captionTop} beforeHeightDp=${before.height} afterHeightDp=${after.height} beforeCaptionHeightDp=${before.captionHeight} afterCaptionHeightDp=${after.captionHeight}")
            }
            card(AppearanceBasePalette.SWISS).performScrollTo().assertIsDisplayed().performTouchInput{click(center)}
            selected(AppearanceBasePalette.SWISS)
            pack.assertIsSelected()
            assertReadyGuest()
            val back=await(hasTestTag("appearance-back") and hasClickAction(),deadline()).performScrollTo().assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            back.performTouchInput{click(center)}
            await(hasTestTag("profile-swiss"),deadline()).assertIsDisplayed()
            compose.onNodeWithTag(appearanceTag).assertDoesNotExist()
            assertReadyGuest()
            println("APPEARANCE_GRID_DIAG_ROUTE case=$slug realMoreProfileAppearance=1 radio8=1 selectedOne=1 draftBaseSwitch=1 iconDraftPreserved=1 noApply=1 noConfirm=1 returned=1 committedUnchanged=1 synthetic=1")
            assertEquals(setOf("swiss","taiga","marble","wood"),measuredDeltas.keys)
            val unstable=measuredDeltas.values.count{abs(it.first)>1||abs(it.second)>1||abs(it.third)>1}
            val maxAbs=measuredDeltas.values.maxOf{maxOf(abs(it.first),abs(it.second),abs(it.third))}
            println("APPEARANCE_GRID_STABILITY_TERMINAL case=$slug unstable=$unstable maxAbsDp=$maxAbs toleranceDp=1 controls=8 actualBack=1 committedUnchanged=1")
            assertEquals("APPEARANCE_GRID_LAYOUT_STABLE case=$slug unstable=$unstable maxAbsDp=$maxAbs",0,unstable)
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


    private data class TileGeometry(val left:Int,val width:Int,val height:Int,val captionTop:Int,val captionHeight:Int)
    private fun measureTile(base:AppearanceBasePalette,title:String):TileGeometry {
        val tag="appearance-base-"+base.name
        val tile=compose.onNodeWithTag(tag).assertIsDisplayed().getUnclippedBoundsInRoot()
        val text=compose.onNode(hasText(title) and hasAnyAncestor(hasTestTag(tag)) and
            SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true).assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(text.top.value>=tile.top.value+64f && text.bottom.value<=tile.bottom.value+1f)
        assertTrue(text.left.value>=tile.left.value-1f && text.right.value<=tile.right.value+1f)
        return TileGeometry(tile.left.value.roundToInt(),(tile.right-tile.left).value.roundToInt(),(tile.bottom-tile.top).value.roundToInt(),
            (text.top-tile.top).value.roundToInt(),(text.bottom-text.top).value.roundToInt())
    }

    /** Full native frames; normal eight cards and large first four only.
     * Each required card's actual role, label, full hit bounds and artwork
     * marker are reverified on the same saved bitmap before any draft change. */
    private fun captureFeaturedGrid(slug:String,expectedWidth:Int,tiles:List<Pair<AppearanceBasePalette,String>>,appearance:AppearanceSettings) {
        val wanted=if(slug=="normal")tiles else tiles.take(4)
        val radio=SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.RadioButton)
        fun card(base:AppearanceBasePalette)=await(hasTestTag("appearance-base-"+base.name) and radio and hasClickAction(),
            System.nanoTime()+TimeUnit.SECONDS.toNanos(60))
        fun path(base:AppearanceBasePalette)=when(base) {
            AppearanceBasePalette.SWISS -> "images/dalveter/swiss/weather_panorama.webp"
            AppearanceBasePalette.TAIGA_V2 -> "images/dalveter/themes-v2/taiga.webp"
            AppearanceBasePalette.MARBLE_V2 -> "images/dalveter/themes-v2/marble.webp"
            AppearanceBasePalette.WOOD_V2 -> "images/dalveter/themes-v2/wood.webp"
            AppearanceBasePalette.AURORA_V2 -> "images/dalveter/themes-v2/aurora.webp"
            AppearanceBasePalette.GRAPHITE_V2 -> "images/dalveter/themes-v2/graphite.webp"
            AppearanceBasePalette.STONE_V2 -> "images/dalveter/themes-v2/stone.webp"
            AppearanceBasePalette.LAKE_V2 -> "images/dalveter/themes-v2/lake.webp"
            else -> error("Only actual featured bases")
        }
        card(wanted.first().first).performScrollTo().assertIsDisplayed()
        card(wanted.last().first).performScrollTo().assertIsDisplayed()
        val bounds=linkedMapOf<AppearanceBasePalette,Rect>()
        for((base,title) in wanted) {
            val node=card(base).assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            if(base==AppearanceBasePalette.SWISS) node.assertIsSelected() else node.assertIsNotSelected()
            assertUnclipped(node,"captured complete theme radio")
            completeText("appearance-base-"+base.name,title)
            val g=measureTile(base,title)
            assertTrue(abs(g.captionTop-73)<=1&&abs(g.height-(if(slug=="normal")95 else 113))<=1)
            bounds[base]=node.fetchSemanticsNode().boundsInWindow
        }
        compose.waitUntil(20_000){wanted.all{(base,_)->DikoraAssetBitmapCache.get(DikoraAssetBitmapCache.key(path(base),128))?.let{!it.isRecycled&&it.width>0&&it.height>0}==true}}
        val tokens=resolveDalveterSwissPresentation(resolveDalveterAppearanceScheme(appearance,false),appearance)
        val accent=tokens.accent.toArgb()
        compose.waitForIdle()
        compose.runOnIdle {
            val view=compose.activity.window.decorView
            check(view.isAttachedToWindow&&view.isLaidOut&&view.width==expectedWidth&&view.height==844)
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame));val origin=IntArray(2);view.getLocationInWindow(origin)
                fun delta(a:Int,b:Int)=listOf(16,8,0).sumOf{shift->abs(((a shr shift) and 255)-((b shr shift) and 255))}
                for((index,item) in wanted.withIndex()) {
                    val base=item.first
                    val b=bounds.getValue(base)
                    val w=b.width;val h=64f
                    val original=requireNotNull(DikoraAssetBitmapCache.get(DikoraAssetBitmapCache.key(path(base),128)))
                    val scale=maxOf(w/original.width,h/original.height)
                    val dw=(original.width*scale).roundToInt();val dh=(original.height*scale).roundToInt()
                    val dx=((w.roundToInt()-dw)/2f).roundToInt();val dy=((h.roundToInt()-dh)/2f).roundToInt()
                    fun reference(px:Double,py:Double):Int {
                        val sx=((px-dx)*original.width/dw-.5).coerceIn(0.0,original.width-1.0)
                        val sy=((py-dy)*original.height/dh-.5).coerceIn(0.0,original.height-1.0)
                        val x0=sx.toInt();val y0=sy.toInt();val x1=(x0+1).coerceAtMost(original.width-1);val y1=(y0+1).coerceAtMost(original.height-1)
                        val fx=sx-x0;val fy=sy-y0
                        val a=original.getPixel(x0,y0);val b=original.getPixel(x1,y0);val c=original.getPixel(x0,y1);val d=original.getPixel(x1,y1)
                        fun channel(shift:Int):Int {
                            fun value(pixel:Int)=(pixel shr shift) and 255
                            return ((1-fx)*(1-fy)*value(a)+fx*(1-fy)*value(b)+(1-fx)*fy*value(c)+fx*fy*value(d)).roundToInt().coerceIn(0,255)
                        }
                        return android.graphics.Color.argb(channel(24),channel(16),channel(8),channel(0))
                    }
                    var matching=0;val colors=mutableSetOf<Int>()
                    for(u in listOf(.15f,.3f,.45f,.6f,.75f,.9f))for(v in listOf(.15f,.3f,.45f,.6f,.75f,.9f)) {
                        val x=(b.left+w*u-origin[0]).toInt();val y=(b.top+h*v-origin[1]).toInt()
                        assertTrue(x in 0 until frame.width&&y in 0 until frame.height)
                        val pixel=frame.getPixel(x,y);assertEquals(255,android.graphics.Color.alpha(pixel));colors.add(pixel)
                        if(delta(pixel,reference(x+origin[0]+.5-b.left,y+origin[1]+.5-b.top))<=80)matching++
                    }
                    assertTrue(matching>=29&&colors.size>=12)
                    var red=0;var hair=0
                    val top=(b.top-origin[1]).roundToInt()
                    for(u in listOf(.25f,.5f,.75f)) {
                        val x=(b.left+b.width*u-origin[0]).toInt()
                        assertTrue(x in 0 until frame.width&&top+69 in 0 until frame.height&&top+66>=0)
                        val gap=frame.getPixel(x,top+66);assertEquals(255,android.graphics.Color.alpha(gap))
                        val expectedHair=tokens.hairline.compositeOver(Color(gap)).toArgb()
                        for(y in 67..69) {
                            val pixel=frame.getPixel(x,top+y);assertEquals(255,android.graphics.Color.alpha(pixel))
                            if(delta(pixel,accent)<=6)red++
                            if(delta(pixel,expectedHair)<=6)hair++
                        }
                    }
                    val active=base==AppearanceBasePalette.SWISS
                    if(active)assertEquals(9,red) else {assertEquals(0,red);assertEquals(3,hair)}
                    println("APPEARANCE_GRID_CAPTURE_TILE case=$slug index=$index matching=$matching colors=${colors.size} samples=36 stripeAccent=$red stripeHairline=$hair stripeSamples=9 selected=${if(active)1 else 0} fullControl=1")
                }
                val directory=File(requireNotNull(System.getProperty("dalveter.previewDir")))
                val allowed=setOf("appearance-grid-normal-guest.png","appearance-grid-large-guest.png")
                val filename="appearance-grid-$slug-guest.png"
                assertTrue(filename in allowed&&directory.isDirectory&&!Files.isSymbolicLink(directory.toPath()))
                val previous=requireNotNull(directory.listFiles())
                assertTrue(previous.all{it.isFile&&!Files.isSymbolicLink(it.toPath())&&it.name in allowed}&&previous.none{it.name==filename})
                assertEquals(160,view.resources.displayMetrics.densityDpi)
                val screenColors=mutableSetOf<Int>()
                for(y in 0 until frame.height step 7)for(x in 0 until frame.width step 7) {
                    val pixel=frame.getPixel(x,y);assertEquals(255,android.graphics.Color.alpha(pixel));screenColors.add(pixel)
                }
                assertTrue(screenColors.size>=8)
                Files.newOutputStream(File(directory,filename).toPath(),StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)
                    .use{check(frame.compress(Bitmap.CompressFormat.PNG,100,it))}
                assertEquals(previous.map{it.name}.toSet()+filename,directory.listFiles()?.map{it.name}?.toSet())
                println("APPEARANCE_GRID_CAPTURE_FRAME case=$slug width=$expectedWidth height=844 firstIndex=0 completeCards=${wanted.size} nativeThumbs=${wanted.size} stripeChecks=${wanted.size} selectedSwiss=1 colors=${screenColors.size} synthetic=1 physical=0")
            } finally {frame.recycle()}
        }
    }

    /** Actual native selection marker remains a three-pixel accent when active
     * and a one-pixel hairline when inactive. The neighboring gap supplies the
     * actual compositing background; no sampled value is treated as user data. */
    private fun sampleSelectionStripe(slug:String,phase:String,active:Boolean,base:AppearanceBasePalette,bounds:Rect,appearance:AppearanceSettings) {
        val tokens=resolveDalveterSwissPresentation(resolveDalveterAppearanceScheme(appearance,false),appearance)
        val accent=tokens.accent.toArgb()
        compose.waitForIdle()
        compose.runOnIdle {
            val view=compose.activity.window.decorView
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame));val origin=IntArray(2);view.getLocationInWindow(origin)
                val top=(bounds.top-origin[1]).roundToInt()
                fun match(a:Int,b:Int)=listOf(16,8,0).sumOf{shift->abs(((a shr shift) and 255)-((b shr shift) and 255))}<=6
                var red=0;var hair=0
                for(u in listOf(.25f,.5f,.75f)) {
                    val x=(bounds.left+bounds.width*u-origin[0]).toInt()
                    assertTrue(x in 0 until frame.width&&top+69 in 0 until frame.height&&top+66>=0)
                    val gap=frame.getPixel(x,top+66)
                    assertEquals(255,android.graphics.Color.alpha(gap))
                    val expectedHair=tokens.hairline.compositeOver(Color(gap)).toArgb()
                    for(y in 67..69) {
                        val pixel=frame.getPixel(x,top+y)
                        assertEquals(255,android.graphics.Color.alpha(pixel))
                        if(match(pixel,accent))red++
                        if(match(pixel,expectedHair))hair++
                    }
                }
                if(active) assertEquals("Selected marker remains 3px at each sample column",9,red)
                else {
                    assertEquals("Inactive marker never impersonates selection",0,red)
                    assertEquals("Inactive hairline remains one pixel per sample column",3,hair)
                }
                val key=if(base==AppearanceBasePalette.SWISS)"swiss" else "taiga"
                println("APPEARANCE_GRID_STABILITY_STRIPE case=$slug phase=$phase tile=$key active=${if(active)1 else 0} samples=9 accent=$red hairline=$hair")
            } finally {frame.recycle()}
        }
    }

    /** Source layout defines the top 64dp image box; actual native pixels must
     * match the corresponding decoded existing asset. No new asset rights claim. */
    private fun sampleFeaturedArtwork(context:Context,slug:String,index:Int,base:AppearanceBasePalette,bounds:Rect) {
        val stem=when(base) {
            AppearanceBasePalette.SWISS -> null
            AppearanceBasePalette.TAIGA_V2 -> "taiga"
            AppearanceBasePalette.MARBLE_V2 -> "marble"
            AppearanceBasePalette.WOOD_V2 -> "wood"
            AppearanceBasePalette.AURORA_V2 -> "aurora"
            AppearanceBasePalette.GRAPHITE_V2 -> "graphite"
            AppearanceBasePalette.STONE_V2 -> "stone"
            AppearanceBasePalette.LAKE_V2 -> "lake"
            else -> error("Only actual featured bases")
        }
        val path=if(stem==null) "images/dalveter/swiss/weather_panorama.webp" else "images/dalveter/themes-v2/$stem.webp"
        compose.waitUntil(20_000){DikoraAssetBitmapCache.get(DikoraAssetBitmapCache.key(path,128))?.let{!it.isRecycled&&it.width>0&&it.height>0}==true}
        compose.waitForIdle()
        compose.runOnIdle {
            val view=compose.activity.window.decorView
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame));val origin=IntArray(2);view.getLocationInWindow(origin)
                val original=requireNotNull(DikoraAssetBitmapCache.get(DikoraAssetBitmapCache.key(path,128)))
                val w=bounds.width;val h=64f
                val scale=maxOf(w/original.width,h/original.height)
                val dw=(original.width*scale).roundToInt();val dh=(original.height*scale).roundToInt()
                val dx=((w.roundToInt()-dw)/2f).roundToInt();val dy=((h.roundToInt()-dh)/2f).roundToInt()
                fun reference(px:Double,py:Double):Int {
                    val sx=((px-dx)*original.width/dw-.5).coerceIn(0.0,original.width-1.0)
                    val sy=((py-dy)*original.height/dh-.5).coerceIn(0.0,original.height-1.0)
                    val x0=sx.toInt();val y0=sy.toInt();val x1=(x0+1).coerceAtMost(original.width-1);val y1=(y0+1).coerceAtMost(original.height-1)
                    val fx=sx-x0;val fy=sy-y0
                    val a=original.getPixel(x0,y0);val b=original.getPixel(x1,y0);val c=original.getPixel(x0,y1);val d=original.getPixel(x1,y1)
                    fun channel(shift:Int):Int {
                        fun value(pixel:Int)=(pixel shr shift) and 255
                        return ((1-fx)*(1-fy)*value(a)+fx*(1-fy)*value(b)+(1-fx)*fy*value(c)+fx*fy*value(d)).roundToInt().coerceIn(0,255)
                    }
                    return android.graphics.Color.argb(channel(24),channel(16),channel(8),channel(0))
                }
                fun delta(a:Int,b:Int)=listOf(16,8,0).sumOf{shift->abs(((a shr shift) and 255)-((b shr shift) and 255))}
                var matching=0;val colors=mutableSetOf<Int>()
                for(u in listOf(.15f,.3f,.45f,.6f,.75f,.9f))for(v in listOf(.15f,.3f,.45f,.6f,.75f,.9f)) {
                    val x=(bounds.left+w*u-origin[0]).toInt();val y=(bounds.top+h*v-origin[1]).toInt()
                    assertTrue(x in 0 until frame.width&&y in 0 until frame.height)
                    val pixel=frame.getPixel(x,y);assertEquals(255,android.graphics.Color.alpha(pixel));colors.add(pixel)
                    if(delta(pixel,reference(x+origin[0]+.5-bounds.left,y+origin[1]+.5-bounds.top))<=80)matching++
                }
                assertTrue("Actual existing thumbnail",matching>=29&&colors.size>=12)
                println("APPEARANCE_GRID_DIAG_PHOTO case=$slug index=$index widthPx=${w.roundToInt()} heightPx=64 samples=36 matching=$matching colors=${colors.size}")
            } finally {frame.recycle()}
        }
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
        val V2_CASE_BITS=listOf("11011")
    }
}
