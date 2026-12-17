package ru.dikora.app.data.map

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import ru.dikora.app.data.PlaceCoordinates

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RouteTransferDocumentTest {
    private val sourcePrefs = prefs("route-transfer-source")
    private val destinationPrefs = prefs("route-transfer-destination")
    private val source = RouteStore(sourcePrefs)
    private val destination = RouteStore(destinationPrefs)
    private val route = SavedRoute("stable route", "Выезд к реке 🧭",
        listOf(RouteStop("east", "Старт", PlaceCoordinates(54.0, 179.5)),
            RouteStop("west", "Западный берег", PlaceCoordinates(54.1, -179.5)),
            RouteStop("pending", "Запланированная остановка", null)), true)

    @Test fun linkedRouteTransfersThroughExportedDocumentWithoutMovingPlanLinks() {
        source.save(route).getOrThrow()
        source.linkPlan("source-plan", route.id).getOrThrow()
        destination.save(route.copy(id = "local-route", title = "Местный маршрут")).getOrThrow()
        destination.linkPlan("local-plan", "local-route").getOrThrow()
        val beforeSource = sourcePrefs.all.toMap()
        val beforePreview = destinationPrefs.all.toMap()

        val full = source.exportSnapshot().getOrThrow()
        val bytes = source.exportRouteTransferSnapshot().getOrThrow().toString().toByteArray(Charsets.UTF_8)
        val transferred = decodeRouteImportSnapshot(bytes)
        assertEquals(1, transferred.getInt("schemaVersion"))
        assertEquals(full.getJSONObject("library").toString(), transferred.getJSONObject("library").toString())
        assertEquals(route.id, full.getJSONObject("planLinks").getString("source-plan"))
        assertEquals(0, transferred.getJSONObject("planLinks").length())
        assertEquals(1, destination.previewImport(transferred).getOrThrow().newRoutes)
        assertEquals(beforePreview, destinationPrefs.all)
        destination.mergeImport(transferred, emptySet()).getOrThrow()

        assertEquals(route, destination.load().getOrThrow().single { it.id == route.id })
        assertEquals("local-route", destination.linkedRouteId("local-plan").getOrThrow())
        assertNull(destination.linkedRouteId("source-plan").getOrThrow())
        assertEquals(beforeSource, sourcePrefs.all)
        assertEquals(1, destination.previewImport(transferred).getOrThrow().identicalRoutes)
    }

    @Test fun damagedPlannerSidecarDoesNotBlockRouteOnlyTransferOrGetOverwritten() {
        source.save(route).getOrThrow()
        assertTrue(sourcePrefs.edit().putInt("plan_route:broken", 17).commit())
        val originalBytes = sourcePrefs.getString("routes", null)
        assertTrue(source.exportSnapshot().isFailure)
        val transferred = source.exportRouteTransferSnapshot().getOrThrow()
        assertEquals(0, transferred.getJSONObject("planLinks").length())
        assertEquals(1, destination.previewImport(transferred).getOrThrow().newRoutes)
        assertEquals(17, sourcePrefs.getInt("plan_route:broken", -1))
        assertEquals(originalBytes, sourcePrefs.getString("routes", null))
    }

    @Test fun unsupportedRouteFieldsAreNeverSilentlyDroppedOrSoldAsTransferCompatible() {
        source.save(route).getOrThrow()
        val library = JSONObject(sourcePrefs.getString("routes", null)!!)
        library.getJSONArray("routes").getJSONObject(0).put("futureField", "preserve me")
        assertTrue(sourcePrefs.edit().putString("routes", library.toString()).commit())
        val failure = source.exportRouteTransferSnapshot().exceptionOrNull()
        assertTrue(failure?.message.orEmpty().contains("неизвестные поля"))
        assertEquals("preserve me", source.exportSnapshot().getOrThrow().getJSONObject("library")
            .getJSONArray("routes").getJSONObject(0).getString("futureField"))
        assertEquals(library.toString(), sourcePrefs.getString("routes", null))
    }

    private fun prefs(name: String): SharedPreferences =
        RuntimeEnvironment.getApplication().getSharedPreferences(name, Context.MODE_PRIVATE)
}
