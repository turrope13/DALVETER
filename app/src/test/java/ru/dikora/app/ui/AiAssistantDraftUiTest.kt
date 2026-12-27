package ru.dikora.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import android.content.ContextWrapper
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.InternalPlacePhotoStorage
import ru.dikora.app.data.LocalPlaceRepository
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.ai.AiContextGateway
import ru.dikora.app.data.ai.AiConversation
import ru.dikora.app.data.ai.AiLoadResult
import ru.dikora.app.data.ai.AiLaunchContext
import ru.dikora.app.data.ai.AiMessage
import ru.dikora.app.data.ai.AiMessageRole
import ru.dikora.app.data.ai.AiMode
import ru.dikora.app.data.ai.AiModule
import ru.dikora.app.data.ai.AiModelManager
import ru.dikora.app.data.ai.AiModelRegistry
import ru.dikora.app.data.ai.AiProviderMode
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import ru.dikora.app.data.ai.AiRepository
import ru.dikora.app.data.ai.AiStorage
import ru.dikora.app.data.ai.AiWriteResult
import ru.dikora.app.data.ai.LocalLlmProvider
import ru.dikora.app.data.ai.SharedPreferencesAiStorage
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
import ru.dikora.app.data.planner.PlannerPlanDraft
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.planner.PlannerTripType
import ru.dikora.app.data.planner.PlannerTripLinksStore
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.safety.SharedPreferencesSafetyStorage
import ru.dikora.app.data.weather.SharedPreferencesWeatherStorage
import ru.dikora.app.data.weather.WeatherPhotoStore
import ru.dikora.app.data.weather.WeatherRepository
import ru.dikora.app.ui.screens.AiAssistantScreen
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AiAssistantDraftUiTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    @Config(qualifiers = "w411dp-h1000dp-mdpi")
    fun onlyAUserQuestionCanBeReusedAndReuseNeverSubmitsOrReplacesADraft() {
        val userText = "Где посмотреть карту?"
        val answerText = "Синтетический ответ."
        val messages = listOf(
            AiMessage(role = AiMessageRole.USER, text = userText, createdAt = 2L),
            AiMessage(role = AiMessageRole.ASSISTANT, text = answerText, createdAt = 3L),
        )
        val chat = AiConversation(title = "Тест черновика", createdAt = 1L, updatedAt = 3L, messages = messages)
        showAssistant(chat)
        waitFor(hasText(userText))
        compose.onNodeWithText(answerText).assertExists()
        compose.onAllNodes(hasText("Повторить")).assertCountEquals(0)
        val reuse = hasText("В черновик")
        compose.onAllNodes(reuse).assertCountEquals(1)
        val storage = SharedPreferencesAiStorage(ApplicationProvider.getApplicationContext<Context>())
        fun snapshot() = (storage.load() as AiLoadResult.Success).snapshot
        val before = snapshot()

        compose.onNode(reuse).assertIsEnabled().performClick()
        compose.onNode(hasSetTextAction() and editableText(userText)).assertExists()
        compose.onNode(reuse).assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).performTextInput(" Ещё вопрос.")
        compose.onNode(reuse).assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).assertTextContains("Ещё вопрос.", substring = true)
        assertEquals(before, snapshot())
    }

    @Test
    fun offlineGuidePreservesDraftAndCreatesNoHistory() {
        showAssistant()
        waitFor(hasSetTextAction())
        compose.onNode(hasSetTextAction()).performTextInput("Мой черновик")
        compose.onNodeWithText("Офлайн-справка").performClick()
        compose.onNodeWithText("Что видно на карте без сети?").assertExists()
        compose.onNodeWithText("Natural Earth", substring = true).assertExists()
        compose.onNodeWithText("Закрыть справку").performClick()
        compose.onNode(hasSetTextAction()).assertTextContains("Мой черновик")
        compose.onNodeWithText("История (0)").assertExists()
    }

    @Test
    fun offlineGuideRejectsUnsupportedAdviceAndPersistsBothReplies() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = SharedPreferencesAiStorage(context)
        val chat = AiConversation(title = "Проверка", createdAt = 1L)
        assertTrue(storage.update { it.copy(conversations = listOf(chat)) } is AiWriteResult.Saved)
        val repository = buildRepository(context, storage) { error("Не нужен доступ к каталогу") }
        val mode = ru.dikora.app.data.ai.AiMode.LOCAL
        runBlocking {
            assertTrue(repository.ask(chat.id, "Съедобен ли гриб?", mode) is AiWriteResult.Saved)
            val reply = repository.askStream(chat.id, "Можно ловить щуку?", mode) { error("Не нужна генерация") }
            assertTrue(reply is AiWriteResult.Saved)
        }
        val reloaded = SharedPreferencesAiStorage(context).load() as ru.dikora.app.data.ai.AiLoadResult.Success
        val replies = reloaded.snapshot.conversations.single().messages.filter { it.role == AiMessageRole.ASSISTANT }
        assertTrue(replies.size == 2 && replies.all { it.sources.isEmpty() && it.actionDraft == null })
        assertTrue(replies.first().text.contains("не могу определить"))
        assertTrue(replies.last().text.contains("Нет официального источника"))
    }

    @Test
    @Config(qualifiers = "w411dp-h1000dp-mdpi")
    fun reviewedRussianFishingQuestionUsesOfflineGuideWithSourcesWithoutModelPreflight() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val question = "Объясни по-русски разницу между спиннингом и поплавочной удочкой"
        val nysdec = "https://dec.ny.gov/things-to-do/freshwater-fishing/learn-to-fish/tips-skills/basics"
        val rbff = "https://www.takemefishing.org/how-to-fish/fishing-with-lures/cast-and-retrieve-fishing/"
        val guideLabel = "Справка DALVETER · без нейросети"
        val storage = SharedPreferencesAiStorage(context)
        val chat = AiConversation(title = "Офлайн-справка", createdAt = 1L)
        assertTrue(storage.update {
            it.copy(
                conversations = listOf(chat),
                preferences = it.preferences.copy(
                    providerMode = AiProviderMode.ONLY_LOCAL,
                    mode = AiMode.LOCAL,
                    usePersonalData = false,
                    enabledModules = emptySet(),
                    isCloudConsentGranted = false,
                    userCloudApiKey = "",
                ),
            )
        } is AiWriteResult.Saved)

        val modelFileLookups = AtomicInteger()
        val modelDirectory = Files.createTempDirectory(context.cacheDir.toPath(), "fishing-guide-no-model-").toFile()
        val modelContext = object : ContextWrapper(context) {
            override fun getFilesDir(): File {
                modelFileLookups.incrementAndGet()
                return modelDirectory
            }
        }
        val modelManager = AiModelManager(modelContext)
        val modelProvider = LocalLlmProvider(modelManager)
        // The observer must see even readiness checks; no GGUF or JNI is needed for this control.
        assertTrue("The fixture must exercise the model-file preflight", modelManager.isAbiSupported())
        assertFalse("The temporary model directory must not contain model weights", modelProvider.isReady())
        assertTrue("Readiness did not use the observable directory", modelFileLookups.get() > 0)
        modelFileLookups.set(0)

        val catalogueReads = AtomicInteger()
        val repository = buildRepository(context, storage, localLlmProvider = modelProvider) {
            catalogueReads.incrementAndGet()
        }
        val streamedTokens = mutableListOf<String>()
        val result = runBlocking {
            repository.askStream(chat.id, question, AiMode.LOCAL) { streamedTokens += it }
        }
        assertTrue("The app repository did not save the reply: $result", result is AiWriteResult.Saved)
        assertTrue("Guide must not emit generated tokens", streamedTokens.isEmpty())
        assertEquals("Guide must bypass model-file preflight", 0, modelFileLookups.get())
        assertEquals("Guide must bypass the knowledge catalogue", 0, catalogueReads.get())

        val reloaded = SharedPreferencesAiStorage(context).load() as AiLoadResult.Success
        assertEquals((result as AiWriteResult.Saved).snapshot, reloaded.snapshot)
        val messages = reloaded.snapshot.conversations.single { it.id == chat.id }.messages
        assertEquals(listOf(AiMessageRole.USER, AiMessageRole.ASSISTANT), messages.map { it.role })
        assertEquals(question, messages.first().text)
        val reply = messages.last()
        assertTrue(reply.evidenceSummary.startsWith("Офлайн-справка DALVETER."))
        assertTrue(reply.text.contains("проводкой"))
        assertTrue(reply.text.contains("показывает поклёвку"))
        assertEquals(listOf(nysdec, rbff), reply.text.lineSequence()
            .mapNotNull { line -> line.indexOf("https://").takeIf { it >= 0 }?.let(line::substring) }
            .toList())
        assertTrue(reply.sources.isEmpty()) // The guide currently renders source URLs inline.
        assertNull(reply.actionDraft)

        // Open the separately reloaded saved reply in the real screen. Background insight reads
        // after mounting Compose are separate from the direct request checked above.
        val reopenedRepository = buildRepository(context, SharedPreferencesAiStorage(context))
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                AiAssistantScreen(reopenedRepository, AiLaunchContext(), onBack = {}, onOpenSource = {})
            }
        }
        waitFor(hasText(guideLabel))
        compose.onNodeWithText(guideLabel).assertExists()
        compose.onNodeWithText(nysdec, substring = true).assertExists()
        compose.onNodeWithText(rbff, substring = true).assertExists()
        compose.onAllNodes(hasText("Модель Qwen2.5 · на телефоне")).assertCountEquals(0)
    }

    @Test
    fun staleEncyclopediaReplyCannotCommitAfterAnotherWriterResetsTheConversation() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = SharedPreferencesAiStorage(context)
        val chat = AiConversation(title = "Тестовый диалог", createdAt = 1L)
        assertTrue(storage.update { it.copy(conversations = listOf(chat)) } is AiWriteResult.Saved)
        val secondWriter = buildRepository(context, SharedPreferencesAiStorage(context))
        var reset: AiWriteResult.Saved? = null
        val repository = buildRepository(context, storage) {
            // The request has read its original snapshot, but has not reached its history write.
            if (reset == null) reset = secondWriter.clearConversationContext(chat.id) as AiWriteResult.Saved
        }
        val query = "Подготовка выезда"
        val stale = repository.searchEncyclopedia(chat.id, query)
        val expected = requireNotNull(reset) { "Каталог должен быть прочитан во время запроса" }.snapshot
        assertTrue("The in-flight reply must be rejected", stale is AiWriteResult.Failure)
        fun reload() = (SharedPreferencesAiStorage(context).load() as AiLoadResult.Success).snapshot
        assertEquals(expected, reload())

        // Control: the identical request started *after* reset may persist exactly one pair.
        assertTrue(repository.searchEncyclopedia(chat.id, query) is AiWriteResult.Saved)
        val saved = reload().conversations.single()
        assertEquals(expected.conversations.single().contextResetAt, saved.contextResetAt)
        assertEquals(listOf(AiMessageRole.USER, AiMessageRole.ASSISTANT), saved.messages.map { it.role })
        assertEquals(query, saved.messages.first().text)
        assertTrue(saved.messages.last().text.isNotBlank())
    }

    @Test
    fun restoresSeparateDraftsAndClearsOnlyTheSentDraft() {
        var stage = "SHOW_ASSISTANT"
        fun diagnostic(state: String) {
            // Fixed stage and numeric process-local witnesses only; never inspect a stuck Compose tree.
            runCatching {
                val runtime = Runtime.getRuntime()
                println("SYSTEMIC_COMPOSE_METHOD_RESULT scope=ai state=$state stage=$stage " +
                    "loader=${System.identityHashCode(javaClass.classLoader).toUInt().toLong()} " +
                    "heapUsed=${runtime.totalMemory() - runtime.freeMemory()} heapMax=${runtime.maxMemory()} threads=${Thread.activeCount()}")
            }
        }
        try {
            val restoration = showAssistant(
                AiConversation(title = "Первый диалог", createdAt = 2L),
                AiConversation(title = "Второй диалог", createdAt = 1L)
            )
            val firstDraft = "Составь чеклист для выезда"
            val secondDraft = "Что взять в дождь?"

            stage = "WAIT_HISTORY_INITIAL"
            waitFor(hasText("История (2)"))
            stage = "INPUT_FIRST"
            compose.onNode(hasSetTextAction()).performTextInput(firstDraft)
            stage = "OPEN_SECOND"
            openConversation("Второй диалог")
            stage = "INPUT_SECOND"
            compose.onNode(hasSetTextAction()).performTextInput(secondDraft)

            stage = "RESTORE_STATE"
            restoration.emulateSavedInstanceStateRestore()

            stage = "WAIT_HISTORY_RESTORED"
            waitFor(hasText("История (2)"))
            stage = "ASSERT_SECOND_RESTORED"
            compose.onNode(hasSetTextAction()).assertTextContains(secondDraft)
            stage = "REOPEN_FIRST"
            openConversation("Первый диалог")
            stage = "ASSERT_FIRST_RESTORED"
            compose.onNode(hasSetTextAction()).assertTextContains(firstDraft)
            stage = "SEND_FIRST"
            compose.onNodeWithContentDescription("Отправить")
                .assertIsEnabled().assertIsDisplayed().performClick()
            stage = "WAIT_SENT_DRAFT_CLEARED"
            waitFor(hasSetTextAction() and editableText(""))
            stage = "READ_PERSISTED"
            val persisted = (SharedPreferencesAiStorage(ApplicationProvider.getApplicationContext<Context>()).load()
                as ru.dikora.app.data.ai.AiLoadResult.Success).snapshot
            stage = "CHECK_PERSISTED"
            val sent = persisted.conversations.single { it.messages.any { message -> message.text == firstDraft } }
            assertTrue(sent.messages.any { it.role == AiMessageRole.ASSISTANT })
            assertTrue(persisted.conversations.single { it.title == "Второй диалог" }.messages.isEmpty())
            stage = "REOPEN_SECOND"
            openConversation("Второй диалог")
            stage = "ASSERT_SECOND_RETAINED"
            compose.onNode(hasSetTextAction()).assertTextContains(secondDraft)
            stage = "COMPLETE"
            diagnostic("PASS")
        } catch (failure: Throwable) {
            diagnostic("FAIL")
            throw failure
        }
    }

    @Test
    @Config(qualifiers = "w320dp-h470dp-mdpi")
    fun sendsDraftFromShortScreenAtDoubleFontScale() {
        showAssistant(AiConversation(title = "Проверка отправки", createdAt = 1L), fontScale = 2f)
        val composer = hasSetTextAction()
        val question = "Как работает глобальный поиск?"
        waitFor(composer)
        compose.onNode(composer).assertIsDisplayed().performTextInput(question)
        compose.onNodeWithContentDescription("Отправить")
            .assertIsEnabled().assertIsDisplayed().performClick()
        waitFor(composer and editableText(""))

        val storage = SharedPreferencesAiStorage(ApplicationProvider.getApplicationContext<Context>())
        val messages = (storage.load() as ru.dikora.app.data.ai.AiLoadResult.Success)
            .snapshot.conversations.single().messages
        assertTrue(messages.size == 2 && messages.first().role == AiMessageRole.USER &&
            messages.first().text == question && messages.last().role == AiMessageRole.ASSISTANT)
    }

    @Test
    fun keepsDraftWhenConversationHasReachedItsLimit() {
        val messages = List(AiStorage.MAX_MESSAGES_PER_CONVERSATION) { index ->
            val role = if (index % 2 == 0) AiMessageRole.USER else AiMessageRole.ASSISTANT
            AiMessage(role = role, text = "Сообщение $index", createdAt = index.toLong() + 1)
        }
        showAssistant(AiConversation(title = "Заполненный диалог", createdAt = 1L, updatedAt = 61L, messages = messages))
        val draft = "Сохрани этот вопрос"

        waitFor(hasText("История (1)"))
        compose.onNode(hasSetTextAction()).performTextInput(draft)
        compose.onNodeWithContentDescription("Отправить").performClick()

        waitFor(hasText("Диалог достиг лимита", substring = true))
        compose.onNode(hasSetTextAction()).assertTextContains(draft)
    }

    @Test
    fun anInFlightInsightDropsResultsWhenModuleAccessIsRevoked() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = SharedPreferencesAiStorage(context)
        assertTrue(storage.update {
            it.copy(preferences = it.preferences.copy(usePersonalData = true, enabledModules = setOf(AiModule.PLANNER)))
        } is AiWriteResult.Saved)
        val planner = PlannerRepository(SharedPreferencesPlannerStorage(context))
        val fixture = planner.save(PlannerPlanDraft(
            title = "Синтетический план проверки", type = PlannerTripType.REST, startsAt = 1_700_000_000_000L,
            durationMinutes = 60, placeId = null, notes = "", goals = "", status = PlannerStatus.PLANNED,
            gearKitIds = emptySet()
        )).getOrThrow()
        var revokeOnCatalogueRead = false
        var revoked = false
        val repository = buildRepository(context, storage, planner) {
            if (revokeOnCatalogueRead && !revoked) {
                val written = storage.update { it.copy(preferences = it.preferences.copy(enabledModules = emptySet())) }
                revoked = written is AiWriteResult.Saved
            }
        }
        val stillAllowed = repository.loadInsights().first
        assertTrue("Granted input must produce a real Planner citation",
            stillAllowed.any { insight -> insight.sources.any { it.id == fixture.id } })

        // Planner was already read when the later catalogue lookup revokes access.
        revokeOnCatalogueRead = true
        val (results, _) = repository.loadInsights()
        assertTrue("Expected the synthetic revocation to be committed inside the read", revoked)
        assertFalse("An in-flight result must no longer include the revoked Planner citation",
            results.any { insight -> insight.sources.any { it.module == AiModule.PLANNER } })

        val refreshed = repository.loadInsights().first
        assertFalse(refreshed.any { insight -> insight.sources.any { it.module == AiModule.PLANNER } })
    }

    @Test
    fun inFlightReplyCannotCommitAfterOnlyPermissionsChange() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = SharedPreferencesAiStorage(context)
        val otherWriter = SharedPreferencesAiStorage(context)
        val chat = AiConversation(title = "Синтетический диалог", createdAt = 1L)
        val initial = storage.update {
            it.copy(
                conversations = listOf(chat),
                preferences = it.preferences.copy(
                    usePersonalData = true,
                    enabledModules = setOf(AiModule.JOURNAL, AiModule.GEAR),
                ),
            )
        } as AiWriteResult.Saved
        var revokeJournal = true
        var competingWrite: AiWriteResult? = null
        val repository = buildRepository(context, storage) {
            if (competingWrite == null) {
                // Both requests see a competing write at the same point in catalogue loading.
                competingWrite = otherWriter.update {
                    if (revokeJournal) {
                        it.copy(preferences = it.preferences.copy(enabledModules = setOf(AiModule.GEAR)))
                    } else it
                }
            }
        }
        fun reload() = (SharedPreferencesAiStorage(context).load() as AiLoadResult.Success).snapshot
        val query = "Подготовка выезда"
        val mode = AiMode.KNOWLEDGE
        val expected = initial.snapshot.copy(
            preferences = initial.snapshot.preferences.copy(enabledModules = setOf(AiModule.GEAR)),
        )

        val stale = repository.ask(chat.id, query, mode)
        assertEquals(AiWriteResult.Saved(expected), competingWrite)
        assertTrue("A reply started before the permission change must fail", stale is AiWriteResult.Failure)
        assertEquals(expected, reload())

        // An identical request under current permissions may save after a no-op competing write.
        revokeJournal = false
        competingWrite = null
        val eligible = repository.ask(chat.id, query, mode)
        assertEquals(AiWriteResult.Saved(expected), competingWrite)
        assertTrue("Unchanged permissions must allow the new reply", eligible is AiWriteResult.Saved)
        val saved = reload()
        assertEquals((eligible as AiWriteResult.Saved).snapshot, saved)
        assertEquals(expected.preferences.copy(mode = mode), saved.preferences)
        val conversation = saved.conversations.single()
        assertEquals(chat.id, conversation.id)
        assertEquals(chat.contextResetAt, conversation.contextResetAt)
        assertEquals(listOf(AiMessageRole.USER, AiMessageRole.ASSISTANT), conversation.messages.map { it.role })
        assertEquals(query, conversation.messages.first().text)
        assertTrue(conversation.messages.last().text.isNotBlank())
    }

    @Test
    fun consentTogglesExposeTheirNamesAndStillRequireSave() {
        showAssistant()
        waitFor(hasText("Доступ"))
        compose.onNodeWithText("Доступ").performClick()
        val namedToggle = SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState)
        val master = namedToggle and hasText("Разрешить анализ личных данных")
        val journal = namedToggle and hasText(AiModule.JOURNAL.label)

        compose.onAllNodes(master).assertCountEquals(1)
        compose.onAllNodes(journal).assertCountEquals(1)
        compose.onNode(journal).performScrollTo().assertIsNotEnabled()
        compose.onNode(master).performScrollTo().assertIsOff().performClick().assertIsOn()
        compose.onNode(journal).performScrollTo().assertIsOff().performClick().assertIsOn()

        val store = SharedPreferencesAiStorage(ApplicationProvider.getApplicationContext<Context>())
        val beforeSave = (store.load() as ru.dikora.app.data.ai.AiLoadResult.Success).snapshot.preferences
        assertFalse(beforeSave.usePersonalData)
        assertFalse(AiModule.JOURNAL in beforeSave.enabledModules)

        compose.onNodeWithText("Сохранить локально").performClick()
        waitFor(hasText("Личные данные включены: JOURNAL"))
        val saved = (store.load() as ru.dikora.app.data.ai.AiLoadResult.Success).snapshot.preferences
        assertTrue(saved.usePersonalData)
        assertTrue(AiModule.JOURNAL in saved.enabledModules)
    }

    @Test
    fun localModelDeletionReportsRefusalAndCanBeRetried() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val metadata = AiModelRegistry.QWEN_2_5_0_5B
        val file = AiModelManager(context).getModelFile(metadata)
        val header = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
            .put(byteArrayOf(0x47, 0x47, 0x55, 0x46)).putInt(3).putLong(1).putLong(0).array()
        // Only the 24-byte header is written; the remaining length is a sparse test fixture.
        RandomAccessFile(file, "rw").use {
            it.setLength(metadata.downloadSizeBytes)
            it.write(header)
        }
        try {
            showAssistant()
            val settings = hasText("Авто (Core 3.0)", substring = true)
            waitFor(settings)
            compose.onNode(settings).performClick()
            fun openDeleteConfirmation() {
                compose.onNodeWithText("Удалить модель").performScrollTo().performClick()
                compose.onNodeWithText("Удалить модель?").assertExists()
            }
            openDeleteConfirmation()
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
                compose.onNodeWithText("Удалить").performClick()
                assertTrue("The local file must remain when deletion is refused", file.exists())
                compose.onNodeWithText("Модель Qwen2.5 удалена.").assertDoesNotExist()
                compose.onNodeWithText("Не удалось удалить модель Qwen2.5. Повторите попытку позже.").assertExists()
            }
            openDeleteConfirmation()
            compose.onNodeWithText("Удалить").performClick()
            compose.onNodeWithText("Модель Qwen2.5 удалена.").assertExists()
            assertFalse("Retry after releasing the barrier must delete the synthetic file", file.exists())
        } finally {
            file.delete()
        }
    }

    @Test
    fun wifiEditDoesNotRestoreLocalConsentRevokedWhileProviderDialogWasOpen() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = SharedPreferencesAiStorage(context)
        assertTrue(storage.update {
            it.copy(preferences = it.preferences.copy(usePersonalData = true, enabledModules = setOf(AiModule.PLANNER)))
        } is AiWriteResult.Saved)
        showAssistant()
        val settings = hasText("Авто (Core 3.0)", substring = true)
        waitFor(settings)
        compose.onNode(settings).performClick()
        val wifi = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)
        compose.onNode(wifi).performScrollTo().assertIsOn().performClick().assertIsOff()

        assertTrue(storage.update {
            it.copy(preferences = it.preferences.copy(usePersonalData = false, enabledModules = emptySet()))
        } is AiWriteResult.Saved)
        compose.onNodeWithText("Сохранить").performClick()
        compose.waitUntil(timeoutMillis = 10_000) { !aiPreferencesFrom(storage).downloadOverWifiOnly }
        val saved = aiPreferencesFrom(storage)
        assertFalse("Wi-Fi settings must not restore revoked personal access", saved.usePersonalData)
        assertTrue(saved.enabledModules.isEmpty())
    }

    @Test
    fun localConsentEditDoesNotRestoreCloudConsentRevokedWhilePrivacyDialogWasOpen() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = SharedPreferencesAiStorage(context)
        assertTrue(storage.update {
            it.copy(preferences = it.preferences.copy(isCloudConsentGranted = true))
        } is AiWriteResult.Saved)
        showAssistant()
        waitFor(hasText("Доступ"))
        compose.onNodeWithText("Доступ").performClick()
        val switch = SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState) and
            hasText("Разрешить анализ личных данных")
        compose.onNode(switch).performScrollTo().assertIsOff().performClick().assertIsOn()

        assertTrue(storage.update {
            it.copy(preferences = it.preferences.copy(isCloudConsentGranted = false))
        } is AiWriteResult.Saved)
        compose.onNodeWithText("Сохранить локально").performClick()
        compose.waitUntil(timeoutMillis = 10_000) { aiPreferencesFrom(storage).usePersonalData }
        assertFalse("Local access settings must not restore revoked cloud consent",
            aiPreferencesFrom(storage).isCloudConsentGranted)
    }

    @Test
    fun staleModuleEditDoesNotRestoreAnotherModuleJustRevoked() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = SharedPreferencesAiStorage(context)
        assertTrue(storage.update {
            it.copy(preferences = it.preferences.copy(usePersonalData = true, enabledModules = setOf(AiModule.JOURNAL)))
        } is AiWriteResult.Saved)
        showAssistant()
        waitFor(hasText("Доступ"))
        compose.onNodeWithText("Доступ").performClick()
        val gear = SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState) and hasText(AiModule.GEAR.label)
        compose.onNode(gear).performScrollTo().assertIsOff().performClick().assertIsOn()

        assertTrue(storage.update {
            it.copy(preferences = it.preferences.copy(enabledModules = emptySet()))
        } is AiWriteResult.Saved)
        compose.onNodeWithText("Сохранить локально").performClick()
        val conflict = hasText("Настройки AI изменились после открытия", substring = true)
        compose.waitUntil(timeoutMillis = 10_000) {
            aiPreferencesFrom(storage).enabledModules.isNotEmpty() ||
                compose.onAllNodes(conflict).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue("Reject a stale module draft rather than restoring a revoked module",
            aiPreferencesFrom(storage).enabledModules.isEmpty())
        compose.onNode(conflict).assertExists()
        waitFor(hasText("Личные данные включены: модули не выбраны"))
    }

    private fun aiPreferencesFrom(storage: SharedPreferencesAiStorage) =
        (storage.load() as ru.dikora.app.data.ai.AiLoadResult.Success).snapshot.preferences

    private fun openConversation(title: String) {
        compose.onNodeWithText("История (2)").performClick()
        compose.onNodeWithText(title).performClick()
    }

    private fun waitFor(matcher: SemanticsMatcher) {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun editableText(text: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(text))

    private fun showAssistant(vararg conversations: AiConversation, fontScale: Float? = null): StateRestorationTester {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = SharedPreferencesAiStorage(context)
        assertTrue(storage.update { it.copy(conversations = conversations.toList()) } is AiWriteResult.Saved)
        val repository = buildRepository(context, storage)
        val screen: @Composable () -> Unit = {
            DikoraTheme(darkTheme = false) {
                AiAssistantScreen(repository, AiLaunchContext(), onBack = {}, onOpenSource = {})
            }
        }
        return StateRestorationTester(compose).also { restoration ->
            restoration.setContent {
                if (fontScale == null) screen()
                else CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                    screen()
                }
            }
        }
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
