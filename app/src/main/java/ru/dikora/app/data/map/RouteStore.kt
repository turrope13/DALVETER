package ru.dikora.app.data.map

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import android.content.Context
import android.content.SharedPreferences
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.util.concurrent.CancellationException
import ru.dikora.app.data.backup.withRestoreDocumentWrite
import ru.dikora.app.data.backup.guardBackupJson
import org.json.JSONArray
import org.json.JSONObject
import ru.dikora.app.data.PlaceCoordinates

data class RouteImportPreview(
    val newRoutes: Int,
    val identicalRoutes: Int,
    val conflictingRouteIds: List<String>,
    val danglingPlanIds: List<String>,
    val conflictingPlanIds: List<String>
)

data class RouteIntegrityReport(val routes: Int, val incompleteRoutes: Int, val links: Int, val danglingRouteLinks: Int, val missingPlanLinks: Int? = null,
    val ambiguousPlanLinks: Int? = null, val sharedRoutes: Int = 0, val ambiguousRouteLinks: Int = 0, val invalidLinks: Int = 0,
    val repairCandidates: List<RouteLinkRepairCandidate> = emptyList())

data class PlanRouteSnapshot(val routes: List<SavedRoute>, val linkedRouteId: String?)

/** A damaged link sidecar does not hide a readable route library. Both reads use the same lock. */
data class RouteLibrarySnapshot(val routes: List<SavedRoute>, val planLinks: Result<Map<String, String>>)

/** Validate the original bytes before JSONObject can collapse duplicate keys. */
internal fun decodeRouteImportSnapshot(bytes: ByteArray, checkCancellation: () -> Unit = {}): JSONObject {
    require(bytes.size in 1..MAX_ROUTE_DOCUMENT_BYTES) { "Файл маршрутов пуст или превышает допустимый размер." }
    checkCancellation()
    val text = try {
        Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
    } catch (error: CharacterCodingException) {
        throw IllegalArgumentException("Не удалось прочитать кодировку файла маршрутов. Сохраните JSON в UTF-8 и повторите импорт.", error)
    }
    checkCancellation()
    guardBackupJson(text, '{', maxTextLength = MAX_ROUTE_DOCUMENT_BYTES)
    checkCancellation()
    val root = JSONObject(text)
    checkCancellation()
    return root.optJSONObject("routeStudioSnapshot") ?: root
}

// Last claimed editor write for this process only. No route data retained.
internal enum class EditorWrite { WRITING, CONFIRMED, UNCONFIRMED }
internal data class EditorReceipt(val number: Long, val json: Boolean, val state: EditorWrite)
private val lastEditorWrite = MutableStateFlow<EditorReceipt?>(null)
internal val editorWriteStatus = lastEditorWrite.asStateFlow()

class RouteStore internal constructor(private val prefs: SharedPreferences) {
    constructor(context: Context) : this(context.applicationContext.getSharedPreferences("dikora_routes_v1", Context.MODE_PRIVATE))

    fun load(): Result<List<SavedRoute>> =
        ru.dikora.app.data.core.PerformanceMonitor.session.measure("Чтение маршрутов") {
            synchronized(lock) { runCatching { read() } }
        }

    fun loadLibraryWithLinks(): Result<RouteLibrarySnapshot> = synchronized(lock) {
        runCatching { RouteLibrarySnapshot(read(), runCatching {
            val links = readLinks()
            links.keys().asSequence().associateWith { links.getString(it) }
        }) }
    }

    fun save(route: SavedRoute): Result<Unit> = withRestoreDocumentWrite({ Result.failure(IllegalStateException("Запись временно заблокирована.")) }) {
        synchronized(lock) {
            runCatching {
                validate(route)
                val routes = read().filterNot { it.id == route.id } + route
                write(routes)
            }
        }
    }

    /** A null baseline means creation only. An edited or deleted route must never be silently replaced. */
    fun saveIfUnchanged(route: SavedRoute, expected: SavedRoute?): Result<Unit> =
        saveIfUnchanged(route, expected, null)

