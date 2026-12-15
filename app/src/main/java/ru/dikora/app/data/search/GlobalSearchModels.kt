package ru.dikora.app.data.search

/** Modules represented in the global-search UI. All source reads remain local. */
enum class GlobalSearchModule(val label: String) {
    ALL("Все модули"), JOURNAL("JOURNAL"), MAP("MAP"), GEAR("GEAR"), PLANNER("PLANNER"),
    KNOWLEDGE("KNOWLEDGE"), WEATHER("WEATHER"), SAFETY("SAFETY"), COMMUNITY("COMMUNITY")
}

enum class GlobalSearchTarget {
    JOURNAL_OUTING, MAP_PLACE, MAP_ROUTE, GEAR_ITEM, GEAR_KIT, PLANNER_PLAN, KNOWLEDGE_ARTICLE,
    WEATHER_OBSERVATION, SAFETY_PLAN, COMMUNITY_DRAFT, COMMUNITY_PROFILE
}

data class GlobalSearchResult(
    val module: GlobalSearchModule,
    val target: GlobalSearchTarget,
    /** Stable source ID; intentionally not rendered by the UI. */
    val recordId: String,
    /** Stable row key; for JOURNAL event hits this is the event ID while navigation uses outing ID. */
    val resultKey: String,
    val title: String,
    val description: String,
    val category: String?,
    val status: String?,
    val timestamp: Long?,
    val isFavorite: Boolean?,
    val relevance: Int,
    val fieldModePlanId: String? = null,
    val fieldModeOutingId: String? = null,
    val fieldModePlaceId: String? = null,
    val hasPhotos: Boolean? = null,
    val hasLinks: Boolean? = null
)

data class GlobalSearchLoad(
    val results: List<GlobalSearchResult>,
    val errors: Map<GlobalSearchModule, String>,
    val warnings: Map<GlobalSearchModule, String>,
    val limitedModules: Set<GlobalSearchModule>,
    val categories: List<String> = emptyList(),
    val statuses: List<String> = emptyList(),
    val matchingCounts: Map<GlobalSearchModule, Int> = emptyMap()
)

