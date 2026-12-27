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

/** Observed per-request denial remains sticky through an actual restored consent setting. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class)
class AiPilotPermitStickyDenialTest {
    @Test fun observedDenialCannotBeReauthorizedByRestoreDuringClose()=runBlocking {
        val context=ApplicationProvider.getApplicationContext<Context>()
        assertTrue(context.javaClass==Application::class.java&&context===RuntimeEnvironment.getApplication())
        shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(Manifest.permission.INTERNET)
        assertEquals(PackageManager.PERMISSION_DENIED,context.checkSelfPermission(Manifest.permission.INTERNET))
        var opens=0;var calls=0;var closes=0;var denied=0;var callbacks=0
        for(stream in listOf(false,true)){
            val name="ai_pilot_sticky_test_"+java.util.UUID.randomUUID().toString()
            assertNotEquals(SharedPreferencesAiStorage.PREFERENCES_NAME,name)
            val prefs=context.getSharedPreferences(name,Context.MODE_PRIVATE);assertTrue(prefs.all.isEmpty())
            try {
                val authority="example.invalid"
                val activeLease=PilotCredentialLease(authority,120_000L,1L,"a".repeat(64))
                val supplier=object:PilotCredentialSupplier {
                    override fun acquire()=activeLease
                    override fun isCurrent(lease:PilotCredentialLease)=lease===activeLease
                }
                lateinit var repo:AiRepository
                var restored:AiSnapshot?=null;var restoredRaw:String?=null
                val exchange=object:PilotExchangeFactory,PilotExchange {
                    override fun open():PilotExchange {
                        opens++
                        val changed=repo.updateCloudSettings("",false)
                        assertTrue(changed is AiWriteResult.Saved);assertFalse((changed as AiWriteResult.Saved).snapshot.preferences.isCloudConsentGranted)
                        return this
                    }
                    override suspend fun execute(request:PilotRequest):PilotExchangeResult {
                        calls++
                        return PilotExchangeResult.Response(PilotResponse(200,"application/json","""{"answer":"Синтетический ответ","confirmed":true}""".toByteArray()))
                    }
                    override fun close(){
                        closes++
                        val result=repo.updateCloudSettings("",true);assertTrue(result is AiWriteResult.Saved)
                        restored=(result as AiWriteResult.Saved).snapshot;restoredRaw=prefs.getString(SharedPreferencesAiStorage.SNAPSHOT_KEY,null)
                    }
                }
                val protocol=AiPilotProtocolClient(PilotTargetApproval("https://example.invalid/v1/ask",authority),supplier,exchange,PilotMonotonicClock{1000L})
                repo=buildRepository(context,SharedPreferencesAiStorage(prefs),AiProtocolPilotTransport(protocol));assertNull(repo.localLlmProvider)
                assertTrue(repo.updateProviderMode(AiProviderMode.AUTO) is AiWriteResult.Saved)
                assertTrue(repo.updateCloudSettings("",true) is AiWriteResult.Saved)
                val original=(repo.createConversation() as AiWriteResult.Saved).snapshot
                val id=original.conversations.single().id;val raw=prefs.getString(SharedPreferencesAiStorage.SNAPSHOT_KEY,null)
                val command="/онлайн согласен Сколько будет 7 плюс 8?"
                val result=if(stream)repo.askStream(id,command,AiMode.LOCAL){callbacks++}else repo.ask(id,command,AiMode.LOCAL)
                val observed=(SharedPreferencesAiStorage(prefs).load() as AiLoadResult.Success).snapshot
                assertTrue(result is AiWriteResult.Failure)
                assertNotNull(restored);assertTrue(restored==original&&observed==original)
                assertTrue(restoredRaw==raw&&prefs.getString(SharedPreferencesAiStorage.SNAPSHOT_KEY,null)==raw)
                assertTrue(observed.conversations.single().messages.isEmpty());assertTrue(supplier.isCurrent(activeLease));denied++
            } finally {
                assertTrue(prefs.edit().clear().commit());assertTrue(prefs.all.isEmpty())
                assertTrue(context.deleteSharedPreferences(name));assertTrue(context.getSharedPreferences(name,Context.MODE_PRIVATE).all.isEmpty())
            }
        }
        assertEquals(2,denied);assertEquals(2,opens);assertEquals(0,calls);assertEquals(2,closes);assertEquals(0,callbacks)
        println("AI_COMPOSITION_CONTROL case=stickyDenial denied=2 opens=2 calls=0 closes=2 restored=2 callbacks=0 cleanup=2")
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
