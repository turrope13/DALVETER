package ru.dikora.app.ui

import android.app.Application
import ru.dikora.app.data.weather.WeatherRepository
import ru.dikora.app.data.weather.WeatherPhotoStore
import ru.dikora.app.data.weather.SharedPreferencesWeatherStorage
import ru.dikora.app.data.safety.SharedPreferencesSafetyStorage
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.planner.PlannerTripLinksStore
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.PlannerGearPreparationStore
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgePersonalStorage
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.KnowledgeWriteResult
import ru.dikora.app.data.knowledge.KnowledgeCatalogLoadResult
import ru.dikora.app.data.knowledge.KnowledgeCatalog
import ru.dikora.app.data.knowledge.KnowledgeCatalogStorage
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import ru.dikora.app.data.knowledge.KnowledgeCategory
import ru.dikora.app.data.knowledge.KnowledgeArticle
import ru.dikora.app.data.knowledge.KnowledgeCatalogProvider
import ru.dikora.app.data.journal.SharedPreferencesJournalGearStorage
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.data.journal.JournalGearRepository
import ru.dikora.app.data.journal.InternalJournalPhotoStore
import ru.dikora.app.data.gear.SharedPreferencesGearStorage
import ru.dikora.app.data.gear.InternalGearPhotoStorage
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.gear.GearMaintenanceStore
import ru.dikora.app.data.community.SharedPreferencesCommunityStorage
import ru.dikora.app.data.community.CommunityRepository
import ru.dikora.app.data.community.CommunityPhotoStore
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.LocalPlaceRepository
import ru.dikora.app.data.InternalPlacePhotoStorage
import ru.dikora.app.ui.screens.formatAssistantText
import ru.dikora.app.data.ai.*
import android.content.SharedPreferences
import android.Manifest
import android.content.pm.PackageManager
import org.robolectric.Shadows.shadowOf
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.roundToInt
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
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage

