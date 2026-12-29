package ru.dikora.app.data.ai

import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Job

/** AI Core: coordinates permission-aware context reads, deterministic local analysis and history writes. */
class AiRepository(
    private val storage: AiStorage,
    private val gateway: AiContextGateway,
    private val engine: AiLocalEngine = AiLocalEngine(),
    private val actionEngine: AiActionEngine = gateway.createActionEngine(),
    val internetSearchEngine: InternetSearchEngine = InternetSearchEngine(),
    val cloudProvider: CloudAiProvider = CloudAiProvider(),
    val localLlmProvider: LocalLlmProvider? = null
) {
    private var onlinePilotTransport: AiOnlinePilotTransport? = null

    /** Isolated injection seam. Ordinary construction has no pilot transport. */
    internal constructor(
        storage: AiStorage,
        gateway: AiContextGateway,
        onlinePilotTransport: AiOnlinePilotTransport,
    ) : this(storage, gateway) {
        this.onlinePilotTransport = onlinePilotTransport
    }

    internal constructor(storage: AiStorage, gateway: AiContextGateway, pcServerTransport: AiPcServerTransport,
        localLlmProvider: LocalLlmProvider? = null) : this(storage, gateway, localLlmProvider = localLlmProvider) {
        this.pcServerTransport = pcServerTransport
    }

    private var pcServerTransport: AiPcServerTransport? = null
    private val pcServerOwner = Any()
    private val activePcSession = java.util.concurrent.atomic.AtomicReference<PcServerSessionGrant?>(null)

    internal fun canOfferPcServerSession(): Boolean {
        val prefs=(storage.load() as? AiLoadResult.Success)?.snapshot?.preferences ?: return false
        return pcServerTransport!=null && prefs.providerMode==AiProviderMode.AUTO
    }

    /** Legacy synthetic fixture path; never substitutes BYOK permission for the PC disclosure. */
    internal fun grantPcServerSession(): PcServerSessionGrant? {
        val prefs=(storage.load() as? AiLoadResult.Success)?.snapshot?.preferences ?: return null
        if(!canOfferPcServerSession() || !prefs.isCloudConsentGranted) return null
        return installPcSession(PcServerSessionGrant.create(pcServerOwner))
    }

    /** Explicit affirmative PC disclosure, independent of OpenRouter and any model download. */
    internal fun grantPcServerSessionAfterDisclosure(): PcServerSessionGrant? =
        if(canOfferPcServerSession()) installPcSession(PcServerSessionGrant.afterDisclosure(pcServerOwner)) else null

    private fun installPcSession(grant: PcServerSessionGrant): PcServerSessionGrant {
        activePcSession.getAndSet(grant)?.revoke()
        return grant
    }

    private fun revokePcSessionIfIneligible(result: AiWriteResult): AiWriteResult {
        val prefs=(result as? AiWriteResult.Saved)?.snapshot?.preferences ?: return result
        val current=activePcSession.get()
        if(current!=null && (prefs.providerMode!=AiProviderMode.AUTO ||
                current.requiresCloudConsent() && !prefs.isCloudConsentGranted)) {
            current.revoke()
            activePcSession.compareAndSet(current,null)
        }
        return result
    }

    internal suspend fun askPcServer(conversationId: String, prompt: String, mode: AiMode, grant: PcServerSessionGrant): AiWriteResult =
        askAndSave(conversationId, prompt, mode, encyclopediaOnly = false, pcSession = grant)

    internal suspend fun askPcServerOffline(conversationId: String, prompt: String, mode: AiMode): AiWriteResult =
        askAndSave(conversationId, prompt, mode, encyclopediaOnly = false, pcOfflineOnly = true)

    fun load(): AiLoadResult = storage.load()

    fun updatePreferences(transform: (AiPreferences) -> AiPreferences): AiWriteResult = revokePcSessionIfIneligible(storage.update { snapshot ->
        val next = transform(snapshot.preferences)
        require(next.maxConversations in 5..AiStorage.MAX_CONVERSATIONS) { "Лимит истории должен быть от 5 до ${AiStorage.MAX_CONVERSATIONS} диалогов." }
        require(snapshot.conversations.size <= next.maxConversations) { "Сначала удали диалоги вручную или установи лимит выше; история не очищается автоматически." }
        snapshot.copy(preferences = next, conversations = conversationsAfterPermissionChange(snapshot, next, System.currentTimeMillis()))
    })

    fun updateProviderMode(mode: AiProviderMode): AiWriteResult = revokePcSessionIfIneligible(storage.update { snapshot ->
        snapshot.copy(preferences = snapshot.preferences.copy(providerMode = mode))
    })

    fun updateCloudSettings(apiKey: String, consentGranted: Boolean): AiWriteResult = revokePcSessionIfIneligible(storage.update { snapshot ->
        snapshot.copy(preferences = snapshot.preferences.copy(userCloudApiKey = apiKey.trim(), isCloudConsentGranted = consentGranted))
    })

    fun updateModelSettings(modelId: String, wifiOnly: Boolean): AiWriteResult = storage.update { snapshot ->
        snapshot.copy(preferences = snapshot.preferences.copy(selectedModelId = modelId, downloadOverWifiOnly = wifiOnly))
    }

    suspend fun searchInternetGear(query: String, isOnline: Boolean = true): PriceComparisonReport {
        val snapshot = (storage.load() as? AiLoadResult.Success)?.snapshot ?: AiSnapshot()
        val context = gateway.read(snapshot.preferences, AiLaunchContext(), requested = AiModule.GEAR).restrictToPreferences(snapshot.preferences)
        return internetSearchEngine.searchProducts(query, isOnline, context.records)
    }

    fun createConversation(context: AiLaunchContext = AiLaunchContext()): AiWriteResult = storage.update { snapshot ->
        val now = System.currentTimeMillis()
        val fresh = AiConversation(context = context, title = context.title?.take(100)?.ifBlank { null } ?: "Новый диалог", createdAt = now, updatedAt = now)
        require(snapshot.conversations.size < snapshot.preferences.maxConversations) { "Достигнут лимит диалогов. Удали ненужный диалог вручную перед созданием нового." }
        snapshot.copy(conversations = listOf(fresh) + snapshot.conversations)
    }

    fun deleteConversation(expected: AiConversation): AiWriteResult =
        deleteConfirmedLocalAiConversation(storage, expected)

    fun clearConversationContext(id: String): AiWriteResult = storage.update { snapshot ->
        val conversation = snapshot.conversations.singleOrNull { it.id == id } ?: error("Диалог не найден.")
        val now = System.currentTimeMillis()
        val lastVersion = maxOf(conversation.updatedAt, conversation.contextResetAt ?: 0L,
            conversation.messages.maxOfOrNull { it.createdAt } ?: 0L)
        require(lastVersion < Long.MAX_VALUE) { "Временная версия диалога исчерпана." }
        val resetAt = maxOf(now, lastVersion + 1L)
        val changed = conversation.copy(context = AiLaunchContext(), contextResetAt = resetAt, updatedAt = resetAt)
        snapshot.copy(conversations = snapshot.conversations.map { if (it.id == id) changed else it })
    }

    fun clearHistory(): AiWriteResult = storage.clearHistory()

    fun hideInsight(key: String, hidden: Boolean): AiWriteResult = storage.update { snapshot ->
        require(key.length in 1..80) { "ID вывода AI некорректен." }
        val changed = if (hidden) snapshot.preferences.hiddenInsightKeys + key else snapshot.preferences.hiddenInsightKeys - key
        snapshot.copy(preferences = snapshot.preferences.copy(hiddenInsightKeys = changed))
    }

    fun updateUserProfile(transform: (AiUserProfile) -> AiUserProfile): AiWriteResult = storage.update { snapshot ->
        val updatedProfile = transform(snapshot.preferences.userProfile)
        snapshot.copy(preferences = snapshot.preferences.copy(userProfile = updatedProfile))
    }

    fun resetUserProfile(): AiWriteResult = storage.update { snapshot ->
        snapshot.copy(preferences = snapshot.preferences.copy(userProfile = AiUserProfile()))
    }

    fun rateAnswer(conversationId: String, messageId: String, rating: AiAnswerRating, topic: String? = null): AiWriteResult = storage.update { snapshot ->
        val conversation = snapshot.conversations.singleOrNull { it.id == conversationId } ?: error("Диалог не найден.")
        require(conversation.messages.count { it.id == messageId && it.role == AiMessageRole.ASSISTANT } == 1) { "Ответ AI не найден." }
        val changed = conversation.copy(messages = conversation.messages.map { if (it.id == messageId) it.copy(rating = rating) else it }, updatedAt = System.currentTimeMillis())
        val updatedFeedback = if (topic != null) {
            snapshot.preferences.feedbackProfile.withRating(topic, rating)
        } else {
            snapshot.preferences.feedbackProfile
        }
        snapshot.copy(
            preferences = snapshot.preferences.copy(feedbackProfile = updatedFeedback),
            conversations = snapshot.conversations.map { if (it.id == conversationId) changed else it }
        )
    }

    suspend fun applyActionDraft(conversationId: String, messageId: String): Result<String> {
        val before = (storage.load() as? AiLoadResult.Success)?.snapshot
            ?: return Result.failure(IllegalStateException("Не удалось прочитать историю AI."))
        val conversation = before.conversations.singleOrNull { it.id == conversationId }
            ?: return Result.failure(IllegalStateException("Диалог не найден."))
        val message = conversation.messages.singleOrNull { it.id == messageId }
            ?: return Result.failure(IllegalStateException("Сообщение не найдено."))
        val draft = message.actionDraft
            ?: return Result.failure(IllegalStateException("В сообщении нет черновика действия."))

        if (draft.status == ActionDraftStatus.APPLIED) {
            return Result.failure(IllegalStateException("Это действие уже было применено."))
        }
        if (draft.status == ActionDraftStatus.DISMISSED) {
            return Result.failure(IllegalStateException("Отклонённое действие нельзя применить."))
        }

        val result = actionEngine.applyDraft(draft)
        if (result.isSuccess) {
            val updatedDraft = when (draft) {
                is AiActionDraft.GearKit -> draft.copy(status = ActionDraftStatus.APPLIED)
                is AiActionDraft.Checklist -> draft.copy(status = ActionDraftStatus.APPLIED)
                is AiActionDraft.MapPlaceDraft -> draft.copy(status = ActionDraftStatus.APPLIED)
                is AiActionDraft.JournalDraft -> draft.copy(status = ActionDraftStatus.APPLIED)
                is AiActionDraft.TripPlanDraft -> draft.copy(status = ActionDraftStatus.APPLIED)
            }
            storage.update { latest ->
                val current = latest.conversations.singleOrNull { it.id == conversationId } ?: return@update latest
                val updatedMessages = current.messages.map {
                    if (it.id == messageId) it.copy(actionDraft = updatedDraft) else it
                }
                val updatedFp = latest.preferences.feedbackProfile.withAction(draft.type, applied = true)
                latest.copy(
                    preferences = latest.preferences.copy(feedbackProfile = updatedFp),
                    conversations = latest.conversations.map {
                        if (it.id == conversationId) current.copy(messages = updatedMessages) else it
                    }
                )
            }
        }
        return result
    }

    suspend fun dismissActionDraft(conversationId: String, messageId: String): Result<Unit> =
        dismissLocalAiActionDraft(storage, conversationId, messageId)

    suspend fun ask(conversationId: String, prompt: String, mode: AiMode): AiWriteResult =
        askAndSave(conversationId, prompt, mode, encyclopediaOnly = false)

    suspend fun searchEncyclopedia(conversationId: String, query: String): AiWriteResult =
        askAndSave(conversationId, query, AiMode.KNOWLEDGE, encyclopediaOnly = true)

    private suspend fun askAndSave(
        conversationId: String,
        prompt: String,
        mode: AiMode,
        encyclopediaOnly: Boolean,
        pcSession: PcServerSessionGrant? = null,
        pcOfflineOnly: Boolean = false,
    ): AiWriteResult {
        val pcRequested = pcSession != null || pcOfflineOnly
        if (pcOfflineOnly && (prompt.isBlank() || isReservedAiPilotCommand(prompt)))
            return AiWriteResult.Failure("Напиши обычный вопрос.")
        val pc = if (pcSession != null) {
            if (encyclopediaOnly || mode != AiMode.LOCAL || !pcSession.isCurrent(pcServerOwner) ||
                !PcV2Codec.validQuestion(prompt) || isReservedAiPilotCommand(prompt))
                return AiWriteResult.Failure("Сервер ПК: вопрос или разрешение недействительны.")
            pcServerTransport ?: return AiWriteResult.Failure("Сервер ПК DALVETER недоступен.")
        } else null
        val pilotRequested = isReservedAiPilotCommand(prompt)
        val pilot = if (pilotRequested) {
            if (encyclopediaOnly || mode != AiMode.LOCAL) return AiWriteResult.Failure(AI_PILOT_DISABLED_MESSAGE)
            onlinePilotTransport ?: return AiWriteResult.Failure(AI_PILOT_DISABLED_MESSAGE)
        } else null
        val question = if (pilotRequested) {
            parseAiPilotQuestion(prompt) ?: return AiWriteResult.Failure(AI_PILOT_DISABLED_MESSAGE)
        } else sanitizeAiText(prompt).trim()
        require(question.isNotBlank()) { "Напиши вопрос." }
        val before = (storage.load() as? AiLoadResult.Success)?.snapshot ?: return AiWriteResult.Failure((storage.load() as? AiLoadResult.Failure)?.message ?: "Не удалось прочитать историю AI.")
        val conversation = before.conversations.singleOrNull { it.id == conversationId }
            ?: return AiWriteResult.Failure("Диалог AI больше не найден. Создай новый диалог.")
        if (conversation.messages.size + 2 > AiStorage.MAX_MESSAGES_PER_CONVERSATION) return AiWriteResult.Failure("Диалог достиг лимита ${AiStorage.MAX_MESSAGES_PER_CONVERSATION} сообщений. Создай новый диалог; история не удалена.")
        val preferences = before.preferences.copy(mode = mode)
        if (pilotRequested && (preferences.providerMode != AiProviderMode.AUTO || !preferences.isCloudConsentGranted)) {
            return AiWriteResult.Failure(AI_PILOT_DISABLED_MESSAGE)
        }
        if (pcSession != null && (preferences.providerMode != AiProviderMode.AUTO ||
                pcSession.requiresCloudConsent() && !preferences.isCloudConsentGranted))
            return AiWriteResult.Failure("Передача вопроса на сервер ПК не разрешена.")
        if (preferences.providerMode == AiProviderMode.DISABLED) return AiWriteResult.Failure("Интеллектуальный ассистент отключён в настройках.")
        val previous = conversation.messages.filter { it.role == AiMessageRole.USER && it.createdAt >= (conversation.contextResetAt ?: 0L) }.takeLast(5).map { it.text }
        val fieldGuide = fieldAdviceLimit(question, previous)?.let { limit ->
            AiAnswer(
                text = limit, mode = mode, insufficientData = true,
                evidenceSummary = "Офлайн-справка DALVETER. Проверенного ответа нет.",
            )
        } ?: findFishingMethodsGuide(question, mode, conversation.context)
        val fixedAppHelp = AiTopicRouting.isFixedAppHelp(question)
        val requested = engine.requestedModule(question, mode, conversation.context, previous)
        // Synthetic pilot scope is deliberately narrow; unclassified free-form text is local.
        val eligiblePilot = pilot != null && fieldGuide == null && !fixedAppHelp && requested == null &&
            conversation.context == AiLaunchContext() && !AiFollowUpPolicy.isFollowUp(question) &&
            isSyntheticArithmeticPilotQuestion(question)
        // No inherited history, personal records, unknown formatted text or raw redaction can leave the app.
        val eligiblePc = pc != null && fieldGuide == null && !fixedAppHelp && requested == null &&
            conversation.context == AiLaunchContext() && !AiFollowUpPolicy.isFollowUp(question) &&
            question == prompt.trim() && PcV2Codec.validQuestion(question)
        val context = if (eligiblePilot || eligiblePc || fieldGuide != null) {
            AiContextRead(emptyList(), emptyList(), emptySet(), isPersonalDataEnabled = false)
        } else if (encyclopediaOnly) try {
            gateway.read(preferences.copy(usePersonalData = false), AiLaunchContext(), AiModule.KNOWLEDGE)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            AiContextRead(emptyList(), listOf("Не удалось прочитать энциклопедию."), emptySet())
        } else if (fixedAppHelp) AiContextRead(emptyList(), emptyList(), emptySet(), isPersonalDataEnabled = false) else try { gateway.read(preferences, conversation.context, requested, analyzeAll = mode == AiMode.DATA, relatedModules = relatedModulesFor(requested ?: conversation.context.module)) }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (error: Exception) { AiContextRead(emptyList(), listOf(error.message ?: "Не удалось прочитать разрешённые источники."), emptySet()) }
        val chatTurns = if (pilotRequested || pcRequested) emptyList() else modelHistory(conversation, preferences)
            .map { QwenChatTurn(role = if (it.role == AiMessageRole.USER) "user" else "assistant", text = it.text) }

        // 1. Internet Product & Gear Search detection
        val isGearPriceSearch = listOf("найди", "купить", "цена", "цены", "дешевле", "эхолот", "катушк", "палатк", "комплект").any { question.contains(it, true) } &&
            (question.contains("руб", true) || question.contains("купить", true) || question.contains("дешев", true) || question.contains("эхолот", true) || question.contains("катушк", true))
        val structured = useLocalEvidence(requested, mode, conversation.context)
        val productReport = if (!pilotRequested && !pcRequested && fieldGuide == null && !encyclopediaOnly && !fixedAppHelp && !structured && isGearPriceSearch) {
            internetSearchEngine.searchProducts(question, isOnline = true, context.records)
        } else null

        val productTextPrefix = if (productReport != null && productReport.items.isNotEmpty()) {
            buildString {
                append("🛒 **Результаты поиска снаряжения в интернет-магазинах:**\n")
                append(productReport.comparisonSummary).append("\n\n")
                productReport.items.forEach { item ->
                    append("• **${item.title}** — ${item.formattedPrice()}\n")
                    append("  Магазин: ${item.storeName}\n")
                    if (item.specifications.isNotEmpty()) {
                        append("  Характеристики: ${item.specifications.entries.joinToString { "${it.key}: ${it.value}" }}\n")
                    }
                }
                if (productReport.existingGearMatches.isNotEmpty()) {
                    append("\n🎒 **Совпадения с вашим каталогом DALVETER GEAR:**\n")
                    productReport.existingGearMatches.forEach { append("• $it\n") }
                }
                append("\nℹ️ ").append(productReport.disclaimers.joinToString(" ")).append("\n\n---\n\n")
            }
        } else ""

        // 2. Provider resolution: Local Neural (Qwen) -> Cloud (BYOK) -> Local Core 3.0 Fallback
        var pcPermit: PcServerPermit? = null
        var answer = if (fieldGuide != null) {
            fieldGuide
        } else if (encyclopediaOnly) {
            engine.searchEncyclopedia(question, context.records).let { result ->
                if (context.warnings.isEmpty()) result
                else result.copy(text = result.text + "\n\nСправочник прочитан с предупреждениями.", insufficientData = true)
            }
        } else if (fixedAppHelp) {
            // Fixed application guidance must not be sent to a model or read personal stores.
            engine.answer(question, mode, conversation.context, context).copy(providerAttribution = AiProviderType.DETERMINISTIC_CORE)
        } else if (eligiblePc) {
            val permit = PcServerPermit.capture(storage,before,conversation,checkNotNull(pcSession),pcServerOwner)
            pcPermit = permit
            if (!permit.stillCurrent()) return AiWriteResult.Failure("Разрешение или контекст изменились; ответ не сохранён.")
            val outcome = try { checkNotNull(pc).ask(question, permit) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { PcServerOutcome.Unavailable }
            currentCoroutineContext().ensureActive()
            if (!permit.stillCurrent()) return AiWriteResult.Failure("Разрешение или контекст изменились; ответ не сохранён.")
            val remote = (outcome as? PcServerOutcome.Answer)?.text?.takeIf {
                PcV2Codec.validAnswer(it) && sanitizeAiText(it) == it
            }
            if (remote != null) {
                AiAnswer(text = remote, mode = mode,
                    evidenceSummary = "Сервер ПК DALVETER · ответ удалённой модели; факты не проверены.",
                    providerAttribution = AiProviderType.CLOUD_LLM)
            } else {
                val fallback = engine.answer(question, mode, AiLaunchContext(), context)
                fallback.copy(evidenceSummary = "Сервер ПК недоступен · офлайн-ответ DALVETER. " + fallback.evidenceSummary,
                    actionDraft = null, providerAttribution = AiProviderType.DETERMINISTIC_CORE)
            }
        } else if (eligiblePilot) {
            // Revalidate immediately before dispatch; an in-flight call cannot be recalled here.
            val latest = (storage.load() as? AiLoadResult.Success)?.snapshot
                ?: return AiWriteResult.Failure("Не удалось подтвердить разрешение онлайн-пилота.")
            val current = latest.conversations.singleOrNull { it.id == conversationId }
                ?: return AiWriteResult.Failure("Диалог удалён до запроса.")
            try {
                requireAiRequestUnchanged(before, conversation, latest, current)
                require(latest.preferences.isCloudConsentGranted && latest.preferences.providerMode == AiProviderMode.AUTO)
            } catch (_: IllegalArgumentException) {
                return AiWriteResult.Failure("Разрешение или контекст изменились; онлайн-запрос отменён.")
            }
            currentCoroutineContext().ensureActive()
            // Only the composed protocol adapter requires this concrete, request-local storage permit.
            // The original direct fake seam stays unchanged; the app's normal constructor remains null.
            val permit = if (pilot is AiProtocolPilotTransport) AiPilotRequestPermit.capture(storage, before, conversation) else null
            val outcome = try {
                if (pilot is AiProtocolPilotTransport) pilot.askWithPermit(question, checkNotNull(permit))
                else checkNotNull(pilot).ask(question)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                AiOnlinePilotOutcome.Unavailable
            }
            currentCoroutineContext().ensureActive()
            // A denied or unreadable permit cannot become an offline fallback saved under a stale request.
            if (permit != null && !permit.stillCurrent()) return AiWriteResult.Failure("Разрешение или контекст изменились; ответ не сохранён.")
            val remoteText = (outcome as? AiOnlinePilotOutcome.Answer)?.text?.let(::boundedPilotAnswer)
            if (remoteText != null) {
                AiAnswer(text = remoteText, mode = mode, evidenceSummary =
                    "Онлайн-пилот DALVETER · ответ удалённой модели; факты не проверены.",
                    providerAttribution = AiProviderType.CLOUD_LLM)
            } else {
                val fallback = engine.answer(question, mode, AiLaunchContext(), context)
                fallback.copy(evidenceSummary = "Онлайн-пилот недоступен · офлайн-ответ DALVETER. " + fallback.evidenceSummary,
                    actionDraft = null, providerAttribution = AiProviderType.DETERMINISTIC_CORE)
            }
        } else if (pilotRequested || pcRequested || structured) {
            // Explicit pilot commands that are not in its narrow safe scope use only local evidence.
            engine.answer(question, mode, conversation.context, context, previous,
                preferences.userProfile, preferences.feedbackProfile)
                .copy(providerAttribution = AiProviderType.DETERMINISTIC_CORE)
        } else if (localLlmProvider != null) {
            val fallbackController = AiFallbackController(localLlmProvider, cloudProvider, engine)
            val (resolvedAnswer, providerType) = fallbackController.resolveAnswer(
                question = question,
                selectedMode = mode,
                launch = conversation.context,
                context = context,
                previousTurns = previous,
                preferences = preferences,
                userApiKey = preferences.userCloudApiKey,
                conversationTurns = chatTurns
            )
            resolvedAnswer.copy(providerAttribution = providerType, productReport = productReport)
        } else if (preferences.providerMode == AiProviderMode.ONLY_CLOUD ||
            (preferences.providerMode == AiProviderMode.AUTO && preferences.userCloudApiKey.isNotBlank() && preferences.isCloudConsentGranted)) {
            val cloudRes = cloudProvider.answerWithKey(
                prompt = question,
                context = "",
                userApiKey = preferences.userCloudApiKey,
                isConsentGranted = preferences.isCloudConsentGranted
            )
            if (cloudRes.isSuccess) {
                AiAnswer(
                    text = cloudRes.getOrThrow(),
                    sources = emptyList(),
                    evidenceSummary = "Ответ облачной модели (OpenRouter BYOK). Локальные записи не передавались; факты не проверены.",
                    nextActions = listOf("Сохранить в заметки", "Собрать план"),
                    mode = mode,
                    providerAttribution = AiProviderType.CLOUD_LLM,
                    productReport = productReport
                )
            } else {
                val fallbackCore = engine.answer(
                    question = question,
                    selectedMode = mode,
                    launch = conversation.context,
                    context = context,
                    previousUserTurns = previous,
                    userProfile = preferences.userProfile,
                    feedbackProfile = preferences.feedbackProfile
                )
                fallbackCore.copy(
                    evidenceSummary = "Облачный сервис недоступен (${cloudRes.exceptionOrNull()?.message ?: "ошибка сети"}). Автоматический возврат к локальному эксперту Core 3.0.",
                    providerAttribution = AiProviderType.DETERMINISTIC_CORE,
                    productReport = productReport
                )
            }
        } else {
            val localCore = engine.answer(
                question = question,
                selectedMode = mode,
                launch = conversation.context,
                context = context,
                previousUserTurns = previous,
                userProfile = preferences.userProfile,
                feedbackProfile = preferences.feedbackProfile
            )
            localCore.copy(
                providerAttribution = AiProviderType.DETERMINISTIC_CORE,
                productReport = productReport
            )
        }

        val fullAnswerText = productTextPrefix + answer.text
        val now = maxOf(System.currentTimeMillis(), conversation.contextResetAt ?: 0L)
        val user = AiMessage(role = AiMessageRole.USER, text = question, createdAt = now)
        val answerTextWithLimit = fullAnswerText + if (answer.insufficientData) "\n\nОграничение: данных мало или результат неполный; не делай уверенный вывод." else ""
        val response = AiMessage(
            role = AiMessageRole.ASSISTANT,
            text = sanitizeAiText(answerTextWithLimit, AiStorage.MAX_MESSAGE_LENGTH),
            createdAt = now + 1,
            sources = answer.sources.take(AiStorage.MAX_SOURCES),
            evidenceSummary = sanitizeAiText(answer.evidenceSummary, 500),
            actionDraft = answer.actionDraft
        )
        val requestJob = currentCoroutineContext()[Job]
        requestJob?.ensureActive()
        if (pcPermit?.stillCurrent() == false || pcSession != null && !pcSession.isCurrent(pcServerOwner))
            return AiWriteResult.Failure("Разрешение или контекст изменились; ответ не сохранён.")
        val transform: (AiSnapshot) -> AiSnapshot = { latest ->
            requestJob?.ensureActive()
            val current = latest.conversations.singleOrNull { it.id == conversationId } ?: error("Диалог удалён до сохранения ответа.")
            requireAiRequestUnchanged(before, conversation, latest, current)
            if (pilotRequested) require(latest.preferences.isCloudConsentGranted && latest.preferences.providerMode == AiProviderMode.AUTO)
            if (pcSession != null) require(pcSession.isCurrent(pcServerOwner) && latest.preferences.providerMode==AiProviderMode.AUTO &&
                (!pcSession.requiresCloudConsent() || latest.preferences.isCloudConsentGranted)) { "Передача вопроса на сервер ПК не разрешена." }
            val title = if (current.messages.isEmpty()) question.take(72).ifBlank { "Диалог AI" } else current.title
            val updated = current.copy(title = title, updatedAt = maxOf(now + 1, current.updatedAt + 1L), context = current.context, messages = current.messages + user + response)
            latest.copy(preferences = if (encyclopediaOnly) latest.preferences else latest.preferences.copy(mode = mode), conversations = (latest.conversations.map { if (it.id == conversationId) updated else it }).sortedByDescending { it.updatedAt })
        }
        // Capture the release lease outside the writer lock. Never call the storage-reading
        // PcServerPermit here; only atomic session/denial state and an atomic-only release lease
        // may be revalidated at the durable boundary after encoding and before commit.
        val releaseCommitLease = pcPermit?.releaseLeaseForCommit()
        return if (pcSession == null) storage.update(transform)
        else storage.updateGuarded({
            requestJob?.ensureActive()
            pcSession.isCurrent(pcServerOwner) &&
                (releaseCommitLease == null ||
                    (pcPermit?.releaseDenialObserved() != true && releaseCommitLease.beforeStorageCommit()))
        }, transform)
    }

    suspend fun askStream(
        conversationId: String,
        prompt: String,
        mode: AiMode,
        onToken: suspend (String) -> Unit
    ): AiWriteResult {
        // A pilot exchange is committed once, never published as unverified partial tokens.
        if (isReservedAiPilotCommand(prompt)) return askAndSave(conversationId, prompt, mode, encyclopediaOnly = false)
        val question = sanitizeAiText(prompt).trim()
        require(question.isNotBlank()) { "Напиши вопрос." }
        val before = (storage.load() as? AiLoadResult.Success)?.snapshot
            ?: return AiWriteResult.Failure((storage.load() as? AiLoadResult.Failure)?.message ?: "Не удалось прочитать историю AI.")
        val conversation = before.conversations.singleOrNull { it.id == conversationId }
            ?: return AiWriteResult.Failure("Диалог AI больше не найден. Создай новый диалог.")
        if (conversation.messages.size + 2 > AiStorage.MAX_MESSAGES_PER_CONVERSATION) {
            return AiWriteResult.Failure("Диалог достиг лимита ${AiStorage.MAX_MESSAGES_PER_CONVERSATION} сообщений. Создай новый диалог; история не удалена.")
        }
        val preferences = before.preferences.copy(mode = mode)
        if (preferences.providerMode == AiProviderMode.DISABLED) return AiWriteResult.Failure("Интеллектуальный ассистент отключён в настройках.")
        val previous = conversation.messages.filter { it.role == AiMessageRole.USER && it.createdAt >= (conversation.contextResetAt ?: 0L) }.takeLast(5).map { it.text }
        val requested = engine.requestedModule(question, mode, conversation.context, previous)
        if (fieldAdviceLimit(question, previous) != null || findFishingMethodsGuide(question, mode, conversation.context) != null) {
            return ask(conversationId, prompt, mode)
        }
        val isLocalLlmReady = localLlmProvider != null &&
            (preferences.providerMode == AiProviderMode.AUTO || preferences.providerMode == AiProviderMode.ONLY_LOCAL) &&
            localLlmProvider.isReady()
        // The non-streaming path already loads and validates the context in ask().
        // Avoid building the full catalog twice when no native model is ready.
        if (AiTopicRouting.isFixedAppHelp(question) || useLocalEvidence(requested, mode, conversation.context) || !isLocalLlmReady) {
            // Non-streaming answers already have an authoritative persisted result.
            // Do not suspend in a fake final token callback after committing it.
            return ask(conversationId, prompt, mode)
        }
        val context = try {
            gateway.read(
                preferences,
                conversation.context,
                requested,
                analyzeAll = mode == AiMode.DATA,
                relatedModules = relatedModulesFor(requested ?: conversation.context.module)
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            AiContextRead(emptyList(), listOf(error.message ?: "Не удалось прочитать разрешённые источники."), emptySet())
        }

        val chatTurns = modelHistory(conversation, preferences)
            .map { QwenChatTurn(role = if (it.role == AiMessageRole.USER) "user" else "assistant", text = it.text) }

        run {
            val streamBuilder = StringBuilder()
            // Direct structured delivery: every callback completes before native inference advances.
            // No detached collector, replay truncation, or shared mutable buffer across threads.
            val responseStream = AiResponseStream { token ->
                val accepted = token.take((AiStorage.MAX_MESSAGE_LENGTH - streamBuilder.length).coerceAtLeast(0))
                if (accepted.isNotEmpty()) {
                    streamBuilder.append(accepted)
                    onToken(accepted)
                }
            }
            val baseline = engine.answer(question, mode, conversation.context, context, previous,
                preferences.userProfile, preferences.feedbackProfile)
            // Bound first-token latency on phones; keep the two highest-ranked verified citations.
            val evidence = modelEvidence(context, baseline.sources, 2)
            val inference = localLlmProvider!!.answerStream(
                prompt = question,
                context = evidence.joinToString("\n", transform = ::modelExcerpt),
                responseStream = responseStream,
                conversationTurns = chatTurns
            )
            currentCoroutineContext().ensureActive()
            if (inference.isFailure) {
                return AiWriteResult.Failure("Локальная генерация не завершена. Ответ не сохранён. ${inference.exceptionOrNull()?.message.orEmpty()}")
            }
            val answerText = streamBuilder.toString().trim()
            if (answerText.isNotBlank()) {
                val now = maxOf(System.currentTimeMillis(), conversation.contextResetAt ?: 0L)
                val user = AiMessage(role = AiMessageRole.USER, text = question, createdAt = now)
                val response = AiMessage(
                    role = AiMessageRole.ASSISTANT,
                    text = sanitizeAiText(answerText, AiStorage.MAX_MESSAGE_LENGTH),
                    createdAt = now + 1,
                    sources = evidence.map(AiLocalRecord::citation),
                    evidenceSummary = "Локальная модель. Передано записей: ${evidence.size}. Они не подтверждают все выводы модели."
                )
                val requestJob = currentCoroutineContext()[Job]
                requestJob?.ensureActive()
                return storage.update { latest ->
                    requestJob?.ensureActive()
                    val current = latest.conversations.singleOrNull { it.id == conversationId } ?: error("Диалог удалён.")
                    requireAiRequestUnchanged(before, conversation, latest, current)
                    val title = if (current.messages.isEmpty()) question.take(72).ifBlank { "Диалог AI" } else current.title
                    val updated = current.copy(
                        title = title,
                        updatedAt = maxOf(now + 1, current.updatedAt + 1L),
                        context = current.context,
                        messages = current.messages + user + response
                    )
                    latest.copy(
                        preferences = latest.preferences.copy(mode = mode),
                        conversations = (latest.conversations.map { if (it.id == conversationId) updated else it }).sortedByDescending { it.updatedAt }
                    )
                }
            }
            return AiWriteResult.Failure("Нейросеть вернула пустой ответ. История не изменена.")
        }

    }

    suspend fun runCrossAnalytics(): CrossAnalyticsReport {
        val snapshot = (storage.load() as? AiLoadResult.Success)?.snapshot ?: AiSnapshot()
        val context = gateway.read(snapshot.preferences, AiLaunchContext(), requested = null, analyzeAll = true)
        val analytics = CrossDomainAnalyticsEngine()
        return analytics.generateReport(context.records, snapshot.preferences.userProfile)
    }

    suspend fun loadInsights(): Pair<List<AiAnswer>, List<String>> =
        loadInsightBatch().let { it.answers to it.warnings }

    internal suspend fun loadInsightBatch(): AiInsightBatch {
        val preferences = (storage.load() as? AiLoadResult.Success)?.snapshot?.preferences
            ?: return AiInsightBatch(null, emptyList(), listOf("Не удалось прочитать настройки AI."))
        val access = preferences.insightAccess()
        val context = gateway.read(preferences, AiLaunchContext(), requested = null, analyzeAll = true)
        val answers = engine.insights(context).filterNot { answer -> answer.insightKey?.let(access.hiddenKeys::contains) == true }
        currentCoroutineContext().ensureActive()
        val latest = (storage.load() as? AiLoadResult.Success)?.snapshot?.preferences
            ?: return AiInsightBatch(null, emptyList(), listOf("Не удалось подтвердить настройки AI."))
        // Derived summaries can mix modules; dropping the whole result is safer than filtering citations.
        if (latest.insightAccess() != access) {
            return AiInsightBatch(null, emptyList(), listOf("Доступ или видимость выводов изменились. Обновите сводку."))
        }
        return AiInsightBatch(access, answers, context.warnings)
    }

    private fun relatedModulesFor(module: AiModule?): Set<AiModule> = when (module) {
        AiModule.MAP -> setOf(AiModule.JOURNAL)
        AiModule.JOURNAL -> setOf(AiModule.MAP, AiModule.GEAR, AiModule.WEATHER)
        AiModule.GEAR -> setOf(AiModule.PLANNER, AiModule.JOURNAL)
        AiModule.PLANNER -> setOf(AiModule.GEAR, AiModule.MAP, AiModule.JOURNAL, AiModule.WEATHER)
        AiModule.WEATHER -> setOf(AiModule.MAP, AiModule.JOURNAL)
        else -> emptySet()
    }

    companion object {
        const val MAX_USER_MESSAGE_LENGTH = AiStorage.MAX_MESSAGE_LENGTH
        fun newId(): String = UUID.randomUUID().toString()
    }
}


internal data class AiInsightAccess(
    val personalDataEnabled: Boolean,
    val modules: Set<AiModule>,
    val hiddenKeys: Set<String>,
)

internal fun AiPreferences.insightAccess(): AiInsightAccess =
    AiInsightAccess(usePersonalData, allowedPersonalModules(), hiddenInsightKeys.toSet())

internal data class AiInsightBatch(
    val access: AiInsightAccess?,
    val answers: List<AiAnswer>,
    val warnings: List<String>,
)

private const val AI_PILOT_DISABLED_MESSAGE =
    "Онлайн-помощник не подключён. Команды /онлайн и /pc пока отключены; задай вопрос без команды."

private const val AI_PILOT_QUESTION_LIMIT = 800
private const val AI_PILOT_ANSWER_LIMIT = AiStorage.MAX_MESSAGE_LENGTH

private fun wellFormedPilotText(text: String): Boolean = text.indices.all { i ->
    val c = text[i]
    when {
        c.isHighSurrogate() -> i + 1 < text.length && text[i + 1].isLowSurrogate()
        c.isLowSurrogate() -> i > 0 && text[i - 1].isHighSurrogate()
        c.category == CharCategory.FORMAT -> false
        c.isISOControl() -> c == '\n' || c == '\r' || c == '\t'
        else -> true
    }
}

private fun parseAiPilotQuestion(prompt: String): String? {
    // Bound the command as well as the raw question before any redaction or storage access.
    if (prompt.length > AI_PILOT_QUESTION_LIMIT + 64 || !wellFormedPilotText(prompt) || prompt.any { it.isISOControl() }) return null
    val parts = prompt.trimStart().split(Regex("\\s+"), limit = 3)
    if (parts.size != 3 || !parts[0].equals("/онлайн", ignoreCase = true) || parts[1] != "согласен") return null
    val raw = parts[2].trim()
    if (raw.isEmpty() || raw.length > AI_PILOT_QUESTION_LIMIT || isReservedAiPilotCommand(raw)) return null
    return sanitizeAiText(raw, AI_PILOT_QUESTION_LIMIT).trim().takeIf { it.isNotBlank() }
}

// Synthetic-only allowlist: an explicit calculation request, two bounded integers, one operator.
// A redacted credential label may remain but never its original value. All uncertain text is local.
private val syntheticArithmeticPilot = Regex(
    "(?:сколько будет|вычисли|посчитай)\\s+[0-9]{1,6}\\s*(?:плюс|минус|умножить на|разделить на|[+*×÷/−-])\\s*[0-9]{1,6}\\s*\\??(?:\\s+(?:пароль|password)\\s*:\\s*\\[скрыто\\])?",
    RegexOption.IGNORE_CASE
)
private fun isSyntheticArithmeticPilotQuestion(question: String): Boolean = syntheticArithmeticPilot.matches(question)

private fun boundedPilotAnswer(text: String): String? {
    if (text.isBlank() || text.length > AI_PILOT_ANSWER_LIMIT || !wellFormedPilotText(text)) return null
    return sanitizeAiText(text, AI_PILOT_ANSWER_LIMIT).trim().takeIf { it.isNotBlank() }
}

/** Only a reserved first token; ordinary questions mentioning a command stay on the existing path. */
internal fun isReservedAiPilotCommand(prompt: String): Boolean {
    val token = prompt.trimStart().takeWhile { !it.isWhitespace() }
    return token.equals("/онлайн", ignoreCase = true) || token.equals("/pc", ignoreCase = true)
}

/** Reject results produced from a previous conversation or privacy/provider configuration. */
internal fun requireAiRequestUnchanged(
    before: AiSnapshot,
    original: AiConversation,
    latest: AiSnapshot,
    current: AiConversation
) {
    require(current.messages == original.messages &&
        current.context == original.context &&
        current.contextResetAt == original.contextResetAt) {
        "Диалог или его контекст изменился во время генерации. Ответ не сохранён."
    }
    // A changed global selected display mode alone is harmless; permissions, provider, key and
    // user profile changes must invalidate an answer generated under the former configuration.
    require(latest.preferences.copy(mode = before.preferences.mode) == before.preferences) {
        "Настройки AI изменились во время генерации. Ответ не сохранён."
    }
}

/**
 * Opaque call-scoped permit based on the actual repository storage and original request snapshot.
 * Not a caller-supplied Boolean, transport credential, returned result, or exchange descriptor.
 * Observe changes without holding any storage lock across a suspend/dispatch; no recall guarantee.
 */
internal class AiPilotRequestPermit private constructor(
    private val storage: AiStorage,
    private val before: AiSnapshot,
    private val conversation: AiConversation,
) {
    private var begun = false
    private var denied = false

    internal fun begin(): Boolean {
        if (begun || denied) { denied = true; return false }
        begun = true
        return stillCurrent()
    }

    internal fun stillCurrent(): Boolean {
        if (!begun || denied) return false
        val valid = try {
            val latest = (storage.load() as? AiLoadResult.Success)?.snapshot
            val current = latest?.conversations?.singleOrNull { it.id == conversation.id }
            if (latest == null || current == null) false else {
                requireAiRequestUnchanged(before, conversation, latest, current)
                latest.preferences.isCloudConsentGranted && latest.preferences.providerMode == AiProviderMode.AUTO
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
        if (!valid) denied = true // Sticky only for this call, even if a changed setting is later restored.
        return valid
    }

    override fun toString(): String = "AiPilotRequestPermit(redacted)"

    companion object {
        internal fun capture(storage: AiStorage, before: AiSnapshot, conversation: AiConversation): AiPilotRequestPermit =
            AiPilotRequestPermit(storage, before, conversation)
    }
}

internal fun dismissLocalAiActionDraft(storage: AiStorage, conversationId: String, messageId: String): Result<Unit> {
    val receipt = storage.update { snapshot ->
        val conversation = snapshot.conversations.singleOrNull { it.id == conversationId } ?: error("Диалог не найден.")
        val message = conversation.messages.singleOrNull { it.id == messageId } ?: error("Сообщение не найдено.")
        val draft = message.actionDraft ?: error("В сообщении нет черновика действия.")
        check(draft.status != ActionDraftStatus.APPLIED) { "Уже применённое действие нельзя отклонить." }
        // Retry can confirm an already visible dismissal, but must not count it again.
        if (draft.status == ActionDraftStatus.DISMISSED) return@update snapshot

        val dismissed = when (draft) {
            is AiActionDraft.GearKit -> draft.copy(status = ActionDraftStatus.DISMISSED)
            is AiActionDraft.Checklist -> draft.copy(status = ActionDraftStatus.DISMISSED)
            is AiActionDraft.MapPlaceDraft -> draft.copy(status = ActionDraftStatus.DISMISSED)
            is AiActionDraft.JournalDraft -> draft.copy(status = ActionDraftStatus.DISMISSED)
            is AiActionDraft.TripPlanDraft -> draft.copy(status = ActionDraftStatus.DISMISSED)
        }
        val changed = conversation.copy(messages = conversation.messages.map {
            if (it.id == messageId) it.copy(actionDraft = dismissed) else it
        })
        snapshot.copy(
            preferences = snapshot.preferences.copy(
                feedbackProfile = snapshot.preferences.feedbackProfile.withAction(draft.type, applied = false)
            ),
            conversations = snapshot.conversations.map { if (it.id == conversationId) changed else it }
        )
    }
    return when (receipt) {
        is AiWriteResult.Saved -> Result.success(Unit)
        is AiWriteResult.Failure -> Result.failure(IllegalStateException(receipt.message))
    }
}

/** Unrelated preferences do not invalidate a confirmation; changed target data does. */
internal fun deleteConfirmedLocalAiConversation(storage: AiStorage, expected: AiConversation): AiWriteResult =
    storage.update { snapshot ->
        val current = snapshot.conversations.singleOrNull { it.id == expected.id }
        require(current == expected) { "Диалог изменился или уже удалён. Проверь историю и подтверди удаление заново." }
        snapshot.copy(conversations = snapshot.conversations.filterNot { it.id == expected.id })
    }