    internal fun saveIfUnchanged(route: SavedRoute, expected: SavedRoute?, claimWrite: (() -> Unit)?): Result<Unit> =
        withRestoreDocumentWrite({ Result.failure(IllegalStateException("Запись временно заблокирована.")) }) {
            synchronized(lock) {
                runCatching {
                    validate(route)
                    require(expected == null || expected.id == route.id)
                    val routes = read()
                    val current = routes.singleOrNull { it.id == route.id }
                    check(current == expected) { "Маршрут изменился или удалён. Сохрани изменения отдельно или открой актуальную версию." }
                    // AOSP JSON writes -0.0 as -0 and reads it back as unsigned integer zero.
                    // Canonicalize only a newly created route, never the library or an existing edit.
                    val candidate = if (expected == null) canonicalNewRouteZeros(route) else route
                    // An earlier failed disk write can already have changed preferences in memory.
                    // Confirm even a no-op retry, without changing route order.
                    // Preserve existing library order: an edit replaces the same CAS slot;
                    // a verified creation appends exactly one route.
                    val updated = when {
                        current == candidate -> routes
                        current == null -> routes + candidate
                        else -> routes.map { if (it.id == candidate.id) candidate else it }
                    }
                    write(updated, claimWrite)
                }
            }
        }

    fun deleteIfUnchanged(expected: SavedRoute): Result<Unit> =
        withRestoreDocumentWrite({ Result.failure(IllegalStateException("Запись временно заблокирована.")) }) {
            synchronized(lock) {
                runCatching {
                    val routes = read()
                    check(routes.singleOrNull { it.id == expected.id } == expected) {
                        "Маршрут изменился или удалён. Обнови список перед удалением."
                    }
                    val links = readLinks()
                    require(links.keys().asSequence().none { links.getString(it) == expected.id }) {
                        "Маршрут связан с планами. Сначала убери связи в планировщике."
                    }
                    write(routes.filterNot { it.id == expected.id })
                }
            }
        }

    fun delete(id: String): Result<Unit> = withRestoreDocumentWrite({ Result.failure(IllegalStateException("Запись временно заблокирована.")) }) {
        synchronized(lock) {
            runCatching {
                val routes = read()
                val links = readLinks()
                require(links.keys().asSequence().none { links.getString(it) == id }) {
                    "Маршрут связан с планами. Сначала убери связи в планировщике."
                }
                write(routes.filterNot { it.id == id })
            }
        }
    }

    fun linkedRouteId(planId: String): Result<String?> = synchronized(lock) {
        runCatching { prefs.getString("plan_route:" + planId, null) }
    }

    fun loadForPlan(planId: String): Result<PlanRouteSnapshot> = synchronized(lock) {
        runCatching {
            require(planId.isNotBlank())
            PlanRouteSnapshot(read(), prefs.getString("plan_route:" + planId, null))
        }
    }

