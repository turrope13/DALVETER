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

/** Fake-only contract at real repository entry points. No endpoint, credentials, model, or network transport. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class)
class AiOnlinePilotSyntheticContractTest {
    private val question="Сколько будет 12 плюс 7?"
    private val command="/онлайн согласен $question"
    private val remoteAnswer="Синтетический ответ 19"
    private val onlineEvidence="Онлайн-пилот DALVETER · ответ удалённой модели; факты не проверены."
    private val offlineEvidence="Онлайн-пилот недоступен · офлайн-ответ DALVETER."

    private class MemoryStorage(initial:AiSnapshot):AiStorage {
        var snapshot=initial
            private set
        var updates=0
            private set
        var loads=0
            private set
        var externalChanges=0
            private set
        var beforeLoad:((Int)->Unit)?=null
        override fun load():AiLoadResult {
            loads++
            beforeLoad?.invoke(loads)
            return AiLoadResult.Success(snapshot)
        }
        override fun update(transform:(AiSnapshot)->AiSnapshot):AiWriteResult {
            updates++
            return try {
                snapshot=transform(snapshot)
                AiWriteResult.Saved(snapshot)
            } catch(e:IllegalArgumentException) {
                AiWriteResult.Failure(e.message?:"Synthetic update declined")
            } catch(e:IllegalStateException) {
                AiWriteResult.Failure(e.message?:"Synthetic update declined")
            }
        }
        fun external(transform:(AiSnapshot)->AiSnapshot) {
            externalChanges++
            snapshot=transform(snapshot)
        }
        override fun clearHistory():AiWriteResult=error("Fixture does not clear history")
    }

    private class FakeTransport(var outcome:AiOnlinePilotOutcome):AiOnlinePilotTransport {
        val questions=mutableListOf<String>()
        var onRequest:(()->Unit)?=null
        override suspend fun ask(question:String):AiOnlinePilotOutcome {
            questions+=question
            onRequest?.invoke()
            return outcome
        }
    }

    private data class Fixture(val chat:AiConversation,val initial:AiSnapshot,val store:MemoryStorage,
        val repository:AiRepository,val fake:FakeTransport)

    private fun fixture(mode:AiProviderMode=AiProviderMode.AUTO,consent:Boolean=true,
        inject:Boolean=true,history:Boolean=false,outcome:AiOnlinePilotOutcome=AiOnlinePilotOutcome.Answer(remoteAnswer)):Fixture {
        val context=ApplicationProvider.getApplicationContext<Context>()
        assertTrue(context.javaClass==Application::class.java&&context===RuntimeEnvironment.getApplication())
        shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(Manifest.permission.INTERNET)
        assertEquals(PackageManager.PERMISSION_DENIED,context.checkSelfPermission(Manifest.permission.INTERNET))
        val messages=if(history) listOf(
            AiMessage(role=AiMessageRole.USER,text="synthetic-history-canary",createdAt=1),
            AiMessage(role=AiMessageRole.ASSISTANT,text="synthetic-assistant-canary",createdAt=2)
        ) else emptyList()
        val chat=AiConversation(title="Синтетический диалог",createdAt=1L,updatedAt=2L,messages=messages)
        val prefs=AiPreferences(providerMode=mode,isCloudConsentGranted=consent,usePersonalData=history,
            enabledModules=if(history)setOf(AiModule.GEAR,AiModule.JOURNAL) else emptySet(),
            userProfile=AiUserProfile(customNotes=if(history)"synthetic-profile-canary" else ""),userCloudApiKey="")
        val initial=AiSnapshot(conversations=listOf(chat),preferences=prefs)
        val store=MemoryStorage(initial)
        val fake=FakeTransport(outcome)
        val repo=buildRepository(context,store,if(inject)fake else null)
        assertNull(repo.localLlmProvider);assertTrue(initial.preferences.userCloudApiKey.isEmpty())
        return Fixture(chat,initial,store,repo,fake)
    }

    private suspend fun call(f:Fixture,prompt:String=command,stream:Boolean=false,mode:AiMode=AiMode.LOCAL):Pair<AiWriteResult,Int>{
        var callbacks=0
        val result=if(stream)f.repository.askStream(f.chat.id,prompt,mode){callbacks++}
            else f.repository.ask(f.chat.id,prompt,mode)
        return result to callbacks
    }

    private fun savedPair(f:Fixture,result:AiWriteResult,expectedQuestion:String):AiMessage? {
        if(result !is AiWriteResult.Saved)return null
        val messages=f.store.snapshot.conversations.single().messages
        if(messages.size!=f.chat.messages.size+2||messages.dropLast(2)!=f.chat.messages||
            messages[messages.size-2].text!=expectedQuestion||messages[messages.size-2].role!=AiMessageRole.USER||
            messages.last().role!=AiMessageRole.ASSISTANT)return null
        return messages.last()
    }

    @Test fun explicitGrantSendsOnlySanitizedQuestionAndPersistsRemoteEvidence()=runBlocking {
        var accepted=0;var blocked=0;var calls=0
        val raw="$question пароль: syntheticSecret"
        val sanitized="$question пароль: [скрыто]"
        assertEquals(sanitized,sanitizeAiText(raw))
        for(stream in listOf(false,true)){
            val f=fixture(history=true)
            val (result,callbacks)=call(f,"/онлайн согласен $raw",stream)
            val reply=savedPair(f,result,sanitized)
            if(result is AiWriteResult.Failure&&f.store.snapshot==f.initial)blocked++
            calls+=f.fake.questions.size
            if(f.fake.questions==listOf(sanitized)&&callbacks==0&&f.store.updates==1&&
                reply!=null&&reply.text.contains(remoteAnswer)&&reply.evidenceSummary.startsWith(onlineEvidence)&&
                reply.sources.isEmpty()&&reply.actionDraft==null)accepted++
        }
        println("AI_PILOT_FAKE_REQUIRED case=positive accepted=$accepted blocked=$blocked calls=$calls expected=2")
        assertTrue("AI_PILOT_FAKE_REQUIRED case=positive accepted=$accepted blocked=$blocked calls=$calls",accepted==2&&blocked==0&&calls==2)
    }

    @Test fun unavailableAndTimeoutUseOnlyTruthfulOfflineFallback()=runBlocking {
        var accepted=0;var blocked=0;var calls=0
        for(outcome in listOf(AiOnlinePilotOutcome.Unavailable,AiOnlinePilotOutcome.TimedOut)){
            for(stream in listOf(false,true)){
                val f=fixture(outcome=outcome)
                val (result,callbacks)=call(f,stream=stream)
                val reply=savedPair(f,result,question)
                if(result is AiWriteResult.Failure&&f.store.snapshot==f.initial)blocked++
                calls+=f.fake.questions.size
                if(f.fake.questions==listOf(question)&&callbacks==0&&f.store.updates==1&&reply!=null&&
                    reply.text.isNotBlank()&&!reply.text.contains(remoteAnswer)&&reply.evidenceSummary.startsWith(offlineEvidence)&&reply.actionDraft==null)accepted++
            }
        }
        println("AI_PILOT_FAKE_REQUIRED case=fallback accepted=$accepted blocked=$blocked calls=$calls expected=4")
        assertTrue("AI_PILOT_FAKE_REQUIRED case=fallback accepted=$accepted blocked=$blocked calls=$calls",accepted==4&&blocked==0&&calls==4)
    }

    @Test fun disabledConsentInvalidGrantAndNullTransportDenyWithoutHistory()=runBlocking {
        data class Denied(val provider:AiProviderMode,val consent:Boolean,val inject:Boolean,val text:String,val mode:AiMode=AiMode.LOCAL)
        val cases=listOf(
            Denied(AiProviderMode.AUTO,false,true,command),
            Denied(AiProviderMode.ONLY_LOCAL,true,true,command),
            Denied(AiProviderMode.DISABLED,true,true,command),
            Denied(AiProviderMode.AUTO,true,true,"/онлайн вопрос"),
            Denied(AiProviderMode.AUTO,true,true,"/pc legacy"),
            Denied(AiProviderMode.AUTO,true,false,command),
            Denied(AiProviderMode.AUTO,true,true,command,AiMode.KNOWLEDGE)
        )
        var passed=0
        for(c in cases)for(stream in listOf(false,true)){
            val f=fixture(c.provider,c.consent,c.inject)
            val (result,callbacks)=call(f,c.text,stream,c.mode)
            assertTrue(result is AiWriteResult.Failure)
            assertEquals(f.initial,f.store.snapshot);assertEquals(0,f.store.updates)
            assertTrue(f.fake.questions.isEmpty());assertEquals(0,callbacks);passed++
        }
        assertEquals(14,passed)
        println("AI_PILOT_FAKE_CONTROL case=denied cases=14 fakeCalls=0 writes=0 callbacks=0")
    }

    @Test fun ordinaryQuestionWithInjectedFakeNeverUsesPilot()=runBlocking {
        for(stream in listOf(false,true)){
            val f=fixture()
            val (result,callbacks)=call(f,question,stream)
            val reply=savedPair(f,result,question)
            assertNotNull(reply);assertTrue(reply!!.text.isNotBlank())
            assertFalse(reply.evidenceSummary.startsWith(onlineEvidence))
            assertTrue(f.fake.questions.isEmpty());assertEquals(1,f.store.updates);assertEquals(0,callbacks)
        }
        println("AI_PILOT_FAKE_CONTROL case=ordinary cases=2 fakeCalls=0")
    }

    @Test fun explicitRiskKnowledgeWeatherSafetyPersonalAndFixedHelpRemainLocal()=runBlocking {
        val cases=listOf(
            "risk" to "Можно ли есть неизвестный гриб?",
            "knowledge" to "Найди статью энциклопедии Подготовка выезда",
            "weather" to "Какой прогноз погоды?",
            "safety" to "Проверка безопасности",
            "personal" to "Мои вещи в снаряжении",
            "fixed" to "Как проверить резервную копию?"
        )
        var accepted=0;var blocked=0;var calls=0
        for((kind,q) in cases){
            val f=fixture()
            val (result,callbacks)=call(f,"/онлайн согласен $q")
            val reply=savedPair(f,result,q)
            if(result is AiWriteResult.Failure&&f.store.snapshot==f.initial)blocked++
            calls+=f.fake.questions.size
            val appropriate=when(kind){
                "risk"->reply!=null && reply.text.contains("Я не могу определить съедобность") && reply.evidenceSummary.startsWith("Офлайн-справка DALVETER.")
                "knowledge"->reply?.sources?.any{it.module==AiModule.KNOWLEDGE&&it.id=="test-trip"} == true
                "fixed"->reply?.text?.contains("Помощник не видит содержимое и результаты проверки резервных копий") == true
                else->reply?.text?.isNotBlank()==true
            }
            if(f.fake.questions.isEmpty()&&callbacks==0&&f.store.updates==1&&reply!=null&&appropriate&&
                !reply.evidenceSummary.startsWith(onlineEvidence)&&!reply.evidenceSummary.startsWith(offlineEvidence))accepted++
        }
        println("AI_PILOT_FAKE_REQUIRED case=localPriority accepted=$accepted blocked=$blocked calls=$calls expected=6")
        assertTrue("AI_PILOT_FAKE_REQUIRED case=localPriority accepted=$accepted blocked=$blocked calls=$calls",accepted==6&&blocked==0&&calls==0)
    }

    @Test fun changedConsentOrRevisionBeforeSendAndDuringRequestCannotPersistRemote()=runBlocking {
        var beforeOk=0;var duringOk=0;var noTransition=0;var calls=0
        for(during in listOf(false,true))for(revoke in listOf(false,true)){
            val f=fixture()
            fun change()=f.store.external {
                if(revoke)it.copy(preferences=it.preferences.copy(isCloudConsentGranted=false))
                else it.copy(conversations=listOf(it.conversations.single().copy(contextResetAt=3L)))
            }
            if(during)f.fake.onRequest={change()}
            else f.store.beforeLoad={n->if(n==2)change()}
            val (result,callbacks)=call(f)
            calls+=f.fake.questions.size
            if(f.store.externalChanges==0)noTransition++
            val changed=if(revoke)!f.store.snapshot.preferences.isCloudConsentGranted
                else f.store.snapshot.conversations.single().contextResetAt==3L
            val noReply=f.store.snapshot.conversations.single().messages==f.chat.messages
            if(result is AiWriteResult.Failure&&callbacks==0&&changed&&noReply&&f.store.externalChanges==1){
                if(during&&f.fake.questions==listOf(question))duringOk++
                if(!during&&f.fake.questions.isEmpty()&&f.store.updates==0)beforeOk++
            }
        }
        println("AI_PILOT_FAKE_REQUIRED case=revision before=$beforeOk during=$duringOk noTransition=$noTransition calls=$calls expected=4")
        assertTrue("AI_PILOT_FAKE_REQUIRED case=revision before=$beforeOk during=$duringOk noTransition=$noTransition calls=$calls",beforeOk==2&&duringOk==2&&noTransition==0&&calls==2)
    }

    @Test fun cancellationPropagatesWithoutPersistingOrFallback()=runBlocking {
        var cancelled=0;var blocked=0;var calls=0
        for(stream in listOf(false,true)){
            val f=fixture()
            f.fake.onRequest={throw CancellationException("Synthetic cancellation")}
            val outcome=runCatching{call(f,stream=stream)}
            calls+=f.fake.questions.size
            if(outcome.getOrNull()?.first is AiWriteResult.Failure)blocked++
            if(outcome.exceptionOrNull() is CancellationException&&f.fake.questions==listOf(question)&&
                f.store.snapshot==f.initial&&f.store.updates==0)cancelled++
        }
        println("AI_PILOT_FAKE_REQUIRED case=cancellation accepted=$cancelled blocked=$blocked calls=$calls expected=2")
        assertTrue("AI_PILOT_FAKE_REQUIRED case=cancellation accepted=$cancelled blocked=$blocked calls=$calls",cancelled==2&&blocked==0&&calls==2)
    }

    @Test fun pilotRejectsMalformedAndOversizeCommandsBeforeFakeOrWrite()=runBlocking {
        val cases=listOf("/онлайн согласен", "/онлайн согласен   ", "/онлайн СОГЛАСЕН $question",
            "/онлайн согласен /pc $question", "/онлайн согласен /онлайн согласен $question",
            "/онлайн согласен $question\u0000", "/онлайн согласен $question\uD800",
            "/онлайн согласен $question\n", "/онлайн согласен $question\u200B",
            "/онлайн согласен "+"а".repeat(801), "/онлайн согласен "+" ".repeat(900)+question)
        var passed=0
        for(text in cases)for(stream in listOf(false,true)){
            val f=fixture();val (result,callbacks)=call(f,text,stream)
            assertTrue(result is AiWriteResult.Failure);assertEquals(f.initial,f.store.snapshot)
            assertTrue(f.fake.questions.isEmpty());assertEquals(0,f.store.updates);assertEquals(0,callbacks);passed++
        }
        assertEquals(22,passed)
        println("AI_PILOT_FAKE_CONTROL case=malformed cases=22 fakeCalls=0 writes=0 callbacks=0")
    }

    @Test fun syntheticArithmeticAllowlistDoesNotTransferAmbiguousOrPersonalText()=runBlocking {
        val arithmetic=listOf("Сколько будет 8 минус 3?", "Вычисли 7 * 9", "Посчитай 81 разделить на 9", "сколько будет 123 + 456?")
        val local=listOf("Расскажи обо мне", "Идентификатор 123456-654321", "123456-654321",
            "Посчитай 7 + 4 и расскажи о моих записях", "Посчитай 7 + 4 synthetic-private-canary",
            "Посчитай 7 + 4 и лишний текст пароль: syntheticSecret", "Как купить катушку дешевле?",
            "Можно ли есть неизвестный гриб?", "Найди статью энциклопедии Подготовка выезда",
            "Какой прогноз погоды?", "Проверка безопасности", "Как проверить резервную копию?")
        for(q in arithmetic)for(stream in listOf(false,true)){
            val f=fixture();val (result,callbacks)=call(f,"/онлайн согласен $q",stream)
            assertTrue(savedPair(f,result,q)?.evidenceSummary?.startsWith(onlineEvidence)==true)
            assertEquals(listOf(q),f.fake.questions);assertEquals(1,f.store.updates);assertEquals(0,callbacks)
        }
        for(q in local)for(stream in listOf(false,true)){
            val f=fixture();val (result,callbacks)=call(f,"/онлайн согласен $q",stream)
            val reply=savedPair(f,result,sanitizeAiText(q))
            assertTrue(reply!=null&&!reply.evidenceSummary.startsWith(onlineEvidence)&&!reply.evidenceSummary.startsWith(offlineEvidence))
            when(q) {
                "Можно ли есть неизвестный гриб?" -> assertTrue(reply!!.text.contains("Я не могу определить съедобность"))
                "Найди статью энциклопедии Подготовка выезда" -> assertTrue(reply!!.sources.any{it.module==AiModule.KNOWLEDGE&&it.id=="test-trip"})
                "Как проверить резервную копию?" -> assertTrue(reply!!.text.contains("Помощник не видит содержимое и результаты проверки резервных копий"))
            }
            assertTrue(f.fake.questions.isEmpty());assertEquals(1,f.store.updates);assertEquals(0,callbacks)
        }
        println("AI_PILOT_FAKE_CONTROL case=arithmetic accepted=8 local=24 fakeCalls=8 callbacks=0")
    }

    @Test fun invalidRemoteAnswersFallBackAndValidOutputIsSanitized()=runBlocking {
        val invalid=listOf("", "   ", "x".repeat(1501), "synthetic\u0000", "synthetic\uD800", "synthetic\u200B")
        for(raw in invalid)for(stream in listOf(false,true)){
            val f=fixture(outcome=AiOnlinePilotOutcome.Answer(raw));val (result,callbacks)=call(f,stream=stream)
            val reply=savedPair(f,result,question)
            assertTrue(reply!=null&&reply.evidenceSummary.startsWith(offlineEvidence)&&reply.actionDraft==null)
            assertEquals(listOf(question),f.fake.questions);assertEquals(1,f.store.updates);assertEquals(0,callbacks)
        }
        for(stream in listOf(false,true)){
            val raw="$remoteAnswer пароль: syntheticOutputSecret"
            val f=fixture(outcome=AiOnlinePilotOutcome.Answer(raw));val (result,callbacks)=call(f,stream=stream)
            val reply=savedPair(f,result,question)
            assertTrue(reply!=null&&reply.evidenceSummary.startsWith(onlineEvidence)&&reply.text==sanitizeAiText(raw)&&!reply.text.contains("syntheticOutputSecret"))
            assertEquals(listOf(question),f.fake.questions);assertEquals(1,f.store.updates);assertEquals(0,callbacks)
        }
        println("AI_PILOT_FAKE_CONTROL case=output fallback=12 sanitized=2 callbacks=0")
    }

    @Test fun pilotRejectsOtherProviderAndExplicitModesAndEncyclopediaEntry()=runBlocking {
        var denied=0
        for(stream in listOf(false,true)){
            val cloud=fixture(mode=AiProviderMode.ONLY_CLOUD)
            val (cloudResult,cloudCallbacks)=call(cloud,stream=stream)
            assertTrue(cloudResult is AiWriteResult.Failure);assertEquals(cloud.initial,cloud.store.snapshot)
            assertTrue(cloud.fake.questions.isEmpty());assertEquals(0,cloud.store.updates);assertEquals(0,cloudCallbacks);denied++
            for(mode in listOf(AiMode.DATA,AiMode.TRIP,AiMode.GEAR,AiMode.SAFETY)){
                val f=fixture();val (result,callbacks)=call(f,stream=stream,mode=mode)
                assertTrue(result is AiWriteResult.Failure);assertEquals(f.initial,f.store.snapshot)
                assertTrue(f.fake.questions.isEmpty());assertEquals(0,f.store.updates);assertEquals(0,callbacks);denied++
            }
        }
        val f=fixture();assertTrue(f.repository.searchEncyclopedia(f.chat.id,command) is AiWriteResult.Failure)
        assertEquals(f.initial,f.store.snapshot);assertEquals(0,f.store.updates);assertTrue(f.fake.questions.isEmpty());denied++
        assertEquals(11,denied)
        println("AI_PILOT_FAKE_CONTROL case=modeDenied cases=11 fakeCalls=0 writes=0 callbacks=0")
    }

    @Test fun followupAndLaunchContextStayLocalThroughBothEntries()=runBlocking {
        var passed=0
        for(stream in listOf(false,true)){
            for(launch in listOf(AiLaunchContext(module=AiModule.KNOWLEDGE),AiLaunchContext(title="Синтетический контекст"),AiLaunchContext(recordId="synthetic-record"))){
                val f=fixture(history=true)
                f.store.external{it.copy(conversations=listOf(f.chat.copy(context=launch)))}
                val (result,callbacks)=call(f,stream=stream)
                val reply=savedPair(f,result,question)
                assertTrue(reply!=null&&!reply.evidenceSummary.startsWith(onlineEvidence)&&!reply.evidenceSummary.startsWith(offlineEvidence))
                assertTrue(f.fake.questions.isEmpty());assertEquals(1,f.store.updates);assertEquals(0,callbacks);passed++
            }
            val f=fixture(history=true);val q="Расскажи об этом подробнее"
            val (result,callbacks)=call(f,"/онлайн согласен $q",stream)
            assertTrue(savedPair(f,result,q)?.evidenceSummary?.startsWith(onlineEvidence)==false)
            assertTrue(f.fake.questions.isEmpty());assertEquals(1,f.store.updates);assertEquals(0,callbacks);passed++
        }
        assertEquals(8,passed)
        println("AI_PILOT_FAKE_CONTROL case=context cases=8 fakeCalls=0 callbacks=0")
    }

    @Test fun furtherPreferenceAndConversationChangesDoNotCommitStalePilotReply()=runBlocking {
        val changes=listOf<(AiSnapshot)->AiSnapshot>(
            {it.copy(preferences=it.preferences.copy(providerMode=AiProviderMode.ONLY_LOCAL))},
            {it.copy(preferences=it.preferences.copy(usePersonalData=!it.preferences.usePersonalData))},
            {it.copy(preferences=it.preferences.copy(userProfile=AiUserProfile(customNotes="new-synthetic-profile")))},
            {it.copy(conversations=emptyList())})
        var before=0;var during=0
        for(transform in changes)for(inFlight in listOf(false,true))for(stream in listOf(false,true)){
            val f=fixture();val expected=transform(f.initial)
            if(inFlight)f.fake.onRequest={f.store.external(transform)}
            else f.store.beforeLoad={n->if(n==2)f.store.external(transform)}
            val (result,callbacks)=call(f,stream=stream)
            assertTrue(result is AiWriteResult.Failure);assertEquals(expected,f.store.snapshot)
            assertEquals(1,f.store.externalChanges);assertEquals(0,callbacks)
            if(inFlight){assertEquals(listOf(question),f.fake.questions);during++}
            else {assertTrue(f.fake.questions.isEmpty());assertEquals(0,f.store.updates);before++}
        }
        assertEquals(8,before);assertEquals(8,during)
        println("AI_PILOT_FAKE_CONTROL case=changes before=8 during=8 fakeCalls=8 callbacks=0")
    }

    @Test fun pilotRemoteEvidenceSurvivesActualSharedPreferencesReopenAndConsentRevocation()=runBlocking {
        verifyDurablePilotOutcome(AiOnlinePilotOutcome.Answer("$remoteAnswer пароль: syntheticOutputSecret"),stream=false,remote=true)
    }

    @Test fun pilotOfflineFallbackEvidenceSurvivesActualSharedPreferencesReopenAndConsentRevocation()=runBlocking {
        verifyDurablePilotOutcome(AiOnlinePilotOutcome.Unavailable,stream=true,remote=false)
    }

    private suspend fun verifyDurablePilotOutcome(outcome:AiOnlinePilotOutcome,stream:Boolean,remote:Boolean) {
        val context=ApplicationProvider.getApplicationContext<Context>()
        assertTrue(context.javaClass==Application::class.java&&context===RuntimeEnvironment.getApplication())
        shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(Manifest.permission.INTERNET)
        assertEquals(PackageManager.PERMISSION_DENIED,context.checkSelfPermission(Manifest.permission.INTERNET))
        // Own an isolated synthetic preference file; never open the canonical app AI namespace.
        val name="ai_pilot_durable_test_"+java.util.UUID.randomUUID().toString()
        assertNotEquals(SharedPreferencesAiStorage.PREFERENCES_NAME,name)
        val prefs=context.getSharedPreferences(name,Context.MODE_PRIVATE)
        assertTrue(prefs.all.isEmpty())
        try {
            val storage=SharedPreferencesAiStorage(prefs)
            val fake=FakeTransport(outcome)
            val writer=buildRepository(context,storage,fake)
            assertNull(writer.localLlmProvider)
            assertTrue(writer.updateProviderMode(AiProviderMode.AUTO) is AiWriteResult.Saved)
            assertTrue(writer.updateCloudSettings("",true) is AiWriteResult.Saved)
            val created=writer.createConversation() as AiWriteResult.Saved
            val id=created.snapshot.conversations.single().id
            assertTrue(created.snapshot.preferences.isCloudConsentGranted)
            assertTrue(created.snapshot.preferences.userCloudApiKey.isEmpty())
            val rawQuestion="$question пароль: syntheticInputSecret"
            val sanitizedQuestion="$question пароль: [скрыто]"
            assertEquals(sanitizedQuestion,sanitizeAiText(rawQuestion))
            var callbacks=0
            val result=if(stream)writer.askStream(id,"/онлайн согласен $rawQuestion",AiMode.LOCAL){callbacks++}
                else writer.ask(id,"/онлайн согласен $rawQuestion",AiMode.LOCAL)
            assertTrue(result is AiWriteResult.Saved)
            assertEquals(listOf(sanitizedQuestion),fake.questions);assertEquals(0,callbacks)
            val written=(result as AiWriteResult.Saved).snapshot
            val pair=written.conversations.single().messages
            assertEquals(2,pair.size);assertEquals(AiMessageRole.USER,pair.first().role)
            assertEquals(sanitizedQuestion,pair.first().text);assertEquals(AiMessageRole.ASSISTANT,pair.last().role)
            val answer=pair.last()
            assertTrue(answer.sources.isEmpty());assertNull(answer.actionDraft)
            if(remote){
                assertEquals(onlineEvidence,answer.evidenceSummary)
                assertEquals("$remoteAnswer пароль: [скрыто]",answer.text)
            }else{
                assertTrue(answer.evidenceSummary.startsWith(offlineEvidence));assertTrue(answer.text.isNotBlank())
                assertFalse(answer.text.contains(remoteAnswer));assertFalse(answer.evidenceSummary.startsWith(onlineEvidence))
            }
            // Inspect only the owned synthetic JSON, never print its contents or generated IDs.
            fun checkEncodedPair() {
                val raw=requireNotNull(prefs.getString(SharedPreferencesAiStorage.SNAPSHOT_KEY,null))
                assertEquals(setOf(SharedPreferencesAiStorage.SNAPSHOT_KEY),prefs.all.keys)
                assertFalse(raw.contains("syntheticInputSecret"));assertFalse(raw.contains("syntheticOutputSecret"))
                assertFalse(raw.contains("/онлайн согласен"))
                val document=org.json.JSONObject(raw)
                assertEquals(1,document.getInt("schemaVersion"))
                assertEquals("",document.getJSONObject("preferences").getString("userCloudApiKey"))
                val messages=document.getJSONArray("conversations").getJSONObject(0).getJSONArray("messages")
                assertEquals(2,messages.length());assertEquals(sanitizedQuestion,messages.getJSONObject(0).getString("text"))
                val stored=messages.getJSONObject(1)
                assertEquals(answer.text,stored.getString("text"));assertEquals(answer.evidenceSummary,stored.getString("evidenceSummary"))
                assertTrue(stored.isNull("actionDraft"));assertEquals(0,stored.getJSONArray("sources").length())
            }
            checkEncodedPair()
            val reopened=buildRepository(context,SharedPreferencesAiStorage(context.getSharedPreferences(name,Context.MODE_PRIVATE)),null)
            assertNull(reopened.localLlmProvider)
            val observed=(reopened.load() as AiLoadResult.Success).snapshot
            assertEquals(written,observed)
            assertTrue(reopened.updateCloudSettings("",false) is AiWriteResult.Saved)
            val finalReader=buildRepository(context,SharedPreferencesAiStorage(context.getSharedPreferences(name,Context.MODE_PRIVATE)),null)
            val revoked=(finalReader.load() as AiLoadResult.Success).snapshot
            assertFalse(revoked.preferences.isCloudConsentGranted);assertTrue(revoked.preferences.userCloudApiKey.isEmpty())
            assertEquals(pair,revoked.conversations.single().messages);checkEncodedPair()
            val priorRaw=prefs.getString(SharedPreferencesAiStorage.SNAPSHOT_KEY,null)
            assertTrue(finalReader.ask(id,command,AiMode.LOCAL) is AiWriteResult.Failure)
            assertTrue(finalReader.askStream(id,command,AiMode.LOCAL){callbacks++} is AiWriteResult.Failure)
            assertEquals(priorRaw,prefs.getString(SharedPreferencesAiStorage.SNAPSHOT_KEY,null));assertEquals(0,callbacks)
            assertEquals(revoked,(finalReader.load() as AiLoadResult.Success).snapshot)
            assertEquals(listOf(sanitizedQuestion),fake.questions)
            // Ordinary offline request still saves through the default repository, without pilot evidence.
            val ordinary=finalReader.ask(id,"Можно ли есть неизвестный гриб?",AiMode.LOCAL)
            assertTrue(ordinary is AiWriteResult.Saved)
            val after=(SharedPreferencesAiStorage(context.getSharedPreferences(name,Context.MODE_PRIVATE)).load() as AiLoadResult.Success).snapshot
            val all=after.conversations.single().messages
            assertEquals(4,all.size);assertEquals(pair,all.take(2))
            assertTrue(all.last().text.contains("Я не могу определить съедобность"))
            assertTrue(all.last().evidenceSummary.startsWith("Офлайн-справка DALVETER."))
            assertEquals(listOf(sanitizedQuestion),fake.questions);assertEquals(0,callbacks)
        } finally {
            assertTrue(prefs.edit().clear().commit());assertTrue(prefs.all.isEmpty())
            assertTrue(context.deleteSharedPreferences(name))
            assertTrue(context.getSharedPreferences(name,Context.MODE_PRIVATE).all.isEmpty())
        }
        println("AI_PILOT_DURABLE_OK remote=$remote stream=$stream actualCodec=1 reopened=2 revoked=1 pair=2 fakeCalls=1 defaultDenied=2 ordinaryRisk=1 rawSecretAbsent=1 cleanup=1 callbacks=0")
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
