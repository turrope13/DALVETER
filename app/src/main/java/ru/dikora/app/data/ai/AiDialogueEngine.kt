package ru.dikora.app.data.ai

/**
 * Formats and composes final structured AI response with source attribution and safety notices.
 */
object ResponseComposer {
    fun compose(
        specialistEvaluation: SpecialistEvaluation,
        searchResults: List<ScoredRecord>,
        activeMode: AiMode
    ): AiAnswer {
        val sources = mutableListOf<AiSource>()
        val eligible = AiKnowledgeEvidence.eligible(searchResults.map { it.record }).toSet()
        val topSearchResults = searchResults.filter { it.record in eligible }.distinctBy { it.record }.take(4)
        for (res in topSearchResults) {
            sources += res.record.citation()
        }

        val sb = StringBuilder()
        sb.append(specialistEvaluation.summary).append("\n\n")

        if (specialistEvaluation.recommendations.isNotEmpty()) {
            sb.append("📋 **Рекомендации:**\n")
            specialistEvaluation.recommendations.forEach {
                sb.append("• ").append(it).append("\n")
            }
            sb.append("\n")
        }

        val allWarnings = specialistEvaluation.warnings.toMutableList()

        val hasUnverified = topSearchResults.any {
            it.record.module == AiModule.KNOWLEDGE &&
                !AiKnowledgeEvidence.hasVerificationMetadata(it.record)
        }
        allWarnings += topSearchResults.mapNotNull { AiKnowledgeEvidence.riskNotice(it.record) }.distinct()
        if (hasUnverified) {
            allWarnings += "Внимание: среди найденных статей есть материалы без подтверждённой проверки. Не используйте их как нормативные правила."
        }

        if (allWarnings.isNotEmpty()) {
            sb.append("⚠️ **Внимание и безопасность:**\n")
            allWarnings.forEach {
                sb.append("• ").append(it).append("\n")
            }
            sb.append("\n")
        }

        if (specialistEvaluation.epistemicBreakdown.isNotEmpty()) {
            sb.append("🏷️ **Категории источников и достоверность:**\n")
            specialistEvaluation.epistemicBreakdown.forEach { stmt ->
                val ref = stmt.sourceReference?.let { " ($it)" } ?: ""
                sb.append("• ${stmt.category.badge} ${stmt.statement}$ref\n")
            }
            sb.append("\n")
        }

        if (topSearchResults.isNotEmpty()) {
            sb.append("📚 **Связанные материалы и записи:**\n")
            topSearchResults.forEach { res ->
                val record = res.record
                val statusInfo = record.fields["status"]?.let { " [$it]" } ?: ""
                sb.append("• [${record.module.label}] ${record.title}$statusInfo\n")
            }
            sb.append("\n")
        }

        val evidenceSummary = if (topSearchResults.isNotEmpty()) {
            "Найдено записей: ${topSearchResults.size} (${topSearchResults.joinToString { it.record.module.label }})"
        } else {
            "Связанные локальные источники не найдены"
        }

        val nextActions = specialistEvaluation.suggestedPrompts.ifEmpty {
            listOf("Собрать чеклист подготовки", "Оценить влияние погоды", "Техника безопасности")
        }

        return AiAnswer(
            text = sb.toString().trim(),
            sources = sources.distinctBy { it.module to it.id },
            evidenceSummary = evidenceSummary,
            nextActions = nextActions,
            mode = activeMode,
            insufficientData = topSearchResults.isEmpty() || hasUnverified || specialistEvaluation.confidence < 0.7f,
            insightKey = null,
            actionDraft = specialistEvaluation.actionDraft,
            epistemicBreakdown = specialistEvaluation.epistemicBreakdown
        )
    }
}

/**
 * Central Intelligence 3.0 Dialogue Engine.
 */