    /** Interactive selection must not publish a link from a missing or unreadable parent plan.
     * Keep explicit unlink available for repair; lock order: restore admission -> planner -> routes. */
    internal fun changePlanLinkForExistingPlan(
        planner: ru.dikora.app.data.planner.SharedPreferencesPlannerStorage,
        planId: String,
        expectedRouteId: String?,
        routeId: String?
    ): Result<PlanRouteSnapshot> {
        if (routeId == null) return changePlanLink(planId, expectedRouteId, null)
        return withRestoreDocumentWrite({ Result.failure(IllegalStateException("Запись временно заблокирована.")) }) {
            try {
                planner.withStablePlans { plans ->
                    require(planId.isNotBlank() && plans.count { it.id == planId } == 1) {
                        "Экспедиция не найдена или её ID неоднозначен. Открой актуальный план."
                    }
                    changePlanLink(planId, expectedRouteId, routeId)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Result.failure(error)
            }
        }
    }

    fun changePlanLink(planId: String, expectedRouteId: String?, routeId: String?): Result<PlanRouteSnapshot> = withRestoreDocumentWrite({ Result.failure(IllegalStateException("Запись временно заблокирована.")) }) {
        synchronized(lock) {
            runCatching {
                val current = loadForPlan(planId).getOrThrow()
                check(current.linkedRouteId == expectedRouteId) { "Связь уже изменилась. Обнови данные планировщика." }
                linkPlan(planId, routeId).getOrThrow()
                loadForPlan(planId).getOrThrow()
            }
        }
    }

    fun linkPlan(planId: String, routeId: String?): Result<Unit> = withRestoreDocumentWrite({ Result.failure(IllegalStateException("Запись временно заблокирована.")) }) {
        synchronized(lock) {
            runCatching {
                require(planId.isNotBlank())
                require(routeId == null || read().any { it.id == routeId }) { "Маршрут не найден" }
                val editor = prefs.edit()
                if (routeId == null) editor.remove("plan_route:" + planId)
                else editor.putString("plan_route:" + planId, routeId)
                check(editor.commit()) { "Запись связи не подтверждена" }
                check(prefs.getString("plan_route:" + planId, null) == routeId) { "Связь не подтверждена повторным чтением" }
            }
        }
    }

    /** Consistent read-only snapshot for future backup integration. */
    fun exportSnapshot(): Result<JSONObject> = synchronized(lock) {
        runCatching {
            read()
            val links = readLinks()
            val routes = prefs.getString("routes", null)?.let(::JSONObject)
                ?: JSONObject().put("version", 1).put("routes", JSONArray())
            JSONObject().put("schemaVersion", 1).put("library", routes).put("planLinks", links)
        }
    }

    /** Portable route-only document; leave the source planner sidecar and full snapshot intact. */
    internal fun exportRouteTransferSnapshot(): Result<JSONObject> = synchronized(lock) {
        runCatching {
            val raw = prefs.getString("routes", null) ?: "{\"version\":1,\"routes\":[]}"
            guardBackupJson(raw, '{')
            val library = JSONObject(raw)
            // Use the same strict schema as the receiving importer, rather than stripping unknown data.
            decodeLibrary(library, forMutation = true)
            JSONObject().put("schemaVersion", 1).put("library", library).put("planLinks", JSONObject())
        }
    }

    /** Read-only diagnosis of the current route library and its route references. */
    fun inspectIntegrity(existingPlanIds: Collection<String>? = null): Result<RouteIntegrityReport> = synchronized(lock) {
        runCatching {
            val routes = read()
            val links = readLinks()
            val review = reviewRouteLinks(links.keys().asSequence().associateWith { links.getString(it) },
                routes.map { it.id }, existingPlanIds)
            RouteIntegrityReport(routes.size, routes.count { it.geometry().completeMeters == null },
                review.links, review.missingRoutes, review.missingPlans, review.ambiguousPlans,
                review.sharedRoutes, review.ambiguousRoutes, review.invalidLinks,
                routeLinkRepairCandidates(links.keys().asSequence().associateWith { links.getString(it) }, routes.map { it.id }, existingPlanIds))
        }
    }

    /** Explicit single-link repair; both local source locks held until durable confirmation.
     * Never delete a plan, route, or other reference. No distributed transaction claimed. */
    internal fun repairMissingLink(planner: ru.dikora.app.data.planner.SharedPreferencesPlannerStorage,
        expected: RouteLinkRepairCandidate): Result<Unit> = withRestoreDocumentWrite({ Result.failure(IllegalStateException("Запись временно заблокирована.")) }) {
        runCatching {
            planner.withStablePlans { plans ->
                synchronized(lock) {
                    val routes = read()
                    val raw = readLinks()
                    val links = raw.keys().asSequence().associateWith { raw.getString(it) }
                    check(canRepairRouteLink(expected, links, routes.map { it.id }, plans.map { it.id })) {
                        "Связь или данные изменились. Обнови диагностику."
                    }
                    check(prefs.edit().remove("plan_route:" + expected.planId).commit()) {
                        "Запись на диск не подтверждена. Обнови диагностику перед повтором."
                    }
                    val observed = readLinks()
                    check(observed.keys().asSequence().associateWith { observed.getString(it) } == links - expected.planId && read() == routes) {
                        "Результат записи не подтверждён. Обнови диагностику."
                    }
                }
            }
        }
    }

    /** Read-only import preview; never changes local preferences. */
    fun previewImport(snapshot: JSONObject): Result<RouteImportPreview> = synchronized(lock) {
        runCatching {
            val (stable, local, incoming) = prepareImport(snapshot)
            previewImport(stable, local, incoming).getOrThrow()
        }
    }

    private fun previewImport(snapshot: JSONObject, localRoutes: List<SavedRoute>, incoming: List<SavedRoute>): Result<RouteImportPreview> =
        runCatching {
            require(ru.dikora.app.data.core.StoredNumbers.exactInt(snapshot.get("schemaVersion")) == 1)
            val local = localRoutes.associateBy { it.id }
            val links = snapshot.getJSONObject("planLinks")
            val incomingIds = incoming.mapTo(hashSetOf()) { it.id }
            val dangling = mutableListOf<String>()
            val conflictingLinks = mutableListOf<String>()
            links.keys().forEach { planId ->
                require(planId.isNotBlank())
                val routeId = links.get(planId) as String
                require(routeId.isNotBlank())
                if (routeId !in incomingIds && routeId !in local) dangling.add(planId)
                val existing = prefs.getString("plan_route:" + planId, null)
                if (existing != null && existing != routeId) conflictingLinks.add(planId)
            }
            RouteImportPreview(
                incoming.count { it.id !in local },
                incoming.count { local[it.id] == it },
                incoming.filter { it.id in local && local[it.id] != it }.map { it.id },
                dangling.sorted(), conflictingLinks.sorted()
            )
        }

    private data class PreparedImport(val snapshot: JSONObject, val local: List<SavedRoute>, val incoming: List<SavedRoute>)

    private fun prepareImport(snapshot: JSONObject): PreparedImport {
        val raw = snapshot.toString()
        guardBackupJson(raw, '{')
        val stable = JSONObject(raw)
        requireKnownFields(stable, SNAPSHOT_FIELDS)
        return PreparedImport(stable, read(forMutation = true),
            decodeLibrary(stable.getJSONObject("library"), forMutation = true))
    }

    /** Additive import only. Rechecks conflicts under the same lock as the write. */
    fun mergeImport(snapshot: JSONObject, existingPlanIds: Set<String>): Result<RouteImportPreview> =
        mergeImport(snapshot, existingPlanIds, null)

    internal fun mergeImport(snapshot: JSONObject, existingPlanIds: Set<String>,
        claimWrite: (() -> Unit)?): Result<RouteImportPreview> = withRestoreDocumentWrite({ Result.failure(IllegalStateException("Запись временно заблокирована.")) }) {
        synchronized(lock) {
            runCatching {
                val (stable, local, incoming) = prepareImport(snapshot)
                val preview = previewImport(stable, local, incoming).getOrThrow()
                require(preview.conflictingRouteIds.isEmpty() && preview.danglingPlanIds.isEmpty() &&
                    preview.conflictingPlanIds.isEmpty()) { "Импорт содержит конфликты" }
                val links = stable.getJSONObject("planLinks")
                require(links.keys().asSequence().all { it in existingPlanIds }) { "Экспедиция не найдена" }
                // An identical import still needs durable confirmation after an uncertain write.
                val ids = local.mapTo(hashSetOf()) { it.id }
                val updated = local + incoming.filter { it.id !in ids }
                val encoded = encodeLibrary(updated)
                confirmWrite(claimWrite, json = true) {
                    val editor = prefs.edit().putString("routes", encoded)
                    links.keys().forEach { planId -> editor.putString("plan_route:" + planId, links.get(planId) as String) }
                    check(editor.commit()) { "Запись импорта на диск не подтверждена" }
                    check(read() == updated &&
                        links.keys().asSequence().all { prefs.getString("plan_route:" + it, null) == links.getString(it) }) {
                        "Импорт не подтверждён повторным чтением"
                    }
                }
                preview
            }
        }
    }

    private fun readLinks(): JSONObject {
        val links = JSONObject()
        prefs.all.entries.filter { it.key.startsWith("plan_route:") }.sortedBy { it.key }.forEach { (key, value) ->
            val planId = key.removePrefix("plan_route:")
            require(planId.isNotBlank())
            require(value is String && value.isNotBlank())
            links.put(planId, value)
        }
        return links
    }

    private fun read(forMutation: Boolean = false): List<SavedRoute> {
        val raw = prefs.getString("routes", null) ?: return emptyList()
        guardBackupJson(raw, '{')
        return decodeLibrary(JSONObject(raw), forMutation)
    }

    private fun decodeLibrary(root: JSONObject, forMutation: Boolean = false): List<SavedRoute> {
        if (forMutation) requireKnownFields(root, LIBRARY_FIELDS)
        require(ru.dikora.app.data.core.StoredNumbers.exactInt(root.get("version")) == 1) { "Неизвестная версия маршрутов" }
        val array = root.getJSONArray("routes")
        val routes = (0 until array.length()).map { i ->
            val row = array.getJSONObject(i)
            if (forMutation) requireKnownFields(row, ROUTE_FIELDS)
            val stops = row.getJSONArray("stops")
            require(stops.length() <= 500)
            SavedRoute(row.get("id") as String, row.get("title") as String, (0 until stops.length()).map { j ->
                val stop = stops.getJSONObject(j)
                if (forMutation) requireKnownFields(stop, STOP_FIELDS)
                require(stop.has("lat") && stop.has("lon")) { "Координаты отсутствуют в записи" }
                val point = if (stop.isNull("lat") && stop.isNull("lon")) null else
                    PlaceCoordinates((stop.get("lat") as Number).toDouble(), (stop.get("lon") as Number).toDouble())
                RouteStop(stop.get("id") as String, stop.get("title") as String, point)
            }, row.get("returnToStart") as Boolean).also(::validate)
        }
        require(routes.map { it.id }.distinct().size == routes.size)
        return routes
    }

    private fun validate(route: SavedRoute) {
        require(route.id.isNotBlank() && route.title.isNotBlank())
        require(route.stops.size <= 500)
        require(route.stops.all { it.id.isNotBlank() && it.title.isNotBlank() })
        require(route.stops.map { it.id }.distinct().size == route.stops.size)
        require(route.stops.all { stop -> stop.coordinates?.let { OfflineGeodesy.leg(it,it) != null } ?: true })
    }

    private fun canonicalNewRouteZeros(route: SavedRoute): SavedRoute {
        val negativeZero = (-0.0).toRawBits()
        return route.copy(stops = route.stops.map { stop ->
            val point = stop.coordinates ?: return@map stop
            val latitude = if (point.latitude.toRawBits() == negativeZero) 0.0 else point.latitude
            val longitude = if (point.longitude.toRawBits() == negativeZero) 0.0 else point.longitude
            if (latitude.toRawBits() == point.latitude.toRawBits() && longitude.toRawBits() == point.longitude.toRawBits()) stop
            else stop.copy(coordinates = PlaceCoordinates(latitude, longitude))
        })
    }

    private fun encodeLibrary(routes: List<SavedRoute>): String {
        val array = JSONArray()
        routes.forEach { route ->
            val stops = JSONArray()
            route.stops.forEach { stop ->
                stops.put(JSONObject().put("id",stop.id).put("title",stop.title)
                    .put("lat",stop.coordinates?.latitude ?: JSONObject.NULL)
                    .put("lon",stop.coordinates?.longitude ?: JSONObject.NULL))
            }
            array.put(JSONObject().put("id",route.id).put("title",route.title)
                .put("returnToStart",route.returnToStart).put("stops",stops))
        }
        return JSONObject().put("version",1).put("routes",array).toString().also {
            guardBackupJson(it, '{', maxDepth = 5)
            require(decodeLibrary(JSONObject(it), forMutation = true) == routes) {
                "Маршруты не проходят проверку перед записью."
            }
        }
    }

    private fun write(routes: List<SavedRoute>, claimWrite: (() -> Unit)? = null) {
        // A readable newer document may contain fields this version cannot preserve.
        read(forMutation = true)
        val encoded = encodeLibrary(routes)
        confirmWrite(claimWrite, json = false) {
            check(prefs.edit().putString("routes", encoded).commit()) { "Запись маршрутов на диск не подтверждена" }
            check(read() == routes) { "Запись маршрутов не подтверждена повторным чтением" }
        }
    }

    // Both callers hold the same route lock and restore guard through readback.
    private fun confirmWrite(claim: (() -> Unit)?, json: Boolean, commitAndVerify: () -> Unit) {
        if (claim == null) return commitAndVerify()
        claim()
        val receipt = EditorReceipt((lastEditorWrite.value?.number ?: 0L) + 1L, json, EditorWrite.WRITING)
        lastEditorWrite.value = receipt
        var confirmed = false
        try {
            commitAndVerify()
            confirmed = true
        } finally {
            lastEditorWrite.value = receipt.copy(state =
                if (confirmed) EditorWrite.CONFIRMED else EditorWrite.UNCONFIRMED)
        }
    }

    private fun requireKnownFields(value: JSONObject, known: Set<String>) {
        require(value.keys().asSequence().all { it in known }) {
            "Маршруты содержат неизвестные поля. Изменение заблокировано для сохранности данных."
        }
    }

    private companion object {
        val lock = Any()
        val SNAPSHOT_FIELDS = setOf("schemaVersion", "library", "planLinks")
        val LIBRARY_FIELDS = setOf("version", "routes")
        val ROUTE_FIELDS = setOf("id", "title", "returnToStart", "stops")
        val STOP_FIELDS = setOf("id", "title", "lat", "lon")
    }
}
