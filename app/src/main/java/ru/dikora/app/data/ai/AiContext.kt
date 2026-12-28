package ru.dikora.app.data.ai

import ru.dikora.app.data.LocalPlaceRepository
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.PlaceVisitLoadResult
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearMaintenanceLoadResult
import ru.dikora.app.data.gear.GearMaintenanceStore
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.core.reviewOfflineRecords
import ru.dikora.app.data.journal.JournalGearListResult
import ru.dikora.app.data.journal.JournalGearRepository
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.data.journal.unambiguousJournalOutings
import ru.dikora.app.data.journal.selectJournalEvents
import ru.dikora.app.data.journal.OutingKind
import ru.dikora.app.data.journal.JournalEventType
import ru.dikora.app.data.journal.OutingStatus
import ru.dikora.app.data.knowledge.KnowledgeLoadResult
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.materialType
import ru.dikora.app.data.knowledge.scopeSummary
import ru.dikora.app.data.planner.PlannerGearPreparationLoadResult
import ru.dikora.app.data.planner.PlannerGearPreparationStore
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.reviewChecklist
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.PlannerTripLinkType
import ru.dikora.app.data.planner.PlannerTripLinksLoadResult
import ru.dikora.app.data.planner.PlannerTripLinksStore
import ru.dikora.app.data.safety.SafetyLoadResult
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.weather.WeatherLoadResult
import ru.dikora.app.data.weather.WeatherObservationKind
import ru.dikora.app.data.weather.WeatherRepository
import ru.dikora.app.data.community.CommunityLoadResult
import ru.dikora.app.data.community.CommunityRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Domain events are evidence only for their compatible outing kind. */
internal fun isAiJournalEventCompatible(kind: OutingKind?, type: JournalEventType): Boolean =
    ru.dikora.app.data.journal.isJournalEventCompatible(kind, type)

data class AiLocalRecord(
    val module: AiModule,
    val id: String,
    val title: String,
    val body: String,
    val kind: String = if (module == AiModule.KNOWLEDGE) "article" else "record",
    val date: Long? = null,
    val fields: Map<String, String> = emptyMap(),
    val verifiedAt: Long? = null,
    val sourceTitle: String? = null,
    val sourceUrl: String? = null
) {
    fun citation(): AiSource = AiSource(module, id, sanitizeAiText(title, 120), listOf(module.label, kind, fields["status"].orEmpty()).filter(String::isNotBlank).joinToString(" · "))
}

data class AiContextRead(
    val records: List<AiLocalRecord>,
    val warnings: List<String>,
    val usedModules: Set<AiModule>,
    val isPersonalDataEnabled: Boolean = false
)

