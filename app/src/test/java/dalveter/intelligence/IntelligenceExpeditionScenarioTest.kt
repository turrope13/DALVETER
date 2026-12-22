package dalveter.intelligence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Coverage for expedition planning, scenario cadence and equipment inspection
 * (previously untested): resource/energy/checkpoint planners, multi-day budgets,
 * route comparison, notice diffs, review cadence and equipment states.
 */
class IntelligenceExpeditionScenarioTest {

    private val now = 1_000_000L

    // ---------- ResourcePlanner ----------

    private fun budget(
        id: String = "water",
        available: Double? = 12.0,
        pph: Double? = 0.5,
        reserve: Double = 1.0,
        unit: ResourceUnit = ResourceUnit.LITER,
    ) = ResourceBudget(id, "Ресурс $id", unit, available, pph, reserve)

    @Test
    fun resourceProjectMeetsShortfallAndUnknown() {
        val meets = ResourcePlanner.project(listOf(budget()), people = 2, hours = 10.0).single()
        // required = 0.5 * 2 * 10 + 1 = 11; balance = 12 - 11 = 1
        assertEquals(11.0, meets.required!!, 1e-9)
        assertEquals(1.0, meets.balance!!, 1e-9)
        assertEquals(BudgetState.MEETS_INPUT_PLAN, meets.state)

        val shortfall = ResourcePlanner.project(listOf(budget(available = 10.0)), people = 2, hours = 10.0).single()
        assertEquals(BudgetState.SHORTFALL, shortfall.state)
        assertEquals(-1.0, shortfall.balance!!, 1e-9)

        val unknown = ResourcePlanner.project(listOf(budget(pph = null)), people = 1, hours = 1.0).single()
        assertNull(unknown.required)
        assertEquals(BudgetState.UNKNOWN, unknown.state)
    }

