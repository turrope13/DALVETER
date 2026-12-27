package ru.dikora.app.ui

import ru.dikora.app.data.ai.*

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import ru.dikora.app.data.InternalPlacePhotoStorage
import ru.dikora.app.data.LocalPlaceRepository
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.community.CommunityPhotoStore
import ru.dikora.app.data.community.CommunityRepository
import ru.dikora.app.data.community.SharedPreferencesCommunityStorage
import ru.dikora.app.data.gear.GearMaintenanceStore
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.gear.InternalGearPhotoStorage
import ru.dikora.app.data.gear.SharedPreferencesGearStorage
import ru.dikora.app.data.journal.InternalJournalPhotoStore
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.journal.JournalGearRepository
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.data.journal.SharedPreferencesJournalGearStorage
import ru.dikora.app.data.knowledge.KnowledgeCatalogProvider
import ru.dikora.app.data.knowledge.KnowledgeCatalog
import ru.dikora.app.data.knowledge.KnowledgeArticle
import ru.dikora.app.data.knowledge.KnowledgeCategory
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import ru.dikora.app.data.knowledge.KnowledgeCatalogStorage
import ru.dikora.app.data.knowledge.KnowledgeCatalogLoadResult
import ru.dikora.app.data.knowledge.KnowledgeWriteResult
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgePersonalStorage
import ru.dikora.app.data.planner.PlannerGearPreparationStore
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.PlannerTripLinksStore
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.safety.SharedPreferencesSafetyStorage
import ru.dikora.app.data.weather.SharedPreferencesWeatherStorage
import ru.dikora.app.data.weather.WeatherPhotoStore
import ru.dikora.app.data.weather.WeatherRepository

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import org.junit.Rule
import ru.dikora.app.ui.screens.AiAssistantScreen
import ru.dikora.app.ui.screens.formatAssistantText
import ru.dikora.app.ui.theme.DikoraTheme
import kotlin.math.roundToInt