/** Actual default guest root and actual persisted AI history. Synthetic only, no screenshot/physical/model claim. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AiSyntheticPilotAttributionRootUiTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()
    private var ownedJournal: FreshJournalFixture? = null
    private var ownedAi: SharedPreferences? = null
    private var ownedAiContext: Context? = null
    private var diagnosticCase = "unset"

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
                        try { releaseOwnedAi() } finally { releaseOwnedJournal() }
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


    private val onlineEvidence="Онлайн-пилот DALVETER · ответ удалённой модели; факты не проверены."
    private val offlineEvidence="Онлайн-пилот недоступен · офлайн-ответ DALVETER."
    private val onlineLabel="Тестовый онлайн-пилот · факты не проверены"
    private val offlineLabel="Офлайн-ответ DALVETER · пилот недоступен"
    private val question="Сколько будет 12 плюс 7?"
    private val remoteAnswer="Синтетический ответ 19"
    private val layout=SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
    private val messageList=SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex)
    private class FakeTransport(private val outcome:AiOnlinePilotOutcome):AiOnlinePilotTransport {
        val questions=mutableListOf<String>()
        override suspend fun ask(question:String):AiOnlinePilotOutcome { questions.add(question);return outcome }
    }
    private data class History(val raw:String,val snapshot:AiSnapshot,val fake:FakeTransport)

    @Test fun actualRemoteRootNormal()=render("remoteNormal",true,390,844,1f)
    @Test fun actualFallbackRootNormal()=render("fallbackNormal",false,390,844,1f)
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun actualRemoteRootLarge()=render("remoteLarge",true,320,760,2f)
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun actualFallbackRootLarge()=render("fallbackLarge",false,320,760,2f)

    private fun createHistory(context:Context,prefs:SharedPreferences,remote:Boolean):History=runBlocking {
        val fake=FakeTransport(if(remote)AiOnlinePilotOutcome.Answer("$remoteAnswer пароль: syntheticOutputSecret") else AiOnlinePilotOutcome.Unavailable)
        val writer=buildRepository(context,SharedPreferencesAiStorage(prefs),fake)
        assertTrue(writer.updateProviderMode(AiProviderMode.AUTO) is AiWriteResult.Saved)
        assertTrue(writer.updateCloudSettings("",true) is AiWriteResult.Saved)
        val id=(writer.createConversation() as AiWriteResult.Saved).snapshot.conversations.single().id
        val written=(writer.ask(id,"/онлайн согласен $question пароль: syntheticInputSecret",AiMode.LOCAL) as AiWriteResult.Saved).snapshot
        val pair=written.conversations.single().messages
        assertEquals(2,pair.size);assertEquals(AiMessageRole.USER,pair.first().role);assertEquals(AiMessageRole.ASSISTANT,pair.last().role)
        assertEquals("$question пароль: [скрыто]",pair.first().text);assertEquals(listOf(pair.first().text),fake.questions)
        val answer=pair.last()
        assertTrue(answer.sources.isEmpty());assertNull(answer.actionDraft)
        if(remote){assertEquals(onlineEvidence,answer.evidenceSummary);assertEquals("$remoteAnswer пароль: [скрыто]",answer.text)}
        else {assertTrue(answer.evidenceSummary.startsWith(offlineEvidence+" "));assertFalse(answer.text.contains(remoteAnswer));assertTrue(answer.text.isNotBlank())}
        val reopen=buildRepository(context,SharedPreferencesAiStorage(context),null)
        assertEquals(written,(reopen.load() as AiLoadResult.Success).snapshot)
        assertTrue(reopen.updateCloudSettings("",false) is AiWriteResult.Saved)
        val finalReader=buildRepository(context,SharedPreferencesAiStorage(context),null)
        assertNull(finalReader.localLlmProvider)
        val revoked=(finalReader.load() as AiLoadResult.Success).snapshot
        assertFalse(revoked.preferences.isCloudConsentGranted);assertTrue(revoked.preferences.userCloudApiKey.isEmpty())
        assertEquals(pair,revoked.conversations.single().messages)
        val before=prefs.getString(SharedPreferencesAiStorage.SNAPSHOT_KEY,null)
        assertTrue(finalReader.ask(id,"/онлайн согласен $question",AiMode.LOCAL) is AiWriteResult.Failure)
        assertEquals(before,prefs.getString(SharedPreferencesAiStorage.SNAPSHOT_KEY,null))
        // Original local guidance control generated through actual ordinary repository, not a seeded message.
        val ordinary=(finalReader.ask(id,"Можно ли есть неизвестный гриб?",AiMode.LOCAL) as AiWriteResult.Saved).snapshot
        val all=ordinary.conversations.single().messages
        assertEquals(4,all.size);assertEquals(pair,all.take(2))
        assertTrue(all.last().evidenceSummary.startsWith("Офлайн-справка DALVETER."));assertTrue(all.last().text.contains("Я не могу определить съедобность"))
        val snapshot=(SharedPreferencesAiStorage(context).load() as AiLoadResult.Success).snapshot
        assertEquals(ordinary,snapshot)
        val raw=requireNotNull(prefs.getString(SharedPreferencesAiStorage.SNAPSHOT_KEY,null))
        assertEquals(setOf(SharedPreferencesAiStorage.SNAPSHOT_KEY),prefs.all.keys)
        assertFalse(raw.contains("syntheticInputSecret")||raw.contains("syntheticOutputSecret"))
        val doc=org.json.JSONObject(raw);assertEquals(1,doc.getInt("schemaVersion"))
        assertEquals("",doc.getJSONObject("preferences").getString("userCloudApiKey"))
        val encoded=doc.getJSONArray("conversations").getJSONObject(0).getJSONArray("messages")
        assertEquals(4,encoded.length());assertEquals(answer.evidenceSummary,encoded.getJSONObject(1).getString("evidenceSummary"))
        assertEquals(answer.text,encoded.getJSONObject(1).getString("text"));assertEquals(1,fake.questions.size)
        History(raw,snapshot,fake)
    }

    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun actualCompactControlsReachability()=renderCompactControls()

    private fun renderCompactControls() {
        val case="controlsLarge";val remote=false;val widthExpected=320;val heightExpected=760;val fontExpected=2f
        diagnosticCase=case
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
            val appRoot=context.dataDir.canonicalFile
            val sandbox=RuntimeEnvironment.getTempDirectory().basePath.toFile().canonicalFile
            val aiFile=File(appRoot,"shared_prefs/"+SharedPreferencesAiStorage.PREFERENCES_NAME+".xml")
            assertTrue(contained(sandbox,appRoot)&&ordinaryCanonicalPath(aiFile)&&contained(appRoot,aiFile.canonicalFile))
            assertTrue(Files.notExists(aiFile.toPath(),LinkOption.NOFOLLOW_LINKS)&&Files.notExists(File(aiFile.path+".bak").toPath(),LinkOption.NOFOLLOW_LINKS))
            val aiPrefs=context.getSharedPreferences(SharedPreferencesAiStorage.PREFERENCES_NAME,Context.MODE_PRIVATE)
            assertTrue(aiPrefs.all.isEmpty())
            ownedAi=aiPrefs
            ownedAiContext=context
            val fixture=createHistory(context,aiPrefs,remote)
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
                assertEquals(widthExpected, width); assertEquals(heightExpected, height)
                assertEquals(1f, density, 0f); assertEquals(fontExpected, font, 0f)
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


            val hubTag="dalveter-hub-tools"
            fun routeDeadline()=System.nanoTime()+TimeUnit.SECONDS.toNanos(60)
            fun historyUnchanged() {
                assertEquals(fixture.raw,aiPrefs.getString(SharedPreferencesAiStorage.SNAPSHOT_KEY,null))
                assertEquals(fixture.snapshot,(SharedPreferencesAiStorage(context).load() as AiLoadResult.Success).snapshot)
                assertFalse(fixture.snapshot.preferences.isCloudConsentGranted)
                assertFalse(fixture.snapshot.preferences.usePersonalData)
                assertEquals(1,fixture.fake.questions.size)
                assertReadyGuest()
            }
            await(bottomTab(label),routeDeadline()).assertIsDisplayed().assertHasClickAction().performTouchInput{click(center)}
            await(bottomTab(label),routeDeadline()).assertIsSelected()
            await(hasTestTag(hubTag),routeDeadline()).assertIsDisplayed()
            await(hasTestTag("$hubTag-search") and hasSetTextAction(),routeDeadline()).performScrollTo().assertIsDisplayed().performTextInput("Локальный помощник")
            await(button and hasText("Локальный помощник") and hasClickAction() and hasAnyAncestor(hasTestTag(hubTag)),routeDeadline())
                .performScrollTo().assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performTouchInput{click(center)}
            await(hasTestTag("dv_ai_question"),routeDeadline()).assertExists()
            historyUnchanged()
            println("AI_PILOT_COMPACT_CONTROLS_READY root=1 width=320 font=200 codec=1 revoked=1 noWrites=1")
            var stage="header";var target:SemanticsMatcher?=null;var unmerged=false;var phase="lookup"
            var witnesses=0
            var menuOpens=0;var menuControlWitnesses=0;var controlsViewportId:Int?=null
            fun begin(scope:String,matcher:SemanticsMatcher,tree:Boolean=false):SemanticsNodeInteraction {
                stage=scope;target=matcher;unmerged=tree;phase="lookup"
                return compose.onNode(matcher,useUnmergedTree=tree)
            }
            fun visible(node:SemanticsNodeInteraction,scroll:Boolean=true) {
                if(scroll){
                    phase="scroll"
                    val semantics=node.fetchSemanticsNode()
                    // The approved chat-first UI moves controls into a real modal vertical viewport.
                    // Require the actual scroll ancestor, not a synthetic label or an offscreen toolbar.
                    val menuAction=stage in setOf("guide","new","history","access","provider","privacy","footer") || stage.startsWith("mode_") || stage.startsWith("prompt_")
                    if(menuAction) {
                        var vertical=semantics.parent
                        while(vertical!=null&&!vertical.config.contains(SemanticsActions.ScrollBy))vertical=vertical.parent
                        val viewport=requireNotNull(vertical)
                        check(viewport.config.contains(SemanticsProperties.VerticalScrollAxisRange))
                        controlsViewportId=viewport.id
                        menuControlWitnesses++
                    }
                    // Use real existing ScrollBy ancestor only; a pinned control must already be displayed.
                    var ancestor=semantics.parent
                    var canScroll=false
                    while(ancestor!=null) {
                        if(ancestor.config.contains(SemanticsActions.ScrollBy)){canScroll=true;break}
                        ancestor=ancestor.parent
                    }
                    if(canScroll)node.performScrollTo()
                }
                phase="display";node.assertIsDisplayed()
                phase="bounds";assertUnclipped(node,stage)
            }
            fun hit(node:SemanticsNodeInteraction) {
                phase="role";node.assertHasClickAction()
                phase="width";node.assertWidthIsAtLeast(48.dp)
                phase="height";node.assertHeightIsAtLeast(48.dp)
            }
            fun read(scope:String,value:String,scroll:Boolean=true) {
                val n=begin(scope,hasText(value) and layout,true)
                visible(n,scroll=scroll)
                phase="layout";val r=mutableListOf<TextLayoutResult>()
                n.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(r))}
                val l=r.single();val bounds=n.fetchSemanticsNode().boundsInWindow
                phase="text";assertEquals(value,l.layoutInput.text.text)
                assertEquals(value.length,l.getLineEnd(l.lineCount-1,visibleEnd=true))
                assertFalse(l.didOverflowHeight||l.multiParagraph.didExceedMaxLines||(0 until l.lineCount).any(l::isLineEllipsized))
                for(line in 0 until l.lineCount) assertTrue(l.getLineLeft(line)>=-1f&&l.getLineRight(line)<=bounds.width+1f&&l.getLineTop(line)>=-1f&&l.getLineBottom(line)<=bounds.height+1f)
                phase="glyph";value.forEachIndexed{index,c->if(!c.isWhitespace()){
                    val g=l.getBoundingBox(index);assertTrue(g.left>=-1f&&g.right<=bounds.width+1f&&g.top>=-1f&&g.bottom<=bounds.height+1f)
                }}
                witnesses++
            }
            fun action(scope:String,tag:String,caption:String,open:Boolean=false) {
                val n=begin(scope,hasTestTag(tag) and hasText(caption) and hasAnyAncestor(isDialog()))
                visible(n);hit(n);phase="enabled";n.assertIsEnabled();witnesses++
                if(open){phase="open";n.performClick()}
            }
            fun openMenu() {
                val menu=begin("menu",hasTestTag("dv_ai_chat_menu") and hasContentDescription("Настройки помощника"))
                visible(menu,scroll=false);hit(menu);phase="enabled";menu.assertIsEnabled();menu.performClick()
                read("menu_title","Настройки помощника",scroll=false)
                menuOpens++;historyUnchanged()
            }
            try {
                read("header","Помощник",scroll=false)
                val back=begin("back",hasContentDescription("Назад"));visible(back,scroll=false);hit(back);witnesses++
                openMenu()
                action("guide","dv_ai_guide","Офлайн-справка")
                action("new","dv_ai_new","Новый диалог")
                action("history","dv_ai_history","История (1)",open=true)
                read("history_dialog","История диалогов · только устройство",scroll=false)
                val closeHistory=begin("history_close",hasText("Готово") and hasClickAction());visible(closeHistory,scroll=false);phase="close";closeHistory.performClick()
                historyUnchanged()
                openMenu()
                read("privacy","Личные данные выключены · доступен справочник")
                action("access","dv_ai_access","Приватность",open=true)
                read("access_dialog","AI · приватность и доступ",scroll=false)
                val master=begin("personal_access",hasText("Разрешить анализ личных данных") and SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.Switch))
                visible(master);hit(master);phase="off";master.assertIsOff();witnesses++
                val cancelAccess=begin("access_cancel",hasText("Отмена") and hasClickAction());visible(cancelAccess,scroll=false);phase="close";cancelAccess.performClick()
                historyUnchanged()
                openMenu()
                action("provider","dv_ai_provider","Дополнительно: другие подключения",open=true)
                read("provider_dialog","AI · Провайдеры и модели",scroll=false)
                val consentCopy="Я согласен на передачу текста вопросов в облако после фильтрации. Не вводи личные данные."
                read("consent_label",consentCopy)
                val consentLabel=compose.onNode(hasText(consentCopy) and layout,useUnmergedTree=true).fetchSemanticsNode()
                val consentParentId=requireNotNull(consentLabel.parent).id
                val consentScope=hasAnyAncestor(SemanticsMatcher("actual consent text parent") { it.id==consentParentId })
                val consent=begin("consent_off",SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.Checkbox) and consentScope,tree=true)
                visible(consent);phase="off";consent.assertIsOff();witnesses++
                val cancelProvider=begin("provider_cancel",hasText("Отмена") and hasClickAction());visible(cancelProvider,scroll=false);phase="close";cancelProvider.performClick()
                historyUnchanged()
                openMenu()
                for((index,mode) in AiMode.entries.withIndex()) {
                    val n=begin("mode_$index",hasText(mode.label) and hasClickAction() and hasAnyAncestor(isDialog()))
                    visible(n);hit(n);phase="enabled";n.assertIsEnabled();witnesses++
                }
                val prompts=listOf(
                    "fishing" to "Как ловить щуку на спиннинг?",
                    "reel" to "Найди катушку до 3000 рублей",
                    "checklist" to "Собрать чеклист снаряжения",
                    "recent_trips" to "Покажи мои последние выезды",
                    "sonar" to "Подбери бюджетный эхолот",
                    "bear" to "Что делать при встрече с медведем?",
                    "fishing_gear" to "Проверь снаряжение к рыбалке")
                for((index,prompt) in prompts.withIndex()) {
                    val n=begin("prompt_$index",hasTestTag("dv_ai_prompt_"+prompt.first) and hasText(prompt.second) and hasAnyAncestor(isDialog()))
                    visible(n);hit(n);phase="enabled";n.assertIsEnabled();witnesses++
                }
                // Empty composer must not turn the moved encyclopedia action into an enabled send.
                val footer=begin("footer",hasTestTag("dv_ai_search_encyclopedia") and hasAnyAncestor(isDialog()))
                visible(footer);footer.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp);phase="disabled";footer.assertIsNotEnabled();witnesses++
                val viewportId=requireNotNull(controlsViewportId)
                val controls=compose.onNode(SemanticsMatcher("actual modal vertical controls viewport") { it.id==viewportId })
                val cf=controls.getUnclippedBoundsInRoot();val cv=controls.getBoundsInRoot()
                fun h(top:androidx.compose.ui.unit.Dp,bottom:androidx.compose.ui.unit.Dp)=(bottom-top).value.roundToInt()
                assertTrue("Actual menu scroll area",h(cf.top,cf.bottom)>0&&h(cv.top,cv.bottom)>0)
                assertEquals(4,menuOpens)
                assertEquals(7+AiMode.entries.size+prompts.size,menuControlWitnesses)
                println("AI_PILOT_COMPACT_MENU_RELOCATED opens=$menuOpens controls=$menuControlWitnesses menuVisibleH="+h(cv.top,cv.bottom))
                val closeMenu=begin("menu_close",hasText("Готово") and hasClickAction() and hasAnyAncestor(isDialog()));visible(closeMenu,scroll=false);hit(closeMenu);phase="close";closeMenu.performClick()
                compose.onNodeWithTag("dv_ai_guide").assertDoesNotExist()
                historyUnchanged()
                val composer=begin("composer",hasTestTag("dv_ai_question") and hasSetTextAction())
                visible(composer,scroll=false);phase="enabled";composer.assertIsEnabled()
                phase="editable";assertEquals("",composer.fetchSemanticsNode().config[SemanticsProperties.EditableText].text);witnesses++
                val send=begin("send",hasTestTag("dv_ai_send"))
                visible(send,scroll=false);phase="disabled";send.assertIsNotEnabled();witnesses++
                listOf("Главная","Карта","Выезд","Инструменты","Ещё").forEachIndexed{index,name->
                    val n=begin("dock_$index",bottomTab(name));visible(n,scroll=false);hit(n);witnesses++
                }
                historyUnchanged()
                println("AI_PILOT_COMPACT_CONTROLS_PASS witnesses=$witnesses noWrites=1 fakeCalls=1")
                // Root history must be a genuine nonzero scrollable area, not replaced by a controls-only screen.
                val history=begin("history_list",messageList);visible(history,scroll=false)
                val hf=history.getUnclippedBoundsInRoot();val hv=history.getBoundsInRoot()
                assertTrue("Actual chat history remains visible",h(hf.top,hf.bottom)>0&&h(hv.top,hv.bottom)>0)
                println("AI_PILOT_COMPACT_LAYOUT_BOUNDS historyFullH="+h(hf.top,hf.bottom)+" historyVisibleH="+h(hv.top,hv.bottom)+" menuOpens=$menuOpens")
                phase="scroll";history.performScrollToIndex(1);compose.waitForIdle()
                completeLabel(offlineLabel,colors.surface)
                val labelNode=compose.onNode(hasText(offlineLabel) and layout,useUnmergedTree=true)
                val lf=labelNode.getUnclippedBoundsInRoot();val lv=labelNode.getBoundsInRoot()
                println("AI_PILOT_COMPACT_LAYOUT_LABEL fullH="+h(lf.top,lf.bottom)+" visibleH="+h(lv.top,lv.bottom))
                // Placement is a separate final assertion: modal controls do not replace the real history.
                phase="placement";assertEquals(4,menuOpens);compose.onNode(isDialog()).assertDoesNotExist()
                historyUnchanged()
                println("AI_PILOT_COMPACT_HISTORY_PASS history=1 labels=1 noWrites=1")
            } catch(failure:Throwable) {
                runCatching {
                    val kind=when {
                        failure.javaClass.simpleName=="ComposeTimeoutException"->"compose_timeout"
                        failure.javaClass.simpleName=="AppNotIdleException"->"app_not_idle"
                        failure is AssertionError->"assertion"
                        failure is IllegalArgumentException->"illegal_argument"
                        failure is IllegalStateException->"illegal_state"
                        else->"other"
                    }
                    println("AI_PILOT_COMPACT_CONTROL_FAILURE stage=$stage phase=$phase kind=$kind witnesses=$witnesses")
                    if(kind!="app_not_idle"&&target!=null){
                        val nodes=compose.onAllNodes(requireNotNull(target),useUnmergedTree=unmerged).fetchSemanticsNodes()
                        val count=nodes.size.coerceAtMost(2)
                        var fw=-1;var fh=-1;var vw=-1;var vh=-1
                        if(count==1){
                            val n=compose.onNode(requireNotNull(target),useUnmergedTree=unmerged)
                            fun bounded(v:Float)=if(v.isFinite()&&v>=0&&v<=4096)v.roundToInt()else -1
                            val f=n.getUnclippedBoundsInRoot();val v=n.getBoundsInRoot()
                            fw=bounded((f.right-f.left).value);fh=bounded((f.bottom-f.top).value)
                            vw=bounded((v.right-v.left).value);vh=bounded((v.bottom-v.top).value)
                        }
                        println("AI_PILOT_COMPACT_CONTROL_BOUNDS stage=$stage count=$count fullW=$fw fullH=$fh visibleW=$vw visibleH=$vh")
                    }
                }
                throw failure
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

    private fun render(case:String,remote:Boolean,widthExpected:Int,heightExpected:Int,fontExpected:Float) {
        diagnosticCase=case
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
            val appRoot=context.dataDir.canonicalFile
            val sandbox=RuntimeEnvironment.getTempDirectory().basePath.toFile().canonicalFile
            val aiFile=File(appRoot,"shared_prefs/"+SharedPreferencesAiStorage.PREFERENCES_NAME+".xml")
            assertTrue(contained(sandbox,appRoot)&&ordinaryCanonicalPath(aiFile)&&contained(appRoot,aiFile.canonicalFile))
            assertTrue(Files.notExists(aiFile.toPath(),LinkOption.NOFOLLOW_LINKS)&&Files.notExists(File(aiFile.path+".bak").toPath(),LinkOption.NOFOLLOW_LINKS))
            val aiPrefs=context.getSharedPreferences(SharedPreferencesAiStorage.PREFERENCES_NAME,Context.MODE_PRIVATE)
            assertTrue(aiPrefs.all.isEmpty())
            ownedAi=aiPrefs
            ownedAiContext=context
            val fixture=createHistory(context,aiPrefs,remote)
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
                assertEquals(widthExpected, width); assertEquals(heightExpected, height)
                assertEquals(1f, density, 0f); assertEquals(fontExpected, font, 0f)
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

            val messages=fixture.snapshot.conversations.single().messages
            val answer=messages[1]
            val expected=if(remote)onlineLabel else offlineLabel
            val hubTag="dalveter-hub-tools"
            fun routeDeadline()=System.nanoTime()+TimeUnit.SECONDS.toNanos(60)
            fun historyUnchanged() {
                assertEquals(fixture.raw,aiPrefs.getString(SharedPreferencesAiStorage.SNAPSHOT_KEY,null))
                assertEquals(fixture.snapshot,(SharedPreferencesAiStorage(context).load() as AiLoadResult.Success).snapshot)
                assertEquals(1,fixture.fake.questions.size)
                assertReadyGuest()
            }
            await(bottomTab(label),routeDeadline()).assertIsDisplayed().assertHasClickAction().performTouchInput{click(center)}
            await(bottomTab(label),routeDeadline()).assertIsSelected()
            await(hasTestTag(hubTag),routeDeadline()).assertIsDisplayed()
            // Actual search field, then actual uniquely labeled helper action. No fake destination.
            val search=await(hasTestTag("$hubTag-search") and hasSetTextAction(),routeDeadline()).performScrollTo().assertIsDisplayed()
            search.performTextInput("Локальный помощник")
            val target=button and hasText("Локальный помощник") and hasClickAction() and hasAnyAncestor(hasTestTag(hubTag))
            fun enter() {
                var phase="target_await"
                try {
                    val entry=await(target,routeDeadline())
                    phase="target_scroll";entry.performScrollTo()
                    phase="target_display";entry.assertIsDisplayed()
                    phase="target_enabled";entry.assertIsEnabled()
                    phase="target_width";entry.assertWidthIsAtLeast(48.dp)
                    phase="target_height";entry.assertHeightIsAtLeast(48.dp)
                    phase="target_click";entry.performTouchInput{click(center)}
                    phase="composer_await";val composer=await(hasTestTag("dv_ai_question"),routeDeadline())
                    phase="composer_exists";composer.assertExists()
                    phase="list_await";val list=await(messageList,routeDeadline())
                    phase="list_display";list.assertIsDisplayed()
                } catch(failure:Throwable) {
                    runCatching { rootFailure("enter",phase,failure) }
                    throw failure
                }
            }
            fun scroll(index:Int) {
                await(messageList,routeDeadline()).performScrollToIndex(index)
                compose.waitForIdle()
            }
            enter()
            // The actual default root reader has no injected transport; only writer's fixture used it before mount.
            scroll(0)
            completeLabel("Ты",colors.primaryContainer,messages[0].text)
            compose.onNode(hasText(messages[0].text) and layout,useUnmergedTree=true).assertExists()
            scroll(1)
            compose.onNode(hasText(formatAssistantText(answer.text).text) and layout,useUnmergedTree=true).assertExists()
            compose.onNode(hasText("Основание: "+answer.evidenceSummary) and layout,useUnmergedTree=true).assertExists()
            assertEquals(0,compose.onAllNodes(hasText("Локальный ответ DALVETER") and layout,useUnmergedTree=true).fetchSemanticsNodes().size)
            val ratio=completeLabel(expected,colors.surface)
            assertEquals(fixture.raw,aiPrefs.getString(SharedPreferencesAiStorage.SNAPSHOT_KEY,null))
            assertEquals(1,fixture.fake.questions.size)
            println("AI_PILOT_ROOT_RED_LABELS_OK case=$case user=1 text=1 evidence=1 rawUnchanged=1 fakeCalls=1 contrastMilli=$ratio")
            for(action in listOf("Полезно","Не помогло")) {
                var phase="index"
                var ratingMatcher=hasText(action)
                try {
                    scroll(1)
                    phase="rating_lookup"
                    ratingMatcher=ratingMatcher and actualMessageCard(formatAssistantText(answer.text).text)
                    val rating=compose.onNode(ratingMatcher)
                    phase="rating_scroll";rating.performScrollTo()
                    phase="rating_display";rating.assertIsDisplayed()
                    phase="rating_role";rating.assertHasClickAction()
                    phase="rating_width";rating.assertWidthIsAtLeast(48.dp)
                    phase="rating_height";rating.assertHeightIsAtLeast(48.dp)
                } catch(failure:Throwable) {
                    runCatching { rootFailure(if(action=="Полезно")"rating_positive" else "rating_negative",phase,failure,ratingMatcher) }
                    throw failure
                }
            }
            scroll(3)
            val ordinaryRatio=completeLabel("Справка DALVETER · без нейросети",colors.surface)
            compose.onNode(hasText(formatAssistantText(messages[3].text).text) and layout,useUnmergedTree=true).assertExists()
            historyUnchanged()
            // Native actual Back action, no screen injection. Reenter genuine route and reread recorded history.
            compose.onNodeWithContentDescription("Назад").assertIsDisplayed().assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick()
            await(bottomTab(label),routeDeadline()).assertIsSelected()
            await(hasTestTag(hubTag),routeDeadline()).assertIsDisplayed()
            historyUnchanged()
            // Tools search state may reset when actual AI child closes; use actual editable field.
            val again=await(hasTestTag("$hubTag-search") and hasSetTextAction(),routeDeadline()).performScrollTo()
            again.performTextClearance();again.performTextInput("Локальный помощник")
            enter()
            scroll(1)
            val reopenedRatio=completeLabel(expected,colors.surface)
            historyUnchanged()
            println("AI_PILOT_ATTRIBUTION_ROOT_OK case=$case codec=1 revoked=1 actualRoute=2 back=1 labels=2 ordinary=1 text=1 evidence=1 actions=2 noWrites=1 fakeCalls=1 contrastMilli=$ratio ordinaryMilli=$ordinaryRatio reopenedMilli=$reopenedRatio synthetic=1 physical=0")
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

    private companion object { val V2_CASE_BITS=listOf("11001") }

    private fun releaseOwnedAi() {
        val prefs=ownedAi?:return
        val context=requireNotNull(ownedAiContext)
        assertTrue(prefs.edit().clear().commit());assertTrue(prefs.all.isEmpty())
        assertTrue(context.deleteSharedPreferences(SharedPreferencesAiStorage.PREFERENCES_NAME))
        assertTrue(context.getSharedPreferences(SharedPreferencesAiStorage.PREFERENCES_NAME,Context.MODE_PRIVATE).all.isEmpty())
        ownedAi=null;ownedAiContext=null
        println("AI_PILOT_ATTRIBUTION_ROOT_AI_CLEANUP owned=1 empty=1")
    }
    // The full unique actual writer-generated message body identifies its actual card.
    // The accepted ordinary-control screen test also pairs actual body and title under the same semantic parent.
    private fun actualMessageCard(body:String):SemanticsMatcher {
        val bodyNode=compose.onNode(hasText(body) and layout,useUnmergedTree=true).fetchSemanticsNode()
        val cardId=requireNotNull(bodyNode.parent).id
        return hasAnyAncestor(SemanticsMatcher("actual message card") { it.id==cardId })
    }
    private fun completeLabel(value:String,background:Color,body:String?=null):Int {
        var phase="label_lookup"
        var matcher=hasText(value) and layout
        try {
        if(body!=null)matcher=matcher and actualMessageCard(body)
        val node=compose.onNode(matcher,useUnmergedTree=true)
        phase="label_scroll";node.performScrollTo()
        phase="label_display";node.assertIsDisplayed()
        phase="label_bounds";assertUnclipped(node,value)
        phase="label_layout";val results=mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(results))}
        val l=results.single()
        val bounds=node.fetchSemanticsNode().boundsInWindow
        phase="label_exact";assertEquals(value,l.layoutInput.text.text)
        phase="label_visible_end";assertEquals(value.length,l.getLineEnd(l.lineCount-1,visibleEnd=true))
        phase="label_overflow";assertFalse(l.didOverflowHeight||l.multiParagraph.didExceedMaxLines||(0 until l.lineCount).any(l::isLineEllipsized))
        phase="label_lines";for(line in 0 until l.lineCount) assertTrue(l.getLineLeft(line)>=-1f&&l.getLineRight(line)<=bounds.width+1f&&l.getLineTop(line)>=-1f&&l.getLineBottom(line)<=bounds.height+1f)
        phase="label_glyphs";value.forEachIndexed{index,c->if(!c.isWhitespace()){
            val g=l.getBoundingBox(index)
            assertTrue(g.left>=-1f&&g.right<=bounds.width+1f&&g.top>=-1f&&g.bottom<=bounds.height+1f)
        }}
        phase="label_ink";val ink=l.layoutInput.style.color
        assertTrue(ink!=Color.Unspecified&&background!=Color.Unspecified&&ink.alpha==1f&&background.alpha==1f)
        val a=ink.luminance();val b=background.luminance()
        val ratio=(maxOf(a,b)+.05f)/(minOf(a,b)+.05f)
        phase="label_contrast";assertTrue(ratio>=4.5f)
        return (ratio*1000f).roundToInt()
        } catch(failure:Throwable) {
            val labelScope=when(value) {"Ты"->"user";onlineLabel->"remote";offlineLabel->"fallback";"Справка DALVETER · без нейросети"->"ordinary";else->"other"}
            runCatching { rootFailure(labelScope,phase,failure,matcher,unmerged=true) }
            throw failure
        }
    }

    /** Failure-only bounded probe; no clicks, waits, scrolling, state updates or raw text. */
    private fun rootFailure(scope:String,phase:String,failure:Throwable,target:SemanticsMatcher?=null,unmerged:Boolean=false) {
        val kind=when {
            failure.javaClass.simpleName=="ComposeTimeoutException"->"compose_timeout"
            failure.javaClass.simpleName=="AppNotIdleException"->"app_not_idle"
            failure is AssertionError->"assertion"
            failure is IllegalArgumentException->"illegal_argument"
            failure is IllegalStateException->"illegal_state"
            else->"other"
        }
        println("AI_PILOT_ROOT_FAILURE case=$diagnosticCase scope=$scope phase=$phase kind=$kind")
        if(kind=="app_not_idle")return
        fun probe(nodeScope:String,matcher:SemanticsMatcher,tree:Boolean=false) {
            var count=-1
            var fullW=-1;var fullH=-1;var visibleW=-1;var visibleH=-1
            runCatching {
                val nodes=compose.onAllNodes(matcher,useUnmergedTree=tree).fetchSemanticsNodes()
                count=nodes.size.coerceAtMost(2)
                if(count==1) {
                    val node=compose.onNode(matcher,useUnmergedTree=tree)
                    fun bounded(value:Float)=if(value.isFinite()&&value>=0f&&value<=4096f)value.roundToInt() else -1
                    val full=node.getUnclippedBoundsInRoot()
                    fullW=bounded((full.right-full.left).value); fullH=bounded((full.bottom-full.top).value)
                    val visible=node.getBoundsInRoot()
                    visibleW=bounded((visible.right-visible.left).value);visibleH=bounded((visible.bottom-visible.top).value)
                }
            }
            println("AI_PILOT_ROOT_FAILURE_NODE case=$diagnosticCase scope=$nodeScope count=$count fullW=$fullW fullH=$fullH visibleW=$visibleW visibleH=$visibleH")
        }
        probe("list",messageList)
        probe("composer",hasTestTag("dv_ai_question"))
        probe("privacy",hasTestTag("dv_ai_privacy_summary"))
        probe("header",hasText("ИИ-помощник") and layout,true)
        probe("dock",dock)
        if(target!=null)probe("target",target,unmerged)
    }
    private fun buildRepository(
        context: Context,
        storage: AiStorage,
        transport: AiOnlinePilotTransport?,
        planner: PlannerRepository = PlannerRepository(SharedPreferencesPlannerStorage(context)),
        beforeCatalogueRead: () -> Unit = {},
    ): AiRepository {
        val placeVisits = PlaceVisitStore(context)
        val gateway=AiContextGateway(
                journal = JournalRepository(JournalDatabase.get(context), InternalJournalPhotoStore(context), placeVisits),
                placeRepository = LocalPlaceRepository(LocalStore(context), InternalPlacePhotoStorage(context)),
                placeVisits = placeVisits,
                gear = GearRepository(SharedPreferencesGearStorage(context), InternalGearPhotoStorage(context)),
                gearMaintenance = GearMaintenanceStore(context),
                journalGear = JournalGearRepository(SharedPreferencesJournalGearStorage(context)),
                planner = planner,
                plannerGearPreparation = PlannerGearPreparationStore(context),
                plannerTripLinks = PlannerTripLinksStore(context),
                knowledge = KnowledgeRepository(
                    object : KnowledgeCatalogStorage {
                        private var catalog: KnowledgeCatalog? = null
                        override fun load(): KnowledgeCatalogLoadResult {
                            beforeCatalogueRead()
                            return KnowledgeCatalogLoadResult.Success(catalog)
                        }
                        override fun replace(catalog: KnowledgeCatalog): KnowledgeWriteResult {
                            this.catalog = catalog
                            return KnowledgeWriteResult.Updated
                        }
                    },
                    SharedPreferencesKnowledgePersonalStorage(context),
                    KnowledgeCatalogProvider {
                        Result.success(KnowledgeCatalog(1, listOf(KnowledgeArticle(
                            id = "test-trip", title = "Подготовка выезда", category = KnowledgeCategory.GUIDES,
                            summary = "Проверка снаряжения", body = "Проверь список вещей перед выездом.",
                            imageAssetPath = null, regionalNotes = "", seasonalNotes = "",
                            sourceTitle = "Тестовый материал", sourceUrl = null,
                            sourceStatus = KnowledgeSourceStatus.NEEDS_VERIFICATION, verifiedAt = null,
                            isOfflineAvailable = true, catalogRevision = 1
                        ))))
                    }
                ),
                weather = WeatherRepository(SharedPreferencesWeatherStorage(context), WeatherPhotoStore(context)),
                safety = SafetyRepository(SharedPreferencesSafetyStorage(context)),
                community = CommunityRepository(SharedPreferencesCommunityStorage(context), CommunityPhotoStore(context))
            )
        return if(transport==null)AiRepository(storage,gateway)
            else AiRepository(storage,gateway,onlinePilotTransport=transport)
    }

}
