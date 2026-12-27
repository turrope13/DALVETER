package ru.dikora.app.data.ai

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

/** Actual synthetic repository + owned SharedPreferences + validated fake protocol; no root wiring. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class)
class AiPilotRepositoryCompositionTest {
    private val authority="example.invalid"
    private val target="https://example.invalid/v1/ask"
    private val question="Сколько будет 7 плюс 8?"
    private val command="/онлайн согласен $question"
    private val answer="Синтетический ответ"
    private val onlineEvidence="Онлайн-пилот DALVETER · ответ удалённой модели; факты не проверены."
    private val offlineEvidence="Онлайн-пилот недоступен · офлайн-ответ DALVETER."

    private class Supplier(val lease:PilotCredentialLease):PilotCredentialSupplier {
        var onAcquire:(()->Unit)?=null
        override fun acquire():PilotCredentialLease {onAcquire?.invoke();return lease}
        override fun isCurrent(lease:PilotCredentialLease)=lease===this.lease
    }
    private class Exchange(val result:PilotExchangeResult):PilotExchangeFactory,PilotExchange {
        var opens=0;var calls=0;var closes=0
        var onOpen:(()->Unit)?=null;var onExecute:(()->Unit)?=null
        var request:PilotRequest?=null
        override fun open():PilotExchange {opens++;onOpen?.invoke();return this}
        override suspend fun execute(request:PilotRequest):PilotExchangeResult {
            calls++;this.request=request;onExecute?.invoke();return result
        }
        override fun close(){closes++}
    }
    private class Fixture(val context:Context,val prefs:android.content.SharedPreferences,val repo:AiRepository,
        val id:String,val initial:AiSnapshot,val supplier:Supplier,val exchange:Exchange) {
        fun read()=(SharedPreferencesAiStorage(prefs).load() as AiLoadResult.Success).snapshot
        fun raw()=prefs.getString(SharedPreferencesAiStorage.SNAPSHOT_KEY,null)
    }
    private fun response(status:Int=200,body:String="""{"answer":"$answer","confirmed":true}""")=
        PilotExchangeResult.Response(PilotResponse(status,"application/json",body.toByteArray(Charsets.UTF_8)))
    private suspend fun withFixture(result:PilotExchangeResult=response(),inject:Boolean=true,consent:Boolean=true,block:suspend(Fixture)->Unit) {
        val context=ApplicationProvider.getApplicationContext<Context>()
        assertTrue(context.javaClass==Application::class.java&&context===RuntimeEnvironment.getApplication())
        shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(Manifest.permission.INTERNET)
        assertEquals(PackageManager.PERMISSION_DENIED,context.checkSelfPermission(Manifest.permission.INTERNET))
        val name="ai_pilot_composition_test_"+java.util.UUID.randomUUID().toString()
        assertNotEquals(SharedPreferencesAiStorage.PREFERENCES_NAME,name)
        val prefs=context.getSharedPreferences(name,Context.MODE_PRIVATE);assertTrue(prefs.all.isEmpty())
        try {
            val supplier=Supplier(PilotCredentialLease(authority,120_000L,1L,"a".repeat(64)))
            val exchange=Exchange(result)
            val protocol=AiPilotProtocolClient(PilotTargetApproval(target,authority),supplier,exchange,PilotMonotonicClock{1000L})
            val repo=buildRepository(context,SharedPreferencesAiStorage(prefs),if(inject)AiProtocolPilotTransport(protocol) else null)
            assertNull(repo.localLlmProvider)
            assertTrue(repo.updateProviderMode(AiProviderMode.AUTO) is AiWriteResult.Saved)
            assertTrue(repo.updateCloudSettings("",consent) is AiWriteResult.Saved)
            val initial=(repo.createConversation() as AiWriteResult.Saved).snapshot
            assertEquals(consent,initial.preferences.isCloudConsentGranted);assertTrue(initial.preferences.userCloudApiKey.isEmpty())
            block(Fixture(context,prefs,repo,initial.conversations.single().id,initial,supplier,exchange))
        } finally {
            assertTrue(prefs.edit().clear().commit());assertTrue(prefs.all.isEmpty())
            assertTrue(context.deleteSharedPreferences(name));assertTrue(context.getSharedPreferences(name,Context.MODE_PRIVATE).all.isEmpty())
        }
    }
    private suspend fun call(f:Fixture,prompt:String=command,stream:Boolean=false,mode:AiMode=AiMode.LOCAL):Pair<AiWriteResult,Int> {
        var callbacks=0
        val result=if(stream)f.repo.askStream(f.id,prompt,mode){callbacks++}else f.repo.ask(f.id,prompt,mode)
        return result to callbacks
    }
    private fun once(f:Fixture)=f.exchange.opens==1&&f.exchange.calls==1&&f.exchange.closes==1
    private fun noOpen(f:Fixture)=f.exchange.opens==0&&f.exchange.calls==0&&f.exchange.closes==0
    private fun savedPair(f:Fixture,result:AiWriteResult,expectedQuestion:String):AiMessage {
        assertTrue(result is AiWriteResult.Saved)
        val written=(result as AiWriteResult.Saved).snapshot
        assertTrue(f.read()==written)
        val messages=written.conversations.single().messages
        assertEquals(2,messages.size);assertEquals(AiMessageRole.USER,messages.first().role)
        assertEquals(AiMessageRole.ASSISTANT,messages.last().role);assertTrue(messages.first().text==expectedQuestion)
        assertTrue(written.preferences.userCloudApiKey.isEmpty());return messages.last()
    }

    @Test fun composedAdapterPersistsActualUnverifiedAndLocalFallbackOnlyFromAllowedArithmetic()=runBlocking {
        val cases=listOf(response(body="""{"answer":"$answer пароль: syntheticOutputSecret","confirmed":true,"ref":"synthetic-only-reference"}""") to true,
            PilotExchangeResult.TimedOut to false,response(422,body="""{"confirmed":false,"offlineEvidence":{"fact":"synthetic-server-fact"}}""") to false)
        var remote=0;var offline=0;var calls=0;var closes=0
        for((wire,isRemote)in cases)for(stream in listOf(false,true))withFixture(wire){f->
            val raw="$question пароль: syntheticInputSecret";val expected="$question пароль: [скрыто]"
            val (result,callbacks)=call(f,"/онлайн согласен $raw",stream)
            val reply=savedPair(f,result,expected)
            assertTrue(once(f));assertEquals(0,callbacks);assertTrue(reply.sources.isEmpty());assertNull(reply.actionDraft)
            assertTrue(String(requireNotNull(f.exchange.request).body,Charsets.UTF_8)=="{\"question\":\"$expected\"}")
            val encoded=requireNotNull(f.raw());assertFalse(encoded.contains("syntheticInputSecret"));assertFalse(encoded.contains("syntheticOutputSecret"))
            assertFalse(encoded.contains("synthetic-only-reference"));assertFalse(encoded.contains("synthetic-server-fact"));assertFalse(encoded.contains("/онлайн согласен"))
            if(isRemote){assertTrue(reply.text=="$answer пароль: [скрыто]");assertTrue(reply.evidenceSummary==onlineEvidence);remote++}
            else {assertTrue(reply.text.isNotBlank());assertFalse(reply.text.contains(answer));assertTrue(reply.evidenceSummary.startsWith(offlineEvidence));offline++}
            calls+=f.exchange.calls;closes+=f.exchange.closes
        }
        assertEquals(2,remote);assertEquals(4,offline);assertEquals(6,calls);assertEquals(6,closes)
        println("AI_COMPOSITION_CONTROL case=actualStorage remote=2 offline=4 calls=6 closes=6 callbacks=0 noRawSecret=1 cleanup=6")
    }

    @Test fun acquireAndOpenConsentOrRevisionChangesNeverExecuteAndNeverCommit()=runBlocking {
        var acquireSafe=0;var openSafe=0;var noStale=0;var changes=0;var opens=0;var calls=0;var closes=0;var callbacks=0
        for(duringOpen in listOf(false,true))for(revoke in listOf(false,true))for(stream in listOf(false,true))withFixture{f->
            var changed:AiSnapshot?=null;var changedRaw:String?=null
            fun change(){
                assertNull(changed)
                val result=if(revoke)f.repo.updateCloudSettings("",false)else f.repo.clearConversationContext(f.id)
                assertTrue(result is AiWriteResult.Saved);changed=(result as AiWriteResult.Saved).snapshot;changedRaw=f.raw();changes++
                if(revoke)assertFalse(changed!!.preferences.isCloudConsentGranted)
                else assertNotNull(changed!!.conversations.single().contextResetAt)
                assertTrue(changed!!.conversations.single().messages.isEmpty())
            }
            if(duringOpen)f.exchange.onOpen={change()}else f.supplier.onAcquire={change()}
            val (result,count)=call(f,stream=stream);callbacks+=count
            if(result is AiWriteResult.Failure&&changed!=null&&f.read()==changed&&f.raw()==changedRaw&&f.read().conversations.single().messages.isEmpty())noStale++
            assertTrue(f.supplier.isCurrent(f.supplier.lease)) // credential still current; app consent/revision changed
            if(f.exchange.calls==0&&count==0){
                if(duringOpen&&f.exchange.opens==1&&f.exchange.closes==1)openSafe++
                if(!duringOpen&&f.exchange.opens==0&&f.exchange.closes==0)acquireSafe++
            }
            opens+=f.exchange.opens;calls+=f.exchange.calls;closes+=f.exchange.closes
        }
        val marker="AI_COMPOSITION_REQUIRED case=preExecute acquireSafe=$acquireSafe openSafe=$openSafe noStale=$noStale changes=$changes opens=$opens calls=$calls closes=$closes callbacks=$callbacks"
        println("$marker expected=8")
        assertTrue(marker,acquireSafe==4&&openSafe==4&&noStale==8&&changes==8&&opens==4&&calls==0&&closes==4&&callbacks==0)
    }

    @Test fun inFlightConsentOrRevisionChangesDiscardRemoteAndKeepChange()=runBlocking {
        var denied=0;var calls=0;var closes=0
        for(revoke in listOf(false,true))for(stream in listOf(false,true))withFixture{f->
            var changed:AiSnapshot?=null;var changedRaw:String?=null
            f.exchange.onExecute={
                val result=if(revoke)f.repo.updateCloudSettings("",false)else f.repo.clearConversationContext(f.id)
                assertTrue(result is AiWriteResult.Saved);changed=(result as AiWriteResult.Saved).snapshot;changedRaw=f.raw()
                if(revoke)assertFalse(changed!!.preferences.isCloudConsentGranted)else assertNotNull(changed!!.conversations.single().contextResetAt)
            }
            val (result,callbacks)=call(f,stream=stream)
            assertTrue(result is AiWriteResult.Failure);assertNotNull(changed);assertTrue(f.read()==changed&&f.raw()==changedRaw)
            assertTrue(f.read().conversations.single().messages.isEmpty());assertTrue(f.supplier.isCurrent(f.supplier.lease))
            assertTrue(once(f));assertEquals(0,callbacks);denied++;calls+=f.exchange.calls;closes+=f.exchange.closes
        }
        assertEquals(4,denied);assertEquals(4,calls);assertEquals(4,closes)
        println("AI_COMPOSITION_CONTROL case=inFlight denied=4 calls=4 closes=4 callbacks=0 noStale=4 cleanup=4")
    }

    @Test fun deniedOrdinaryLocalPriorityAndCancellationStayFailClosed()=runBlocking {
        var local=0;var denied=0;var cancelled=0
        val localCases=listOf(question to false,"Можно ли есть неизвестный гриб?" to true,
            "Найди статью энциклопедии Подготовка выезда" to true,"Какой прогноз погоды?" to true,
            "Проверка безопасности" to true,"Мои вещи в снаряжении" to true,"Как проверить резервную копию?" to true)
        for(stream in listOf(false,true)){
            for((q,pilot)in localCases)withFixture{f->
                val (result,callbacks)=call(f,if(pilot)"/онлайн согласен $q" else q,stream)
                val reply=savedPair(f,result,q);assertTrue(noOpen(f));assertEquals(0,callbacks)
                assertFalse(reply.evidenceSummary.startsWith(onlineEvidence));assertFalse(reply.evidenceSummary.startsWith(offlineEvidence))
                if(q=="Можно ли есть неизвестный гриб?")assertTrue(reply.text.contains("Я не могу определить съедобность"))
                if(q=="Найди статью энциклопедии Подготовка выезда")assertTrue(reply.sources.any{it.module==AiModule.KNOWLEDGE&&it.id=="test-trip"})
                local++
            }
            for(inject in listOf(false,true))withFixture(inject=inject,consent=!inject){f->
                val raw=f.raw();val (result,callbacks)=call(f,stream=stream)
                assertTrue(result is AiWriteResult.Failure);assertTrue(f.read()==f.initial&&f.raw()==raw)
                assertTrue(noOpen(f));assertEquals(0,callbacks);denied++
            }
            withFixture{f->
                val raw=f.raw();f.exchange.onExecute={throw CancellationException("synthetic cancellation")}
                var callbacks=0
                val result=runCatching{if(stream)f.repo.askStream(f.id,command,AiMode.LOCAL){callbacks++}else f.repo.ask(f.id,command,AiMode.LOCAL)}
                assertTrue(result.exceptionOrNull() is CancellationException);assertTrue(once(f));assertEquals(0,callbacks)
                assertTrue(f.read()==f.initial&&f.raw()==raw);cancelled++
            }
        }
        assertEquals(14,local);assertEquals(4,denied);assertEquals(2,cancelled)
        println("AI_COMPOSITION_CONTROL case=localAndCancel local=14 denied=4 cancelled=2 cancellationCalls=2 cancellationCloses=2 localCalls=0 callbacks=0 cleanup=20")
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
