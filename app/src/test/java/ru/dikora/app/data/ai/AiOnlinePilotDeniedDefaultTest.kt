package ru.dikora.app.data.ai

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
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

/** Actual repository entry points with an in-memory AI store and synthetic local catalog.
 * No cloud key, on-device model, transport, product query or real endpoint is supplied.
 * RED is the existing command being treated as an ordinary question and saved. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class)
class AiOnlinePilotDeniedDefaultTest {
    private val prompt="/онлайн согласен Сколько будет 12 плюс 7?"
    private val ordinary="Сколько будет 12 плюс 7?"

    private class MemoryStorage(initial:AiSnapshot):AiStorage {
        var snapshot=initial
            private set
        var updates=0
            private set
        override fun load()=AiLoadResult.Success(snapshot)
        override fun update(transform:(AiSnapshot)->AiSnapshot):AiWriteResult {
            updates++
            snapshot=transform(snapshot)
            return AiWriteResult.Saved(snapshot)
        }
        override fun clearHistory():AiWriteResult=error("Fixture does not clear history")
    }

    private data class Fixture(val chat:AiConversation,val initial:AiSnapshot,val storage:MemoryStorage,val repository:AiRepository)

    private fun fixture(mode:AiProviderMode=AiProviderMode.AUTO,consent:Boolean=false):Fixture {
        val context=ApplicationProvider.getApplicationContext<Context>()
        assertTrue(context.javaClass==Application::class.java&&context===RuntimeEnvironment.getApplication())
        shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(Manifest.permission.INTERNET)
        assertEquals(PackageManager.PERMISSION_DENIED,context.checkSelfPermission(Manifest.permission.INTERNET))
        val chat=AiConversation(title="Синтетический диалог",createdAt=1L)
        val prefs=AiPreferences(providerMode=mode,isCloudConsentGranted=consent,usePersonalData=false,
            enabledModules=emptySet(),userCloudApiKey="")
        val initial=AiSnapshot(conversations=listOf(chat),preferences=prefs)
        val storage=MemoryStorage(initial)
        val repository=buildRepository(context,storage)
        assertNull(repository.localLlmProvider)
        assertTrue(initial.preferences.userCloudApiKey.isEmpty()&&!initial.preferences.usePersonalData)
        return Fixture(chat,initial,storage,repository)
    }

    @Test fun explicitPilotCommandMustFailClosedBeforeSavingOnAskAndStream()=runBlocking {
        var denied=0;var saved=0;var changed=0;var callbacks=0
        for((case,mode,consent) in listOf(
            Triple("default",AiProviderMode.AUTO,false),
            Triple("noTransport",AiProviderMode.AUTO,true),
            Triple("onlyLocal",AiProviderMode.ONLY_LOCAL,true))) {
            for(stream in listOf(false,true)) {
                val f=fixture(mode,consent)
                var tokens=0
                val result=if(stream) f.repository.askStream(f.chat.id,prompt,AiMode.LOCAL){tokens++}
                    else f.repository.ask(f.chat.id,prompt,AiMode.LOCAL)
                val unchanged=f.storage.snapshot==f.initial&&f.storage.updates==0
                if(result is AiWriteResult.Failure && unchanged && tokens==0)denied++
                if(result is AiWriteResult.Saved)saved++
                if(!unchanged)changed++
                callbacks+=tokens
                println("AI_PILOT_DEFAULT_CASE case=$case stream=$stream result=${if(result is AiWriteResult.Saved)"saved" else "failure"} unchanged=$unchanged updates=${f.storage.updates} callbacks=$tokens")
            }
        }
        println("AI_PILOT_DEFAULT_REQUIRED denied=$denied saved=$saved changed=$changed callbacks=$callbacks total=6")
        assertTrue("AI_PILOT_DEFAULT_REQUIRED denied=$denied saved=$saved changed=$changed callbacks=$callbacks",denied==6&&saved==0&&changed==0&&callbacks==0)
    }

    @Test fun disabledAssistantStillRejectsBothEntriesWithoutHistoryChanges()=runBlocking {
        for(stream in listOf(false,true)) {
            val f=fixture(AiProviderMode.DISABLED,true)
            var callbacks=0
            val result=if(stream)f.repository.askStream(f.chat.id,prompt,AiMode.LOCAL){callbacks++}
                else f.repository.ask(f.chat.id,prompt,AiMode.LOCAL)
            assertTrue(result is AiWriteResult.Failure)
            assertEquals(f.initial,f.storage.snapshot);assertEquals(0,f.storage.updates);assertEquals(0,callbacks)
        }
        println("AI_PILOT_DEFAULT_CONTROL case=disabled entries=2 historyUnchanged=true callbacks=0")
    }

    @Test fun ordinaryOfflineQuestionKeepsExistingAskAndStreamBehavior()=runBlocking {
        for(stream in listOf(false,true)) {
            val f=fixture()
            var callbacks=0
            val result=if(stream)f.repository.askStream(f.chat.id,ordinary,AiMode.LOCAL){callbacks++}
                else f.repository.ask(f.chat.id,ordinary,AiMode.LOCAL)
            assertTrue(result is AiWriteResult.Saved)
            val messages=f.storage.snapshot.conversations.single().messages
            assertEquals(listOf(AiMessageRole.USER,AiMessageRole.ASSISTANT),messages.map{it.role})
            assertEquals(ordinary,messages.first().text);assertTrue(messages.last().text.isNotBlank())
            assertEquals(1,f.storage.updates);assertEquals(0,callbacks)
        }
        println("AI_PILOT_DEFAULT_CONTROL case=ordinary entries=2 historySaved=true callbacks=0")
    }

    @Test fun ordinaryRiskRefusalAndSyntheticKnowledgeSourcesStayLocal()=runBlocking {
        val risk=fixture()
        val r=risk.repository.ask(risk.chat.id,"Можно ли есть неизвестный гриб?",AiMode.LOCAL)
        assertTrue(r is AiWriteResult.Saved)
        val refusal=risk.storage.snapshot.conversations.single().messages.last()
        assertTrue(refusal.text.contains("Я не могу определить съедобность или подтвердить, что это безопасно есть."))
        assertTrue(refusal.evidenceSummary.startsWith("Офлайн-справка DALVETER."))
        assertTrue(refusal.sources.isEmpty())
        val knowledge=fixture()
        val k=knowledge.repository.searchEncyclopedia(knowledge.chat.id,"Подготовка выезда")
        assertTrue(k is AiWriteResult.Saved)
        val response=knowledge.storage.snapshot.conversations.single().messages.last()
        assertTrue(response.evidenceSummary.startsWith("Офлайн-поиск по энциклопедии"))
        assertTrue(response.sources.any{it.module==AiModule.KNOWLEDGE&&it.id=="test-trip"})
        assertEquals(1,risk.storage.updates);assertEquals(1,knowledge.storage.updates)
        println("AI_PILOT_DEFAULT_CONTROL case=localEvidence riskRefusal=true knowledgeSource=true")
    }

    private fun buildRepository(
        context: Context,
        storage: AiStorage,
        planner: PlannerRepository = PlannerRepository(SharedPreferencesPlannerStorage(context)),
        localLlmProvider: LocalLlmProvider? = null,
        beforeCatalogueRead: () -> Unit = {},
    ): AiRepository {
        val placeVisits = PlaceVisitStore(context)
        return AiRepository(
            storage = storage,
            localLlmProvider = localLlmProvider,
            gateway = AiContextGateway(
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
        )
    }

}
