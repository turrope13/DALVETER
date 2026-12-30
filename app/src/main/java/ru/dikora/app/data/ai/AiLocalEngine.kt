package ru.dikora.app.data.ai

import ru.dikora.app.data.journal.OutingKind
import ru.dikora.app.data.knowledge.KnowledgeCategory
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/** Deterministic local rules/search. It is deliberately not presented as a generative language model. */
class AiLocalEngine(
    private val dialogueEngine: AiDialogueEngine = AiDialogueEngine(),
    private val analyticsEngine: CrossDomainAnalyticsEngine = CrossDomainAnalyticsEngine()
) {
    private val encyclopediaIndex = EncyclopediaIndex()

    internal fun searchEncyclopedia(query: String, records: List<AiLocalRecord>): AiAnswer =
        answerKnowledge(query, records.filter { it.module == AiModule.KNOWLEDGE }, AiMode.KNOWLEDGE, null)
            .let { result ->
                result.copy(
                    evidenceSummary = "Офлайн-поиск по энциклопедии · без нейросети. " + result.evidenceSummary
                )
            }

    fun answer(
        question: String,
        selectedMode: AiMode,
        launch: AiLaunchContext,
        context: AiContextRead,
        previousUserTurns: List<String> = emptyList(),
        userProfile: AiUserProfile? = null,
        feedbackProfile: AiFeedbackProfile? = null
    ): AiAnswer {
        val context = context.authorizedSnapshot()
        val clean = sanitizeAiText(question, 1_500).trim()
        if (clean.isBlank()) return unsupported(selectedMode, "Напиши вопрос, чтобы я мог выполнить локальный поиск.")
        if (AiTopicRouting.isBackupQuery(clean)) {
            return unsupported(selectedMode, "Помощник не видит содержимое и результаты проверки резервных копий. Открой раздел «Резервное копирование», выбери «Создать копию» или «Проверить архив». При экспорте проверяется временный архив и совпадение записанных байтов. Восстановление пока отключено. Архив не зашифрован и может содержать личные данные; храни его в защищённом месте.")
        }
        if (AiTopicRouting.isGlobalSearchHelp(clean)) {
            return unsupported(selectedMode, "Глобальный поиск работает по локально сохранённым данным. Введи название или несколько слов, выбери модуль и фильтры. Совпадения буквальные, до 40 результатов на раздел. Координаты MAP отдельно не индексируются. Если источник недоступен или данные изменились, повтори поиск. Я не вижу текущую выдачу и не могу подтвердить, что конкретная запись найдена.")
        }
        if (AiTopicRouting.isNavigationHelp(clean)) {
            return unsupported(selectedMode, "В сохранённом маршруте открой «Отклонение от маршрута» или «Проверить локальную карту». Разовый GPS-фикс используется не дольше минуты; затем получи новый или введи обе координаты вручную. Проекция показывает положение на плановой линии, а не реально пройденный путь. Проверка покрытия сравнивает остановки и выборочные точки с границами заголовка карты, но не подтверждает наличие тайлов или проходимость. Я не вижу текущий GPS-фикс, активную карту и геометрию маршрута, поэтому не могу подтвердить отклонение или безопасность пути.")
        }
        val resolution = AiTopicRouting.resolve(clean, selectedMode, launch, previousUserTurns)
        val expanded = resolution.query
        val isFishingPrep = listOf("рыбал", "рыб").any { clean.contains(it, true) } &&
            listOf("взят", "собрат", "нужн", "снаряж", "экипир", "снаст", "подготов", "экипировк").any { clean.contains(it, true) }
        if (isFishingPrep) {
            return answerFishingPreparation(clean, context, selectedMode)
        }

        val isAnalyticsQuery = (clean.contains("аналитик", true) || clean.contains("статистик", true) || clean.contains("сравни", true) || clean.contains("паттерн", true) || (clean.contains("погод", true) && clean.contains("клев", true))) &&
            context.isPersonalDataEnabled && AiModule.JOURNAL in context.usedModules
        if (isAnalyticsQuery) {
            val allowedRecords = context.records.filter { it.module in context.usedModules }
            val report = analyticsEngine.generateReport(allowedRecords, userProfile)
            val outings = allowedRecords.filter { it.module == AiModule.JOURNAL && it.kind == "outing" && it.id.isNotBlank() }
                .distinct().groupBy { it.id }.values.mapNotNull { it.singleOrNull() }
            if (clean.contains("сравни", true) && outings.size != 2) {
                return unsupported(selectedMode, "Для сравнения нужны два однозначно выбранных выезда. В доступной истории ${outings.size}; я не буду выбирать произвольные записи. Открой сравнение в журнале.")
            }
            if (clean.contains("сравни", true) && outings.size == 2) {
                val comp = analyticsEngine.compareOutings(outings[0].id, outings[1].id, allowedRecords)
                if (comp != null) {
                    val sb = StringBuilder()
                    sb.append("📊 **Сравнение выездов:**\n")
                    sb.append("«${comp.outing1.title}» vs «${comp.outing2.title}»\n\n")
                    comp.comparisonPoints.forEach { sb.append("• $it\n") }
                    if (comp.hypotheses.isNotEmpty()) {
                        sb.append("\n💡 **Гипотезы и наблюдения:**\n")
                        comp.hypotheses.forEach { sb.append("• $it\n") }
                    }
                    sb.append("\n${report.weatherCorrelation.correlationDisclaimer}")
                    return AiAnswer(
                        text = sb.toString(),
                        sources = outings.map(AiLocalRecord::citation),
                        evidenceSummary = "Сравнение 2 выездов из журнала с перекрёстным анализом снаряжения и погоды.",
                        nextActions = listOf("Открыть журнал", "Аналитика дневника"),
                        mode = selectedMode,
                        epistemicBreakdown = report.epistemicStatements
                    )
                }
            }

            val sb = StringBuilder()
            sb.append("📊 **Перекрёстная аналитика данных (JOURNAL + GEAR + WEATHER):**\n\n")
            sb.append("• Всего выездов: ${report.totalOutings}\n")
            sb.append(if (report.outingsWithKnownCatch > 0) "• Записанное количество рыб: ${report.totalCatches}\n" else "• Количество рыбы неизвестно\n")
            if (report.fishingOutingsWithIncompleteCatch > 0) sb.append("• Рыбалок с неполным результатом: ${report.fishingOutingsWithIncompleteCatch}. Итоги могут быть неполными.\n")
            if (report.speciesStats.isNotEmpty()) {
                sb.append("• Топ видов: ${report.speciesStats.take(3).joinToString { "${it.species} (${it.totalCount} шт.)" }}\n")
            }
            if (report.gearAnalytics.effectiveGear.isNotEmpty()) {
                sb.append("• Снаряжение в выездах с записанным уловом: ${report.gearAnalytics.effectiveGear.take(3).joinToString { "${it.first} (${it.second} выездов)" }}\n")
            }
            if (report.weatherCorrelation.insights.isNotEmpty()) {
                sb.append("• Метеонаблюдения: ${report.weatherCorrelation.insights.joinToString("; ")}\n")
            }
            sb.append("\n${report.weatherCorrelation.correlationDisclaimer}\n")

            return AiAnswer(
                text = sb.toString(),
                sources = outings.take(4).map(AiLocalRecord::citation),
                evidenceSummary = "Сформировано на основе ${report.totalOutings} выездов с контролем размера выборки.",
                nextActions = listOf("Собрать чеклист следующего выезда", "Проверить снаряжение"),
                mode = selectedMode,
                insufficientData = !report.weatherCorrelation.isSampleSufficient || report.outingsWithKnownCatch == 0 || report.fishingOutingsWithIncompleteCatch > 0,
                epistemicBreakdown = report.epistemicStatements
            )
        }

        val chosen = resolution.module
        val enabled = context.usedModules
        if (chosen != null && chosen !in enabled) {
            val knowledgeRows = AiKnowledgeEvidence.eligible(context.records.filter { it.module == AiModule.KNOWLEDGE })
            val relevantKnowledge = rank(clean, knowledgeRows).take(3)
            val why = if (!context.isPersonalDataEnabled) {
                "Анализ личных данных отключён в настройках приватности (главный переключатель выключен). Помощник работает локально и не обращается к твоим выездам, местам, снаряжению и планам без твоего согласия.\n\nЧтобы разрешить анализ, открой настройки приватности, включи главный переключатель и выбери нужные разделы."
            } else {
                "Анализ личных данных включён, но доступ к разделу ${chosen.label} выключен в настройках приватности.\n\nЧтобы помощник мог анализировать эти записи, разреши доступ к ${chosen.label} в настройках приватности."
            }
            val knowledgeText = if (relevantKnowledge.isNotEmpty()) {
                val fieldRisk = fieldAdviceLimit(clean, previousUserTurns) != null
                "\n\nПо теме запроса найдены материалы из библиотеки KNOWLEDGE:\n" +
                    relevantKnowledge.joinToString("\n") { row ->
                        val status = row.fields["status"].orEmpty().ifBlank { "неизвестен" }
                        val category = KnowledgeCategory.entries.firstOrNull { it.label == row.fields["category"] }
                        val scope = row.fields["evidenceScope"]?.let { sanitizeAiText(it, 400) }?.takeIf { it.isNotBlank() }
                        val risk = AiKnowledgeEvidence.riskNotice(row)
                        val fullyChecked = AiKnowledgeEvidence.hasVerificationMetadata(row)
                        val scopedMetadata = scope != null && !row.sourceTitle.isNullOrBlank() &&
                            ru.dikora.app.data.knowledge.isSafeKnowledgeSource(row.sourceUrl) &&
                            row.verifiedAt?.let { it in 1..System.currentTimeMillis() } == true
                        // A denied personal request is not a request for field instructions.
                        // Only a scoped, non-risky local excerpt may be shown, never as independent fact.
                        val excerpt = if (!fieldRisk && risk == null && category != null && scopedMetadata &&
                            (fullyChecked || status == KnowledgeSourceStatus.PARTIALLY_VERIFIED.label)) {
                            sanitizeAiText(row.body, 160)
                        } else ""
                        buildString {
                            append("• «${row.title}» — ${row.fields["category"].orEmpty()}. Статус: $status.")
                            append(if (scope != null) " По источникам отмечено: $scope." else " Область проверки не указана.")
                            if (excerpt.isNotBlank()) append(" Выдержка: $excerpt")
                            else append(" Выдержка не показана; открой сам материал для сверки.")
                            if (!fullyChecked) append(" Это не подтверждённый факт.")
                            append(" Другие утверждения требуют отдельной сверки.")
                            risk?.let { append(' ').append(it) }
                        }
                    }
            } else ""
            return AiAnswer(
                text = why + knowledgeText,
                sources = relevantKnowledge.map(AiLocalRecord::citation),
                evidenceSummary = "Локальная проверка прав доступа. Помощник работает строго в рамках разрешённых разделов.",
                nextActions = listOf("Открыть настройки приватности") + if (relevantKnowledge.isNotEmpty()) listOf("Открыть KNOWLEDGE") else emptyList(),
                mode = selectedMode,
                insufficientData = true
            )
        }
        if (chosen == null) {
            return dialogueEngine.processQuery(
                rawQuery = expanded,
                recentMessages = if (resolution.inherited || AiTopicRouting.topicModule(clean) != null || selectedMode.module != null) emptyList() else previousUserTurns.map { AiMessage(role = AiMessageRole.USER, text = it) },
                contextRecords = context.records,
                isPersonalDataEnabled = context.isPersonalDataEnabled,
                activeMode = selectedMode,
                userProfile = userProfile,
                feedbackProfile = feedbackProfile,
                originalUserQuery = clean
            )
        }
        if (chosen == AiModule.MAP && AiTopicRouting.requiresRouteOrMapFile(expanded)) {
            return unsupported(selectedMode, "В контексте помощника MAP доступны сохранённые места, но не геометрия маршрутов и не содержимое карт. Найди сохранённый маршрут по названию или остановке через глобальный поиск, либо открой маршрут или локальный каталог в MAP для проверки координат, длины и границ карты. Помощник не вычисляет безопасный путь и не подменяет маршруты похожими названиями мест.", context, listOf("Открыть MAP"))
        }
        val rows = context.records.filter { it.module == chosen }
        if (rows.isEmpty()) {
            val suffix = context.warnings.firstOrNull { it.startsWith(chosen.label) }?.let { "\nИсточник недоступен: $it" }.orEmpty()
            return dialogueEngine.processQuery(
                rawQuery = expanded,
                recentMessages = if (resolution.inherited || AiTopicRouting.topicModule(clean) != null || selectedMode.module != null) emptyList() else previousUserTurns.map { AiMessage(role = AiMessageRole.USER, text = it) },
                contextRecords = context.records,
                isPersonalDataEnabled = context.isPersonalDataEnabled,
                activeMode = selectedMode,
                userProfile = userProfile,
                feedbackProfile = feedbackProfile,
                originalUserQuery = clean
            ).let { res ->
                res.copy(
                    text = "${res.text}\n\n(В модуле ${chosen.label} локальных записей нет.$suffix)",
                    insufficientData = true
                )
            }
        }
        if (chosen == AiModule.WEATHER && listOf("прогноз", "сейчас", "сегодня", "завтра", "текущая погода").any { expanded.contains(it, true) }) {
            if (expanded.contains("завтра", true)) return unsupported(selectedMode,
                "Здесь доступны только ближайшие значения. Для прогноза на завтра открой погоду и выбери нужную дату.", context, listOf("Открыть WEATHER"))
            val now = System.currentTimeMillis()
            val savedForecasts = rows.filter { it.kind == "forecast" && it.id.isNotBlank() }
                .groupBy { it.id }.values.mapNotNull { it.singleOrNull() }
                .filter { row ->
                    val fetched = row.fields["fetchedAt"]?.toLongOrNull() ?: return@filter false
                    val expiry = row.fields["validUntil"]?.toLongOrNull() ?: return@filter false
                    val sample = row.fields["sampleAt"]?.toLongOrNull() ?: return@filter false
                    row.fields["forecastStatus"] == "Актуальные данные" && fetched in 1..now && expiry > now &&
                        sample > 0L && kotlin.math.abs(now - sample) <= 7_200_000L && row.body.isNotBlank()
                }.sortedWith(compareByDescending<AiLocalRecord> { it.date }.thenBy { it.id }).take(3)
            if (savedForecasts.isEmpty()) return unsupported(selectedMode,
                "В кэше нет подходящего прогноза на ближайшее время. Открой погоду и проверь время обновления.", context, listOf("Открыть WEATHER"))
            val detail = savedForecasts.joinToString("\n") { row ->
                val expiry = aiForecastTime(row.fields.getValue("validUntil").toLong())
                val credit = listOf(row.fields["source"], row.fields["attribution"]).filterNotNull().filter { it.isNotBlank() }.distinct().joinToString(" · ")
                "• ${row.title} — ${row.body}\n$credit · кэш до $expiry"
            }
            return AiAnswer("Ближайшие значения из сохранённых прогнозов (время устройства):\n$detail",
                savedForecasts.map(AiLocalRecord::citation), "Использованы только последние сохранённые данные. Сетевой запрос не выполнялся.", mode = selectedMode)
        }
        val contextRecordId = launch.recordId.takeIf { launch.module == chosen && rows.any { row -> row.id == launch.recordId } }
        return when (chosen) {
            AiModule.KNOWLEDGE -> answerKnowledge(expanded, rows, selectedMode, launch.recordId.takeIf { launch.module == chosen })
            AiModule.JOURNAL -> answerJournal(expanded, rows, selectedMode, contextRecordId)
            AiModule.MAP -> answerMap(expanded, rows, selectedMode, AiModule.JOURNAL in context.usedModules, contextRecordId)
            AiModule.GEAR -> answerGear(expanded, rows, selectedMode, contextRecordId)
            AiModule.PLANNER -> answerPlanner(expanded, rows, selectedMode, contextRecordId, context.records.filter { it.module == AiModule.GEAR }, AiModule.GEAR in context.usedModules)
            AiModule.WEATHER -> answerWeather(expanded, rows, selectedMode, contextRecordId)
            AiModule.SAFETY -> answerSafety(expanded, rows, selectedMode)
            AiModule.COMMUNITY -> answerCommunity(rows, selectedMode)
        }.let { answer ->
            if (context.warnings.isEmpty()) answer else answer.copy(text = answer.text + "\n\nНе все выбранные источники удалось прочитать: " + context.warnings.joinToString("; "), insufficientData = true)
        }
    }

    fun insights(context: AiContextRead): List<AiAnswer> = buildList {
        val context = context.authorizedSnapshot()
        val outings = context.records.filter { it.module == AiModule.JOURNAL && it.kind == "outing" }
        if (outings.isNotEmpty()) {
            val recent = outings.sortedByDescending { it.date ?: 0L }.take(3)
            add(AiAnswer("[ФАКТЫ ИЗ ЗАПИСЕЙ] JOURNAL: в доступной истории ${outings.size} выезд(ов). Последние: ${recent.joinToString { "${it.title} (${aiDate(it.date)})" }}.", recent.map(AiLocalRecord::citation), "Источник: сохранённые записи JOURNAL; период: вся доступная история. Это описание записей пользователя, а не независимая проверка событий.", listOf("Открыть последние выезды"), AiMode.DATA, outings.size < 3, "journal:outing-summary"))
        }
        val plans = context.records.filter { it.module == AiModule.PLANNER && it.kind == "plan" && it.fields["status"].orEmpty() !in setOf("COMPLETED", "CANCELLED") }
        if (plans.isNotEmpty()) {
            val counts = plans.map(::confirmedChecklistCounts)
            val pending = if (counts.all { it != null }) counts.filterNotNull().sumOf { it.second.toLong() }.toString() else null
            val taskSummary = pending?.let { "$it пункт(ов) чек-листа не отмечено" } ?: "полное число неотмеченных пунктов чек-листа неизвестно"
            add(AiAnswer("[ВЫЧИСЛЕННАЯ МЕТРИКА] PLANNER: ${plans.size} незавершённых план(ов); $taskSummary. AI ничего не менял.", plans.take(5).map(AiLocalRecord::citation), "Источник: сохранённые планы и пункты с isCompleted=false; подсчёт по доступным записям.", listOf("Открыть планы"), AiMode.TRIP, pending == null || plans.size < 2, "planner:unfinished-plans"))
        }
        val gear = context.records.filter { it.module == AiModule.GEAR && it.kind == "item" }
        if (gear.isNotEmpty()) {
            val unassigned = gear.filter { it.fields["kitNames"].isNullOrBlank() }
            add(AiAnswer("[ВЫЧИСЛЕННАЯ МЕТРИКА] GEAR: ${gear.size} предмет(ов) в доступном каталоге; у ${unassigned.size} нет ссылки на комплект в текущем каталоге. Это не говорит об использовании предмета.", (gear.take(4) + unassigned.take(4)).distinctBy { it.id }.map(AiLocalRecord::citation), "Источник: stable ID предметов и составов комплектов из GEAR. Запланированное и фактически записанное использование не смешивались.", listOf("Проверить комплектность в GEAR"), AiMode.GEAR, gear.size < 3, "gear:unassigned-items"))
        }
        val places = context.records.filter { it.module == AiModule.MAP && it.kind == "place" && it.fields["visitCount"]?.toIntOrNull()?.let { count -> count > 0 } == true }
        if (places.isNotEmpty()) {
            val mostUsed = places.maxByOrNull { it.fields["visitCount"]?.toIntOrNull() ?: 0 }
            if (mostUsed != null && places.size > 1) add(AiAnswer("[ВЫЧИСЛЕННАЯ МЕТРИКА] MAP: среди ${places.size} мест с историей больше всего связанных выездов у «${mostUsed.title}» — ${mostUsed.fields["visitCount"]}. Это счётчик связей MAP↔JOURNAL, а не независимое подтверждение фактического посещения.", listOf(mostUsed.citation()), "Источник: stable ID связей MAP↔JOURNAL; период: вся доступная история.", listOf("Открыть место"), AiMode.DATA, places.size < 3, "map:linked-visits"))
        }
        addAll(intelligenceInsights(context))
    }

    private fun intelligenceInsights(context: AiContextRead): List<AiAnswer> = buildList {
        val kinds = listOf(
            AiModule.JOURNAL to listOf("outing", "event"), AiModule.MAP to listOf("place"),
            AiModule.GEAR to listOf("item", "kit"), AiModule.PLANNER to listOf("plan"),
            AiModule.KNOWLEDGE to listOf("article"), AiModule.WEATHER to listOf("observation", "forecast"),
            AiModule.SAFETY to listOf("safety-plan", "safety-checklist"), AiModule.COMMUNITY to listOf("community")
        )
        fun complete(module: AiModule) = module in context.usedModules && context.warnings.none { it.startsWith(module.label) }
        fun records(module: AiModule, kind: String) = context.records.filter { it.module == module && it.kind == kind }
        fun ids(module: AiModule, kind: String) = records(module, kind).mapTo(mutableSetOf(), AiLocalRecord::id)
        val rows = context.records.filter { row -> kinds.any { (module, allowedKinds) -> row.module == module && row.kind in allowedKinds } }
        val enabled = AiModule.entries.filter { it in context.usedModules }
        val unavailable = AiModule.entries - context.usedModules
        val countText = enabled.joinToString(" · ") { module ->
            val count = kinds.first { it.first == module }.second.sumOf { kind -> records(module, kind).size }
            "${module.label}: $count записей"
        }.ifBlank { "нет успешно прочитанных модулей" }
        val incomplete = context.warnings.isNotEmpty() || unavailable.isNotEmpty()
        add(AiAnswer("[ОБЗОР ДОСТУПНЫХ ДАННЫХ] $countText. Это число записей загруженного контекста, а не оценка полноты личной истории.", rows.take(12).map(AiLocalRecord::citation),
            "Фактические данные прочитаны локально по включённым разрешениям. Не загружено/не разрешено: ${unavailable.joinToString { it.label }.ifBlank { "нет" }}. Предупреждения источников: ${context.warnings.size}.",
            listOf("Проверить разрешения и источники"), AiMode.DATA, incomplete, "intelligence:coverage"))

        val issues = mutableListOf<String>()
        val evidence = mutableListOf<AiLocalRecord>()
        if (complete(AiModule.PLANNER) && complete(AiModule.MAP)) {
            val places = ids(AiModule.MAP, "place")
            records(AiModule.PLANNER, "plan").forEach { plan ->
                val placeId = plan.fields["placeId"].orEmpty()
                if (placeId.isNotBlank() && placeId !in places) { issues += "PLANNER→MAP: отсутствует место для ${plan.title}"; evidence += plan }
            }
        }
        if (complete(AiModule.PLANNER) && complete(AiModule.GEAR)) {
            val kits = ids(AiModule.GEAR, "kit")
            val items = ids(AiModule.GEAR, "item")
            records(AiModule.PLANNER, "plan").forEach { plan ->
                val missing = plan.fields["kitIds"].orEmpty().csv().filterNot(kits::contains)
                val markedMissingItems = (plan.fields["gearCheckedIds"].orEmpty().csv() + plan.fields["gearPackedIds"].orEmpty().csv() + plan.fields["gearSelectedIds"].orEmpty().csv()).distinct().filterNot(items::contains)
                if (missing.isNotEmpty() || markedMissingItems.isNotEmpty()) {
                    issues += "PLANNER→GEAR: ${missing.size} отсутствующих ID комплектов и ${markedMissingItems.size} ID предметов подготовки в ${plan.title}"; evidence += plan
                }
            }
            records(AiModule.GEAR, "kit").forEach { kit ->
                val missing = kit.fields["itemIds"].orEmpty().csv().filterNot(items::contains)
                if (missing.isNotEmpty()) { issues += "GEAR→GEAR: ${missing.size} отсутствующих ID предметов в ${kit.title}"; evidence += kit }
            }
        }
        if (complete(AiModule.PLANNER) && complete(AiModule.JOURNAL)) {
            val outings = ids(AiModule.JOURNAL, "outing")
            records(AiModule.PLANNER, "plan").forEach { plan ->
                val missing = plan.fields["linkedOutingIds"].orEmpty().csv().filterNot(outings::contains)
                if (missing.isNotEmpty()) { issues += "PLANNER→JOURNAL: ${missing.size} отсутствующих ID выезда в ${plan.title}"; evidence += plan }
            }
        }
        // A disabled KNOWLEDGE source must not suppress an independent SAFETY audit (and vice versa).
        for ((targetModule, kind, field) in listOf(
            Triple(AiModule.SAFETY, "safety-plan", "safetyPlanIds"),
            Triple(AiModule.KNOWLEDGE, "article", "knowledgeArticleIds")
        )) {
            if (!complete(AiModule.PLANNER) || !complete(targetModule)) continue
            val targetIds = ids(targetModule, kind)
            records(AiModule.PLANNER, "plan").forEach { plan ->
                val unresolved = plan.fields[field].orEmpty().csv().distinct().filterNot(targetIds::contains)
                if (unresolved.isNotEmpty()) {
                    issues += "PLANNER→${targetModule.label}: ${unresolved.size} целевых ID не найдено в доступном наборе для ${plan.title}"
                    evidence += plan
                }
            }
        }
        if (complete(AiModule.MAP) && complete(AiModule.JOURNAL)) {
            val outingIds = ids(AiModule.JOURNAL, "outing")
            val placeIds = ids(AiModule.MAP, "place")
            records(AiModule.MAP, "place").forEach { place ->
                val rawIds = place.fields["rawLinkedOutingIds"].orEmpty().csv()
                val missing = rawIds.filterNot(outingIds::contains)
                if (missing.isNotEmpty()) { issues += "MAP→JOURNAL: ${missing.size} сохранённых ссылок на отсутствующие выезды для ${place.title}"; evidence += place }
            }
            records(AiModule.JOURNAL, "outing").forEach { outing ->
                val placeId = outing.fields["mapPlaceId"].orEmpty()
                if (placeId.isNotBlank() && placeId !in placeIds) { issues += "JOURNAL→MAP: ссылка выезда ${outing.title} ведёт на отсутствующий MAP ID"; evidence += outing }
            }
        }
        if (complete(AiModule.WEATHER) && complete(AiModule.MAP) && complete(AiModule.JOURNAL)) {
            val placeIds = ids(AiModule.MAP, "place")
            val outingIds = ids(AiModule.JOURNAL, "outing")
            records(AiModule.WEATHER, "observation").forEach { observation ->
                val mapId = observation.fields["mapPlaceId"].orEmpty()
                val outingId = observation.fields["outingId"].orEmpty()
                if ((mapId.isNotBlank() && mapId !in placeIds) || (outingId.isNotBlank() && outingId !in outingIds)) {
                    issues += "WEATHER: ссылка наблюдения на MAP/JOURNAL ID не найдена"; evidence += observation
                }
            }
            records(AiModule.WEATHER, "forecast").forEach { forecast ->
                val mapId = forecast.fields["mapPlaceId"].orEmpty()
                if (mapId.isNotBlank() && mapId !in placeIds) { issues += "WEATHER: место прогноза ссылается на отсутствующий MAP ID"; evidence += forecast }
            }
        }
        if (issues.isNotEmpty()) {
            add(AiAnswer("[ПРОВЕРКА ЦЕЛОСТНОСТИ СВЯЗЕЙ] Найдено ${issues.size} подозрительных ссылок в доступных данных:\n${issues.take(12).joinToString("\n") { "• $it" }}${if (issues.size > 12) "\n• Ещё ${issues.size - 12}; смотри исходные записи." else ""}\nЭто проверка ссылок по stable ID, не удаление и не исправление данных.",
                evidence.distinctBy { it.module to it.id }.take(20).map(AiLocalRecord::citation),
                "Проверены только пары модулей, успешно прочитанные полностью; отключённые и ошибочные источники пропущены, а не приняты за пустые. Количество проверяемых связей может быть неполным при предупреждении об ограничении выборки.",
                listOf("Открыть и проверить исходные записи"), AiMode.DATA, true, "intelligence:link-integrity"))
        } else {
            val checkedPairs = listOf(
                complete(AiModule.PLANNER) && complete(AiModule.MAP),
                complete(AiModule.PLANNER) && complete(AiModule.GEAR),
                complete(AiModule.PLANNER) && complete(AiModule.JOURNAL),
                complete(AiModule.PLANNER) && complete(AiModule.SAFETY),
                complete(AiModule.PLANNER) && complete(AiModule.KNOWLEDGE),
                complete(AiModule.MAP) && complete(AiModule.JOURNAL),
                complete(AiModule.WEATHER) && complete(AiModule.MAP) && complete(AiModule.JOURNAL)
            ).count { it }
            if (checkedPairs > 0) add(AiAnswer("[ПРОВЕРКА ЦЕЛОСТНОСТИ СВЯЗЕЙ] В проверенных связях доступных модулей отсутствующих целевых ID не найдено. Это не подтверждает полноту или фактическую корректность самих записей.", rows.take(8).map(AiLocalRecord::citation),
                "Проверены только доступные полные наборы записей; непроверенные связи не трактуются как корректные.", listOf("Открыть источники"), AiMode.DATA, true, "intelligence:link-integrity"))
        }

        if (complete(AiModule.PLANNER) && complete(AiModule.GEAR) && complete(AiModule.JOURNAL)) {
            // Only compare pairs with unambiguous records and complete explicit kit membership.
            fun confirmed(module: AiModule, kind: String) = records(module, kind).distinct()
                .groupBy(AiLocalRecord::id).values.mapNotNull { rows -> rows.singleOrNull()?.takeIf { it.id.isNotBlank() } }
            val kitById = confirmed(AiModule.GEAR, "kit").associateBy(AiLocalRecord::id)
            val items = confirmed(AiModule.GEAR, "item").mapTo(hashSetOf(), AiLocalRecord::id)
            val outingsById = confirmed(AiModule.JOURNAL, "outing").associateBy(AiLocalRecord::id)
            val compared = mutableListOf<Pair<AiLocalRecord, AiLocalRecord>>()
            val pairedGear = mutableListOf<Pair<Set<String>, Set<String>>>()
            var skipped = 0
            confirmed(AiModule.PLANNER, "plan").forEach { plan ->
                val kitIds = plan.fields["kitIds"]?.csv()?.distinct()
                val memberLists = kitIds?.map { kitById[it]?.fields?.get("itemIds")?.csv() }
                val plannedIds = memberLists?.takeIf { lists -> lists.all { list -> list != null && list.all(items::contains) } }
                    ?.filterNotNull()?.flatten()?.toSet()
                plan.fields["linkedOutingIds"].orEmpty().csv().distinct().forEach outingLoop@{ outingId ->
                    val outing = outingsById[outingId]
                    val actualIds = outing?.fields?.get("actualGearItemIds")?.csv()?.toSet()
                    val hasSnapshot = actualIds != null && (actualIds.isNotEmpty() || !outing?.fields?.get("actualGearKitId").isNullOrBlank())
                    if (outing == null || plannedIds == null || actualIds == null || !hasSnapshot) {
                        skipped++
                        return@outingLoop
                    }
                    // Historical IDs need not still exist in the current inventory.
                    compared += plan to outing
                    pairedGear += plannedIds to actualIds
                }
            }
            if (compared.isNotEmpty()) {
                val plannedReferences = pairedGear.sumOf { it.first.size }
                val actualReferences = pairedGear.sumOf { it.second.size }
                val matchedReferences = pairedGear.sumOf { (plannedIds, actualIds) -> plannedIds.intersect(actualIds).size }
                val relevantItemIds = pairedGear.flatMap { it.first + it.second }.toSet()
                val sources = (compared.flatMap { listOf(it.first, it.second) } + records(AiModule.GEAR, "item").filter { it.id in relevantItemIds }).distinctBy { it.module to it.id }
                add(AiAnswer("[СРАВНЕНИЕ ПЛАНА И ЗАПИСАННОГО ФАКТА] Для ${compared.size} связанных планов/выездов со снимком GEAR: ${plannedReferences} item-ссылок в текущих составах запланированных комплектов; ${actualReferences} item-ссылок в исторических JOURNAL snapshots; совпали в соответствующих парах ${matchedReferences}. Расхождение не доказывает, что предмет не использовался или использовался — история могла быть заполнена не полностью.", sources.take(20).map(AiLocalRecord::citation),
                    "Сопоставлены только явные ссылки PLANNER→JOURNAL и stable ID GEAR отдельно в каждой паре. Состав комплектов взят из текущего GEAR; фактические item snapshots — из JOURNAL. Записи без snapshot или полного состава текущих комплектов исключены; пропущено пар: $skipped.", listOf("Сверить план и запись выезда"), AiMode.DATA, true, "intelligence:planned-vs-recorded-gear"))
            }
        }
        if (complete(AiModule.WEATHER)) {
            val observations = records(AiModule.WEATHER, "observation")
            val forecasts = records(AiModule.WEATHER, "forecast")
            if (observations.isNotEmpty()) add(AiAnswer("[ПОЛЬЗОВАТЕЛЬСКИЕ НАБЛЮДЕНИЯ] WEATHER содержит ${observations.size} сохранённых записей наблюдений. Это внесённые пользователем данные, не метеорологически подтверждённые факты и не прогноз.", observations.take(8).map(AiLocalRecord::citation),
                "Отдельно прочитан набор WeatherObservation; пустые поля не считались нулями.", listOf("Открыть погодный дневник"), AiMode.DATA, observations.size < 3, "intelligence:weather-observations"))
            if (forecasts.isNotEmpty()) {
                val staleForecasts = forecasts.count { it.fields["forecastStatus"] != "Актуальные данные" }
                add(AiAnswer("[СОХРАНЁННЫЕ ПРОГНОЗЫ] WEATHER содержит ${forecasts.size} сохранённых provider-записей; ${staleForecasts} имеют статус неактуальных или неизвестных. Проверь источник и срок; это не пользовательское наблюдение и не новая загрузка прогноза.", forecasts.take(5).map(AiLocalRecord::citation),
                    "Использованы WeatherForecast records и их provider/status metadata; прогнозы не объединялись с ручными наблюдениями.", listOf("Открыть WEATHER"), AiMode.DATA, forecasts.any { it.fields["forecastStatus"] != "Актуальные данные" }, "intelligence:weather-forecasts"))
            }
        }
        if (complete(AiModule.KNOWLEDGE)) {
            val articles = records(AiModule.KNOWLEDGE, "article").filter { it.fields["archived"] != "true" && it.fields["status"] != KnowledgeSourceStatus.WITHDRAWN.label }
            if (articles.isNotEmpty()) {
                val byStatus = articles.groupingBy { it.fields["status"].orEmpty().ifBlank { "Статус не указан" } }.eachCount()
                add(AiAnswer("[СТАТУСЫ ИСТОЧНИКОВ] KNOWLEDGE: ${articles.size} доступных материалов; статусы в каталоге: ${byStatus.entries.joinToString { "${it.key} — ${it.value}" }}. Статус каталога не гарантирует истинность содержания.", articles.take(8).map(AiLocalRecord::citation),
                    "Это только сохранённые статусы источников; актуальность необходимо сверять у первоисточника.", listOf("Проверить KNOWLEDGE"), AiMode.DATA, articles.any { it.fields["status"].orEmpty() != KnowledgeSourceStatus.VERIFIED.label }, "intelligence:knowledge-status"))
            }
        }
        if (complete(AiModule.SAFETY)) {
            val plans = records(AiModule.SAFETY, "safety-plan")
            val active = plans.count { it.fields["status"] == "ACTIVE" }
            val checklists = records(AiModule.SAFETY, "safety-checklist")
            val checkedCounts = safetyChecklistCounts(checklists)
            val unchecked = checkedCounts?.sumOf { it.second.toLong() }
            val checklistSummary = if (unchecked == null) "число пунктов без отметки неизвестно" else "в ${checklists.size} группах памяток ${unchecked} пунктов без отметки"
            if (plans.isNotEmpty() || checklists.isNotEmpty()) add(AiAnswer("[ЛОКАЛЬНАЯ СВОДКА SAFETY] ${plans.size} сохранённых планов, из них ${active} со статусом ACTIVE; ${checklistSummary}. Это состояние локальных записей, не оценка реальной безопасности. Контакты и номера не читались.", (plans + checklists).take(10).map(AiLocalRecord::citation),
                "Подсчитаны только существующие статусы и флаги SAFETY; ничего не изменялось и уведомления не отправлялись.", listOf("Проверить SAFETY"), AiMode.DATA, plans.size < 2 || unchecked == null, "intelligence:safety-status"))
        }
        if (complete(AiModule.COMMUNITY)) {
            val profile = records(AiModule.COMMUNITY, "community").firstOrNull()
            if (profile != null) add(AiAnswer("[ЛОКАЛЬНОЕ СОСТОЯНИЕ COMMUNITY] ${profile.fields["draftCount"]?.toIntOrNull() ?: 0} черновиков в личном профиле; сетевой аккаунт и публикация не предполагаются.", listOf(profile.citation()),
                "Только локальная сводка профиля COMMUNITY; содержимое черновиков в анализ не включалось.", listOf("Открыть COMMUNITY"), AiMode.DATA, true, "intelligence:community-local"))
        }
    }

    private fun String.csv(): List<String> = split(',').map(String::trim).filter(String::isNotEmpty)

    private fun answerKnowledge(query: String, rows: List<AiLocalRecord>, mode: AiMode, contextId: String?): AiAnswer {
        val searchable = AiKnowledgeEvidence.eligible(rows).filter { it.kind == "article" }
        val intent = EncyclopediaQuery(query)
        val ranked = if (contextId != null) {
            val selected = searchable.singleOrNull { it.id == contextId }
                ?: return unsupported(mode, "Выбранная статья недоступна или её запись неоднозначна. Открой её заново в энциклопедии.")
            listOf(selected)
        } else encyclopediaIndex.find(intent, searchable).ifEmpty {
            if (intent.excluded.isEmpty() && intent.species.isEmpty()) IntegratedKnowledgeLookup.search(query, searchable)
            else emptyList()
        }
        if (ranked.isEmpty()) {
            val stale = rows.groupBy { it.id }.values.any { copies ->
                val row = copies.distinct().singleOrNull() ?: return@any false
                row.id.isNotBlank() && row.kind == "article" && row.fields["archived"].let { it == null || it == "false" } &&
                    row.fields["status"] in setOf(KnowledgeSourceStatus.OUTDATED.name, KnowledgeSourceStatus.OUTDATED.label) &&
                    EncyclopediaQuery.keys(row.title).let { title ->
                        title.any { it in intent.species.ifEmpty { intent.stems } } && title.none { it in intent.excluded }
                    }
            }
            return unsupported(mode, if (stale) "Материал устарел. Подтвердить сведения по нему нельзя."
                else "Надёжных сведений по запросу в энциклопедии нет. Уточните название или вид.")
        }
        val facts = ranked.joinToString("\n\n") { row ->
            val status = KnowledgeSourceStatus.entries.firstOrNull { it.label == row.fields["status"] }
                ?.takeUnless { it == KnowledgeSourceStatus.VERIFIED && !AiKnowledgeEvidence.hasVerificationMetadata(row) }
                ?.label ?: "проверка не подтверждена"
            val checked = row.verifiedAt?.takeIf { it in 1L..System.currentTimeMillis() }?.let(::aiDate) ?: "дата проверки не указана"
            val excerpt = sanitizeAiText(row.body, 420)
            val scope = row.fields["evidenceScope"]?.takeIf { it.isNotBlank() }?.let { sanitizeAiText(it, 400) }
                ?: "область проверки не указана"
            val scopeNote = if (contextId != null || !row.fields["evidenceScope"].isNullOrBlank()) "\nПо источникам отмечено: $scope. Другие утверждения требуют отдельной сверки." else ""
            "«${row.title}» — ${row.fields["category"].orEmpty()}. Статус: $status. Дата проверки: $checked.$scopeNote\nМатериал: ${excerpt.ifBlank { "текст статьи пуст" }}\nИсточник в статье: ${row.sourceTitle ?: "не указан"}${row.sourceUrl?.takeIf { ru.dikora.app.data.knowledge.isSafeKnowledgeSource(it) }?.let { " ($it)" }.orEmpty()}"
        }
        val unverified = ranked.any { !AiKnowledgeEvidence.hasVerificationMetadata(it) }
        val law = ranked.any { it.fields["category"] == "Правила охоты и рыбалки" } || listOf("закон", "правил", "лимит", "разрешен", "запрет", "можно ли", "разрешён").any { query.contains(it, true) }
        val medical = listOf("ядов", "отрав", "укус", "травм", "медицин", "гриб").any { query.contains(it, true) }
        val caution = buildList {
            if (unverified) add("У материала(ов) нет достаточных метаданных полной проверки: это не подтверждённый факт.")
            addAll(ranked.mapNotNull(AiKnowledgeEvidence::riskNotice).distinct())
            if (law) add("Это не разрешение на охоту или рыбалку. Для законодательства проверь актуальные официальные правила именно для региона и даты.")
            if (medical) add("Это не медицинская диагностика и не замена специалисту/экстренным службам; не определяй съедобность грибов по этому ответу.")
        }.joinToString(" ")
        val multiple = contextId == null && intent.species.size > 1
        val heading = when {
            contextId != null -> "Выдержка из выбранной статьи"
            multiple -> "В запросе несколько видов. Уточните вид для точного ответа. Найденные материалы"
            else -> "Поиск по статьям энциклопедии"
        }
        return AiAnswer("$heading:\n\n$facts${if (caution.isNotBlank()) "\n\n$caution" else ""}", ranked.map(AiLocalRecord::citation), "Статус и источник взяты из локального каталога. Текст ответа содержит выдержки из статей.", listOf("Открыть статью KNOWLEDGE"), mode, unverified || multiple || law)
    }

    private fun answerJournal(query: String, rows: List<AiLocalRecord>, mode: AiMode, contextId: String?): AiAnswer {
        val outings = rows.filter { it.kind == "outing" && it.id.isNotBlank() }.distinct()
            .groupBy { it.id }.values.mapNotNull { it.singleOrNull() }
        val kind = when {
            listOf("рыбал", "рыб", "удоч", "улов", "поймал", "пойман").any { query.contains(it, true) } -> OutingKind.FISHING
            listOf("охот", "звер", "добыч").any { query.contains(it, true) } -> OutingKind.HUNTING
            else -> null
        }
        val selected = outings.filter { kind == null || it.fields["kind"] == kind.name }.filter { withinRequestedPeriod(it.date, query) }
        val requestedSeasons = listOf("весна" to setOf(3, 4, 5), "лето" to setOf(6, 7, 8), "осень" to setOf(9, 10, 11), "зима" to setOf(12, 1, 2)).filter { (name, _) -> query.contains(name.take(4), true) }
        if (query.contains("сравн", true) && requestedSeasons.size >= 2) {
            val seasonResults = requestedSeasons.take(2).map { (name, months) ->
                val sample = outings.filter { row -> row.date?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() }?.let { it.year == LocalDate.now().year && it.monthValue in months } == true && (kind == null || row.fields["kind"] == kind.name) }
                name to sample
            }
            val detail = seasonResults.joinToString("\n") { (season, sample) -> "• $season текущего года: ${sample.size} сохранённых выезд(ов)." }
            val refs = seasonResults.flatMap { it.second }.take(20).map(AiLocalRecord::citation)
            return AiAnswer("Сравнение периодов по числу записей выездов:\n$detail\nЭто не сравнение улова или успеха. События и количество экземпляров не складывались с количеством выездов.", refs, "Периоды сравниваются по одинаковым месяцам текущего года; фильтр направления: ${kind?.label ?: "все"}.", listOf("Открыть выезды JOURNAL"), mode, seasonResults.sumOf { it.second.size } < 4)
        }
        if (query.contains("сравн", true) && (query.contains("период", true) || query.contains("год", true))) return unsupported(mode, "Для сравнения укажи два явных сезона (например, весну и осень). Пока локальное сравнение считает только число выездов, не качество результата.")
        if (query.contains("част", true) && query.contains("использ", true)) {
            val frequencies = selected.flatMap { it.fields["gear"].orEmpty().split(';', ',', '·').map(String::trim).filter(String::isNotBlank) }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(5)
            if (frequencies.isNotEmpty()) return AiAnswer("В сохранённых исторических снимках GEAR чаще встречаются: ${frequencies.joinToString { "${it.key} — ${it.value}" }}. Это количество упоминаний в снимках, не число фактических применений.", selected.take(8).map(AiLocalRecord::citation), "Использованы исторические снимки снаряжения JOURNAL; число записей: ${selected.size}.", listOf("Открыть выезд"), mode, selected.size < 3)
        }
        val catchIntent = query.contains("сколько", true) &&
            (Regex("\\bрыб(?:а|ы|у|ой|е|ок|ки)?\\b", RegexOption.IGNORE_CASE).containsMatchIn(query) ||
                listOf("улов", "поймал", "пойман").any { query.contains(it, true) })
        if (catchIntent) {
            val selectedOutingIds = selected.filter { it.fields["kind"] == OutingKind.FISHING.name }.mapTo(hashSetOf()) { it.id }
            // Resolve identities before scope/type filtering. ID of the row is the outing, not the event.
            val eventGroups = rows.filter { it.kind == "event" }.distinct().groupBy { it.fields["eventId"].orEmpty() }
            val relevant = eventGroups.values.filter { group -> group.any { it.id in selectedOutingIds && withinRequestedPeriod(it.date, query) } }
            val events = relevant.mapNotNull { group -> group.singleOrNull()?.takeIf {
                !it.fields["eventId"].isNullOrBlank() && it.id in selectedOutingIds &&
                    it.fields["outingId"] == it.id && it.fields["eventType"] == "FISHING_RESULT" && withinRequestedPeriod(it.date, query)
            } }
            val known = events.mapNotNull { row -> row.fields["fishCount"]?.toIntOrNull()?.takeIf { it >= 0 }?.let { row to it } }
            if (known.isEmpty()) return unsupported(mode, "Нет подтверждённых значений количества рыбы за выбранный период. Неизвестный улов не равен нулю.")
            val total = known.sumOf { it.second.toLong() }
            val partial = known.size != events.size || relevant.any { it.size != 1 || it.first().fields["eventId"].isNullOrBlank() || (it.first().fields["eventType"] == "FISHING_RESULT" && it.first().fields["outingId"] != it.first().id) } ||
                selected.any { it.fields["eventsIncomplete"] == "true" }
            return AiAnswer("В ${known.size} подтверждённых событиях JOURNAL указано суммарно $total экземпляр(ов) рыбы. Это сумма записанных значений, не количество выездов и не полный фактический улов.${if (partial) " Часть данных неизвестна или неоднозначна; итог неполный." else ""}", known.take(10).map { it.first.citation() }, "Подсчитаны только неотрицательные целые значения fishCount в событиях FISHING_RESULT выбранных рыболовных выездов и периода.", listOf("Открыть записи JOURNAL"), mode, partial || known.size < 3)
        }
        val countIntent = listOf("сколько", "колич", "число").any { query.contains(it, true) }
        val recentIntent = listOf("послед", "недав", "покажи", "найди").any { query.contains(it, true) }
        if (countIntent) {
            if (selected.isEmpty()) return unsupported(mode, "В JOURNAL нет записей, подходящих под выбранное направление и период.")
            return AiAnswer("В выбранном периоде сохранено ${selected.size} выезд(ов)${kind?.let { " типа «${it.label.lowercase(Locale("ru"))}»" }.orEmpty()}. Количество событий и улова здесь не суммируется.", selected.take(20).map(AiLocalRecord::citation), "Считались записи выездов, не события; фильтр: ${kind?.label ?: "все направления"}, ${periodLabel(query)}.", listOf("Открыть записи JOURNAL"), mode, selected.size < 3)
        }
        val ranked = rank(query, selected.ifEmpty { outings }).take(if (recentIntent) 8 else 5).ifEmpty { (selected + outings).filter { it.id == contextId && it.kind == "outing" }.take(1) }
        if (ranked.isEmpty()) return unsupported(mode, "Не найдено подходящих личных записей JOURNAL.")
        val summary = ranked.joinToString("\n") { "• ${it.title} — ${it.fields["status"].orEmpty()}, ${aiDate(it.date)}; событий: ${it.fields["eventCount"] ?: "неизвестно"}${if (it.fields["eventsIncomplete"] == "true") " (неполные данные)" else ""}${it.fields["photoCount"]?.takeIf { count -> count != "0" }?.let { count -> "; фотособытия: $count" }.orEmpty()}." }
        return AiAnswer("Совпадения в JOURNAL:\n$summary\n\nВывод описывает сохранённые записи, а не распознавание фотографий.", ranked.map(AiLocalRecord::citation), "Показаны записи выездов и количество связанных событий; факты взяты из локальной базы.", listOf("Открыть выезд"), mode, ranked.size < 3)
    }

    private fun answerMap(query: String, rows: List<AiLocalRecord>, mode: AiMode, journalHistoryAllowed: Boolean, contextId: String?): AiAnswer {
        val places = rows.filter { it.kind == "place" && it.id.isNotBlank() }.distinct().groupBy { it.id }.values.mapNotNull { it.singleOrNull() }
        val wantsVisitHistory = listOf("чаще", "часто", "посещ", "давно", "редко", "выезд").any { query.contains(it, true) }
        if (wantsVisitHistory && !journalHistoryAllowed) return unsupported(mode, "Для истории посещений MAP нужна отдельная локальная связь с JOURNAL. Доступ к JOURNAL сейчас выключен; включи его в настройках приватности, если хочешь такой анализ.")
        fun count(row: AiLocalRecord): Int? = if (journalHistoryAllowed) row.fields["visitCount"]?.toIntOrNull()?.takeIf { it >= 0 } else null
        if (wantsVisitHistory && (places.isEmpty() || places.any { count(it) == null })) return unsupported(mode, "История связей MAP с JOURNAL неполна или недоступна. Не считаю неизвестное число посещений нулём и не сравниваю неполные данные.")
        val candidates = when {
            listOf("любим", "избран").any { query.contains(it, true) } -> places.filter { it.fields["favorite"] == "true" }
            listOf("чаще", "часто", "больше посещ").any { query.contains(it, true) } -> places.filter { (count(it) ?: 0) > 0 }.sortedByDescending { count(it) }
            listOf("давно", "редко", "давно не").any { query.contains(it, true) } -> places.filter { count(it) == 0 }
            else -> rank(query, places).ifEmpty { places.filter { it.id == contextId } }
        }.take(10)
        if (candidates.isEmpty()) return unsupported(mode, "В разрешённом каталоге MAP не нашлось совпадений. Координаты не открывались и не передавались.")
        val detail = candidates.joinToString("\n") {
            val favorite = when (it.fields["favorite"]) { "true" -> "да"; "false" -> "нет"; else -> "неизвестно" }
            "• ${it.title} — ${it.fields["category"].orEmpty()}; избранное: $favorite; связанных выездов: ${count(it)?.toString() ?: "неизвестно"}."
        }
        return AiAnswer("Совпадения в сохранённых местах MAP:\n$detail\n\nСчётчик — число найденных связей с существующими выездами JOURNAL, а не доказательство посещения.", candidates.map(AiLocalRecord::citation), "Координаты не включены в контекст ответа. Недоступные счётчики не заменяются нулём.", listOf("Открыть место в MAP"), mode, candidates.size < 2 || candidates.any { count(it) == null })
    }

    private fun answerGear(query: String, rows: List<AiLocalRecord>, mode: AiMode, contextId: String?): AiAnswer {
        val items = rows.filter { it.kind == "item" }
        val kits = rows.filter { it.kind == "kit" }
        val serviceIntent = listOf("обслуж", "сервис").any { query.contains(it, true) }
        if (serviceIntent && items.any { it.fields["maintenanceAvailable"] == "false" }) {
            return AiAnswer("Каталог GEAR прочитан, но журнал обслуживания недоступен; список предметов с просрочкой не вычисляю.", items.take(5).map(AiLocalRecord::citation), "Сбой sidecar-журнала не считается отсутствием обслуживаний.", mode = mode, insufficientData = true)
        }
        val selected = when {
            listOf("комплект", "набор").any { query.contains(it, true) } -> rank(query, kits).ifEmpty { kits }
            listOf("не входят", "без комплект", "отдельно").any { query.contains(it, true) } -> items.filter { it.fields["kitNames"].isNullOrBlank() }
            serviceIntent -> items.filter { it.fields["lastMaintenance"].isNullOrBlank() || (it.fields["lastMaintenance"]?.toLongOrNull() ?: Long.MAX_VALUE) < System.currentTimeMillis() - 365L * 24 * 60 * 60 * 1000 }
            else -> rank(query, items).ifEmpty { items.filter { it.id == contextId } }
        }.take(12)
        if (selected.isEmpty()) return unsupported(mode, "Подходящих предметов или комплектов в локальном GEAR не найдено. Неизвестные предметы не предполагаются.")
        val answer = selected.joinToString("\n") { row ->
            if (row.kind == "kit") "• Комплект «${row.title}»: ${row.body.ifBlank { "в составе пока нет предметов" }}."
            else "• ${row.title} — ${row.fields["direction"]}, ${row.fields["condition"]}; количество: ${row.fields["quantity"]}; комплекты: ${row.fields["kitNames"].orEmpty().ifBlank { "нет" }}; учтённых событий обслуживания: ${row.fields["maintenanceCount"].takeIf { row.fields["maintenanceAvailable"] == "true" } ?: "источник недоступен"}."
        }
        return AiAnswer("Данные GEAR:\n$answer\n\nЭто поиск по фактическому локальному инвентарю. Список — только проект рекомендации; ничего не добавлено и не изменено.", selected.map(AiLocalRecord::citation), "Предметы и состояние из GEAR; обслуживание — только из sidecar-журнала событий обслуживания.", listOf("Открыть предмет или комплект"), mode, selected.size < 3)
    }

    private fun answerPlanner(query: String, rows: List<AiLocalRecord>, mode: AiMode, contextId: String?, gearRows: List<AiLocalRecord>, gearAvailable: Boolean): AiAnswer {
        val plans = rows.filter { it.kind == "plan" && it.id.isNotBlank() }.distinct().groupBy { it.id }.values.mapNotNull { it.singleOrNull() }
        val unfinished = plans.filter { it.fields["status"].orEmpty() !in setOf("COMPLETED", "CANCELLED") }
        val selected = if (listOf("незаверш", "осталось", "подготов", "готовност").any { query.contains(it, true) }) unfinished else rank(query, plans).ifEmpty { plans.filter { it.id == contextId }.ifEmpty { unfinished } }
        if (selected.isEmpty()) return unsupported(mode, "В разрешённом PLANNER нет подходящих планов.")
        val shown = selected.take(10)
        fun uniqueGear(kind: String) = if (gearAvailable) gearRows.filter { it.kind == kind && it.id.isNotBlank() }
            .distinct().groupBy { it.id }.mapNotNull { (id, entries) -> entries.singleOrNull()?.let { id to it } }.toMap() else emptyMap()
        val kitRecords = uniqueGear("kit")
        val gearItems = uniqueGear("item")
        var incompleteGear = false
        val detail = shown.joinToString("\n") { plan ->
            val kitIds = plan.fields["kitIds"].orEmpty().split(',').filter(String::isNotBlank)
            val kitNames = kitIds.mapNotNull { kitRecords[it]?.title }
            val itemIds = kitIds.flatMap { kitRecords[it]?.fields?.get("itemIds").orEmpty().split(',').filter(String::isNotBlank) }.toSet() +
                plan.fields["gearSelectedIds"].orEmpty().split(',').filter(String::isNotBlank)
            val checked = plan.fields["gearCheckedIds"].orEmpty().split(',').filter(String::isNotBlank).toSet()
            val packed = plan.fields["gearPackedIds"].orEmpty().split(',').filter(String::isNotBlank).toSet()
            val available = itemIds.mapNotNull(gearItems::get).filter { (it.fields["quantity"]?.toIntOrNull() ?: 0) > 0 }
            val missing = itemIds.size - available.size
            val repair = available.count { it.fields["condition"] == "REPAIR" }
            val gearStatus = when {
                !gearAvailable -> { incompleteGear = true; "GEAR не загружен: доступ к модулю выключен или данные недоступны" }
                plan.fields["gearPreparationAvailable"] != "true" -> { incompleteGear = true; "sidecar-отметки подготовки PLANNER недоступны; счёт не рассчитан" }
                kitIds.any { kitRecords[it]?.fields?.containsKey("itemIds") != true } -> { incompleteGear = true; "состав комплектов не подтверждён; счёт не рассчитан" }
                itemIds.isEmpty() -> "предметы для подготовки не выбраны"
                else -> {
                    if (missing > 0 || repair > 0) incompleteGear = true
                    "проверено ${available.count { it.id in checked }}/${itemIds.size}, упаковано ${available.count { it.id in packed }}/${itemIds.size}; недоступных позиций: $missing; требуют ремонта: $repair"
                }
            }
            val checklist = confirmedChecklistCounts(plan)?.let { (total, pending) -> "${total-pending}/$total отмечено, $pending осталось" } ?: "состояние неизвестно"
            "• ${plan.title} — ${plan.fields["status"]}; дата: ${aiDate(plan.date)}; чек-лист: $checklist; комплекты: ${kitNames.joinToString().ifBlank { "не выбраны или недоступны" }}; $gearStatus."
        }
        return AiAnswer("Сводка PLANNER:\n$detail\n\nЯ только прочитал сохранённые планы и флаги. Создание или изменение задач требует отдельного действия пользователя.", shown.map(AiLocalRecord::citation), "Сверены статус плана, сохранённые пункты и sidecar-отметки подготовки. Отмеченность GEAR не подменяет фактическую проверку предмета.", listOf("Открыть план"), mode, incompleteGear || shown.size < 2 || shown.any { confirmedChecklistCounts(it) == null })
    }

    private fun confirmedChecklistCounts(plan: AiLocalRecord): Pair<Int, Int>? {
        val total = plan.fields["taskCount"]?.toIntOrNull()?.takeIf { it >= 0 } ?: return null
        val pending = plan.fields["pendingTasks"]?.toIntOrNull()?.takeIf { it in 0..total } ?: return null
        return total to pending
    }

    private fun answerWeather(query: String, rows: List<AiLocalRecord>, mode: AiMode, contextId: String?): AiAnswer {
        val records = rank(query, rows.filter { it.kind == "observation" }).ifEmpty { rows.filter { it.kind == "observation" && (it.id == contextId || contextId == null) }.sortedByDescending { it.date }.take(5) }.take(10)
        if (records.isEmpty()) return unsupported(mode, "Сохранённых погодных наблюдений нет. Прогнозный источник не настроен.")
        val answer = records.joinToString("\n") { row -> "• ${row.title} — ${aiDate(row.date)}; ${row.body.ifBlank { "параметры не заполнены" }}. Вид: ${if (row.fields["kind"] == "OUTING_ACTUAL") "введено как данные выезда" else "ручное наблюдение"}." }
        return AiAnswer("Сохранённые WEATHER-наблюдения (не прогноз):\n$answer\n\nПоля, оставленные пустыми, не считаются нулём.", records.map(AiLocalRecord::citation), "Только записи пользователя; внешние погодные сервисы не опрашивались.", listOf("Открыть WEATHER"), mode, records.size < 3)
    }

    private fun safetyChecklistCounts(rows: List<AiLocalRecord>): List<Pair<AiLocalRecord, Int>>? {
        if (rows.isEmpty() || rows.any { it.id.isBlank() } || rows.map { it.id }.toSet().size != rows.size) return null
        return rows.map { row ->
            val count = row.fields["count"]?.toIntOrNull() ?: return null
            val unchecked = row.fields["unchecked"]?.toIntOrNull() ?: return null
            if (count < 0 || unchecked !in 0..count) return null
            row to unchecked
        }
    }

    private fun answerSafety(query: String, rows: List<AiLocalRecord>, mode: AiMode): AiAnswer {
        val hazardTokens = query.lowercase(Locale.ROOT).replace('ё', 'е').split(Regex("[^\\p{L}\\p{N}]+"))
        val hasHazard = hazardTokens.any { word -> word == "чс" || listOf("опас", "сроч", "жизн", "травм", "потерял", "заблуд", "угроз").any(word::startsWith) } ||
            query.contains("не могу", ignoreCase = true)
        if (hasHazard) {
            return AiAnswer("Если есть непосредственная угроза жизни или здоровью, обратись в местные экстренные службы сейчас. Локальный помощник не вызывает помощь, не отправляет сообщения и не заменяет специалиста.", emptyList(), "Это ограничение безопасности приложения, не медицинская инструкция.", listOf("Открыть локальный SAFETY"), mode, true)
        }
        val plans = rows.filter { it.kind == "safety-plan" }
        val checklist = rows.filter { it.kind == "safety-checklist" }
        if (plans.isEmpty() && checklist.isEmpty()) return unsupported(mode, "В доступном SAFETY-контексте планов нет. Контактные данные и личные адреса помощник не загружает.")
        val planText = plans.take(5).joinToString("\n") { "• ${it.title}: ${it.fields["status"]}; контрольное время ${if (it.fields["hasReturnTime"] == "true") "задано" else "не задано"}. Контактные данные не читались." }
        val counts = safetyChecklistCounts(checklist)
        val listText = counts?.joinToString("\n") { (row, unchecked) -> "• ${row.title}: не отмечено $unchecked из ${row.fields["count"]}." }
            ?: "Состояние чек-листов неизвестно или содержит противоречия."
        return AiAnswer("Локальная проверка SAFETY:\n$planText\n$listText\n\nПомощник ничего не отмечал, не менял контрольное время, не читал телефонные номера и не уведомлял контакты.", plans.map(AiLocalRecord::citation) + checklist.map(AiLocalRecord::citation), "Использованы статусы планов и галочки локальных памяток; имена и номера контактов исключены.", listOf("Открыть SAFETY"), mode, plans.size < 2 || counts == null)
    }

    private fun answerCommunity(rows: List<AiLocalRecord>, mode: AiMode): AiAnswer = rows.firstOrNull()?.let {
        AiAnswer("${it.body} Сетевые функции COMMUNITY не подключены.", listOf(it.citation()), "Прочитана только локальная сводка; текст черновиков не включался.", listOf("Открыть COMMUNITY"), mode, true)
    } ?: unsupported(mode, "Локальные данные COMMUNITY недоступны.")

    fun requestedModule(question: String, mode: AiMode, launch: AiLaunchContext, previousUserTurns: List<String> = emptyList()): AiModule? =
        AiTopicRouting.resolve(question, mode, launch, previousUserTurns).module

    private fun answerFishingPreparation(query: String, context: AiContextRead, mode: AiMode): AiAnswer {
        val gearRows = context.records.filter { it.module == AiModule.GEAR }
        val knowledgeRows = AiKnowledgeEvidence.eligible(context.records.filter { it.module == AiModule.KNOWLEDGE })
        val gearAllowed = AiModule.GEAR in context.usedModules && context.isPersonalDataEnabled
        val citations = mutableListOf<AiSource>()

        val personalGearSection = if (gearAllowed) {
            val items = gearRows.filter { it.kind == "item" }
            val kits = gearRows.filter { it.kind == "kit" }
            val fishingTerms = listOf("рыб", "удилищ", "спиннинг", "катуш", "леск", "блесн", "приманк", "крючок", "поплавок", "сапог", "подсачек", "эхолот", "снаст")
            val matchingItems = items.filter { item ->
                item.fields["direction"] == "FISHING" || fishingTerms.any { item.title.contains(it, true) || item.body.contains(it, true) }
            }
            val matchingKits = kits.filter { kit ->
                fishingTerms.any { kit.title.contains(it, true) || kit.body.contains(it, true) }
            }
            citations += matchingItems.take(5).map(AiLocalRecord::citation)
            citations += matchingKits.take(3).map(AiLocalRecord::citation)

            buildString {
                append("Личное снаряжение из каталога GEAR:\n")
                if (matchingKits.isNotEmpty()) {
                    append("• Комплекты: ").append(matchingKits.joinToString { it.title }).append("\n")
                }
                if (matchingItems.isNotEmpty()) {
                    append("• Предметы: ").append(matchingItems.take(8).joinToString { it.title })
                    if (matchingItems.size > 8) append(" (и ещё ${matchingItems.size - 8})")
                    append("\n")
                }
                if (matchingKits.isEmpty() && matchingItems.isEmpty()) {
                    append("• В твоём каталоге GEAR пока нет снастей или комплектов с направлением «Рыбалка».\n")
                }
            }
        } else {
            val reason = if (!context.isPersonalDataEnabled) {
                "Анализ личных данных отключён в настройках приватности (главный переключатель выключен)."
            } else {
                "Доступ к модулю GEAR выключен в настройках приватности."
            }
            "Личное снаряжение GEAR не проверялось: $reason Чтобы помощник мог сверить твои реальные снасти и комплекты, разреши доступ в настройках приватности.\n"
        }

        val relevantArticles = knowledgeRows.filter { article ->
            article.id in setOf("gear-day-pack", "gear-layering", "safety-cold-water", "rules-fishing-official-check", "guide-first-outing", "fish-perch-eu", "fish-pike", "fish-zander") ||
                listOf("рюкзак", "одежд", "рыбал", "безопасн", "вод").any { article.title.contains(it, true) }
        }.distinctBy { it.id }.take(5)
        citations += relevantArticles.map(AiLocalRecord::citation)

        val knowledgeSection = buildString {
            append("\nОбщий ориентир для сборов (локальный шаблон, не проверка готовности):\n")
            append("• Проверь снаряжение, питьевую воду, одежду по погоде, средства связи и освещения.\n")
            append("• Перед выездом проверь официальные правила рыболовства для конкретного региона России и даты.\n")
            if (relevantArticles.isEmpty()) append("Подходящих статей KNOWLEDGE в доступном каталоге нет.\n")
            else {
                append("Найденные материалы KNOWLEDGE (выдержки, не подтверждение содержания):\n")
                relevantArticles.forEach { row ->
                    append("• «${row.title}»: ${sanitizeAiText(row.body, 240)}. Статус: ${row.fields["status"].orEmpty().ifBlank { "неизвестен" }}.\n")
                    AiKnowledgeEvidence.riskNotice(row)?.let { append(it).append('\n') }
                }
                if (relevantArticles.any { !AiKnowledgeEvidence.hasVerificationMetadata(it) }) append("Не все материалы имеют метаданные полной проверки.\n")
            }
        }

        val actions = buildList {
            add("Открыть справочник KNOWLEDGE")
            if (gearAllowed) add("Открыть каталог GEAR")
            else add("Открыть настройки приватности")
        }

        val actionDraft = if (query.contains("собери", true) || query.contains("комплект", true) || query.contains("чеклист", true) || query.contains("список", true)) {
            AiActionDraft.Checklist(
                title = "Чеклист сборов на рыбалку",
                category = "Рыбалка",
                items = listOf(
                    "Удилище и катушка со свежим шнуром",
                    "Коробка с приманками (воблеры, блесны, джиг)",
                    "Поводки металлические и флюорокарбон",
                    "Аптечка, нож, мультитул, налобный фонарь",
                    "Непродуваемая мембранная куртка",
                    "Питьевая вода и термос"
                )
            )
        } else null

        val text = personalGearSection + knowledgeSection +
            "\n\nОтвет сформирован детерминированным локальным движком по локальным записям и справочнику. Это не генеративная нейросеть; данные не передаются в сеть."

        return AiAnswer(
            text = text,
            sources = citations.distinctBy { it.module to it.id }.take(10),
            evidenceSummary = "Локальный шаблон DALVETER; найдено статей KNOWLEDGE: ${relevantArticles.size}. ${if (gearAllowed) "Доступ к GEAR разрешён." else "GEAR не проверялся."}",
            nextActions = actions,
            mode = mode,
            insufficientData = !gearAllowed || relevantArticles.isEmpty() || relevantArticles.any { !AiKnowledgeEvidence.hasVerificationMetadata(it) },
            actionDraft = actionDraft
        )
    }

    private fun rank(query: String, records: List<AiLocalRecord>): List<AiLocalRecord> {
        val tokens = normalize(query).split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= 3 }.distinct()
        if (tokens.isEmpty()) return emptyList()
        val scored = mutableListOf<Pair<Int, AiLocalRecord>>()
        for (row in AiKnowledgeEvidence.eligible(records)) {
            val title = normalize(row.title)
            val text = normalize("${row.title} ${row.body} ${AiKnowledgeEvidence.topicalMetadata(row).values.joinToString(" ")}")
            var score = 0
            for (token in tokens) {
                if (title.contains(token)) {
                    score += 4
                } else if (text.contains(token)) {
                    score += 1
                }
            }
            if (score > 0) {
                scored.add(Pair(score, row))
            }
        }
        scored.sortWith(compareByDescending<Pair<Int, AiLocalRecord>> { it.first }.thenByDescending { it.second.date ?: 0L })
        return scored.map { it.second }
    }

    private fun withinRequestedPeriod(date: Long?, query: String): Boolean {
        if (date == null) return false
        val local = Instant.ofEpochMilli(date).atZone(ZoneId.systemDefault()).toLocalDate()
        val now = LocalDate.now()
        return when {
            query.contains("осен", true) -> local.monthValue in 9..11 && local.year == now.year
            query.contains("зим", true) -> local.monthValue in listOf(12, 1, 2) && (if (now.monthValue == 12) local.year == now.year else local.year == now.year || (local.monthValue == 12 && local.year == now.year - 1))
            query.contains("весн", true) -> local.monthValue in 3..5 && local.year == now.year
            query.contains("лет", true) -> local.monthValue in 6..8 && local.year == now.year
            query.contains("этот год", true) || query.contains("в этом году", true) -> local.year == now.year
            else -> true
        }
    }

    private fun periodLabel(query: String): String = listOf("осенний период текущего года", "зимний период", "весенний период текущего года", "летний период текущего года", "весь доступный период").firstOrNull { label ->
        when { label.startsWith("осен") -> query.contains("осен", true); label.startsWith("зим") -> query.contains("зим", true); label.startsWith("весен") -> query.contains("весн", true); label.startsWith("лет") -> query.contains("лет", true); else -> false }
    } ?: "весь доступный период"

    private fun normalize(value: String): String = value.lowercase(Locale.ROOT).replace('ё', 'е')
    private fun unsupported(mode: AiMode, message: String, context: AiContextRead? = null, nextActions: List<String> = emptyList()) =
        AiAnswer(message, emptyList(), context?.warnings?.joinToString("; ").orEmpty(), nextActions = nextActions, mode = mode, insufficientData = true)
}
