package ru.dikora.app.data.search

import ru.dikora.app.data.map.SavedRoute
import java.util.Locale

/** Only titles and route kind are searchable; no coordinates, IDs or invented dates. */
internal fun routeSearchRelevance(query: String, route: SavedRoute): Int? {
    if (route.id.isBlank() || query.isBlank() || query.length > GLOBAL_SEARCH_QUERY_LIMIT) return null
    return globalSearchRelevance(query, route.title, routeSearchFields(route))
}

internal fun routeSearchResult(query: String, route: SavedRoute): GlobalSearchResult? {
    val relevance = routeSearchRelevance(query, route) ?: return null
    val length = route.geometry().completeMeters
    val kind = if (route.returnToStart) "Кольцевой" else "Линейный"
    val summary = buildList {
        add(kind)
        add("Точек: ${route.stops.size}")
        add(length?.let { String.format(Locale.ROOT, "%.2f км по прямой", it / 1000) } ?: "Длина не подтверждена")
        addAll(route.stops.take(3).map { sanitizeText(it.title).take(60) })
        if (route.stops.size > 3) add("…")
    }.joinToString(" · ")
    return GlobalSearchResult(GlobalSearchModule.MAP, GlobalSearchTarget.MAP_ROUTE, route.id,
        "MAP:MAP_ROUTE:${route.id}", sanitizeText(route.title).ifBlank { "Маршрут без названия" }.take(180),
        summary.take(240), "Маршрут", if (length == null) "Длина не подтверждена" else kind,
        null, null, relevance)
}

/** Never select an arbitrary replacement if a hit is stale or identity is ambiguous. */
internal fun resolveSavedRoute(routes: List<SavedRoute>, id: String): SavedRoute? =
    if (id.isBlank()) null else routes.singleOrNull { it.id == id }

/** Filter the entire library before paging. Blank query shows every route. */
internal fun filterSavedRoutes(routes: List<SavedRoute>, query: String, checkCancellation: () -> Unit = {}): List<SavedRoute> {
    if (query.length > GLOBAL_SEARCH_QUERY_LIMIT) return emptyList()
    val normalized = normalizeGlobalSearch(query)
    val unique = uniqueSearchRecords(routes, SavedRoute::id, checkCancellation).values
    return if (normalized.isBlank()) unique.toList() else unique.filter { checkCancellation(); routeSearchRelevance(normalized, it) != null }
}

internal const val ROUTE_PICKER_PAGE_SIZE = 30
internal data class RoutePickerPage(val routes: List<SavedRoute>, val index: Int, val pages: Int, val total: Int)

/** Page is clamped after deletion or filtering; never grows the number of composed rows. */
internal fun routePickerPage(filtered: List<SavedRoute>, requestedIndex: Int): RoutePickerPage {
    val pages = if (filtered.isEmpty()) 0 else (filtered.size - 1) / ROUTE_PICKER_PAGE_SIZE + 1
    val index = requestedIndex.coerceIn(0, (pages - 1).coerceAtLeast(0))
    val start = index * ROUTE_PICKER_PAGE_SIZE
    val end = start + minOf(ROUTE_PICKER_PAGE_SIZE, filtered.size - start)
    return RoutePickerPage(filtered.subList(start, end).toList(), index, pages, filtered.size)
}

/** Searchable fields only, never raw identifiers or coordinate fields. */
internal fun routeSearchFields(route: SavedRoute): List<String> = listOf(route.title,
    if (route.returnToStart) "Кольцевой маршрут" else "Линейный маршрут") + route.stops.map { it.title }

/** A missing or unreadable link cannot be inferred by a matching title. */
internal fun linkedRoutesForSearch(routes: List<SavedRoute>, links: Map<String, String>?, validPlanIds: Set<String>): Map<String, SavedRoute> {
    if (links == null) return emptyMap()
    val byId = uniqueSearchRecords(routes, SavedRoute::id)
    return links.mapNotNull { (planId, routeId) ->
        if (planId.isBlank() || planId !in validPlanIds) null else byId[routeId]?.let { planId to it }
    }.toMap()
}
