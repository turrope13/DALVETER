package ru.dikora.app.data.ai

import android.app.Application
import android.content.Context
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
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

/** Standalone PC disclosure is independent of historical OpenRouter consent. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class)
class PcStandaloneDisclosureTest {
    private val question="Придумай одно нейтральное приветствие."
    private val answer="Синтетический ответ."
    private class Fake:AiPcServerTransport {
        var calls=0
        var hook:()->Unit={}
        var seen:String?=null
        override suspend fun ask(question:String,permit:PcServerPermit):PcServerOutcome {
            check(permit.stillCurrent())
            calls++;seen=question;hook()
            return PcServerOutcome.Answer("Синтетический ответ.")
        }
    }
    private data class Fixture(val repo:AiRepository,val storage:AiStorage,val fake:Fake,val id:String){
        fun read()=(storage.load() as AiLoadResult.Success).snapshot
    }
    private suspend fun withFixture(inject:Boolean=true,block:suspend(Fixture)->Unit){
        val context=RuntimeEnvironment.getApplication()
        val name="pc-standalone-"+UUID.randomUUID().toString()
        val prefs=context.getSharedPreferences(name,Context.MODE_PRIVATE)
        val storage=SharedPreferencesAiStorage(prefs)
        val fake=Fake()
        try {
            val repo=buildRepository(context,storage,if(inject)fake else null)
            val state=(repo.createConversation() as AiWriteResult.Saved).snapshot
            block(Fixture(repo,storage,fake,state.conversations.single().id))
        } finally {assertTrue(prefs.edit().clear().commit());context.deleteSharedPreferences(name)}
    }

    @Test fun explicitStandaloneDisclosureNeedsNoByokConsentOrModel()=runBlocking{
        withFixture{f->
            assertFalse(f.read().preferences.isCloudConsentGranted)
            assertTrue(f.repo.canOfferPcServerSession())
            assertNull(f.repo.grantPcServerSession())
            val before=f.read().preferences
            val grant=f.repo.grantPcServerSessionAfterDisclosure()
            assertNotNull(grant)
            assertTrue(f.repo.askPcServer(f.id,question,AiMode.LOCAL,requireNotNull(grant)) is AiWriteResult.Saved)
            val saved=f.read()
            assertEquals(before,saved.preferences)
            assertEquals(question,f.fake.seen);assertEquals(1,f.fake.calls)
            val reply=saved.conversations.single().messages.last()
            assertEquals(answer,reply.text)
            assertEquals("Сервер ПК DALVETER · ответ удалённой модели; факты не проверены.",reply.evidenceSummary)
            assertTrue(reply.sources.isEmpty()&&reply.actionDraft==null)
            requireNotNull(grant).revoke()
            assertTrue(f.repo.askPcServer(f.id,question,AiMode.LOCAL,requireNotNull(grant)) is AiWriteResult.Failure)
            assertEquals(saved,f.read());assertEquals(1,f.fake.calls)
        }
    }

    @Test fun providerModeAndRevocationInvalidateStandaloneSession()=runBlocking{
        withFixture{f->
            val grant=requireNotNull(f.repo.grantPcServerSessionAfterDisclosure())
            assertTrue(f.repo.updateProviderMode(AiProviderMode.ONLY_LOCAL) is AiWriteResult.Saved)
            assertFalse(f.repo.canOfferPcServerSession());assertNull(f.repo.grantPcServerSessionAfterDisclosure())
            assertTrue(f.repo.updateProviderMode(AiProviderMode.AUTO) is AiWriteResult.Saved)
            val before=f.read()
            assertTrue(f.repo.askPcServer(f.id,question,AiMode.LOCAL,grant) is AiWriteResult.Failure)
            assertEquals(before,f.read());assertEquals(0,f.fake.calls)
            val current=requireNotNull(f.repo.grantPcServerSessionAfterDisclosure())
            f.fake.hook={current.revoke()}
            assertTrue(f.repo.askPcServer(f.id,question,AiMode.LOCAL,current) is AiWriteResult.Failure)
            assertEquals(before,f.read());assertEquals(1,f.fake.calls)
        }
    }

    @Test fun offlineEntryNeverInvokesPcOrImplicitCloudAndDefaultIsDisconnected()=runBlocking{
        withFixture{f->
            assertTrue(f.repo.updateCloudSettings("",true) is AiWriteResult.Saved)
            assertTrue(f.repo.askPcServerOffline(f.id,question,AiMode.LOCAL) is AiWriteResult.Saved)
            assertEquals(0,f.fake.calls)
            assertFalse(f.read().conversations.single().messages.last().evidenceSummary.startsWith("Сервер ПК DALVETER · ответ удалённой модели"))
            assertTrue(f.read().preferences.isCloudConsentGranted)
        }
        withFixture(inject=false){f->
            assertFalse(f.repo.canOfferPcServerSession());assertNull(f.repo.grantPcServerSessionAfterDisclosure())
            assertTrue(f.repo.askPcServerOffline(f.id,question,AiMode.LOCAL) is AiWriteResult.Saved)
            assertFalse(f.read().preferences.isCloudConsentGranted)
        }
    }

    private fun buildRepository(
        context: Context,
        storage: AiStorage,
        transport: AiPcServerTransport?,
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
            else AiRepository(storage,gateway,pcServerTransport=transport)
    }

}
