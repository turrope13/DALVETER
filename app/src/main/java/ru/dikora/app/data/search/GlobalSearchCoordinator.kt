package ru.dikora.app.data.search

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ru.dikora.app.data.map.RouteStore
import ru.dikora.app.data.map.RouteLibrarySnapshot
import ru.dikora.app.data.map.SavedRoute
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.PlaceRepository
import ru.dikora.app.data.PlaceVisitLoadResult
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.community.CommunityDraft
import ru.dikora.app.data.community.CommunityLoadResult
import ru.dikora.app.data.community.CommunityProfile
import ru.dikora.app.data.community.CommunityRepository
import ru.dikora.app.data.community.CommunityDraftStatus
import ru.dikora.app.data.gear.GearFavoriteStore
import ru.dikora.app.data.gear.GearKit
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.journal.JournalFavoriteStore
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.data.journal.JournalEventEntity
import ru.dikora.app.data.journal.OutingEntity
import ru.dikora.app.data.journal.OutingKind
import ru.dikora.app.data.knowledge.KnowledgeLoadResult
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import ru.dikora.app.data.knowledge.KnowledgeSourceFilter
import ru.dikora.app.data.knowledge.referenceFields
import ru.dikora.app.data.planner.PlannerFavoriteStore
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.PlannerTripLinkType
import ru.dikora.app.data.planner.PlannerTripLinksLoadResult
import ru.dikora.app.data.planner.PlannerTripLinksStore
import ru.dikora.app.data.planner.PlannerPlan
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.safety.SafetyLoadResult
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.weather.WeatherLoadResult
import ru.dikora.app.data.weather.WeatherObservation
import ru.dikora.app.data.weather.WeatherRepository
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * A small read-only fan-out over the app's existing local repositories. It builds display/search
 * metadata only: it never opens photos, contacts, or media files and never persists an index.
 */
