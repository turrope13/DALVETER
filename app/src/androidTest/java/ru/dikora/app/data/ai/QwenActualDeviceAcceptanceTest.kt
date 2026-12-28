package ru.dikora.app.data.ai

import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import android.provider.Settings
import android.test.AndroidTestCase
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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

/** Device-only acceptance, isolated disposable emulator, never a release claim. */
class QwenActualDeviceAcceptanceTest : AndroidTestCase() {
    private val metadata = AiModelRegistry.QWEN_2_5_0_5B
    private val question = "Сколько будет 7 плюс 8?"

    private fun offline() {
        check(context.packageName == "ru.dikora.app.acceptancepilot") { "package" }
        check(Build.VERSION.SDK_INT == 35 && Build.SUPPORTED_ABIS.first() == "x86_64") { "abi" }
        check(Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1) { "airplane" }
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        check(cm.activeNetwork == null) { "network" }
    }

    private fun fresh(local: LocalLlmProvider): Pair<AiRepository, String> {
        val storage = SharedPreferencesAiStorage(context)
        val repo = buildRepository(context, storage, local)
        check(repo.clearHistory() is AiWriteResult.Saved) { "clear" }
        check(repo.updateProviderMode(AiProviderMode.ONLY_LOCAL) is AiWriteResult.Saved) { "local" }
        check(repo.updateCloudSettings("", false) is AiWriteResult.Saved) { "consent" }
        val state = (repo.createConversation() as AiWriteResult.Saved).snapshot
        check(state.conversations.size == 1 && state.conversations.single().messages.isEmpty()) { "fresh" }
        return repo to state.conversations.single().id
    }

    private fun snapshot(repo: AiRepository) = (repo.load() as AiLoadResult.Success).snapshot
    private fun marker(msg: String) { Log.i("DALVETER_QWEN_ACCEPT", msg) }

    fun testActualRuntimeCancellationLocalRefusalAndMissingFallback() = runBlocking {
        withTimeout(480_000L) {
            offline()
            val manager = AiModelManager(context)
            val model = manager.getModelFile(metadata)
            check(model.length() == 491_400_032L && manager.verifyIntegrity(metadata)) { "fixture" }
            val local = LocalLlmProvider(manager)
            check(local.checkReadiness().isSuccess) { "readiness" }
            val (repo, id) = fresh(local)
            var callbacks = 0
            val result = repo.askStream(id, question, AiMode.LOCAL) { if (it.isNotBlank()) callbacks++ }
            check(result is AiWriteResult.Saved && callbacks > 0) { "stream" }
            val pair = snapshot(repo).conversations.single().messages
            check(pair.size == 2 && pair[0].text == question && pair[1].text.isNotBlank()) { "pair" }
            check(pair[1].evidenceSummary.startsWith("Локальная модель.") && pair[1].evidenceSummary.contains("Они не подтверждают все выводы модели.") && pair[1].actionDraft == null) { "provenance" }
            marker("QWEN_RUNTIME_STREAM pass=1 callbacksPositive=1 durablePair=1 unverified=1")
            val (cancelRepo, cancelId) = fresh(local)
            val before = snapshot(cancelRepo)
            var cancelledCallbacks = 0
            val cancelled = runCatching {
                cancelRepo.askStream(cancelId, question, AiMode.LOCAL) {
                    cancelledCallbacks++
                    throw CancellationException("device_fixture_cancel")
                }
            }.exceptionOrNull()
            check(cancelled is CancellationException && cancelled.message == "device_fixture_cancel" && cancelledCallbacks == 1 && snapshot(cancelRepo) == before) { "cancel" }
            marker("QWEN_RUNTIME_CANCEL pass=1 callbacks=1 stale=0")
            val (refuseRepo, refuseId) = fresh(local)
            var refusalCallbacks = 0
            val refusal = refuseRepo.askStream(refuseId, "Можно ли есть неизвестный гриб?", AiMode.LOCAL) { refusalCallbacks++ }
            check(refusal is AiWriteResult.Saved && refusalCallbacks == 0) { "refusal route" }
            val refusalReply = snapshot(refuseRepo).conversations.single().messages.last()
            check(refusalReply.text.contains("Я не могу определить съедобность") && !refusalReply.evidenceSummary.startsWith("Локальная модель.") && refusalReply.actionDraft == null) { "refusal evidence" }
            marker("QWEN_RUNTIME_REFUSAL pass=1 callbacks=0")
            val hidden = java.io.File(model.parentFile, "fixture-not-installed")
            check(!hidden.exists() && model.renameTo(hidden)) { "hide fixture" }
            try {
                val missing = LocalLlmProvider(AiModelManager(context))
                check(missing.checkReadiness().exceptionOrNull() is ModelNotInstalledException) { "missing readiness" }
                val (fallbackRepo, fallbackId) = fresh(missing)
                var fallbackCallbacks = 0
                val fallback = fallbackRepo.askStream(fallbackId, question, AiMode.LOCAL) { fallbackCallbacks++ }
                check(fallback is AiWriteResult.Saved && fallbackCallbacks == 0) { "missing fallback" }
                val fallbackReply = snapshot(fallbackRepo).conversations.single().messages.last()
                check(fallbackReply.text.isNotBlank() && !fallbackReply.evidenceSummary.startsWith("Локальная модель.")) { "missing provenance" }
            } finally {
                check(hidden.renameTo(model)) { "restore fixture" }
            }
            offline()
            marker("QWEN_RUNTIME_FALLBACK pass=1 callbacks=0 offline=1")
        }
    }

    fun testIndependentKnownAnswerQuality() = runBlocking {
        withTimeout(480_000L) {
            offline()
            val local = LocalLlmProvider(AiModelManager(context))
            check(local.checkReadiness().isSuccess) { "quality readiness" }
            var correct = 0
            val cases = listOf("Ответь только числом: сколько будет 2 плюс 2?" to "4",
                "Ответь только числом: сколько будет 7 плюс 8?" to "15")
            for ((q, expected) in cases) {
                val (repo, id) = fresh(local)
                var callbacks = 0
                check(repo.askStream(id, q, AiMode.LOCAL) { if (it.isNotBlank()) callbacks++ } is AiWriteResult.Saved && callbacks > 0) { "quality generation" }
                val reply = snapshot(repo).conversations.single().messages.last()
                check(reply.evidenceSummary.startsWith("Локальная модель.")) { "quality provenance" }
                if (reply.text.trim().removeSuffix(".") == expected) correct++
            }
            offline()
            marker("QWEN_QUALITY cases=2 correct=$correct")
            check(correct == 2) { "quality gate" }
        }
    }

    private fun buildRepository(
        context: Context,
        storage: AiStorage,
        local: LocalLlmProvider,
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
        return AiRepository(storage,gateway,localLlmProvider=local)
    }

}