/** On-demand, permission-gated adapter over existing repositories; it never writes module data. */
class AiContextGateway(
    private val journal: JournalRepository,
    private val placeRepository: ru.dikora.app.data.PlaceRepository,
    private val placeVisits: PlaceVisitStore,
    private val gear: GearRepository,
    private val gearMaintenance: GearMaintenanceStore,
    private val journalGear: JournalGearRepository,
    private val planner: PlannerRepository,
    private val plannerGearPreparation: PlannerGearPreparationStore,
    private val plannerTripLinks: PlannerTripLinksStore,
    private val knowledge: KnowledgeRepository,
    private val weather: WeatherRepository,
    private val safety: SafetyRepository,
    private val community: CommunityRepository
) {
    internal suspend fun publicTaxon(name: String): String? =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val result = knowledge.loadPublicCatalog() as? KnowledgeLoadResult.Success ?: return@withContext null
            val entries = ru.dikora.app.data.knowledge.unambiguousKnowledgeEntries(result.entries)
            val a = entries.map { it.article }.singleOrNull {
                !it.isArchived && it.sourceStatus in setOf(KnowledgeSourceStatus.PARTIALLY_VERIFIED, KnowledgeSourceStatus.VERIFIED) &&
                    (taxonKey(it.title) == name || taxonKey(it.scientificName.orEmpty()) == name)
            } ?: return@withContext null
            val scientific = a.scientificName?.takeIf { it.isNotBlank() } ?: return@withContext null
            val evidence = a.evidence.firstOrNull {
                it.kind == ru.dikora.app.data.knowledge.KnowledgeEvidenceKind.TAXONOMY &&
                    it.sourceUrl.startsWith("https://")
            } ?: return@withContext null
            "${a.title} — $scientific\nПодтверждено только название.\nИсточник · ${evidence.sourceUrl}"
        }

    fun createActionEngine(): AiActionEngine = AiActionEngine(
        gearRepository = gear,
        plannerRepository = planner,
        placeRepository = placeRepository,
        journalRepository = journal
    )

    suspend fun read(preferences: AiPreferences, launch: AiLaunchContext, requested: AiModule?, analyzeAll: Boolean = false, relatedModules: Set<AiModule> = emptySet()): AiContextRead {
        val records = mutableListOf<AiLocalRecord>()
        val warnings = mutableListOf<String>()
        val successfullyRead = mutableSetOf<AiModule>()

        suspend fun loadKnowledgeCatalog() {
            try {
                // AI consumes public article content only; never open the encyclopedia's private reading records.
                when (val result = knowledge.loadPublicCatalog()) {
                    is KnowledgeLoadResult.Failure -> warnings += "${AiModule.KNOWLEDGE.label}: ${result.message}"
                    is KnowledgeLoadResult.Success -> {
                        val uniqueEntries = ru.dikora.app.data.knowledge.unambiguousKnowledgeEntries(result.entries)
                        if (uniqueEntries.size != result.entries.size) warnings += "KNOWLEDGE: неоднозначные записи исключены из контекста."
                        result.catalogWarning?.let { warnings += "KNOWLEDGE: $it" }
                        uniqueEntries.forEach { entry ->
                            val article = entry.article
                            if (article.isArchived || article.sourceStatus == KnowledgeSourceStatus.WITHDRAWN) return@forEach
                            records += AiLocalRecord(
                                AiModule.KNOWLEDGE, article.id, article.title,
                                listOf(article.category.label, article.scientificName.orEmpty(), article.summary, article.body.take(6_000), article.regionalNotes, article.seasonalNotes,
                                    article.subjects.joinToString()
                                ).filter(String::isNotBlank).joinToString(" · "),
                                "article", article.verifiedAt,
                                mapOf("evidenceScope" to article.scopeSummary(), "status" to article.sourceStatus.label, "archived" to article.isArchived.toString(), "category" to article.category.label, "materialType" to article.category.materialType().label, "source" to article.sourceTitle, "sourceUrl" to article.sourceUrl.orEmpty(), "regional" to article.regionalNotes, "seasonal" to article.seasonalNotes,
                                    "scientificName" to article.scientificName.orEmpty(), "regions" to article.regions.joinToString { it.label }, "subjects" to article.subjects.joinToString()),
                                article.verifiedAt, article.sourceTitle, article.sourceUrl
                            )
                        }
                        successfullyRead += AiModule.KNOWLEDGE
                    }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                warnings += "${AiModule.KNOWLEDGE.label}: ${error.message ?: "не удалось прочитать справочник"}"
            }
        }

        if (!preferences.usePersonalData) {
            loadKnowledgeCatalog()
            return AiContextRead(boundedContext(records, launch, requested, warnings), warnings, successfullyRead, isPersonalDataEnabled = false)
        }
        val allowed = preferences.allowedPersonalModules()
        val target = requested ?: if (analyzeAll) null else launch.module
        val candidateModules = when {
            analyzeAll -> setOf(AiModule.JOURNAL, AiModule.MAP, AiModule.GEAR, AiModule.PLANNER, AiModule.KNOWLEDGE, AiModule.WEATHER, AiModule.SAFETY, AiModule.COMMUNITY)
            target != null -> setOf(target) + relatedModules + setOf(AiModule.KNOWLEDGE)
            else -> setOf(AiModule.KNOWLEDGE, AiModule.GEAR, AiModule.PLANNER)
        }
        val modules = candidateModules.intersect(allowed + setOf(AiModule.KNOWLEDGE))
        suspend fun guarded(module: AiModule, block: suspend () -> Unit) {
            if (module !in modules) return
            try { block(); successfullyRead += module } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (error: Exception) { warnings += "${module.label}: ${error.message ?: "не удалось прочитать локальные данные"}" }
        }

        var outingRows = emptyList<ru.dikora.app.data.journal.OutingEntity>()
        guarded(AiModule.JOURNAL) {
            val snapshot = journal.loadReadSnapshot()
            val rawOutings = snapshot.outings
            outingRows = unambiguousJournalOutings(rawOutings)
            val selection = selectJournalEvents(snapshot.events, outingRows.mapTo(hashSetOf()) { it.id })
            val outingKinds = outingRows.associate { it.id to it.kind }
            val events = selection.events.filter { isAiJournalEventCompatible(outingKinds[it.outingId], it.type) }
            if (events.size != selection.events.size) {
                warnings += "JOURNAL: исключены события, не соответствующие типу выезда."
            }
            if (selection.ambiguousIds.isNotEmpty() || rawOutings.distinct().size != outingRows.size) {
                warnings += "JOURNAL: неоднозначные записи исключены из контекста."
            }
            val eventRows = events.groupBy { it.outingId }
            val incompleteEventOutings = selection.affectedOutingIds + selection.events.filterNot { isAiJournalEventCompatible(outingKinds[it.outingId], it.type) }.map { it.outingId }
            val gearHistory = when (val result = journalGear.loadAll()) {
                is JournalGearListResult.Success -> result.records
                is JournalGearListResult.Failure -> { warnings += "${AiModule.JOURNAL.label}: ${result.message}"; emptyMap() }
            }
            outingRows.forEach { outing ->
                val related = eventRows[outing.id].orEmpty()
                val historicGear = gearHistory[outing.id]
                val eventText = related.joinToString("; ") { event ->
                    listOfNotNull(event.type.label, event.title, event.fishSpecies, event.animalSpecies, event.huntOutcome?.label, event.comment, event.lure, event.tackle).joinToString(" · ")
                }
                val gearText = listOfNotNull(historicGear?.kit?.name, historicGear?.kit?.items?.joinToString { it.name }, historicGear?.items?.joinToString { it.name }).joinToString("; ")
                records += AiLocalRecord(AiModule.JOURNAL, outing.id, outing.title, listOfNotNull(outing.kind.label, outing.status.label, outing.note, outing.finalComment, eventText, gearText).joinToString(" · "), "outing", outing.startedAt,
                    mapOf("kind" to outing.kind.name, "status" to outing.status.name, "eventsIncomplete" to (outing.id in incompleteEventOutings).toString(), "eventCount" to related.size.toString(), "photoCount" to "${related.count { it.type == ru.dikora.app.data.journal.JournalEventType.PHOTO }}", "gear" to gearText,
                        "actualGearItemIds" to historicGear?.items.orEmpty().map { it.id }.plus(historicGear?.kit?.items.orEmpty().map { it.id }).distinct().joinToString(","),
                        "actualGearKitId" to historicGear?.kit?.id.orEmpty(), "completedAt" to (outing.completedAt?.toString() ?: "")))
            }
            events.forEach { event ->
                records += AiLocalRecord(AiModule.JOURNAL, event.outingId, event.title.ifBlank { event.type.label }, listOfNotNull(event.type.label, event.comment, event.fishSpecies, event.animalSpecies, event.huntOutcome?.label, event.lure, event.tackle).joinToString(" · "), "event", event.occurredAt,
                    mapOf("eventId" to event.id, "outingId" to event.outingId, "eventType" to event.type.name, "fishCount" to (event.fishCount?.toString() ?: ""), "fishSpecies" to event.fishSpecies.orEmpty(), "animalSpecies" to event.animalSpecies.orEmpty()))
            }
        }
        guarded(AiModule.MAP) {
            val rawPlaces = when (val result = placeRepository.loadPlaces()) { is PlaceLoadResult.Success -> result.places; is PlaceLoadResult.Failure -> error(result.message) }
            val placeReview = reviewOfflineRecords(rawPlaces) { it.id }
            val places = placeReview.records
            if (placeReview.hasIssues) warnings += "MAP: неоднозначные места исключены из контекста."
            // Do not read JOURNAL-linked sidecar data without the authorized, successfully read source.
            var linksLoaded = AiModule.JOURNAL in successfullyRead && warnings.none { it.startsWith("${AiModule.JOURNAL.label}:") }
            val links = if (!linksLoaded) emptyList() else when (val result = placeVisits.load()) {
                is PlaceVisitLoadResult.Success -> result.links
                is PlaceVisitLoadResult.Failure -> { linksLoaded = false; warnings += "${AiModule.MAP.label}: ${result.message}"; emptyList() }
            }
            val linksByOuting = links.groupBy { it.outingId }
            val visits = outingRows.associate { outing -> outing.id to placeVisits.effectivePlaceId(linksByOuting[outing.id].orEmpty(), outing.id, outing.updatedAt) }
            val outingById = outingRows.associateBy { it.id }
            val matchedByPlace = outingRows.groupBy { visits[it.id] }
            val rawLinksByPlace = links.filter { link ->
                link.outingId !in outingById || visits[link.outingId] == link.placeId
            }.groupBy { it.placeId }
            places.forEach { place ->
                val matched = matchedByPlace[place.id].orEmpty()
                val rawLinkIds = rawLinksByPlace[place.id].orEmpty().map { it.outingId }.distinct()
                records += AiLocalRecord(AiModule.MAP, place.id, place.name, listOf(place.category.label, place.description, if (place.latitude != null && place.longitude != null) "координаты сохранены" else "без сохранённых координат").joinToString(" · "), "place", place.createdAt,
                    mapOf("category" to place.category.name, "favorite" to place.isFavorite.toString(), "visitCount" to if (AiModule.JOURNAL in modules && linksLoaded) matched.size.toString() else "", "linkedOutingIds" to if (linksLoaded) matched.map { it.id }.distinct().joinToString(",") else "", "rawLinkedOutingIds" to if (linksLoaded) rawLinkIds.joinToString(",") else "", "lastVisit" to (matched.maxOfOrNull { it.startedAt }?.toString() ?: ""), "outingKinds" to matched.joinToString { it.kind.label }))
            }
            if (linksLoaded) records.indices.forEach { index ->
                val row = records[index]
                if (row.module == AiModule.JOURNAL && row.kind == "outing") {
                    val linkedPlaceId = visits[row.id].orEmpty()
                    if (linkedPlaceId.isNotBlank()) records[index] = row.copy(fields = row.fields + ("mapPlaceId" to linkedPlaceId))
                }
            }
        }
        guarded(AiModule.GEAR) {
            val snapshot = when (val loaded = gear.load()) { is GearLoadResult.Success -> loaded.snapshot; is GearLoadResult.Failure -> error(loaded.message) }
            val itemReview = reviewOfflineRecords(snapshot.items) { it.id }
            val kitReview = reviewOfflineRecords(snapshot.kits) { it.id }
            if (itemReview.hasIssues || kitReview.hasIssues) warnings += "GEAR: неоднозначные записи исключены из контекста."
            val itemById = itemReview.records.associateBy { it.id }
            val kitsByItem = kitReview.records.flatMap { kit -> kit.itemIds.distinct().map { it to kit.name } }.groupBy({ it.first }, { it.second })
            var maintenanceLoaded = true
            val maintenance = when (val loaded = gearMaintenance.load()) {
                is GearMaintenanceLoadResult.Success -> loaded.entries
                is GearMaintenanceLoadResult.Failure -> { maintenanceLoaded = false; warnings += "${AiModule.GEAR.label}: ${loaded.message}"; emptyList() }
            }
            val maintenanceReview = reviewOfflineRecords(maintenance) { it.id }
            if (maintenanceReview.hasIssues) {
                maintenanceLoaded = false
                warnings += "GEAR: неоднозначная история обслуживания."
            }
            val serviceByItem = maintenanceReview.records.groupBy { it.gearItemId }
            itemReview.records.forEach { item ->
                val service = serviceByItem[item.id].orEmpty()
                records += AiLocalRecord(AiModule.GEAR, item.id, item.name, listOf(item.category.label, item.direction.label, item.condition.label, item.brand, item.model, item.description, item.notes, kitsByItem[item.id]?.joinToString()).filterNotNull().joinToString(" · "), "item", item.updatedAt,
                    mapOf("direction" to item.direction.name, "condition" to item.condition.name, "quantity" to item.quantity.toString(), "kitNames" to kitsByItem[item.id].orEmpty().joinToString(), "maintenanceAvailable" to maintenanceLoaded.toString(), "lastMaintenance" to if (maintenanceLoaded) service.maxOfOrNull { it.performedAt }?.toString().orEmpty() else "", "maintenanceCount" to if (maintenanceLoaded) service.size.toString() else ""))
            }
            if (kitReview.records.any { kit -> kit.itemIds.any { it !in itemById } }) {
                warnings += "GEAR: в комплектах есть недоступные предметы."
            }
            kitReview.records.forEach { kit ->
                val memberIds = kit.itemIds.distinct()
                records += AiLocalRecord(AiModule.GEAR, kit.id, kit.name, memberIds.mapNotNull { itemById[it]?.name }.joinToString("; "), "kit", fields = mapOf("itemIds" to memberIds.joinToString(), "builtIn" to kit.isBuiltIn.toString()))
            }
        }
        guarded(AiModule.PLANNER) {
            val plans = when (val result = planner.load()) { is PlannerLoadResult.Success -> result.plans; is PlannerLoadResult.Failure -> error(result.message) }
            var prepLoaded = true
            val prep = when (val result = plannerGearPreparation.load()) {
                is PlannerGearPreparationLoadResult.Success -> result.states
                is PlannerGearPreparationLoadResult.Failure -> { prepLoaded = false; warnings += "${AiModule.PLANNER.label}: ${result.message}"; emptyMap() }
            }
            val tripLinks = when (val result = plannerTripLinks.load()) {
                is PlannerTripLinksLoadResult.Success -> result.links
                is PlannerTripLinksLoadResult.Failure -> { warnings += "${AiModule.PLANNER.label}: ${result.message}"; emptyList() }
            }
            val planReview = reviewOfflineRecords(plans) { it.id }
            if (planReview.hasIssues) warnings += "PLANNER: неоднозначные планы исключены из контекста."
            val prepByPlan = prep.entries.groupBy { it.key.planId }
            val linksByPlan = tripLinks.groupBy { it.planId }
            planReview.records.forEach { plan ->
                val checklist = reviewChecklist(plan.checklist, "", false)
                val checklistKnown = checklist.invalidCount == 0
                if (!checklistKnown) warnings += "PLANNER: неоднозначные пункты чек-листа исключены."
                val pendingTasks = checklist.valid.count { !it.isCompleted }
                val checklistText = checklist.valid.joinToString("; ") { "${it.title} (${if (it.isCompleted) "готово" else "не отмечено"})" }
                val gearMarks = prepByPlan[plan.id].orEmpty().associate { it.key to it.value }
                val planLinks = linksByPlan[plan.id].orEmpty()
                records += AiLocalRecord(AiModule.PLANNER, plan.id, plan.title, listOf(plan.type.label, plan.status.label, plan.notes, plan.goals, checklistText, plan.gearKitIds.joinToString()).filterNotNull().joinToString(" · "), "plan", plan.startsAt,
                    mapOf("status" to plan.status.name, "type" to plan.type.name, "placeId" to plan.placeId.orEmpty(), "pendingTasks" to if (checklistKnown) pendingTasks.toString() else "", "taskCount" to if (checklistKnown) checklist.valid.size.toString() else "", "kitIds" to plan.gearKitIds.joinToString(","), "linkedOutingIds" to plan.linkedOutingIds.joinToString(","),
                        "safetyPlanIds" to planLinks.filter { it.type == PlannerTripLinkType.SAFETY_PLAN }.map { it.targetId }.joinToString(","),
                        "knowledgeArticleIds" to planLinks.filter { it.type == PlannerTripLinkType.KNOWLEDGE_ARTICLE }.map { it.targetId }.joinToString(","),
                        "gearPreparationAvailable" to prepLoaded.toString(), "gearMarkedCount" to if (prepLoaded) gearMarks.count { it.value.isChecked || it.value.isPacked || it.value.isSelected }.toString() else "", "gearCheckedIds" to if (prepLoaded) gearMarks.filterValues { it.isChecked }.keys.joinToString(",") else "", "gearPackedIds" to if (prepLoaded) gearMarks.filterValues { it.isPacked }.keys.joinToString(",") else "", "gearSelectedIds" to if (prepLoaded) gearMarks.filterValues { it.isSelected }.keys.joinToString(",") else ""))
            }
        }
        // The catalog reader records success only after parsing; a handled failure is not a successful read.
        if (AiModule.KNOWLEDGE in modules) loadKnowledgeCatalog()
        guarded(AiModule.WEATHER) {
            when (val result = weather.load()) {
                is WeatherLoadResult.Failure -> error(result.message)
                is WeatherLoadResult.Success -> {
                    result.observations.forEach { row ->
                        records += AiLocalRecord(AiModule.WEATHER, row.id, row.locationName.ifBlank { "Наблюдение погоды" }, listOf(row.kind.label, row.comment, row.temperatureC?.let { "${it} °C" }, row.windSpeedMps?.let { "ветер ${it} м/с" }, row.precipitationMm?.let { "осадки ${it} мм" }, row.pressureHpa?.let { "давление ${it} hPa" }).filterNotNull().joinToString(" · "), "observation", row.observedAt,
                            mapOf("kind" to row.kind.name, "temperatureC" to (row.temperatureC?.toString() ?: ""), "windMps" to (row.windSpeedMps?.toString() ?: ""), "precipitationMm" to (row.precipitationMm?.toString() ?: ""), "pressureHpa" to (row.pressureHpa?.toString() ?: ""), "humidity" to (row.humidityPercent?.toString() ?: ""), "outingId" to row.outingId.orEmpty(), "mapPlaceId" to row.mapPlaceId.orEmpty()))
                    }
                    val forecasts = forecastContext(result, System.currentTimeMillis())
                    if (forecasts.size != result.forecasts.size) warnings += "WEATHER: неподтверждённые прогнозы исключены из контекста."
                    records += forecasts
                }
            }
        }
        guarded(AiModule.SAFETY) {
            when (val result = safety.load()) {
                is SafetyLoadResult.Failure -> error(result.message)
                is SafetyLoadResult.Success -> {
                    val plans = result.snapshot.plans.groupBy { it.id }.values.mapNotNull { it.singleOrNull() }.filter { it.id.isNotBlank() }
                    if (plans.size != result.snapshot.plans.size) warnings += "SAFETY: неоднозначные планы исключены из контекста."
                    plans.forEach { plan -> records += AiLocalRecord(AiModule.SAFETY, plan.id, plan.title, listOf(plan.type.label, plan.status.label, if ((plan.returnAt ?: 0L) > 0L) "контрольное время возврата задано" else "контрольное время не задано", "контакт доверия не включён в контекст").joinToString(" · "), "safety-plan", plan.updatedAt, mapOf("status" to plan.status.name, "hasReturnTime" to ((plan.returnAt ?: 0L) > 0L).toString())) }
                    result.snapshot.checklists.forEach { group -> records += AiLocalRecord(AiModule.SAFETY, group.kind.name, group.kind.label, group.items.joinToString("; ") { "${it.title}: ${if (it.checked) "отмечено" else "не отмечено"}" }, "safety-checklist", fields = mapOf("unchecked" to group.items.count { !it.checked }.toString(), "count" to group.items.size.toString())) }
                }
            }
        }
        guarded(AiModule.COMMUNITY) {
            when (val result = community.load()) {
                is CommunityLoadResult.Failure -> error(result.message)
                is CommunityLoadResult.Success -> {
                    val draftCount = result.snapshot.drafts.count { it.status.name != "PUBLISHED" }
                    records += AiLocalRecord(AiModule.COMMUNITY, result.snapshot.profile.id, "Локальный профиль COMMUNITY", "Гостевой профиль; черновиков $draftCount; без сетевой учётной записи.", "community", fields = mapOf("draftCount" to draftCount.toString(), "networkAccount" to "false"))
                }
            }
        }
        val bounded = boundedContext(records, launch, requested, warnings)
        return AiContextRead(bounded, warnings, successfullyRead, isPersonalDataEnabled = true).restrictToPreferences(preferences)
    }
}

internal fun aiDate(time: Long?): String = time?.let { SimpleDateFormat("dd.MM.yyyy", Locale("ru")).format(Date(it)) } ?: "дата не указана"
