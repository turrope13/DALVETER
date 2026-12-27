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
import java.security.MessageDigest
import androidx.compose.runtime.SideEffect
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

/** Capture-only actual combined root, seven legacy V2 palettes, synthetic empty guest.
 * Each exported 390x844 native window is verified on the same bitmap: the visible paired
 * field/gear decorative bands, actual dock and complete real route controls. Not physical. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LegacyV2ToolsRootCaptureTest {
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

    private val dock = hasTestTag("dv_nav_glass_surface")
    private val tab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
    private val button = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    @Test fun captureTaigaLegacyTools() = render(AppearanceBasePalette.TAIGA_V2,"taiga")
    @Test fun captureMarbleLegacyTools() = render(AppearanceBasePalette.MARBLE_V2,"marble")
    @Test fun captureAuroraLegacyTools() = render(AppearanceBasePalette.AURORA_V2,"aurora")
    @Test fun captureGraphiteLegacyTools() = render(AppearanceBasePalette.GRAPHITE_V2,"graphite")
    @Test fun captureWoodLegacyTools() = render(AppearanceBasePalette.WOOD_V2,"wood")
    @Test fun captureLakeLegacyTools() = render(AppearanceBasePalette.LAKE_V2,"lake")
    @Test fun captureStoneLegacyTools() = render(AppearanceBasePalette.STONE_V2,"stone")

    private fun render(palette:AppearanceBasePalette,slug:String) {
        val label="Инструменты"; val caseBits="11001"
        val dark=false
        val appearance=AppearanceSettings(basePalette=palette,cardShape=AppearanceCardShape.ROUNDED,
            density=AppearanceDensity.COMFORTABLE,glassMode=AppearanceGlassMode.FROST,glassIntensity=50,
            iconStyle=AppearanceIconStyle.OUTLINE,motion=AppearanceMotion.OFF)
        val expectedRaw=AppearanceCodec.encode(appearance)
        assertEquals(appearance,AppearanceCodec.decode(expectedRaw))
        assertEquals(palette,appearance.basePalette)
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
                assertEquals(390, width); assertEquals(844, height)
                assertEquals(1f, density, 0f); assertEquals(1f, font, 0f)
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
            val hubTag="dalveter-hub-tools"
            await(bottomTab(label), deadline).assertIsDisplayed().assertHasClickAction().performTouchInput { click(center) }
            await(bottomTab(label), deadline).assertIsSelected()
            await(hasTestTag(hubTag),deadline).assertIsDisplayed()
            compose.onNodeWithTag("$hubTag-swiss").assertDoesNotExist()
            compose.onNodeWithTag("dv_nav_swiss_surface").assertDoesNotExist()
            compose.waitForIdle()
            fun deadline()=System.nanoTime()+TimeUnit.SECONDS.toNanos(60)
            listOf("Главная","Карта","Выезд","Инструменты","Ещё").forEach { tabName ->
                await(bottomTab(tabName),deadline()).assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            }
            await(bottomTab(label),deadline()).assertIsSelected()
            completeText(hubTag,label)
            fun tool(name:String):SemanticsNodeInteraction =
                await(button and hasText(name) and hasClickAction() and hasAnyAncestor(hasTestTag(hubTag)),deadline())
                    .performScrollTo().assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
                    .also{assertUnclipped(it,name)}
            // All nine actual original routes exist, but map/offline actions are never clicked.
            val names=listOf("Карта и места","Офлайн-карты","Прогноз и небесные явления","Полевые расчёты",
                "Снаряжение","Справочник","Локальный помощник","План безопасности","Каталог инструментов")
            names.forEach { name ->
                await(button and hasText(name) and hasClickAction() and hasAnyAncestor(hasTestTag(hubTag)),deadline()).assertExists()
            }
            compose.onNodeWithTag("tools-legacy-photo-map",useUnmergedTree=true).assertDoesNotExist()
            compose.onNodeWithTag("tools-legacy-photo-offline",useUnmergedTree=true).assertDoesNotExist()
            await(hasTestTag("$hubTag-search"),deadline()).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            await(hasTestTag("$hubTag-edit-favorites"),deadline()).performScrollTo().assertIsDisplayed().assertHasClickAction().assertHeightIsAtLeast(48.dp)
            await(hasTestTag("$hubTag-only-favorites"),deadline()).performScrollTo().assertIsDisplayed().assertIsOff().assertHeightIsAtLeast(48.dp)
            val cap=compose.onNodeWithTag("tools-legacy-photo-caption",useUnmergedTree=true)
                .performScrollTo().assertIsDisplayed().assertTextEquals("Иллюстрации · не текущие условия")
            assertUnclipped(cap,"decorative caption")
            completeText(hubTag,"Иллюстрации · не текущие условия")
            assertReadyGuest()
            // The two actual paired non-map cards provide a meaningful native scroll viewport.
            val field=tool("Полевые расчёты")
            val gear=tool("Снаряжение")
            field.assertIsDisplayed();gear.assertIsDisplayed()
            assertUnclipped(field,"field card");assertUnclipped(gear,"gear card")
            completeText(hubTag,"Полевые расчёты");completeText(hubTag,"Измерения в полевом режиме")
            completeText(hubTag,"Снаряжение");completeText(hubTag,"Комплекты и расчёт веса")
            await(bottomTab(label),deadline()).assertIsDisplayed().assertIsSelected()
            assertReadyGuest()
            captureLegacyPair(context,slug,field,gear)
            assertReadyGuest()
            // Genuine read-only route, not a component callback: open existing local
            // encyclopedia, prove destination, return. Never open map or refresh weather.
            tool("Справочник").performTouchInput{click(center)}
            await(hasTestTag("knowledge-catalogue-list"),deadline()).assertIsDisplayed()
            compose.onNodeWithTag(hubTag).assertDoesNotExist()
            assertReadyGuest()
            compose.runOnIdle{compose.activity.onBackPressedDispatcher.onBackPressed()}
            await(bottomTab(label),deadline()).assertIsSelected()
            await(hasTestTag(hubTag),deadline()).assertIsDisplayed()
            assertReadyGuest()
            println("LEGACY_V2_ROOT_CAPTURE_ROUTE palette=$slug originalRoutes=9 actualKnowledge=1 returned=1 mapOpened=0 weatherRequests=0 noLocationNetwork=1")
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


    /** Same native frame proves the two fully visible paired bands, then is exported once. */
    private fun captureLegacyPair(context:Context,slug:String,field:SemanticsNodeInteraction,gear:SemanticsNodeInteraction) {
        val assets=linkedMapOf(
            "weather" to ("images/dalveter/themes-v2/lake.webp" to "0b235bbae5ae121d1d3f9fe46384a7b4524a961fc14d6b77c4ab68242c02c965"),
            "field" to ("images/dalveter/themes-v2/graphite.webp" to "a0ca4be099d627db259bab5e42acfc29337747c13897c11aac0a1283298736bb"),
            "gear" to ("images/dalveter/themes-v2/wood.webp" to "55ee63d5daa167473af3a4ef430747b515569323321aff358409006e6822189a"),
            "knowledge" to ("images/dalveter/themes-v2/taiga.webp" to "6fd18749cdd1153ca7a4ed63e51b6602bcacd222db904a4e9f22c90b39beac17"),
            "ai" to ("images/dalveter/themes-v2/aurora.webp" to "f2b6d488f39185143018a19c4fe7fe83f630f4ecbb24cdab572cb42660202925"),
            "safety" to ("images/dalveter/themes-v2/stone.webp" to "a0c3298529584aa557602aad968bd24826fb745604a7b88420ea7a8a2804afe4"),
            "catalog" to ("images/dalveter/themes-v2/marble.webp" to "de1abb785a1d197b89935d7e86d913cd3d66e2c5cd4ecf1eb6f7d1f9fc20c9e3"),
        )
        for((key,pair) in assets) {
            assertEquals(pair.second,MessageDigest.getInstance("SHA-256").digest(context.assets.open(pair.first).use{it.readBytes()}).joinToString(""){"%02x".format(it)})
            compose.onAllNodesWithTag("tools-legacy-photo-$key",useUnmergedTree=true).assertCountEquals(1)
        }
        val cards=linkedMapOf("field" to field,"gear" to gear)
        val bounds=linkedMapOf<String,Rect>()
        val dockTop=compose.onNode(dock).getBoundsInRoot().top.value
        for((key,card) in cards) {
            val node=compose.onNodeWithTag("tools-legacy-photo-$key",useUnmergedTree=true).assertIsDisplayed()
                .assertHeightIsEqualTo(72.dp)
            assertUnclipped(node,"visible band")
            node.assert(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick).not())
            node.assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription).not())
            val cb=card.getUnclippedBoundsInRoot();val pb=node.getBoundsInRoot()
            assertTrue((pb.right-pb.left).value in ((cb.right-cb.left).value-30f)..((cb.right-cb.left).value-22f))
            assertTrue(pb.bottom.value<=dockTop+1f)
            bounds[key]=node.fetchSemanticsNode().boundsInWindow
        }
        val a=field.getUnclippedBoundsInRoot();val b=gear.getUnclippedBoundsInRoot()
        assertEquals(a.top.value,b.top.value,1f)
        assertEquals((a.right-a.left).value,(b.right-b.left).value,1f)
        assertEquals((a.bottom-a.top).value,(b.bottom-b.top).value,1f)
        compose.waitUntil(20_000){cards.keys.all{key->DikoraAssetBitmapCache.get(DikoraAssetBitmapCache.key(assets.getValue(key).first,384))?.let{!it.isRecycled&&it.width>0&&it.height>0}==true}}
        compose.waitForIdle()
        compose.runOnIdle {
            val view=compose.activity.window.decorView
            check(view.isAttachedToWindow&&view.isLaidOut&&view.width==390&&view.height==844)
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame));val origin=IntArray(2);view.getLocationInWindow(origin)
                fun reference(bitmap:Bitmap,px:Double,py:Double,w:Float,h:Float):Int {
                    val scale=maxOf(w/bitmap.width,h/bitmap.height)
                    val dw=(bitmap.width*scale).roundToInt();val dh=(bitmap.height*scale).roundToInt()
                    val dx=((w.roundToInt()-dw)/2f).roundToInt();val dy=((h.roundToInt()-dh)/2f).roundToInt()
                    val sx=((px-dx)*bitmap.width/dw-.5).coerceIn(0.0,bitmap.width-1.0)
                    val sy=((py-dy)*bitmap.height/dh-.5).coerceIn(0.0,bitmap.height-1.0)
                    val x0=sx.toInt();val y0=sy.toInt();val x1=(x0+1).coerceAtMost(bitmap.width-1);val y1=(y0+1).coerceAtMost(bitmap.height-1)
                    val fx=sx-x0;val fy=sy-y0
                    val a=bitmap.getPixel(x0,y0);val b=bitmap.getPixel(x1,y0);val c=bitmap.getPixel(x0,y1);val d=bitmap.getPixel(x1,y1)
                    fun channel(shift:Int):Int {
                        fun value(pixel:Int)=(pixel shr shift) and 255
                        return ((1-fx)*(1-fy)*value(a)+fx*(1-fy)*value(b)+(1-fx)*fy*value(c)+fx*fy*value(d)).roundToInt().coerceIn(0,255)
                    }
                    return android.graphics.Color.argb(channel(24),channel(16),channel(8),channel(0))
                }
                fun delta(a:Int,b:Int)=listOf(16,8,0).sumOf{shift->abs(((a shr shift) and 255)-((b shr shift) and 255))}
                for((key,pb) in bounds) {
                    val original=requireNotNull(DikoraAssetBitmapCache.get(DikoraAssetBitmapCache.key(assets.getValue(key).first,384)))
                    val wrongKey=if(key=="field")"gear"else"field"
                    val wrong=requireNotNull(DikoraAssetBitmapCache.get(DikoraAssetBitmapCache.key(assets.getValue(wrongKey).first,384)))
                    var matching=0;var flat=0;var wrongAsset=0;val colors=mutableSetOf<Int>()
                    val samples=listOf(.15f,.3f,.45f,.6f,.75f,.9f)
                    for(u in samples)for(v in samples) {
                        val x=(pb.left+pb.width*u-origin[0]).toInt(); val y=(pb.top+pb.height*v-origin[1]).toInt()
                        assertTrue(x in 0 until frame.width&&y in 0 until frame.height)
                        val pixel=frame.getPixel(x,y);assertEquals(255,android.graphics.Color.alpha(pixel));colors.add(pixel)
                        val px=x+origin[0]+.5-pb.left;val py=y+origin[1]+.5-pb.top
                        val expected=reference(original,px,py,pb.width,pb.height);assertEquals(255,android.graphics.Color.alpha(expected))
                        if(delta(pixel,expected)<=80)matching++
                        if(delta(pixel,android.graphics.Color.WHITE)<=80)flat++
                        if(delta(pixel,reference(wrong,px,py,pb.width,pb.height))<=80)wrongAsset++
                    }
                    assertTrue("Actual opaque authored band",matching>=29&&colors.size>=12)
                    assertTrue("Flat and wrong source rejected",flat<29&&wrongAsset<29)
                    println("LEGACY_V2_ROOT_CAPTURE_PHOTO palette=$slug route=$key samples=36 matching=$matching colors=${colors.size} flat=$flat wrongAsset=$wrongAsset")
                }
                val directory=File(requireNotNull(System.getProperty("dalveter.previewDir")))
                val allowed=setOf("taiga","marble","aurora","graphite","wood","lake","stone").map{"legacy-v2-tools-$it-guest.png"}.toSet()
                val filename="legacy-v2-tools-$slug-guest.png"
                assertTrue(filename in allowed&&directory.isDirectory&&!Files.isSymbolicLink(directory.toPath()))
                val previous=requireNotNull(directory.listFiles())
                assertTrue(previous.all{it.isFile&&!Files.isSymbolicLink(it.toPath())&&it.name in allowed}&&previous.none{it.name==filename})
                assertEquals(160,view.resources.displayMetrics.densityDpi)
                val screenColors=mutableSetOf<Int>()
                for(y in 0 until frame.height step 7)for(x in 0 until frame.width step 7) {
                    val pixel=frame.getPixel(x,y);assertEquals(255,android.graphics.Color.alpha(pixel));screenColors.add(pixel)
                }
                assertTrue(screenColors.size>=8)
                val file=File(directory,filename)
                Files.newOutputStream(file.toPath(),StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)
                    .use{check(frame.compress(Bitmap.CompressFormat.PNG,100,it))}
                assertEquals(previous.map{it.name}.toSet()+filename,directory.listFiles()?.map{it.name}?.toSet())
                println("LEGACY_V2_ROOT_CAPTURE_FRAME palette=$slug width=390 height=844 sameVerifiedFrame=1 photoProofs=2 rejectedNegatives=4 captionChecked=1 dockSelected=1 scrollPair=1 colors=${screenColors.size} synthetic=1 physical=0")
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
        val V2_CASE_BITS=listOf("11001")
    }
}