class GlobalSearchCoordinator(
    private val journalRepository: JournalRepository,
    private val journalFavoriteStore: JournalFavoriteStore,
    private val placeRepository: PlaceRepository,
    private val placeVisitStore: PlaceVisitStore,
    private val gearRepository: GearRepository,
    private val gearFavoriteStore: GearFavoriteStore,
    private val plannerRepository: PlannerRepository,
    private val plannerFavoriteStore: PlannerFavoriteStore,
    private val plannerTripLinksStore: PlannerTripLinksStore,
    private val knowledgeRepository: KnowledgeRepository,
    private val weatherRepository: WeatherRepository,
    private val safetyRepository: SafetyRepository,
    private val communityRepository: CommunityRepository,
    private val routeStore: RouteStore
) {
    private val sourceMutex = Mutex()
    private val cachedReads = SearchSnapshotCache<SearchReads>(30_000L)

    fun invalidate() = cachedReads.invalidate()

    suspend fun search(query: String, forceRefresh: Boolean = false): GlobalSearchLoad =
        ru.dikora.app.data.core.PerformanceMonitor.session.measureSuspending("Глобальный поиск") {
            searchInternal(query, forceRefresh, GlobalSearchSelection())
        }

    internal suspend fun search(query: String, forceRefresh: Boolean, selection: GlobalSearchSelection): GlobalSearchLoad =
        ru.dikora.app.data.core.PerformanceMonitor.session.measureSuspending("Глобальный поиск") {
            searchInternal(query, forceRefresh, selection)
        }

    private suspend fun searchInternal(query: String, forceRefresh: Boolean, selection: GlobalSearchSelection): GlobalSearchLoad {
        if (query.length > GLOBAL_SEARCH_QUERY_LIMIT) return GlobalSearchLoad(emptyList(),
            mapOf(GlobalSearchModule.ALL to "Запрос превышает допустимую длину."), emptyMap(), emptySet())
        val normalized = normalize(query)
        if (normalized.isBlank()) return GlobalSearchLoad(emptyList(), emptyMap(), emptyMap(), emptySet())

        return withContext(Dispatchers.Default) {
        val activeContext = currentCoroutineContext()
        val errors = linkedMapOf<GlobalSearchModule, String>()
        val warnings = linkedMapOf<GlobalSearchModule, String>()
        val now = System.currentTimeMillis()
        val collector = GlobalSearchCollector(selection, now, searchYearStart(now))

        val snapshot = readSources(forceRefresh)
        fun staleResult() = GlobalSearchLoad(emptyList(), mapOf(GlobalSearchModule.ALL to
            "Локальные данные изменились во время поиска. Повторите поиск."), emptyMap(), emptySet())
        if (!cachedReads.isCurrent(snapshot)) return@withContext staleResult()
        val reads = snapshot.value
        val prepared = PreparedGlobalSearchQuery(normalized) { activeContext.ensureActive() }

        fun <T> recordRead(module: GlobalSearchModule, read: SourceRead<T>): T? = when (read) {
            is SourceRead.Success -> {
                read.warning?.let { warnings[module] = appendWarning(warnings[module], it) }
                read.value
            }
            is SourceRead.Failure -> {
                errors[module] = read.message
                null
            }
        }

        val journal = recordRead(GlobalSearchModule.JOURNAL, reads.journal)
        val places = recordRead(GlobalSearchModule.MAP, reads.places)
        val routeLibrary = when (val read = reads.routes) {
            is SourceRead.Success -> read.value
            is SourceRead.Failure -> {
                warnings[GlobalSearchModule.MAP] = appendWarning(warnings[GlobalSearchModule.MAP], "Маршруты: ${read.message}")
                null
            }
        }
        val routes = routeLibrary?.routes.orEmpty()
        if (routeLibrary == null || routeLibrary.planLinks.isFailure) {
            warnings[GlobalSearchModule.PLANNER] = appendWarning(warnings[GlobalSearchModule.PLANNER], "Связи с маршрутами не прочитаны.")
        }
        if (reads.routes is SourceRead.Success && reads.places is SourceRead.Failure) {
            errors.remove(GlobalSearchModule.MAP)?.let { message ->
                warnings[GlobalSearchModule.MAP] = appendWarning(warnings[GlobalSearchModule.MAP], "Места: $message")
            }
        }
        val gear = recordRead(GlobalSearchModule.GEAR, reads.gear)
        val planner = recordRead(GlobalSearchModule.PLANNER, reads.planner)
        val tripLinks = when (val read = reads.tripLinks) {
            is SourceRead.Success -> read.value
            is SourceRead.Failure -> {
                warnings[GlobalSearchModule.PLANNER] = appendWarning(warnings[GlobalSearchModule.PLANNER], "Связи поездки не прочитаны: ${read.message}")
                emptyList()
            }
        }
        val knowledge = recordRead(GlobalSearchModule.KNOWLEDGE, reads.knowledge)
        val weather = recordRead(GlobalSearchModule.WEATHER, reads.weather)
        val safety = recordRead(GlobalSearchModule.SAFETY, reads.safety)
        val community = recordRead(GlobalSearchModule.COMMUNITY, reads.community)
        val placeLinks = when (val read = reads.placeLinks) {
            is SourceRead.Success -> read.value
            is SourceRead.Failure -> {
                warnings[GlobalSearchModule.JOURNAL] = appendWarning(warnings[GlobalSearchModule.JOURNAL], "Связанные названия MAP недоступны: ${read.message}")
                null
            }
        }

        fun <T> unique(module: GlobalSearchModule, rows: List<T>, id: (T) -> String): Map<String, T> {
            val resolved = uniqueSearchRecords(rows, id) { activeContext.ensureActive() }
            if (resolved.size != rows.size) {
                val warning = "Записи с пустыми или повторяющимися ID не включены в выдачу."
                if (warnings[module]?.contains(warning) != true)
                    warnings[module] = appendWarning(warnings[module], warning)
            }
            return resolved
        }
        val placeById = unique(GlobalSearchModule.MAP, places.orEmpty(), PlaceEntry::id)
        val linksByOuting = placeLinks?.links.orEmpty().groupBy { it.outingId }
        val outingById = unique(GlobalSearchModule.JOURNAL, journal?.outings.orEmpty(), OutingEntity::id)
        val uniquePlanById = unique(GlobalSearchModule.PLANNER, planner?.plans.orEmpty(), PlannerPlan::id)
        val planRoutes = linkedRoutesForSearch(routes, routeLibrary?.planLinks?.getOrNull(), uniquePlanById.keys)
        val rawPlans = planner?.plans.orEmpty()
        val uniquePlanByOuting = uniqueSearchOwners(rawPlans, uniquePlanById, PlannerPlan::id,
            { it.linkedOutingIds }) { activeContext.ensureActive() }
        val tripLinkIndex = ru.dikora.app.data.planner.TripLinkIndex(tripLinks)
        fun explicitPlanFor(type: PlannerTripLinkType, targetId: String): PlannerPlan? =
            tripLinkIndex.uniqueOwner(type, targetId)?.let(uniquePlanById::get)
        val kitsById = unique(GlobalSearchModule.GEAR, gear?.snapshot?.kits.orEmpty(), GearKit::id)
        val uniquePlanByKit = uniqueSearchOwners(rawPlans, uniquePlanById, PlannerPlan::id,
            { it.gearKitIds }) { activeContext.ensureActive() }
        // A kit's members may only contribute an automatic plan link when the kit itself
        // is unique. An ambiguous kit can still block an otherwise apparently unique claim.
        val rawKitsById = gear?.snapshot?.kits.orEmpty().groupBy(GearKit::id)
        val ambiguousKitItems = hashSetOf<String>()
        val uniquePlanByGearItem = uniqueSearchOwners(rawPlans, uniquePlanById, PlannerPlan::id,
            { plan -> plan.gearKitIds.flatMap { kitId ->
                activeContext.ensureActive()
                if (kitId !in kitsById) {
                    rawKitsById[kitId].orEmpty().forEach { kit -> ambiguousKitItems.addAll(kit.itemIds) }
                }
                kitsById[kitId]?.itemIds.orEmpty()
            } }) { activeContext.ensureActive() }.filterKeys { it !in ambiguousKitItems }

        fun add(module: GlobalSearchModule, result: GlobalSearchResult?) {
            activeContext.ensureActive()
            if (result == null) return
            check(result.module == module)
            collector.add(result)
        }

        if (selection.module == GlobalSearchModule.ALL || selection.module == GlobalSearchModule.JOURNAL) journal?.let { data ->
            val favorites = data.favoriteIds
            val linkedPlaceIds = mutableMapOf<Pair<String, Long>, String?>()
            fun linkedPlaceIdFor(outing: OutingEntity): String? {
                val key = outing.id to outing.updatedAt
                if (!linkedPlaceIds.containsKey(key)) {
                    linkedPlaceIds[key] = linksByOuting[outing.id]?.let { links ->
                        placeVisitStore.effectivePlaceId(links, outing.id, outing.updatedAt)
                    }
                }
                return linkedPlaceIds[key]
            }
            outingById.values.forEach { outing ->
                val linkedPlaceId = linkedPlaceIdFor(outing)
                val linkedPlace = linkedPlaceId?.let(placeById::get)
                val linkedPlan = uniquePlanByOuting[outing.id]
                val fields = listOfNotNull(
                    outing.title, outing.kind.label, outing.kind.name, outing.note, outing.finalComment,
                    outing.place, linkedPlace?.name
                )
                add(GlobalSearchModule.JOURNAL, result(
                    prepared, GlobalSearchModule.JOURNAL, GlobalSearchTarget.JOURNAL_OUTING, outing.id,
                    outing.title, listOfNotNull(outing.kind.label, outing.status.label, outing.place, linkedPlace?.name, outing.note, outing.finalComment).joinToString(" · "),
                    outing.kind.label, outing.status.label, outing.startedAt, favorites?.contains(outing.id), fields,
                    fieldModePlanId = linkedPlan?.id, fieldModeOutingId = outing.id, fieldModePlaceId = linkedPlace?.id,
                    rowId = "outing:${outing.id}"
                ))
            }
            unique(GlobalSearchModule.JOURNAL, data.events, JournalEventEntity::id).values.forEach { event ->
                val outing = outingById[event.outingId]
                if (!ru.dikora.app.data.journal.isJournalEventCompatible(outing?.kind, event.type) || outing == null) {
                    val warning = "События с отсутствующим или несовместимым выездом исключены."
                    if (warnings[GlobalSearchModule.JOURNAL]?.contains(warning) != true) {
                        warnings[GlobalSearchModule.JOURNAL] = appendWarning(warnings[GlobalSearchModule.JOURNAL], warning)
                    }
                    return@forEach
                }
                val linkedPlaceId = linkedPlaceIdFor(outing)
                val linkedPlace = linkedPlaceId?.let(placeById::get)
                val linkedPlan = uniquePlanByOuting[outing.id]
                val fields = listOfNotNull(
                    event.title, event.type.label, event.type.name, event.comment, event.fishSpecies,
                    event.lure, event.tackle, event.animalSpecies, event.placeName, outing.title,
                    linkedPlace?.name
                )
                add(GlobalSearchModule.JOURNAL, result(
                    prepared, GlobalSearchModule.JOURNAL, GlobalSearchTarget.JOURNAL_OUTING, outing.id,
                    event.title.ifBlank { event.type.label }, listOfNotNull(event.type.label, outing.title, event.comment, event.placeName).joinToString(" · "),
                    event.type.label, outing.status.label, event.occurredAt, favorites?.contains(outing.id), fields,
                    fieldModePlanId = linkedPlan?.id, fieldModeOutingId = outing.id, fieldModePlaceId = linkedPlace?.id,
                    rowId = "event:${event.id}"
                ))
            }
        }

        if (selection.module == GlobalSearchModule.ALL || selection.module == GlobalSearchModule.MAP) placeById.values.forEach { place ->
            add(GlobalSearchModule.MAP, result(
                prepared, GlobalSearchModule.MAP, GlobalSearchTarget.MAP_PLACE, place.id,
                place.name, listOf(place.category.label, place.description, if (place.isFavorite) "Избранное" else null).filterNotNull().joinToString(" · "),
                place.category.label, if (place.isFavorite) "Избранное" else null, place.createdAt, place.isFavorite,
                listOf(place.name, place.description, place.category.label),
                fieldModePlaceId = place.id
            ))
        }

        if (selection.module == GlobalSearchModule.ALL || selection.module == GlobalSearchModule.MAP) {
            unique(GlobalSearchModule.MAP, routes, SavedRoute::id).values.forEach { route ->
                activeContext.ensureActive()
                add(GlobalSearchModule.MAP, routeSearchResult(normalized, route))
            }
        }

        if (selection.module == GlobalSearchModule.ALL || selection.module == GlobalSearchModule.GEAR) gear?.let { data ->
            val uniqueItems = unique(GlobalSearchModule.GEAR, data.snapshot.items) { it.id }
            uniqueItems.values.forEach { item ->
                add(GlobalSearchModule.GEAR, result(
                    prepared, GlobalSearchModule.GEAR, GlobalSearchTarget.GEAR_ITEM, item.id,
                    item.name, listOf(item.category.label, item.brand, item.model, item.description).filterNotNull().filter(String::isNotBlank).joinToString(" · "),
                    item.category.label, item.condition.label, item.updatedAt, data.favoriteIds?.contains(item.id),
                    listOf(item.name, item.brand.orEmpty(), item.model.orEmpty(), item.category.label, item.description, item.notes),
                    fieldModePlanId = uniquePlanByGearItem[item.id]?.id
                ))
            }
            kitsById.values.forEach { kit ->
                val memberNames = kit.itemIds.mapNotNull { uniqueItems[it]?.name }
                add(GlobalSearchModule.GEAR, result(
                    prepared, GlobalSearchModule.GEAR, GlobalSearchTarget.GEAR_KIT, kit.id,
                    kit.name, buildList {
                        add(if (kit.isBuiltIn) "Встроенный комплект" else "Локальный комплект")
                        if (memberNames.isNotEmpty()) add("Состав: ${memberNames.joinToString()}")
                    }.joinToString(" · "),
                    "Комплект", if (kit.isBuiltIn) "Встроенный" else "Пользовательский", null, null,
                    listOf(kit.name) + memberNames,
                    fieldModePlanId = uniquePlanByKit[kit.id]?.id
                ))
            }
        }

        if (selection.module == GlobalSearchModule.ALL || selection.module == GlobalSearchModule.PLANNER) planner?.let { data ->
            uniquePlanById.values.forEach { plan ->
                activeContext.ensureActive()
                val linkedPlace = plan.placeId?.let(placeById::get)
                val linkedRoute = planRoutes[plan.id]
                add(GlobalSearchModule.PLANNER, result(
                    prepared, GlobalSearchModule.PLANNER, GlobalSearchTarget.PLANNER_PLAN, plan.id,
                    plan.title, listOf(plan.type.label, plan.status.label, linkedRoute?.let { "Маршрут: ${it.title}" }, linkedPlace?.name, plan.goals, plan.notes).filterNotNull().filter(String::isNotBlank).joinToString(" · "),
                    plan.type.label, plan.status.label, plan.startsAt, data.favoriteIds?.contains(plan.id),
                    listOf(plan.title, plan.type.label, plan.type.name, linkedPlace?.name.orEmpty(), plan.goals, plan.notes, plan.status.label, plan.status.name) + linkedRoute?.let(::routeSearchFields).orEmpty(),
                    fieldModePlanId = plan.id, fieldModePlaceId = linkedPlace?.id
                ))
            }
        }

        if (selection.module == GlobalSearchModule.ALL || selection.module == GlobalSearchModule.KNOWLEDGE) knowledge?.let { data ->
            unique(GlobalSearchModule.KNOWLEDGE, data.entries) { it.article.id }.values.forEach { entry ->
                activeContext.ensureActive()
                val article = entry.article
                if (article.isArchived || article.sourceStatus == KnowledgeSourceStatus.WITHDRAWN ||
                    entry.personal.articleId != article.id) return@forEach
                add(GlobalSearchModule.KNOWLEDGE, result(
                    prepared, GlobalSearchModule.KNOWLEDGE, GlobalSearchTarget.KNOWLEDGE_ARTICLE, article.id,
                    article.title, listOf(article.category.label, article.sourceStatus.label, article.sourceTitle, article.regionalNotes, article.seasonalNotes, article.summary).filter(String::isNotBlank).joinToString(" · "),
                    article.category.label, article.sourceStatus.label, entry.personal.lastViewedAt ?: article.verifiedAt, if (data.personalReadable) entry.personal.isFavorite else null,
                    listOf(article.title, article.scientificName.orEmpty(), article.summary, article.body, article.category.label, article.regionalNotes, article.seasonalNotes, article.sourceStatus.label, if (data.personalReadable) entry.personal.note else "") +
                        article.subjects + article.regions.map { it.label } + article.referenceFields(),
                    fieldModePlanId = explicitPlanFor(PlannerTripLinkType.KNOWLEDGE_ARTICLE, article.id)?.id,
                    hasPhotos = !article.imageAssetPath.isNullOrBlank(),
                    hasLinks = KnowledgeSourceFilter.LINK.accepts(article)
                ))
            }
        }

        if (selection.module == GlobalSearchModule.ALL || selection.module == GlobalSearchModule.WEATHER) weather?.let { data ->
            unique(GlobalSearchModule.WEATHER, data.observations, WeatherObservation::id).values.forEach { observation ->
                val linkedOuting = observation.outingId?.let(outingById::get)
                val linkedPlace = observation.mapPlaceId?.let(placeById::get)
                val linkedPlan = linkedOuting?.id?.let(uniquePlanByOuting::get)
                val dateText = formatDate(observation.observedAt)
                add(GlobalSearchModule.WEATHER, result(
                    prepared, GlobalSearchModule.WEATHER, GlobalSearchTarget.WEATHER_OBSERVATION, observation.id,
                    observation.locationName.ifBlank { "Погодное наблюдение" },
                    listOf("Наблюдение · не прогноз", dateText, linkedOuting?.title, linkedPlace?.name, observation.comment, observation.kind.label).filterNotNull().filter(String::isNotBlank).joinToString(" · "),
                    observation.kind.label, "Наблюдение · не прогноз", observation.observedAt, observation.isFavorite,
                    listOf(observation.locationName, observation.comment, dateText, linkedOuting?.title.orEmpty(), linkedPlace?.name.orEmpty(), observation.kind.label),
                    fieldModePlanId = linkedPlan?.id, fieldModeOutingId = linkedOuting?.id, fieldModePlaceId = linkedPlace?.id
                ))
            }
        }

        if (selection.module == GlobalSearchModule.ALL || selection.module == GlobalSearchModule.SAFETY) safety?.let { data ->
            unique(GlobalSearchModule.SAFETY, data.plans) { it.id }.values.forEach { plan ->
                add(GlobalSearchModule.SAFETY, result(
                    prepared, GlobalSearchModule.SAFETY, GlobalSearchTarget.SAFETY_PLAN, plan.id,
                    plan.title, listOf(plan.type.label, plan.status.label, plan.returnAt?.let(::formatDate)).filterNotNull().joinToString(" · "),
                    plan.type.label, plan.status.label, plan.returnAt ?: plan.createdAt, null,
                    listOf(plan.title, plan.type.label, plan.type.name, plan.place, plan.notes),
                    fieldModePlanId = explicitPlanFor(PlannerTripLinkType.SAFETY_PLAN, plan.id)?.id
                ))
            }
        }

        if (selection.module == GlobalSearchModule.ALL || selection.module == GlobalSearchModule.COMMUNITY) community?.let { data ->
            val profile = data.snapshot.profile
            val hasUserProfileData = profile.hasCustomName || profile.bio.isNotBlank() ||
                profile.region.isNotBlank() || profile.interests.isNotEmpty()
            if (hasUserProfileData && profile.id.isBlank()) {
                warnings[GlobalSearchModule.COMMUNITY] = appendWarning(warnings[GlobalSearchModule.COMMUNITY], "Профиль с пустым ID не включён в выдачу.")
            }
            if (hasUserProfileData && profile.id.isNotBlank()) {
                add(GlobalSearchModule.COMMUNITY, result(
                    prepared, GlobalSearchModule.COMMUNITY, GlobalSearchTarget.COMMUNITY_PROFILE, profile.id,
                    profile.visibleName.ifBlank { "Локальный профиль" }, "Локальный профиль · только на устройстве",
                    "Профиль", profile.visibility.label, profile.createdAt, null,
                    listOf(profile.visibleName, profile.bio, profile.region) + profile.interests.map { it.label }
                ))
            }
            unique(GlobalSearchModule.COMMUNITY, data.snapshot.drafts) { it.id }.values.filter { it.status != CommunityDraftStatus.PUBLISHED }.forEach { draft ->
                val linkedOuting = draft.outingId?.let(outingById::get)
                val linkedPlace = draft.mapPlaceId?.let(placeById::get)
                val linkedPlan = linkedOuting?.id?.let(uniquePlanByOuting::get)
                add(GlobalSearchModule.COMMUNITY, result(
                    prepared, GlobalSearchModule.COMMUNITY, GlobalSearchTarget.COMMUNITY_DRAFT, draft.id,
                    draft.title.ifBlank { "Черновик COMMUNITY" }, listOf(draft.type.label, draft.status.label, draft.body, draft.tags.joinToString(" "), draft.region).filter(String::isNotBlank).joinToString(" · "),
                    draft.type.label, draft.status.label, draft.updatedAt, null,
                    listOf(draft.title, draft.body, draft.type.label, draft.type.name) + draft.tags + listOf(draft.region),
                    fieldModePlanId = linkedPlan?.id, fieldModeOutingId = linkedOuting?.id, fieldModePlaceId = linkedPlace?.id,
                    hasPhotos = draft.photoFileNames.isNotEmpty(),
                    hasLinks = listOf(draft.outingId, draft.mapPlaceId, draft.gearItemId, draft.gearKitId, draft.knowledgeArticleId, draft.weatherObservationId).any { !it.isNullOrBlank() }
                ))
            }
        }

        activeContext.ensureActive()
        val result = collector.finish(errors.mapValues { sanitizeText(it.value).take(240) }, warnings.mapValues { sanitizeText(it.value).take(240) })
        if (!cachedReads.isCurrent(snapshot)) staleResult() else result
        }
    }

    private suspend fun readSources(forceRefresh: Boolean): SearchSnapshot<SearchReads> = sourceMutex.withLock {
        if (!forceRefresh) cachedReads.cached(System.nanoTime() / 1_000_000L)?.let { return@withLock it }
        val epochAtStart = cachedReads.begin()
        val loaded = supervisorScope {
            val journal = async(Dispatchers.IO) { readJournal() }
            val places = async(Dispatchers.IO) { readPlaces() }
            val routes = async(Dispatchers.IO) { sourceRead { routeStore.loadLibraryWithLinks().getOrThrow() } }
            val placeLinks = async(Dispatchers.IO) { readPlaceLinks() }
            val gear = async(Dispatchers.IO) { readGear() }
            val planner = async(Dispatchers.IO) { readPlanner() }
            val tripLinks = async(Dispatchers.IO) { readTripLinks() }
            val knowledge = async(Dispatchers.IO) { readKnowledge() }
            val weather = async(Dispatchers.IO) { readWeather() }
            val safety = async(Dispatchers.IO) { readSafety() }
            val community = async(Dispatchers.IO) { readCommunity() }
            SearchReads(journal.await(), places.await(), routes.await(), placeLinks.await(), gear.await(), planner.await(), tripLinks.await(), knowledge.await(), weather.await(), safety.await(), community.await())
        }
        cachedReads.complete(epochAtStart, loaded, loaded.allSourcesHealthy(), System.nanoTime() / 1_000_000L)
    }

    private suspend fun readJournal(): SourceRead<JournalData> = sourceRead {
        val snapshot = journalRepository.loadReadSnapshot()
        val favoriteResult = journalFavoriteStore.load()
        JournalData(snapshot.outings, snapshot.events, favoriteResult.getOrNull()).also {
            if (favoriteResult.isFailure) it.warning = favoriteResult.exceptionOrNull()?.message ?: "Не удалось прочитать избранное JOURNAL."
        }
    }

    private suspend fun readPlaces(): SourceRead<List<PlaceEntry>> = sourceRead {
        when (val loaded = placeRepository.loadPlaces()) {
            is PlaceLoadResult.Success -> loaded.places
            is PlaceLoadResult.Failure -> throw SearchSourceException(loaded.message)
        }
    }

    private suspend fun readPlaceLinks(): SourceRead<PlaceLinksData> = sourceRead {
        when (val loaded = placeVisitStore.load()) {
            is PlaceVisitLoadResult.Success -> PlaceLinksData(loaded.links)
            is PlaceVisitLoadResult.Failure -> throw SearchSourceException(loaded.message)
        }
    }

    private suspend fun readGear(): SourceRead<GearData> = sourceRead {
        val loaded = gearRepository.load()
        val snapshot = when (loaded) {
            is GearLoadResult.Success -> loaded.snapshot
            is GearLoadResult.Failure -> throw SearchSourceException(loaded.message)
        }
        val favoriteResult = gearFavoriteStore.load()
        GearData(snapshot, favoriteResult.getOrNull()).also {
            if (favoriteResult.isFailure) it.warning = favoriteResult.exceptionOrNull()?.message ?: "Не удалось прочитать избранное GEAR."
        }
    }

    private suspend fun readPlanner(): SourceRead<PlannerData> = sourceRead {
        val loaded = plannerRepository.load()
        val plans = when (loaded) {
            is PlannerLoadResult.Success -> loaded.plans
            is PlannerLoadResult.Failure -> throw SearchSourceException(loaded.message)
        }
        val favoriteResult = plannerFavoriteStore.load()
        PlannerData(plans, favoriteResult.getOrNull()).also {
            if (favoriteResult.isFailure) it.warning = favoriteResult.exceptionOrNull()?.message ?: "Не удалось прочитать избранное PLANNER."
        }
    }

    private suspend fun readTripLinks(): SourceRead<List<ru.dikora.app.data.planner.PlannerTripLink>> = sourceRead {
        when (val loaded = plannerTripLinksStore.load()) {
            is PlannerTripLinksLoadResult.Success -> loaded.links
            is PlannerTripLinksLoadResult.Failure -> throw SearchSourceException(loaded.message)
        }
    }

    private suspend fun readKnowledge(): SourceRead<KnowledgeData> = sourceRead {
        when (val loaded = knowledgeRepository.load()) {
            is KnowledgeLoadResult.Success -> KnowledgeData(loaded.entries, loaded.personalWarning == null, listOfNotNull(loaded.personalWarning, loaded.catalogWarning).joinToString(" ").ifBlank { null })
            is KnowledgeLoadResult.Failure -> throw SearchSourceException(loaded.message)
        }
    }

    private suspend fun readWeather(): SourceRead<WeatherData> = sourceRead {
        when (val loaded = weatherRepository.load()) {
            is WeatherLoadResult.Success -> WeatherData(loaded.locations, loaded.observations)
            is WeatherLoadResult.Failure -> throw SearchSourceException(loaded.message)
        }
    }

    private suspend fun readSafety(): SourceRead<SafetyData> = sourceRead {
        when (val loaded = safetyRepository.load()) {
            is SafetyLoadResult.Success -> SafetyData(loaded.snapshot.plans)
            is SafetyLoadResult.Failure -> throw SearchSourceException(loaded.message)
        }
    }

    private suspend fun readCommunity(): SourceRead<CommunityData> = sourceRead {
        when (val loaded = communityRepository.load()) {
            is CommunityLoadResult.Success -> CommunityData(loaded.snapshot)
            is CommunityLoadResult.Failure -> throw SearchSourceException(loaded.message)
        }
    }

    private suspend fun <T> sourceRead(block: suspend () -> T): SourceRead<T> = try {
        val value = block()
        SourceRead.Success(value, (value as? HasSearchWarning)?.warning)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        SourceRead.Failure(if (error is SearchSourceException) sanitizeText(error.message.orEmpty()).take(240) else "Локальный источник временно недоступен.")
    }

    private fun result(
        query: PreparedGlobalSearchQuery,
        module: GlobalSearchModule,
        target: GlobalSearchTarget,
        id: String,
        title: String,
        description: String,
        category: String?,
        status: String?,
        timestamp: Long?,
        favorite: Boolean?,
        fields: List<String>,
        fieldModePlanId: String? = null,
        fieldModeOutingId: String? = null,
        fieldModePlaceId: String? = null,
        rowId: String = id,
        hasPhotos: Boolean? = null,
        hasLinks: Boolean? = null
    ): GlobalSearchResult? {
        if (id.isBlank()) return null
        val relevance = query.relevance(title, fields) ?: return null
        val safeTitle = sanitizeText(title).ifBlank { "Запись без названия" }
        return GlobalSearchResult(
            module = module, target = target, recordId = id, resultKey = "${module.name}:${target.name}:$rowId",
            title = safeTitle.take(MAX_TITLE_LENGTH),
            description = sanitizeText(description).take(MAX_DESCRIPTION_LENGTH),
            category = category?.let(::sanitizeText)?.take(80),
            status = status?.let(::sanitizeText)?.take(100),
            timestamp = timestamp?.takeIf { it > 0L },
            isFavorite = favorite, relevance = relevance,
            fieldModePlanId = fieldModePlanId, fieldModeOutingId = fieldModeOutingId, fieldModePlaceId = fieldModePlaceId,
            hasPhotos = hasPhotos, hasLinks = hasLinks
        )
    }

    private fun formatDate(value: Long): String = DATE_FORMAT.format(Instant.ofEpochMilli(value).atZone(ZoneId.systemDefault()))

    private sealed interface SourceRead<out T> {
        data class Success<T>(val value: T, val warning: String? = null) : SourceRead<T>
        data class Failure(val message: String) : SourceRead<Nothing>
    }

    private data class SearchReads(
        val journal: SourceRead<JournalData>,
        val places: SourceRead<List<PlaceEntry>>,
        val routes: SourceRead<RouteLibrarySnapshot>,
        val placeLinks: SourceRead<PlaceLinksData>,
        val gear: SourceRead<GearData>,
        val planner: SourceRead<PlannerData>,
        val tripLinks: SourceRead<List<ru.dikora.app.data.planner.PlannerTripLink>>,
        val knowledge: SourceRead<KnowledgeData>,
        val weather: SourceRead<WeatherData>,
        val safety: SourceRead<SafetyData>,
        val community: SourceRead<CommunityData>
    ) {
        fun allSourcesHealthy(): Boolean = listOf(journal, places, routes, placeLinks, gear, planner, tripLinks,
            knowledge, weather, safety, community).all { it is SourceRead.Success && it.warning == null } &&
            routes is SourceRead.Success && routes.value.planLinks.isSuccess
    }

    private interface HasSearchWarning { val warning: String? }
    private data class JournalData(val outings: List<OutingEntity>, val events: List<JournalEventEntity>, val favoriteIds: Set<String>?, override var warning: String? = null) : HasSearchWarning
    private data class PlaceLinksData(val links: List<ru.dikora.app.data.PlaceVisitLink>)
    private data class GearData(val snapshot: ru.dikora.app.data.gear.GearSnapshot, val favoriteIds: Set<String>?, override var warning: String? = null) : HasSearchWarning
    private data class PlannerData(val plans: List<PlannerPlan>, val favoriteIds: Set<String>?, override var warning: String? = null) : HasSearchWarning
    private data class KnowledgeData(val entries: List<ru.dikora.app.data.knowledge.KnowledgeEntry>, val personalReadable: Boolean, override val warning: String? = null) : HasSearchWarning
    private data class WeatherData(val locations: List<ru.dikora.app.data.weather.WeatherLocation>, val observations: List<WeatherObservation>)
    private data class SafetyData(val plans: List<ru.dikora.app.data.safety.SafetyPlan>)
    private data class CommunityData(val snapshot: ru.dikora.app.data.community.CommunitySnapshot)

    private class SearchSourceException(message: String) : IllegalStateException(message)

    private companion object {
        const val MAX_TITLE_LENGTH = 180
        const val MAX_DESCRIPTION_LENGTH = 240
        val DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ROOT)
        val PHONE_PATTERN = Regex("(?<!\\w)(?:\\+?\\d[\\d\\s().-]{5,}\\d)(?!\\w)")
        val COORDINATE_PAIR_PATTERN = Regex("(?<!\\d)[+-]?\\d{1,3}[.,]\\d{4,}\\s*[,;/]\\s*[+-]?\\d{1,3}[.,]\\d{4,}(?!\\d)")
    }
}

private fun appendWarning(current: String?, next: String): String = listOfNotNull(current, next).joinToString(" ")