    @Test(expected = IllegalArgumentException::class)
    fun resourceProjectRejectsZeroPeople() {
        ResourcePlanner.project(listOf(budget()), people = 0, hours = 1.0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun resourceProjectRejectsDuplicateIds() {
        ResourcePlanner.project(listOf(budget(id = "x"), budget(id = "x")), people = 1, hours = 1.0)
    }

    // ---------- EnergyPlanner ----------

    private fun device(id: String, watts: Double?, hours: Double, batteryWh: Double?) =
        EnergyDevice(id, watts, hours, batteryWh)

    @Test
    fun energyPlanStatesFollowBankAndUnknowns() {
        val covered = EnergyPlanner.project(
            listOf(device("d1", 10.0, 5.0, 100.0)), bankWh = 200.0, efficiency = 0.5,
        )
        // demand 50 Wh, device battery covers it → external 0; deliverable 100
        assertEquals(BudgetState.MEETS_INPUT_PLAN, covered.state)
        assertEquals(50.0, covered.devices.single().demandWh!!, 1e-9) // watts * hours
        assertEquals(0.0, covered.devices.single().externalWh!!, 1e-9) // battery covers demand
        assertEquals(0.0, covered.knownExternalWh, 1e-9)
        assertEquals(100.0, covered.deliverableWh!!, 1e-9)

        val shortfall = EnergyPlanner.project(
            listOf(device("d1", 20.0, 10.0, 50.0)), bankWh = 100.0, efficiency = 0.5,
        )
        // external = 200 - 50 = 150 > deliverable 50
        assertEquals(BudgetState.SHORTFALL, shortfall.state)

        val unknownBank = EnergyPlanner.project(
            listOf(device("d1", 10.0, 1.0, 100.0)), bankWh = null, efficiency = 1.0,
        )
        assertEquals(BudgetState.UNKNOWN, unknownBank.state)

        val unknownDevice = EnergyPlanner.project(
            listOf(device("d1", null, 1.0, null)), bankWh = 100.0, efficiency = 1.0,
        )
        assertEquals(1, unknownDevice.unknownDevices)
        assertEquals(BudgetState.UNKNOWN, unknownDevice.state)
        assertNull(unknownDevice.devices.single().demandWh)
    }

    @Test(expected = IllegalArgumentException::class)
    fun energyPlannerRejectsEfficiencyAboveOne() {
        EnergyPlanner.project(emptyList(), bankWh = 10.0, efficiency = 1.5)
    }

    // ---------- CheckpointPlanner ----------

    private fun checkpoint(id: String, due: Long, confirmed: Long? = null) =
        Checkpoint(id, "Точка $id", due, confirmed)

    @Test
    fun checkpointStatesCoverFullLifecycle() {
        val notices = CheckpointPlanner.inspect(
            listOf(
                checkpoint("overdue", now - 10),
                checkpoint("due", now + 30),
                checkpoint("upcoming", now + 100_000),
                checkpoint("confirmed", now - 50, confirmed = now - 5),
                checkpoint("invalid", now + 50, confirmed = now + 500),
            ),
            now, dueWindowSeconds = 60,
        )
        // Sorted by due time: overdue(-10), confirmed(-50? due=now-50)… assert via lookup instead
        val byId = notices.associateBy { it.id }
        assertEquals(CheckpointState.OVERDUE, byId.getValue("overdue").state)
        assertEquals(CheckpointState.DUE, byId.getValue("due").state)
        assertEquals(CheckpointState.UPCOMING, byId.getValue("upcoming").state)
        assertEquals(CheckpointState.CONFIRMED, byId.getValue("confirmed").state)
        assertEquals(CheckpointState.INVALID_TIME, byId.getValue("invalid").state)
        assertEquals(-10L, byId.getValue("overdue").secondsUntilDue)
        assertEquals(5, notices.size)
    }

    @Test
    fun checkpointListIsSortedByDueThenId() {
        val notices = CheckpointPlanner.inspect(
            listOf(checkpoint("b", now + 10), checkpoint("a", now + 10), checkpoint("c", now - 5)),
            now, 60,
        )
        assertEquals(listOf("c", "a", "b"), notices.map { it.id })
    }

    @Test(expected = IllegalArgumentException::class)
    fun checkpointRejectsDuplicateIds() {
        CheckpointPlanner.inspect(listOf(checkpoint("x", now), checkpoint("x", now)), now, 60)
    }

    // ---------- RouteComparison ----------

    @Test
    fun routeComparisonDetectsAddRemoveModifyAndReorder() {
        val a = Leg("a", "A", 10.0, 60)
        val b = Leg("b", "B", 5.0, 30)
        val aChanged = Leg("a", "A", 12.0, 70)
        val change = RouteComparison.compare(listOf(a, b), listOf(b, aChanged))
        assertEquals(emptyList<String>(), change.added)
        assertEquals(emptyList<String>(), change.removed)
        assertEquals(listOf("a"), change.modified)
        assertTrue(change.reordered) // common order [a,b] → [b,a]
        assertEquals(2.0, change.distanceDeltaKm, 1e-9) // 15 → 17
        assertEquals(10L, change.durationDeltaMinutes) // 90 → 100 minutes

        val withNew = RouteComparison.compare(listOf(a), listOf(a, b))
        assertEquals(listOf("b"), withNew.added)
        assertFalse(withNew.reordered)
    }

    // ---------- MultiDayPlanner ----------

    private val days = listOf(
        ExpeditionDay(1, hours = 10.0, people = 2),
        ExpeditionDay(2, hours = 10.0, people = 2),
    )

    @Test
    fun multiDayConsumesCumulativelyAndProtectsReserve() {
        val result = MultiDayPlanner.project(days, listOf(budget(available = 100.0, pph = 1.0, reserve = 5.0))).single()
        // day1: consumed 20 → balance 100-20-5 = 75; day2: consumed 40 → 55
        val balances: List<Double> = result.days.map { day -> day.remaining!! }
        assertEquals(listOf(75.0, 55.0), balances)
        assertTrue(result.days.all { it.state == BudgetState.MEETS_INPUT_PLAN })
        assertEquals(45.0, result.totalRequired!!, 1e-9) // consumed 40 + reserve 5
    }

    @Test
    fun multiDayFlagsShortfallAndUnknown() {
        val shortfall = MultiDayPlanner.project(days, listOf(budget(available = 30.0, pph = 1.0, reserve = 5.0))).single()
        assertEquals(listOf(BudgetState.MEETS_INPUT_PLAN, BudgetState.SHORTFALL), shortfall.days.map { it.state })

        val unknown = MultiDayPlanner.project(days, listOf(budget(pph = null))).single()
        assertTrue(unknown.days.all { it.state == BudgetState.UNKNOWN })
        assertNull(unknown.totalRequired)
    }

    @Test(expected = IllegalArgumentException::class)
    fun multiDayRejectsNonSequentialDayNumbers() {
        MultiDayPlanner.project(listOf(ExpeditionDay(2, 10.0, 1)), listOf(budget()))
    }

    // ---------- DeviceDuty / DutyEnergyPlanner ----------

    @Test
    fun dutyDemandIsNullWhenAnyActiveModeLacksWatts() {
        val known = DeviceDuty("d1", listOf(PowerMode(10.0, 2.0), PowerMode(5.0, 1.0)), batteryWh = null)
        assertEquals(25.0, known.demandWh()!!, 1e-9)
        val unknown = DeviceDuty("d2", listOf(PowerMode(10.0, 2.0), PowerMode(null, 1.0)), batteryWh = null)
        assertNull(unknown.demandWh())
    }

    @Test(expected = IllegalArgumentException::class)
    fun dutyRejectsZeroModes() {
        DeviceDuty("d1", emptyList(), null)
    }

    @Test
    fun dutyEnergyPlanMatchesBankState() {
        val plan = DutyEnergyPlanner.project(
            listOf(DeviceDuty("d1", listOf(PowerMode(10.0, 5.0)), batteryWh = 0.0)),
            bankWh = 40.0, efficiency = 1.0,
        )
        // demand 50, device battery 0 → external 50 > usable 40
        assertEquals(BudgetState.SHORTFALL, plan.state)
        assertEquals(50.0, plan.devices.single().demandWh!!, 1e-9)
    }

    // ---------- ScenarioState / NoticeComparison / ReviewCadence ----------

    @Test
    fun scenarioAdvancesOnlyOnePhaseForwardInTime() {
        val start = ScenarioState(ScenarioPhase.PREPARATION, updatedAt = now - 100)
        val active = start.advance(ScenarioPhase.ACTIVE, now)
        assertEquals(ScenarioPhase.ACTIVE, active.phase)
        assertEquals(now, active.updatedAt)

        val thrownJump = runCatching { start.advance(ScenarioPhase.CLOSED, now) }.exceptionOrNull()
        assertTrue(thrownJump is IllegalArgumentException)
        val thrownBack = runCatching { active.advance(ScenarioPhase.PREPARATION, now + 1) }.exceptionOrNull()
        assertTrue(thrownBack is IllegalArgumentException)
        val thrownClock = runCatching { start.advance(ScenarioPhase.ACTIVE, now - 200) }.exceptionOrNull()
        assertTrue(thrownClock is IllegalArgumentException)
    }

    private fun notice(key: String, priority: ReviewPriority, message: String) =
        ReviewNotice(key, priority, message)

    @Test
    fun noticeComparisonSplitsAddedChangedResolvedUnchanged() {
        val previous = listOf(
            notice("k1", ReviewPriority.VERIFY, "старое"),
            notice("k2", ReviewPriority.INFORMATION, "будет закрыто"),
        )
        val current = listOf(
            notice("k1", ReviewPriority.VERIFY, "старое"), // unchanged
            notice("k3", ReviewPriority.CHECK_NOW, "новое"), // added
            notice("k4", ReviewPriority.VERIFY, "изменено"), // changed vs nothing? no — new key → added
        )
        val delta = NoticeComparison.compare(previous, current)
        assertEquals(setOf("k3", "k4"), delta.added.map { it.key }.toSet())
        assertEquals(emptyList<String>(), delta.changed.map { it.key })
        assertEquals(listOf("k2"), delta.resolved)
        assertEquals(listOf("k1"), delta.unchanged.map { it.key })

        val modified = NoticeComparison.compare(
            listOf(notice("k1", ReviewPriority.VERIFY, "до")),
            listOf(notice("k1", ReviewPriority.CHECK_NOW, "после")),
        )
        assertEquals(listOf("k1"), modified.changed.map { it.key })
        assertEquals(emptyList<String>(), modified.added.map { it.key })
        assertEquals(emptyList<String>(), modified.resolved)
    }

    @Test
    fun reviewCadenceStopsWhenClosedAndTracksInterval() {
        val closed = ScenarioState(ScenarioPhase.CLOSED, updatedAt = now - 10)
        val timing = ReviewCadence.inspect(closed, lastReview = null, now = now, intervalSeconds = 3600)
        assertNull(timing.nextReviewEpochSeconds)
        assertFalse(timing.due)

        val active = ScenarioState(ScenarioPhase.ACTIVE, updatedAt = now - 10)
        val first = ReviewCadence.inspect(active, null, now, 3600)
        assertEquals(now, first.nextReviewEpochSeconds)
        assertTrue(first.due)

        val soon = ReviewCadence.inspect(active, lastReview = now - 100, now = now, intervalSeconds = 3600)
        assertEquals(now + 3500, soon.nextReviewEpochSeconds)
        assertFalse(soon.due)

        val overdue = ReviewCadence.inspect(active, lastReview = now - 4000, now = now, intervalSeconds = 3600)
        assertEquals(now - 400, overdue.nextReviewEpochSeconds)
        assertTrue(overdue.due)
    }

    // ---------- PlanComparison ----------

    @Test
    fun planComparisonComputesBalanceDeltasAcrossUnionOfIds() {
        val baseline = listOf(ResourceProjection("a", ResourceUnit.LITER, 10.0, 100.0, BudgetState.MEETS_INPUT_PLAN))
        val alternative = listOf(
            ResourceProjection("a", ResourceUnit.LITER, 12.0, 90.0, BudgetState.MEETS_INPUT_PLAN),
            ResourceProjection("b", ResourceUnit.GRAM, 5.0, 50.0, BudgetState.MEETS_INPUT_PLAN),
        )
        val diffs = PlanComparison.resources(baseline, alternative).associateBy { it.id }
        assertEquals(-10.0, diffs.getValue("a").balanceDelta!!, 1e-9) // 90 - 100
        assertEquals(100.0, diffs.getValue("a").baseline!!.balance!!, 1e-9)
        assertEquals(90.0, diffs.getValue("a").alternative!!.balance!!, 1e-9)
        assertNull(diffs.getValue("b").balanceDelta) // only on one side
        assertEquals(null, diffs.getValue("b").baseline)
    }

    @Test(expected = IllegalArgumentException::class)
    fun planComparisonRejectsUnitMismatch() {
        PlanComparison.resources(
            listOf(ResourceProjection("a", ResourceUnit.LITER, null, 1.0, BudgetState.UNKNOWN)),
            listOf(ResourceProjection("a", ResourceUnit.GRAM, null, 1.0, BudgetState.UNKNOWN)),
        )
    }

    // ---------- Equipment inspector / advisor ----------

    private fun reading(id: String, percent: Int, source: String = "src", at: Long = now - 5) =
        EquipmentReading(id, Observation(percent, source, at))

    @Test
    fun equipmentInspectorClassifiesFreshConflictStaleFutureUnknown() {
        val statuses = EquipmentInspector.inspect(
            listOf(
                reading("fresh-dev", 80),
                reading("conflict-dev", 70, source = "a"),
                reading("conflict-dev", 75, source = "b"), // same timestamp, different values
                reading("stale-dev", 60, at = now - 600),
                reading("future-dev", 60, at = now + 60),
                EquipmentReading("unknown-dev", Observation(60, "src", null)),
            ),
            now, maxAge = 120,
        ).associateBy { it.deviceId }

        assertEquals(EquipmentState.FRESH, statuses.getValue("fresh-dev").state)
        assertEquals(80, statuses.getValue("fresh-dev").percent)
        assertEquals(EquipmentState.CONFLICT, statuses.getValue("conflict-dev").state)
        assertNull(statuses.getValue("conflict-dev").percent)
        assertEquals(EquipmentState.STALE, statuses.getValue("stale-dev").state)
        assertEquals(EquipmentState.FUTURE, statuses.getValue("future-dev").state)
        assertEquals(EquipmentState.UNKNOWN, statuses.getValue("unknown-dev").state)
    }

    @Test
    fun equipmentAdvisorSortsChecksFirstAndFlagsThreshold() {
        val advice = EquipmentAdvisor.advise(
            listOf(
                reading("ok-dev", 80),
                reading("low-dev", 15),
                reading("stale-dev", 50, at = now - 600),
            ),
            now, PlanningProfile(batteryThreshold = 20, freshnessSeconds = 120),
        )
        // checkRequired first, then by id: stale-dev? all three flagged except ok-dev
        assertEquals(listOf("low-dev", "stale-dev", "ok-dev"), advice.map { it.deviceId })
        assertTrue(advice[0].checkRequired)
        assertTrue(advice[0].message.contains("порог"))
        assertFalse(advice[2].checkRequired)
        assertTrue(advice[2].message.contains("80"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun equipmentReadingRejectsBatteryOverHundred() {
        EquipmentReading("d", Observation(101, "src", now))
    }

    // ---------- PlanningProfile bounds ----------

    @Test(expected = IllegalArgumentException::class)
    fun profileRejectsTooManyPeople() {
        PlanningProfile(people = 101)
    }

    @Test(expected = IllegalArgumentException::class)
    fun profileRejectsShortReviewInterval() {
        PlanningProfile(reviewIntervalSeconds = 59)
    }
}
