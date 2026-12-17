package ru.dikora.app.data.map

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.PlaceCoordinates

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class RouteSignedZeroStorageTest {
    private val prefs = ApplicationProvider.getApplicationContext<Context>()
        .getSharedPreferences("synthetic_route_zero_test", Context.MODE_PRIVATE)
    private val stored = SavedRoute("existing", "Контроль", listOf(
        RouteStop("one", "Первая", PlaceCoordinates(0.0, 1.5)),
        RouteStop("two", "Вторая", PlaceCoordinates(2.25, 0.0))
    ))

    @Test fun ordinaryRouteSavesAndReopensExactly() {
        val store = RouteStore(prefs)
        store.saveIfUnchanged(stored, null).getOrThrow()
        assertEquals(listOf(stored), RouteStore(prefs).load().getOrThrow())
    }

    @Test fun gpxRouteWithSignedZeroSavesWithoutChangingExistingRoute() {
        val gpx = """<gpx xmlns="http://www.topografix.com/GPX/1/1" version="1.1">
            <rte><name>Проба GPX</name><rtept lat="-0.0" lon="2.25"/><rtept lat="1.5" lon="-0"/></rte></gpx>"""
        val imported = decodeRouteGpx(gpx.toByteArray())
        checkImported(SavedRoute("imported-gpx", imported.title,
            imported.points.mapIndexed { i, p -> RouteStop("gpx-$i", p.title, p.coordinates) }))
    }

    @Test fun kmlRouteWithSignedZeroSavesWithoutChangingExistingRoute() {
        val kml = """<kml xmlns="http://www.opengis.net/kml/2.2"><Placemark><name>Проба KML</name>
            <LineString><coordinates>2.25,-0.0 -0,1.5</coordinates></LineString></Placemark></kml>"""
        val imported = decodeRouteKml(kml.toByteArray())
        checkImported(SavedRoute("imported-kml", imported.title,
            imported.points.mapIndexed { i, p -> RouteStop("kml-$i", "Точка", p) }))
    }

    @Test fun existingRouteEditStillFailsClosedOnNonCanonicalCoordinateAndRetainsBytes() {
        val store = RouteStore(prefs)
        store.saveIfUnchanged(stored, null).getOrThrow()
        val before = requireNotNull(prefs.getString("routes", null))
        val changed = stored.copy(stops = listOf(
            stored.stops[0].copy(coordinates = PlaceCoordinates(-0.0, 1.5)), stored.stops[1]
        ))
        assertTrue(store.saveIfUnchanged(changed, stored).isFailure)
        assertEquals(before, prefs.getString("routes", null))
        assertEquals(listOf(stored), RouteStore(prefs).load().getOrThrow())
    }

    @Test fun preexistingNegativeZeroLibraryIsNeverSilentlyRewrittenByNewSave() {
        val legacy = """{"version":1,"routes":[{"id":"legacy","title":"Контроль","returnToStart":false,"stops":[{"id":"one","title":"Точка","lat":-0.0,"lon":1.5}]}]}"""
        check(prefs.edit().putString("routes", legacy).commit())
        val store = RouteStore(prefs)
        assertEquals((-0.0).toRawBits(), store.load().getOrThrow().single().stops.single().coordinates!!.latitude.toRawBits())
        assertTrue(store.saveIfUnchanged(stored, null).isFailure)
        assertEquals(legacy, prefs.getString("routes", null))
    }

    private fun checkImported(route: SavedRoute) {
        val store = RouteStore(prefs)
        store.saveIfUnchanged(stored, null).getOrThrow()
        val before = requireNotNull(prefs.getString("routes", null))
        val first = requireNotNull(route.stops[0].coordinates)
        val second = requireNotNull(route.stops[1].coordinates)
        assertEquals((-0.0).toRawBits(), first.latitude.toRawBits())
        assertEquals((-0.0).toRawBits(), second.longitude.toRawBits())
        val result = store.saveIfUnchanged(route, null)
        if (result.isFailure) {
            assertEquals(before, prefs.getString("routes", null))
            assertEquals(listOf(stored), RouteStore(prefs).load().getOrThrow())
        }
        assertTrue("new route failed while existing library remained byte-identical: ${result.exceptionOrNull()}", result.isSuccess)
        val loaded = RouteStore(prefs).load().getOrThrow()
        assertEquals(stored, loaded.first())
        val reopened = loaded[1]
        assertEquals(route.copy(stops = listOf(
            route.stops[0].copy(coordinates = PlaceCoordinates(0.0, 2.25)),
            route.stops[1].copy(coordinates = PlaceCoordinates(1.5, 0.0))
        )), reopened)
    }
}