/** Actual screen and actual codec, entirely synthetic, shadow OS. No root/device acceptance. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], qualifiers="ru-rRU-w390dp-h844dp-mdpi", application=Application::class)
class AiSyntheticPilotAttributionScreenUiTest {
    @get:Rule val compose=createComposeRule()
    private val onlineEvidence="Онлайн-пилот DALVETER · ответ удалённой модели; факты не проверены."
    private val offlineEvidence="Онлайн-пилот недоступен · офлайн-ответ DALVETER."
    private val onlineLabel="Тестовый онлайн-пилот · факты не проверены"
    private val offlineLabel="Офлайн-ответ DALVETER · пилот недоступен"
    private val oldLabel="Локальный ответ DALVETER"
    private val question="Сколько будет 12 плюс 7?"
    private val remoteAnswer="Синтетический ответ 19"
    private var surface=Color.Unspecified
    private var userSurface=Color.Unspecified
    private val layout=SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
    private val list=SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex)

    private class FakeTransport(private val outcome:AiOnlinePilotOutcome):AiOnlinePilotTransport {
        val questions=mutableListOf<String>()
        override suspend fun ask(question:String):AiOnlinePilotOutcome { questions.add(question);return outcome }
    }
    @Test fun remoteNormal()=verifyPilot("remoteNormal",true,1f)
    @Test fun fallbackNormal()=verifyPilot("fallbackNormal",false,1f)
    @Test @Config(qualifiers="ru-rRU-w320dp-h760dp-mdpi",fontScale=2f)
    fun remoteLarge()=verifyPilot("remoteLarge",true,2f)
    @Test @Config(qualifiers="ru-rRU-w320dp-h760dp-mdpi",fontScale=2f)
    fun fallbackLarge()=verifyPilot("fallbackLarge",false,2f)
    @Test fun ordinaryLabelsNormal()=verifyOrdinary("normal",1f)
    @Test @Config(qualifiers="ru-rRU-w320dp-h760dp-mdpi",fontScale=2f)
    fun ordinaryLabelsLarge()=verifyOrdinary("large",2f)

    private fun ownedContext():Context {
        val context=ApplicationProvider.getApplicationContext<Context>()
        assertTrue(context.javaClass==Application::class.java&&context===RuntimeEnvironment.getApplication())
        shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(Manifest.permission.INTERNET)
        assertEquals(PackageManager.PERMISSION_DENIED,context.checkSelfPermission(Manifest.permission.INTERNET))
        return context
    }
    private fun show(repository:AiRepository,font:Float) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density,font)) {
                DikoraTheme(darkTheme=false) {
                    val s=MaterialTheme.colorScheme.surface
                    val p=MaterialTheme.colorScheme.primaryContainer
                    SideEffect { surface=s;userSurface=p }
                    AiAssistantScreen(repository,AiLaunchContext(),onBack={},onOpenSource={})
                }
            }
        }
        compose.waitUntil(20_000){compose.onAllNodes(list).fetchSemanticsNodes().size==1}
    }
    private fun scrollIndex(index:Int) {
        compose.onNode(list).performScrollToIndex(index)
        compose.waitForIdle()
    }
    private fun textNode(value:String)=compose.onNode(hasText(value) and layout,useUnmergedTree=true)
    private fun completeText(value:String,background:Color):Int {
        val node=textNode(value)
        node.performScrollTo().assertIsDisplayed()
        val full=node.getUnclippedBoundsInRoot()
        val visible=node.getBoundsInRoot()
        assertEquals((full.right-full.left).value,(visible.right-visible.left).value,1f)
        assertEquals((full.bottom-full.top).value,(visible.bottom-visible.top).value,1f)
        val results=mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(results))}
        val l=results.single()
        val bounds=node.fetchSemanticsNode().boundsInWindow
        assertEquals(value,l.layoutInput.text.text)
        assertEquals(value.length,l.getLineEnd(l.lineCount-1,visibleEnd=true))
        assertFalse(l.didOverflowHeight||l.multiParagraph.didExceedMaxLines||(0 until l.lineCount).any(l::isLineEllipsized))
        for(line in 0 until l.lineCount) assertTrue(l.getLineLeft(line)>=-1f && l.getLineRight(line)<=bounds.width+1f &&
            l.getLineTop(line)>=-1f && l.getLineBottom(line)<=bounds.height+1f)
        value.forEachIndexed { index,c -> if(!c.isWhitespace()){
            val g=l.getBoundingBox(index)
            assertTrue(g.left>=-1f&&g.right<=bounds.width+1f&&g.top>=-1f&&g.bottom<=bounds.height+1f)
        }}
        val ink=l.layoutInput.style.color
        assertTrue(ink!=Color.Unspecified&&background!=Color.Unspecified&&ink.alpha==1f&&background.alpha==1f)
        val a=ink.luminance();val b=background.luminance()
        val contrast=(maxOf(a,b)+0.05f)/(minOf(a,b)+0.05f)
        assertTrue(contrast>=4.5f)
        return (contrast*1000f).roundToInt()
    }
    private fun verifyPilot(case:String,remote:Boolean,font:Float) {
        val context=ownedContext()
        val name="ai_pilot_attribution_test_"+java.util.UUID.randomUUID()
        val prefs=context.getSharedPreferences(name,Context.MODE_PRIVATE)
        assertTrue(prefs.all.isEmpty())
        var expectedCount=-1
        var oldCount=-1
        var ratio=0
        try {
            val storage=SharedPreferencesAiStorage(prefs)
            val fake=FakeTransport(if(remote)AiOnlinePilotOutcome.Answer("$remoteAnswer пароль: syntheticOutputSecret") else AiOnlinePilotOutcome.Unavailable)
            val writer=buildRepository(context,storage,fake)
            val stored=runBlocking {
                assertTrue(writer.updateProviderMode(AiProviderMode.AUTO) is AiWriteResult.Saved)
                assertTrue(writer.updateCloudSettings("",true) is AiWriteResult.Saved)
                val id=(writer.createConversation() as AiWriteResult.Saved).snapshot.conversations.single().id
                val result=writer.ask(id,"/онлайн согласен $question пароль: syntheticInputSecret",AiMode.LOCAL)
                assertTrue(result is AiWriteResult.Saved)
                (result as AiWriteResult.Saved).snapshot
            }
            val pair=stored.conversations.single().messages
            assertEquals(2,pair.size)
            assertEquals(AiMessageRole.USER,pair.first().role)
            assertEquals("$question пароль: [скрыто]",pair.first().text)
            assertEquals(AiMessageRole.ASSISTANT,pair.last().role)
            val answer=pair.last()
            assertTrue(answer.sources.isEmpty());assertNull(answer.actionDraft)
            if(remote){assertEquals(onlineEvidence,answer.evidenceSummary);assertEquals("$remoteAnswer пароль: [скрыто]",answer.text)}
            else {assertTrue(answer.evidenceSummary.startsWith(offlineEvidence+" "));assertFalse(answer.text.contains(remoteAnswer));assertTrue(answer.text.isNotBlank())}
            assertEquals(listOf(pair.first().text),fake.questions)
            val reopen=buildRepository(context,SharedPreferencesAiStorage(context.getSharedPreferences(name,Context.MODE_PRIVATE)),null)
            assertEquals(stored,(reopen.load() as AiLoadResult.Success).snapshot)
            runBlocking { assertTrue(reopen.updateCloudSettings("",false) is AiWriteResult.Saved) }
            val reader=buildRepository(context,SharedPreferencesAiStorage(context.getSharedPreferences(name,Context.MODE_PRIVATE)),null)
            assertNull(reader.localLlmProvider)
            val revoked=(reader.load() as AiLoadResult.Success).snapshot
            assertFalse(revoked.preferences.isCloudConsentGranted);assertTrue(revoked.preferences.userCloudApiKey.isEmpty())
            assertEquals(pair,revoked.conversations.single().messages)
            val raw=requireNotNull(prefs.getString(SharedPreferencesAiStorage.SNAPSHOT_KEY,null))
            assertFalse(raw.contains("syntheticInputSecret")||raw.contains("syntheticOutputSecret"))
            val document=org.json.JSONObject(raw)
            assertEquals(1,document.getInt("schemaVersion"))
            val observed=document.getJSONArray("conversations").getJSONObject(0).getJSONArray("messages").getJSONObject(1)
            assertEquals(answer.evidenceSummary,observed.getString("evidenceSummary"));assertEquals(answer.text,observed.getString("text"))
            runBlocking { assertTrue(reader.ask(revoked.conversations.single().id,"/онлайн согласен $question",AiMode.LOCAL) is AiWriteResult.Failure) }
            assertEquals(raw,prefs.getString(SharedPreferencesAiStorage.SNAPSHOT_KEY,null))
            show(reader,font)
            scrollIndex(0)
            completeText("Ты",userSurface)
            textNode(pair.first().text).assertExists()
            scrollIndex(1)
            compose.onNode(hasText("Основание: "+answer.evidenceSummary) and layout,useUnmergedTree=true).assertExists()
            // Full original evidence and answer remain separate for both labels; no provider spoof from body.
            compose.onNode(hasText(formatAssistantText(answer.text).text,substring=false) and layout,useUnmergedTree=true).assertExists()
            val expected=if(remote)onlineLabel else offlineLabel
            expectedCount=compose.onAllNodes(hasText(expected) and layout,useUnmergedTree=true).fetchSemanticsNodes().size
            oldCount=compose.onAllNodes(hasText(oldLabel) and layout,useUnmergedTree=true).fetchSemanticsNodes().size
            assertTrue((expectedCount==0&&oldCount==1)||(expectedCount==1&&oldCount==0))
            ratio=completeText(if(expectedCount==1)expected else oldLabel,surface)
            // Reach previously present actions, no click or mutation.
            for(label in listOf("Полезно","Не помогло")) {
                scrollIndex(1)
                compose.onNodeWithText(label).performScrollTo().assertIsDisplayed()
            }
            assertEquals(raw,prefs.getString(SharedPreferencesAiStorage.SNAPSHOT_KEY,null))
            assertEquals(revoked,(reader.load() as AiLoadResult.Success).snapshot)
            assertEquals(1,fake.questions.size)
            println("AI_PILOT_ATTRIBUTION_READY case=$case codec=1 revoked=1 text=1 evidence=1 user=1 actions=2 noWrites=1 fakeCalls=1 contrastMilli=$ratio")
        } finally {
            assertTrue(prefs.edit().clear().commit());assertTrue(prefs.all.isEmpty());assertTrue(context.deleteSharedPreferences(name))
        }
        println("AI_PILOT_ATTRIBUTION_TERMINAL case=$case expected=$expectedCount oldLocal=$oldCount cleanup=1")
        assertTrue("AI_PILOT_ATTRIBUTION_REQUIRED",expectedCount==1&&oldCount==0)
    }

    private fun verifyOrdinary(case:String,font:Float) {
        val context=ownedContext()
        val name="ai_pilot_attribution_controls_"+java.util.UUID.randomUUID()
        val prefs=context.getSharedPreferences(name,Context.MODE_PRIVATE)
        assertTrue(prefs.all.isEmpty())
        try {
            val cases=listOf(
                Triple(AiMessageRole.ASSISTANT,"Офлайн-справка DALVETER. Тест","Справка DALVETER · без нейросети"),
                Triple(AiMessageRole.ASSISTANT,"Офлайн-поиск по энциклопедии. Тест","Энциклопедия · офлайн-поиск"),
                Triple(AiMessageRole.ASSISTANT,"Локальная модель. Передано записей: 0.","Модель Qwen2.5 · на телефоне"),
                Triple(AiMessageRole.ASSISTANT,"Ответ облачной модели. Тест","Облачная модель · факты не проверены"),
                Triple(AiMessageRole.ASSISTANT,"Wikipedia. Тест","DALVETER AI · Интернет-поиск (Wikipedia)"),
                Triple(AiMessageRole.ASSISTANT,"Синтетическая запись",oldLabel),
                Triple(AiMessageRole.ASSISTANT,"Онлайн-пилот DALVETER · ответ удалённой модели; факты не проверены",oldLabel),
                Triple(AiMessageRole.USER,onlineEvidence,"Ты"))
            val messages=cases.mapIndexed { i,(role,evidence,_) ->
                AiMessage(role=role,text=if(role==AiMessageRole.USER)onlineEvidence else "Синтетическая запись "+i,
                    createdAt=2L+i,evidenceSummary=evidence)
            }
            val chat=AiConversation(title="Синтетическая история",createdAt=1L,updatedAt=20L,messages=messages)
            val storage=SharedPreferencesAiStorage(prefs)
            assertTrue(storage.update{it.copy(conversations=listOf(chat))} is AiWriteResult.Saved)
            val reader=buildRepository(context,SharedPreferencesAiStorage(context.getSharedPreferences(name,Context.MODE_PRIVATE)),null)
            val before=(reader.load() as AiLoadResult.Success).snapshot
            assertFalse(before.preferences.isCloudConsentGranted)
            val raw=prefs.getString(SharedPreferencesAiStorage.SNAPSHOT_KEY,null)
            show(reader,font)
            for(i in cases.indices){
                scrollIndex(i)
                val (role,_,label)=cases[i]
                // Require the label in the actual item containing its unique body; adjacent cards cannot satisfy it.
                val body=messages[i].text
                val item=compose.onNode(hasText(body) and layout,useUnmergedTree=true).fetchSemanticsNode()
                val nodes=compose.onAllNodes(hasText(label) and layout,useUnmergedTree=true).fetchSemanticsNodes()
                val parentId=requireNotNull(item.parent).id
                val sameItem=nodes.filter{ it.parent?.id==parentId && it.id!=item.id }
                assertEquals(1,sameItem.size)
                assertEquals(0,compose.onAllNodes(hasText(onlineLabel) or hasText(offlineLabel)).fetchSemanticsNodes().size)
            }
            assertEquals(raw,prefs.getString(SharedPreferencesAiStorage.SNAPSHOT_KEY,null))
            assertEquals(before,(reader.load() as AiLoadResult.Success).snapshot)
        } finally {
            assertTrue(prefs.edit().clear().commit());assertTrue(prefs.all.isEmpty());assertTrue(context.deleteSharedPreferences(name))
        }
        println("AI_PILOT_ATTRIBUTION_ORDINARY case=$case controls=8 noWrites=1 cleanup=1")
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