class AiDialogueEngine(
    private val searchEngine: MultiDomainSearchEngine = MultiDomainSearchEngine(),
    private val contextManager: DialogueContextManager = DialogueContextManager(),
    private val responseComposer: ResponseComposer = ResponseComposer
) {

    fun processQuery(
        rawQuery: String,
        recentMessages: List<AiMessage>,
        contextRecords: List<AiLocalRecord>,
        isPersonalDataEnabled: Boolean,
        activeMode: AiMode,
        userProfile: AiUserProfile? = null,
        feedbackProfile: AiFeedbackProfile? = null,
        originalUserQuery: String = rawQuery
    ): AiAnswer {
        // This entry point is also callable without AiLocalEngine's module-scoped snapshot.
        val contextRecords = contextRecords.filter { isPersonalDataEnabled || it.module == AiModule.KNOWLEDGE }
        val enrichedQuery = contextManager.enrichQueryWithContext(rawQuery, recentMessages)
        val (intent, _) = AiIntentRecognizer.recognize(enrichedQuery, recentMessages)
        val entities = AiEntityExtractor.extract(enrichedQuery)

        // 1. Multi-domain search with profile and feedback weighting
        val searchResults = searchEngine.search(
            query = enrichedQuery,
            records = contextRecords,
            seasonConstraint = entities.season,
            userProfile = userProfile,
            feedbackProfile = feedbackProfile
        )

        // 2. Delegate to Domain Specialist based on intent
        var specialistEvaluation = when (intent) {
            AiIntent.FISHING_ADVICE -> AiDomainSpecialists.evaluateFishing(enrichedQuery, contextRecords, isPersonalDataEnabled)
            AiIntent.HUNTING_ADVICE -> AiDomainSpecialists.evaluateHunting(enrichedQuery, contextRecords)
            AiIntent.TRIP_PLANNING -> AiDomainSpecialists.evaluateTripPlanning(enrichedQuery, contextRecords)
            AiIntent.GEAR_HELP -> AiDomainSpecialists.evaluateGear(enrichedQuery, contextRecords)
            AiIntent.JOURNAL_ANALYTICS -> AiDomainSpecialists.evaluateJournalAnalytics(enrichedQuery, contextRecords, isPersonalDataEnabled)
            AiIntent.WEATHER_ANALYSIS -> AiDomainSpecialists.evaluateWeather(enrichedQuery, contextRecords)
            AiIntent.SAFETY_ADVICE -> AiDomainSpecialists.evaluateSafety(enrichedQuery)
            else -> {
                if (entities.species.isNotEmpty()) {
                    AiDomainSpecialists.evaluateFishing(enrichedQuery, contextRecords, isPersonalDataEnabled)
                } else if (entities.gearTypes.isNotEmpty()) {
                    AiDomainSpecialists.evaluateGear(enrichedQuery, contextRecords)
                } else {
                    SpecialistEvaluation(
                        domain = AiExpertDomain.FISHING,
                        summary = "Локальный интеллектуальный помощник DALVETER готов к консультации.",
                        recommendations = listOf(
                            "Спросите о тактике ловли (щука, судак, окунь), подготовке к охоте, погоде или выживании в лесу.",
                            "Вы можете запросить формирование плана поездки, чеклиста или комплекта снаряжения для быстрого сохранения."
                        ),
                        suggestedPrompts = listOf("Как подготовиться к рыбалке на щуку?", "Чеклист лагеря на 2 дня", "Что делать при падении давления?"),
                        epistemicBreakdown = listOf(
                            EpistemicStatement(EpistemicCategory.VERIFIED_KNOWLEDGE, "Все данные обрабатываются исключительно локально на устройстве.", "DALVETER Core")
                        )
                    )
                }
            }
        }

        // Cross-domain enrichment: if query asks for trip/planning along with species/gear
        val rawEntities = AiEntityExtractor.extract(originalUserQuery)
        val isTripWithSpecies = entities.species.isNotEmpty() && rawEntities.wantsAction &&
            intent != AiIntent.SAFETY_ADVICE && intent != AiIntent.WEATHER_ANALYSIS &&
            (originalUserQuery.contains("поездк", true) || originalUserQuery.contains("план", true) || originalUserQuery.contains("спланируй", true))
        if (isTripWithSpecies && specialistEvaluation.actionDraft == null) {
            val primarySpecies = entities.species.firstOrNull() ?: "рыбалку"
            val tripPlan = AiActionDraft.TripPlanDraft(
                title = "Выезд: ловля $primarySpecies",
                tripType = if (intent == AiIntent.HUNTING_ADVICE) "HUNTING" else "FISHING",
                durationMinutes = 1440,
                goals = "Выезд на целевой водоем/угодья за $primarySpecies",
                notes = "Сформировано на основе диалога",
                checklistItems = listOf("Проверить снасти на $primarySpecies", "Собрать экипировку по сезону", "Зарядить навигатор", "Уведомить доверенное лицо")
            )
            specialistEvaluation = specialistEvaluation.copy(actionDraft = tripPlan)
        }

        // 3. Compose response using ResponseComposer
        return responseComposer.compose(specialistEvaluation, searchResults, activeMode)
    }
}
