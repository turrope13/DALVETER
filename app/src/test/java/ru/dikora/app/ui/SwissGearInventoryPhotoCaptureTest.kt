package ru.dikora.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import java.security.MessageDigest
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache
import android.Manifest
import android.content.pm.PackageManager
import org.robolectric.Shadows.shadowOf
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.semantics.getOrNull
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
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearSnapshot
import ru.dikora.app.data.gear.SharedPreferencesGearStorage
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage

/** Strict actual Swiss Gear inventory decoration; preserve all accepted tab
 * semantics, truth, real controls and privacy before terminal visual demand. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwissGearInventoryPhotoCaptureTest {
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

    @Test fun captureGearInventoryPhotoNormal390() = render("normal",390,1f)

    private fun render(slug:String,expectedWidth:Int,expectedFont:Float) {
        val label="Выезд"; val caseBits="11101"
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
            "dikora_planner_trip_links", "dikora_journal_preferences", "dikora_journal_gear", "dikora_gear", "dikora_gear_maintenance", "dikora_place_visits",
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
            for(directory in listOf("gear_photos","community_media","journal_photos","places/photos","weather/photos")) {
                val media=File(context.filesDir,directory)
                assertTrue("No synthetic media files",!media.exists() || (media.isDirectory && !Files.isSymbolicLink(media.toPath()) && media.list()?.isEmpty()==true))
            }
            val gear=SharedPreferencesGearStorage(context).load()
            assertTrue("Only genuine empty inventory and built-in kits",gear is GearLoadResult.Success &&
                gear.snapshot.items.isEmpty() && gear.snapshot.kits==GearSnapshot.DEFAULT_KITS)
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
            val hubTag="dalveter-hub-outing"
            await(bottomTab(label), deadline).assertIsDisplayed().assertHasClickAction().performTouchInput { click(center) }
            await(bottomTab(label), deadline).assertIsSelected()
            await(hasTestTag(hubTag),deadline).assertIsDisplayed()
            await(hasTestTag("$hubTag-swiss"),deadline).assertIsDisplayed()
            compose.onNodeWithTag("dv_nav_glass_surface").assertDoesNotExist()
            compose.waitForIdle()
            fun deadline()=System.nanoTime()+TimeUnit.SECONDS.toNanos(60)
            listOf("Главная","Карта","Выезд","Инструменты","Ещё").forEach { tabName ->
                await(bottomTab(tabName),deadline()).assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            }
            val segment=await(hasTestTag("dalveter-outing-segment-active") and hasClickAction(),deadline())
                .performScrollTo().assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp)
            segment.performTouchInput{click(center)}
            segment.assertIsSelected()
            val route=await(button and hasText("Снаряжение") and hasClickAction() and hasAnyAncestor(hasTestTag(hubTag)),deadline())
                .performScrollTo().assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            assertUnclipped(route,"real Gear route")
            completeText(hubTag,"Снаряжение")
            assertReadyGuest()
            route.performTouchInput{click(center)}
            compose.onNodeWithTag(hubTag).assertDoesNotExist()
            await(hasText("Снаряжение"),deadline()).assertIsDisplayed()
            val back=await(hasContentDescription("Назад") and hasClickAction(),deadline()).assertIsDisplayed().assertIsEnabled()
                .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            val kitCount=GearSnapshot.DEFAULT_KITS.size
            assertTrue(kitCount>0)
            val inventoryLabel="Инвентарь · 0"
            val kitsLabel="Комплекты · $kitCount"
            val inventoryTag="dv_gear_inventory";val kitsTag="dv_gear_kits"
            fun control(tag:String)=await(hasTestTag(tag) and hasClickAction(),deadline()).assertIsEnabled()
            fun reveal(node:SemanticsNodeInteraction):SemanticsNodeInteraction {
                if(slug=="large")node.performScrollTo()
                return node.assertIsDisplayed()
            }
            fun showText(label:String):SemanticsNodeInteraction {
                val node=await(hasText(label),deadline())
                node.performScrollTo().assertIsDisplayed()
                assertUnclipped(node,"truthful Gear text")
                return node
            }
            val observed=linkedSetOf<String>()
            val semanticStates=linkedMapOf<String,Boolean>()
            fun roleName(node:SemanticsNodeInteraction):String {
                val role=node.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role)
                return when(role) {
                    null -> "none"
                    Role.Tab -> "tab"
                    Role.Button -> "button"
                    Role.Checkbox -> "checkbox"
                    Role.Switch -> "switch"
                    Role.RadioButton -> "radio"
                    else -> "other"
                }
            }
            fun checkMode(state:String) {
                val inventory=reveal(control(inventoryTag));val kits=reveal(control(kitsTag))
                inventory.assertIsDisplayed();kits.assertIsDisplayed()
                listOf(inventory,kits).forEach {
                    it.assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
                    assertUnclipped(it,"actual catalogue control")
                }
                if(state=="kits"){inventory.assertIsNotSelected();kits.assertIsSelected()}
                else {inventory.assertIsSelected();kits.assertIsNotSelected()}
                val count=compose.onAllNodes(hasTestTag(inventoryTag) or hasTestTag(kitsTag)).fetchSemanticsNodes()
                assertEquals(2,count.size)
                assertEquals(1,count.count{it.config.getOrNull(SemanticsProperties.Selected)==true})
                completeModeText(inventoryTag,inventoryLabel);completeModeText(kitsTag,kitsLabel)
                val a=inventory.getBoundsInRoot();val b=kits.getBoundsInRoot()
                val inline=b.left.value>=a.right.value-1f
                val stacked=b.top.value>=a.bottom.value-1f
                assertTrue(inline||stacked)
                val aw=(a.right-a.left).value.roundToInt();val ah=(a.bottom-a.top).value.roundToInt()
                val bw=(b.right-b.left).value.roundToInt();val bh=(b.bottom-b.top).value.roundToInt()
                val gap=if(inline)(b.left-a.right).value.roundToInt() else (b.top-a.bottom).value.roundToInt()
                val group=SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup)
                val shared=compose.onAllNodes(group and hasAnyDescendant(hasTestTag(inventoryTag)) and
                    hasAnyDescendant(hasTestTag(kitsTag)),useUnmergedTree=true).fetchSemanticsNodes().size
                assertTrue(shared in 0..1)
                assertTrue(observed.add(state))
                val correct=inventory.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role)==Role.Tab &&
                    kits.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role)==Role.Tab && shared==1
                assertTrue(semanticStates.put(state,correct)==null)
                println("GEAR_CATALOG_DIAG_MODE case=$slug state=$state layout=${if(inline)"inline" else "stacked"} inventoryRole=${roleName(inventory)} kitsRole=${roleName(kits)} sharedGroup=$shared inventoryLeftDp=${a.left.value.roundToInt()} inventoryWidthDp=$aw inventoryHeightDp=$ah kitsLeftDp=${b.left.value.roundToInt()} kitsWidthDp=$bw kitsHeightDp=$bh gapDp=$gap selectedOne=1 labels=2 fullVisible=1")
            }
            showText("Позиций: 0 · Единиц: 0")
            showText("Требуют ремонта: 0 · Изношены: 0")
            showText("По сохранённым данным, не проверка исправности.")
            assertReadyGuest()
            checkMode("inventory")
            reveal(control(kitsTag)).performTouchInput{click(center)}
            showText("Готовность комплектов")
            showText("По записям инвентаря. Перед выездом проверь вещи вручную.")
            checkMode("kits")
            // Inventory-only image must never leak to the kit panel.
            compose.onAllNodesWithTag("gear-swiss-inventory-photo",useUnmergedTree=true).assertCountEquals(0)
            compose.onAllNodesWithTag("gear-swiss-inventory-photo-caption",useUnmergedTree=true).assertCountEquals(0)
            assertReadyGuest()
            reveal(control(inventoryTag)).performTouchInput{click(center)}
            showText("Позиций: 0 · Единиц: 0")
            showText("Требуют ремонта: 0 · Изношены: 0")
            val metrics=listOf("gear-inventory-metric-total","gear-inventory-metric-attention").map { tag ->
                val node=compose.onNodeWithTag(tag,useUnmergedTree=true).performScrollTo().assertIsDisplayed()
                assertUnclipped(node,"real inventory metric")
                node.getBoundsInRoot()
            }
            val left=metrics.minOf{it.left.value};val right=metrics.maxOf{it.right.value}
            assertTrue(right-left>=48f)
            showText("По сохранённым данным, не проверка исправности.")
            val authored=verifyInventoryPhoto(context,slug,left,right)
            // Reach genuine search and fixed add without focusing, typing, filtering
            // or activating any create action. Data/privacy guards remain unchanged.
            val search=await(hasText("Название, бренд, модель, описание или заметки") and SemanticsMatcher.keyIsDefined(SemanticsActions.SetText),deadline())
                .performScrollTo().assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            assertUnclipped(search,"actual inventory search")
            assertEquals("",search.fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text)
            val add=await(hasTestTag("dv_gear_add") and hasClickAction(),deadline())
                .assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            assertUnclipped(add,"actual add CTA")
            completeModeText("dv_gear_add","Добавить предмет")
            println("GEAR_INVENTORY_PHOTO_CONTROLS case=$slug search=1 add=1 untouched=1 metrics=2 caution=1")
            checkMode("inventory-return")
            assertReadyGuest()
            back.assertIsDisplayed().performTouchInput{click(center)}
            await(bottomTab(label),deadline()).assertIsSelected()
            await(hasTestTag(hubTag),deadline()).assertIsDisplayed()
            compose.onNodeWithTag(inventoryTag).assertDoesNotExist()
            compose.onNodeWithTag(kitsTag).assertDoesNotExist()
            assertReadyGuest()
            assertEquals(setOf("inventory","kits","inventory-return"),observed)
            println("GEAR_CATALOG_DIAG_ROUTE case=$slug actualInventory=1 actualKits=1 actualInventoryReturn=1 actualBack=1 items=0 builtinKits=$kitCount noMutations=1 mapOpened=0 synthetic=1")
            assertEquals(observed,semanticStates.keys)
            val valid=semanticStates.values.count{it}
            println("GEAR_CATALOG_ROLE_TERMINAL case=$slug valid=$valid expected=3 actualBack=1 noMutations=1")
            assertEquals("GEAR_CATALOG_ROLE_REQUIRED case=$slug valid=$valid expected=3",3,valid)
            if(slug=="normal") {
                println("GEAR_INVENTORY_PHOTO_TERMINAL case=normal present=${authored.first} caption=${authored.second} expected=1")
                assertEquals("GEAR_INVENTORY_PHOTO_REQUIRED present=${authored.first} expected=1",1,authored.first)
                assertEquals(1,authored.second)
            } else {
                assertEquals(0,authored.first);assertEquals(0,authored.second)
                println("GEAR_INVENTORY_PHOTO_FALLBACK case=large bands=0 caption=0 metrics=2 search=1 add=1 actualBack=1")
            }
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

    private fun verifyInventoryPhoto(context:Context,slug:String,laneLeft:Float,laneRight:Float):Pair<Int,Int> {
        val path="images/dalveter/themes-v2/wood.webp"
        val wrongPath="images/dalveter/themes-v2/taiga.webp"
        fun sha(asset:String)=MessageDigest.getInstance("SHA-256").digest(context.assets.open(asset).use{it.readBytes()}).joinToString(""){"%02x".format(it)}
        assertEquals("55ee63d5daa167473af3a4ef430747b515569323321aff358409006e6822189a",sha(path))
        assertEquals("6fd18749cdd1153ca7a4ed63e51b6602bcacd222db904a4e9f22c90b39beac17",sha(wrongPath))
        val photoTag="gear-swiss-inventory-photo";val captionTag="gear-swiss-inventory-photo-caption"
        val present=compose.onAllNodesWithTag(photoTag,useUnmergedTree=true).fetchSemanticsNodes().size
        val captions=compose.onAllNodesWithTag(captionTag,useUnmergedTree=true).fetchSemanticsNodes().size
        assertTrue(present in 0..1&&captions in 0..1)
        if(slug=="large"||present==0) return present to captions
        assertEquals(1,captions)
        val cap=compose.onNodeWithTag(captionTag,useUnmergedTree=true).performScrollTo().assertIsDisplayed()
            .assertTextEquals("Иллюстрация · не фото снаряжения").assertHasNoClickAction()
        val band=compose.onNodeWithTag(photoTag,useUnmergedTree=true).performScrollTo().assertIsDisplayed()
            .assertHeightIsEqualTo(88.dp).assertHasNoClickAction()
        band.assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription).not())
        band.assert(hasAnyAncestor(button).not())
        assertUnclipped(cap,"decorative caption");assertUnclipped(band,"independent artwork band")
        val layout=mutableListOf<TextLayoutResult>()
        cap.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(layout))}
        val text=layout.single()
        assertEquals("Иллюстрация · не фото снаряжения",text.layoutInput.text.text)
        assertEquals(text.layoutInput.text.length,text.getLineEnd(text.lineCount-1,visibleEnd=true))
        assertFalse(text.didOverflowHeight || text.multiParagraph.didExceedMaxLines || (0 until text.lineCount).any(text::isLineEllipsized))
        val captionBounds=cap.fetchSemanticsNode().boundsInWindow
        for(line in 0 until text.lineCount) assertTrue(text.getLineLeft(line)>=-1f && text.getLineRight(line)<=captionBounds.width+1f &&
            text.getLineTop(line)>=-1f && text.getLineBottom(line)<=captionBounds.height+1f)
        val caution=compose.onNode(hasText("По сохранённым данным, не проверка исправности."),useUnmergedTree=true).assertIsDisplayed()
        assertUnclipped(caution,"unchanged truthful caution")
        val c=cap.getBoundsInRoot();val b=band.getBoundsInRoot();val t=caution.getBoundsInRoot()
        assertTrue(t.bottom.value<=c.top.value+1f && c.bottom.value<=b.top.value+1f)
        assertEquals(laneLeft,b.left.value,1f);assertEquals(laneRight,b.right.value,1f)
        val add=compose.onNodeWithTag("dv_gear_add").assertIsDisplayed().assertIsEnabled().assertHasClickAction()
        assertUnclipped(add,"unchanged primary action")
        assertTrue(b.bottom.value<=add.getBoundsInRoot().top.value+1f)
        // Same viewport: both fixed Swiss tabs remain actual full visible controls.
        val inv=compose.onNodeWithTag("dv_gear_inventory").assertIsDisplayed().assertIsEnabled().assertIsSelected().assert(tab)
        val kits=compose.onNodeWithTag("dv_gear_kits").assertIsDisplayed().assertIsEnabled().assertIsNotSelected().assert(tab)
        for(node in listOf(inv,kits)) {
            node.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).assertHasClickAction()
            assertUnclipped(node,"captured complete catalogue tab")
        }
        completeModeText("dv_gear_inventory","Инвентарь · 0")
        completeModeText("dv_gear_kits","Комплекты · ${GearSnapshot.DEFAULT_KITS.size}")
        val photo=band.fetchSemanticsNode().boundsInWindow
        compose.waitUntil(20_000){DikoraAssetBitmapCache.get(DikoraAssetBitmapCache.key(path,384))?.let{!it.isRecycled&&it.width>0&&it.height>0}==true}
        val wrongBitmap=requireNotNull(context.assets.open(wrongPath).use{android.graphics.BitmapFactory.decodeStream(it)})
        try {
            assertEquals(384,wrongBitmap.width);assertEquals(384,wrongBitmap.height)
            compose.waitForIdle()
            compose.runOnIdle {
                val original=requireNotNull(DikoraAssetBitmapCache.get(DikoraAssetBitmapCache.key(path,384)))
                assertEquals(384,original.width);assertEquals(384,original.height)
                val view=compose.activity.window.decorView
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
                    var matching=0;var flat=0;var wrongAsset=0;val colors=mutableSetOf<Int>()
                    for(u in listOf(.15f,.3f,.45f,.6f,.75f,.9f))for(v in listOf(.15f,.3f,.45f,.6f,.75f,.9f)) {
                        val x=(photo.left+photo.width*u-origin[0]).toInt();val y=(photo.top+photo.height*v-origin[1]).toInt()
                        assertTrue(x in 0 until frame.width&&y in 0 until frame.height)
                        val pixel=frame.getPixel(x,y);assertEquals(255,android.graphics.Color.alpha(pixel));colors.add(pixel)
                        val px=x+origin[0]+.5-photo.left;val py=y+origin[1]+.5-photo.top
                        if(delta(pixel,reference(original,px,py,photo.width,photo.height))<=80)matching++
                        if(delta(pixel,android.graphics.Color.WHITE)<=80)flat++
                        if(delta(pixel,reference(wrongBitmap,px,py,photo.width,photo.height))<=80)wrongAsset++
                    }
                    assertTrue("Correct opaque commissioned artwork",matching>=29&&colors.size>=12)
                    assertTrue("Reject flat and wrong source",flat<29&&wrongAsset<29)
                    println("GEAR_INVENTORY_PHOTO_NATIVE case=normal samples=36 matching=$matching colors=${colors.size} flat=$flat wrongAsset=$wrongAsset caption=1 passive=1 geometry=1")
                    // Write the exact same native bitmap that just passed every crop sample.
                    check(view.isAttachedToWindow&&view.isLaidOut&&frame.width==390&&frame.height==844)
                    assertEquals(160,view.resources.displayMetrics.densityDpi)
                    val directory=File(requireNotNull(System.getProperty("dalveter.previewDir")))
                    assertTrue(directory.isDirectory&&!Files.isSymbolicLink(directory.toPath())&&directory.listFiles()?.isEmpty()==true)
                    val screenColors=mutableSetOf<Int>()
                    for(y in 0 until frame.height step 7)for(x in 0 until frame.width step 7) {
                        val pixel=frame.getPixel(x,y);assertEquals(255,android.graphics.Color.alpha(pixel));screenColors.add(pixel)
                    }
                    assertTrue(screenColors.size>=8)
                    val filename="gear-inventory-photo-normal-guest.png"
                    Files.newOutputStream(File(directory,filename).toPath(),StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)
                        .use{check(frame.compress(Bitmap.CompressFormat.PNG,100,it))}
                    assertEquals(setOf(filename),directory.listFiles()?.map{it.name}?.toSet())
                    println("GEAR_INVENTORY_CAPTURE_FRAME case=normal width=390 height=844 photo=1 caption=1 caution=1 add=1 fullTabs=2 inventorySelected=1 colors=${screenColors.size} synthetic=1 physical=0")
                } finally {frame.recycle()}
            }
        } finally {wrongBitmap.recycle()}
        return present to captions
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


    private fun completeModeText(tag:String,label:String) {
        val text=compose.onNode(hasText(label) and hasAnyAncestor(hasTestTag(tag)) and
            SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true).assertIsDisplayed()
        assertUnclipped(text,label)
        val result=mutableListOf<TextLayoutResult>()
        text.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(result))}
        val l=result.single();val bounds=text.fetchSemanticsNode().boundsInWindow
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
        val V2_CASE_BITS=listOf("11101")
    }
}
