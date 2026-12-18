package ru.dikora.app.data.map

import android.content.Context
import android.content.SharedPreferences
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.json.JSONObject
import ru.dikora.app.data.PlaceCoordinates

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RouteImportTest {
    private val store = RouteStore(RuntimeEnvironment.getApplication())
    private fun route(id: String, title: String = id) = SavedRoute(id, title,
        listOf(RouteStop("a", "A", PlaceCoordinates(0.0, 0.0)), RouteStop("b", "B", null)))

    @Test fun identicalImportIsIdempotent() {
        store.save(route("one")).getOrThrow()
        val snapshot = store.exportSnapshot().getOrThrow()
        assertEquals(1, store.mergeImport(snapshot, emptySet()).getOrThrow().identicalRoutes)
        assertEquals(listOf(route("one")), store.load().getOrThrow())
    }

    @Test fun conflictingRouteDoesNotOverwrite() {
        store.save(route("one")).getOrThrow()
        val snapshot = store.exportSnapshot().getOrThrow()
        store.save(route("one", "local")).getOrThrow()
        assertEquals(listOf("one"), store.previewImport(snapshot).getOrThrow().conflictingRouteIds)
        assertTrue(store.mergeImport(snapshot, emptySet()).isFailure)
        assertEquals("local", store.load().getOrThrow().single().title)
    }

    @Test fun newRoutePreservesLocalLibrary() {
        store.save(route("incoming")).getOrThrow()
        val snapshot = store.exportSnapshot().getOrThrow()
        store.delete("incoming").getOrThrow()
        store.save(route("local")).getOrThrow()
        assertEquals(1, store.mergeImport(snapshot, emptySet()).getOrThrow().newRoutes)
        assertEquals(setOf("incoming", "local"), store.load().getOrThrow().map { it.id }.toSet())
    }

    @Test fun missingPlanBlocksImport() {
        store.save(route("one")).getOrThrow()
        store.linkPlan("plan", "one").getOrThrow()
        val snapshot = store.exportSnapshot().getOrThrow()
        store.linkPlan("plan", null).getOrThrow()
        assertTrue(store.mergeImport(snapshot, emptySet()).isFailure)
        assertNull(store.linkedRouteId("plan").getOrThrow())
        store.mergeImport(snapshot, setOf("plan")).getOrThrow()
        assertEquals("one", store.linkedRouteId("plan").getOrThrow())
    }

    @Test fun danglingRouteBlocksImport() {
        val snapshot = store.exportSnapshot().getOrThrow()
        snapshot.getJSONObject("planLinks").put("plan", "missing")
        assertEquals(listOf("plan"), store.previewImport(snapshot).getOrThrow().danglingPlanIds)
        assertTrue(store.mergeImport(snapshot, setOf("plan")).isFailure)
    }

    @Test fun linkedRouteCannotBeDeletedUntilExplicitlyUnlinked() {
        store.save(route("one")).getOrThrow()
        store.linkPlan("plan-a", "one").getOrThrow()
        store.linkPlan("plan-b", "one").getOrThrow()
        assertTrue(store.delete("one").isFailure)
        assertEquals("one", store.linkedRouteId("plan-a").getOrThrow())
        store.linkPlan("plan-a", null).getOrThrow()
        assertTrue(store.delete("one").isFailure)
        val snapshot = store.loadForPlan("plan-b").getOrThrow()
        assertEquals(listOf(route("one")), snapshot.routes)
        assertEquals("one", snapshot.linkedRouteId)
        store.linkPlan("plan-b", null).getOrThrow()
        store.delete("one").getOrThrow()
        assertTrue(store.load().getOrThrow().isEmpty())
    }

    @Test fun stalePlanLinkChangeDoesNotOverwriteAnotherSelection() {
        store.save(route("one")).getOrThrow()
        store.save(route("two")).getOrThrow()
        store.linkPlan("plan", "one").getOrThrow()
        val snapshot = store.loadForPlan("plan").getOrThrow()
        store.linkPlan("plan", "two").getOrThrow()
        assertTrue(store.changePlanLink("plan", snapshot.linkedRouteId, null).isFailure)
        assertEquals("two", store.linkedRouteId("plan").getOrThrow())
    }

    @Test fun staleEditorCannotOverwriteChangedRoute() {
        val first = route("one")
        store.save(first).getOrThrow()
        val second = RouteStore(RuntimeEnvironment.getApplication())
        second.save(first.copy(title = "New version")).getOrThrow()
        assertTrue(store.saveIfUnchanged(first.copy(title = "Stale edit"), first).isFailure)
        assertEquals("New version", store.load().getOrThrow().single().title)
    }

    @Test fun staleEditorCannotResurrectDeletedRouteOrReplaceExistingId() {
        val first = route("one")
        store.save(first).getOrThrow()
        assertTrue(store.saveIfUnchanged(first.copy(title = "Collision"), null).isFailure)
        store.delete(first.id).getOrThrow()
        assertTrue(store.saveIfUnchanged(first.copy(title = "Stale"), first).isFailure)
        assertTrue(store.load().getOrThrow().isEmpty())
        val copy = first.copy(id = "copy")
        store.saveIfUnchanged(copy, null).getOrThrow()
        assertEquals(listOf(copy), store.load().getOrThrow())
    }

    @Test fun conditionalDeletionChecksContentAndCurrentLinks() {
        val first = route("one")
        store.save(first).getOrThrow()
        val changed = first.copy(title = "Changed")
        store.saveIfUnchanged(changed, first).getOrThrow()
        assertTrue(store.deleteIfUnchanged(first).isFailure)
        store.linkPlan("plan", changed.id).getOrThrow()
        assertTrue(store.deleteIfUnchanged(changed).isFailure)
        assertEquals(listOf(changed), store.load().getOrThrow())
        store.linkPlan("plan", null).getOrThrow()
        store.deleteIfUnchanged(changed).getOrThrow()
        assertTrue(store.load().getOrThrow().isEmpty())
    }

    @Test fun unchangedSaveAndIdenticalImportStillRequireDiskConfirmation() {
        val existing = route("one")
        store.save(existing).getOrThrow()
        val snapshot = store.exportSnapshot().getOrThrow()
        val actual = RuntimeEnvironment.getApplication().getSharedPreferences("dikora_routes_v1", Context.MODE_PRIVATE)
        val failing = object : SharedPreferences by actual {
            override fun edit(): SharedPreferences.Editor {
                val delegate = actual.edit()
                return object : SharedPreferences.Editor by delegate {
                    override fun putString(key: String?, value: String?): SharedPreferences.Editor {
                        delegate.putString(key, value)
                        return this
                    }
                    override fun commit(): Boolean = false
                }
            }
        }
        val uncertain = RouteStore(failing)
        assertTrue(uncertain.saveIfUnchanged(existing, existing).isFailure)
        assertTrue(uncertain.mergeImport(snapshot, emptySet()).isFailure)
        assertEquals(listOf(existing), store.load().getOrThrow())
    }

    @Test fun routeLibraryStillReadableWhenLinkSidecarIsDamaged() {
        val existing = route("one")
        store.save(existing).getOrThrow()
        val prefs = RuntimeEnvironment.getApplication().getSharedPreferences("dikora_routes_v1", Context.MODE_PRIVATE)
        assertTrue(prefs.edit().putInt("plan_route:plan", 42).commit())
        val snapshot = store.loadLibraryWithLinks().getOrThrow()
        assertEquals(listOf(existing), snapshot.routes)
        assertTrue(snapshot.planLinks.isFailure)
    }

    @Test fun routeLinkDiagnosticsPreserveDuplicatePlanIdentities() {
        store.save(route("one")).getOrThrow()
        store.linkPlan("plan-a", "one").getOrThrow()
        store.linkPlan("plan-b", "one").getOrThrow()
        val snapshot = store.loadLibraryWithLinks().getOrThrow()
        assertEquals(mapOf("plan-a" to "one", "plan-b" to "one"), snapshot.planLinks.getOrThrow())
        val report = store.inspectIntegrity(listOf("plan-a", "plan-a")).getOrThrow()
        assertEquals(1, report.ambiguousPlanLinks)
        assertEquals(1, report.missingPlanLinks)
        assertEquals(1, report.sharedRoutes)
    }

    @Test fun explicitRepairRemovesOnlyConfirmedOrphan() {
        val existing = route("one")
        store.save(existing).getOrThrow()
        store.linkPlan("deleted", "one").getOrThrow()
        store.linkPlan("other", "one").getOrThrow()
        val planner = ru.dikora.app.data.planner.SharedPreferencesPlannerStorage(RuntimeEnvironment.getApplication())
        val candidate = store.inspectIntegrity(emptyList()).getOrThrow().repairCandidates.single { it.planId == "deleted" }
        store.repairMissingLink(planner, candidate).getOrThrow()
        assertNull(store.linkedRouteId("deleted").getOrThrow())
        assertEquals("one", store.linkedRouteId("other").getOrThrow())
        assertEquals(listOf(existing), store.load().getOrThrow())
        assertTrue(store.repairMissingLink(planner, candidate).isFailure)
    }

    @Test fun repairRejectsChangedTarget() {
        store.save(route("one")).getOrThrow()
        store.save(route("two")).getOrThrow()
        store.linkPlan("deleted", "one").getOrThrow()
        val candidate = store.inspectIntegrity(emptyList()).getOrThrow().repairCandidates.single()
        store.linkPlan("deleted", "two").getOrThrow()
        val planner = ru.dikora.app.data.planner.SharedPreferencesPlannerStorage(RuntimeEnvironment.getApplication())
        assertTrue(store.repairMissingLink(planner, candidate).isFailure)
        assertEquals("two", store.linkedRouteId("deleted").getOrThrow())
    }

    @Test fun newerRouteFieldsRemainReadableButAreNeverSilentlyDiscarded() {
        val existing = route("one")
        store.save(existing).getOrThrow()
        val prefs = RuntimeEnvironment.getApplication().getSharedPreferences("dikora_routes_v1", Context.MODE_PRIVATE)
        val snapshot = store.exportSnapshot().getOrThrow()
        val library = snapshot.getJSONObject("library")
        library.getJSONArray("routes").getJSONObject(0).getJSONArray("stops")
            .getJSONObject(0).put("future", "keep")
        val raw = library.toString()
        assertTrue(prefs.edit().putString("routes", raw).commit())
        assertEquals(listOf(existing), store.load().getOrThrow())
        assertTrue(store.save(existing.copy(title = "Changed")).isFailure)
        assertTrue(store.delete(existing.id).isFailure)
        assertTrue(store.mergeImport(snapshot, emptySet()).isFailure)
        assertEquals(raw, prefs.getString("routes", null))
    }

    @Test fun trailingRouteContentCannotBeOverwritten() {
        store.save(route("one")).getOrThrow()
        val prefs = RuntimeEnvironment.getApplication().getSharedPreferences("dikora_routes_v1", Context.MODE_PRIVATE)
        val raw = prefs.getString("routes", null) + " trailing"
        assertTrue(prefs.edit().putString("routes", raw).commit())
        assertTrue(store.load().isFailure)
        assertTrue(store.save(route("two")).isFailure)
        assertEquals(raw, prefs.getString("routes", null))
    }

    @Test fun unknownIncomingFieldsAreNotDiscardedOnImport() {
        store.save(route("one")).getOrThrow()
        val snapshot = store.exportSnapshot().getOrThrow()
        snapshot.getJSONObject("library").put("future", "keep")
        assertTrue(store.mergeImport(snapshot, emptySet()).isFailure)
        assertEquals(listOf(route("one")), store.load().getOrThrow())
    }

    @Test fun importPreviewRejectsUnknownFieldsWithoutHidingSavedRoutesOrChangingBytes() {
        val saved = route("saved")
        store.save(saved).getOrThrow()
        val exported = store.exportSnapshot().getOrThrow()
        val prefs = RuntimeEnvironment.getApplication().getSharedPreferences("dikora_routes_v1", Context.MODE_PRIVATE)
        val original = prefs.getString("routes", null)
        val unsupportedRoot = JSONObject(exported.toString()).put("future", "keep")
        val unsupportedStop = JSONObject(exported.toString()).apply {
            getJSONObject("library").getJSONArray("routes").getJSONObject(0)
                .getJSONArray("stops").getJSONObject(0).put("future", "keep")
        }
        for (incoming in listOf(unsupportedRoot, unsupportedStop)) {
            assertTrue(store.previewImport(incoming).isFailure)
            assertTrue(store.mergeImport(incoming, emptySet()).isFailure)
            assertEquals(original, prefs.getString("routes", null))
        }
        val localFuture = unsupportedStop.getJSONObject("library").toString()
        assertTrue(prefs.edit().putString("routes", localFuture).commit())
        val reopened = RouteStore(RuntimeEnvironment.getApplication())
        assertEquals(listOf(saved), reopened.load().getOrThrow())
        assertTrue(reopened.previewImport(exported).isFailure)
        assertTrue(reopened.mergeImport(exported, emptySet()).isFailure)
        assertEquals(localFuture, prefs.getString("routes", null))
    }

    @Test fun repeatedImportOfMaximumRoutePreservesStopIdsLinksAndCoordinateEdgesAcrossInstances() {
        val stops = List(500) { i ->
            RouteStop("stop-$i", "Точка $i", PlaceCoordinates(if (i % 2 == 0) -90.0 else 90.0,
                if (i % 2 == 0) -180.0 else 180.0))
        }
        val saved = SavedRoute("route-limit", "Маршрут", stops, true)
        store.save(saved).getOrThrow()
        store.linkPlan("plan", saved.id).getOrThrow()
        val exported = store.exportSnapshot().getOrThrow()
        store.linkPlan("plan", null).getOrThrow()
        store.delete(saved.id).getOrThrow()
        assertEquals(1, store.previewImport(exported).getOrThrow().newRoutes)
        assertEquals(1, store.mergeImport(exported, setOf("plan")).getOrThrow().newRoutes)
        val reopened = RouteStore(RuntimeEnvironment.getApplication())
        assertEquals(1, reopened.previewImport(exported).getOrThrow().identicalRoutes)
        assertEquals(1, reopened.mergeImport(exported, setOf("plan")).getOrThrow().identicalRoutes)
        val restored = RouteStore(RuntimeEnvironment.getApplication()).loadForPlan("plan").getOrThrow()
        assertEquals(listOf(saved), restored.routes)
        assertEquals(saved.id, restored.linkedRouteId)
    }

    @Test fun documentDecoderRejectsDuplicatesBeforeParsingAndKeepsValidWrapperSupport() {
        val raw = """{"schemaVersion":1,"library":{"version":1,"routes":[]},"planLinks":{}}"""
        val ambiguous = raw.replace("\"version\":1", "\"version\":2,\"version\":1")
        assertEquals(1, JSONObject(ambiguous).getJSONObject("library").getInt("version"))
        for (value in listOf(ambiguous, """{"routeStudioSnapshot":$ambiguous}""", "$raw trailing")) {
            assertTrue(runCatching { decodeRouteImportSnapshot(value.toByteArray()) }.isFailure)
        }
        val expected = decodeRouteImportSnapshot(raw.toByteArray())
        val wrapped = decodeRouteImportSnapshot("""{"routeStudioSnapshot":$raw}""".toByteArray())
        assertEquals(expected.toString(), wrapped.toString())
        assertEquals(0, store.previewImport(wrapped).getOrThrow().newRoutes)
    }

    @Test fun documentDecoderDoesNotPublishParsedSnapshotAfterCancellation() {
        val raw = """{"schemaVersion":1,"library":{"version":1,"routes":[]},"planLinks":{}}"""
        val cancelled = java.util.concurrent.CancellationException("cancelled after parse")
        var checkpoints = 0
        val outcome = runCatching {
            decodeRouteImportSnapshot(raw.toByteArray()) { if (++checkpoints == 4) throw cancelled }
        }
        assertSame(cancelled, outcome.exceptionOrNull())
    }

    @Test fun stringVersionIsRejected() {
        val snapshot = JSONObject(store.exportSnapshot().getOrThrow().toString()).put("schemaVersion", "1")
        assertTrue(store.previewImport(snapshot).isFailure)
    }
}
