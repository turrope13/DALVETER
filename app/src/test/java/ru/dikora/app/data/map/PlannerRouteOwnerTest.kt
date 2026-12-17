package ru.dikora.app.data.map

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.planner.*
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlannerRouteOwnerTest {
    private val app = ApplicationProvider.getApplicationContext<Context>()
    private val prefix = "planner_route_owner_${UUID.randomUUID()}_"
    private val context = object : ContextWrapper(app) {
        override fun getApplicationContext(): Context = this
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
            app.getSharedPreferences(prefix + name, mode)
    }
    private val planner = SharedPreferencesPlannerStorage(context)
    private val repository = PlannerRepository(planner)
    private val routes = RouteStore(context)
    private val route = SavedRoute("fixture-route", "Synthetic route", emptyList(), false)
    private val replacement = SavedRoute("replacement-route", "Replacement route", emptyList(), false)
    private val owner = UUID.fromString("00000000-0000-4000-8000-000000000001")

    @Test fun routePickerRejectsNeverCreatedOwnerThenRecoversAndRoundTripsScheduleAndDiaryLinks() = runBlocking {
        routes.save(route).getOrThrow()
        routes.save(replacement).getOrThrow()
        val before = routes.exportSnapshot().getOrThrow().toString()
        val absent = routes.changePlanLinkForExistingPlan(planner, owner.toString(), null, route.id)
        assertTrue("Cannot add a route to a plan that is not in durable PLANNER", absent.isFailure)
        assertEquals(before, RouteStore(context).exportSnapshot().getOrThrow().toString())

        val created = repository.save(draft(), owner).getOrThrow()
        val withDiary = repository.linkOuting(created.id, "fixture-diary").getOrThrow()
        val next = repository.save(
            draft(withDiary.id, withDiary.updatedAt, startsAt = 1_900_100_000_000L).copy(placeId = "fixture-place"),
            owner
        ).getOrThrow()
        assertEquals(withDiary.id, next.id)
        assertEquals(withDiary.linkedOutingIds, next.linkedOutingIds)
        routes.changePlanLinkForExistingPlan(planner, next.id, null, route.id).getOrThrow()
        routes.changePlanLinkForExistingPlan(planner, next.id, route.id, replacement.id).getOrThrow()
        assertTrue(routes.changePlanLinkForExistingPlan(planner, next.id, route.id, route.id).isFailure)

        val read = (SharedPreferencesPlannerStorage(context).load() as PlannerLoadResult.Success).plans.single()
        val durableRoutes = RouteStore(context).loadForPlan(next.id).getOrThrow()
        assertEquals(next, read)
        assertEquals("fixture-place", read.placeId)
        assertEquals(listOf("fixture-diary"), read.linkedOutingIds)
        assertEquals(replacement.id, durableRoutes.linkedRouteId)
        assertEquals(listOf(route, replacement), durableRoutes.routes)
    }

    @Test fun unreadableOwnerDocumentRejectsRouteSelectionWithoutTouchingEitherStore() {
        routes.save(route).getOrThrow()
        val routeBytes = routes.exportSnapshot().getOrThrow().toString()
        val prefs = context.getSharedPreferences(SharedPreferencesPlannerStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val damaged = "{\"version\":1,\"plans\":[\"not an actual plan\"]}"
        assertTrue(prefs.edit().putString("plans_v1", damaged).commit())
        assertTrue(planner.load() is PlannerLoadResult.Failure)
        val denied = routes.changePlanLinkForExistingPlan(planner, owner.toString(), null, route.id)
        assertTrue(denied.isFailure)
        assertEquals(routeBytes, RouteStore(context).exportSnapshot().getOrThrow().toString())
        assertEquals(damaged, prefs.getString("plans_v1", null))
    }

    private fun draft(id: String? = null, expected: Long? = null, startsAt: Long = 1_900_000_000_000L) =
        PlannerPlanDraft(
            id = id, title = "Synthetic expedition", type = PlannerTripType.REST, startsAt = startsAt,
            durationMinutes = 90, placeId = null, notes = "", goals = "", status = PlannerStatus.PLANNED,
            gearKitIds = emptySet(), expectedUpdatedAt = expected
        )
}
