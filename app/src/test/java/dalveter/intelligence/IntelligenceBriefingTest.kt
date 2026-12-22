package dalveter.intelligence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Coverage for the expedition briefing adapter (previously untested):
 * context/pack/resource/energy/checkpoint notice priorities, trip flag
 * statements and deterministic ordering.
 */
class IntelligenceBriefingTest {

    private val now = 1_000_000L
    private val maxAge = 300L

    private val trip = Trip(
        hours = 4.0, distanceKm = 10.0, people = 2, overnight = false,
        offlineMap = null, backupPower = null, contactPlan = null,
    )

    private fun brief(
        context: FieldContext = FieldContext(),
        pack: PackList = PackList(emptyList()),
        resources: List<ResourceBudget> = emptyList(),
        energy: EnergyPlan? = null,
        checkpoints: List<Checkpoint> = emptyList(),
        batteryReviewPercent: Int = 20,
    ) = ExpeditionAdvisor.brief(
        trip, context, pack, resources, energy, checkpoints,
        now, maxAgeSeconds = maxAge, dueWindowSeconds = 3600, batteryReviewPercent = batteryReviewPercent,
    )

    @Test
    fun briefAlwaysCarriesSafetyDisclaimerAndUnconfirmedTripFlags() {
        val result = brief()
        val keys = result.notices.map { it.key }
        assertTrue(keys.contains("limits"))
        // Explicit null trip flags become separate VERIFY statements.
        assertTrue(keys.containsAll(listOf("trip:map", "trip:contact", "trip:power")))
        val disclaimer = result.notices.first { it.key == "limits" }
        assertEquals(ReviewPriority.INFORMATION, disclaimer.priority)
        assertTrue(disclaimer.message.contains("не подтверждает безопасность"))
        // Empty context still reports UNKNOWN measurements as VERIFY.
        assertTrue(keys.containsAll(listOf("context:battery", "context:map", "context:contact")))
    }

    @Test
    fun briefFlagsFreshButNegativeExplicitContext() {
        val context = FieldContext(
            batteryPercent = Observation(15, "device", now - 5),
            offlineMap = Observation(false, "user", now - 5),
            contactPlan = Observation(false, "user", now - 5),
        )
        val result = brief(context = context, batteryReviewPercent = 20)
        val byKey = result.notices.associateBy { it.key }
        assertEquals(ReviewPriority.CHECK_NOW, byKey.getValue("context:map").priority)
        assertEquals(ReviewPriority.CHECK_NOW, byKey.getValue("context:contact").priority)
        assertEquals(ReviewPriority.CHECK_NOW, byKey.getValue("context:battery").priority)
        assertTrue(byKey.getValue("context:battery").message.contains("15"))
    }

    @Test
    fun briefElevatesMissingAndUnknownRequiredPackItems() {
        val pack = PackList(
            listOf(
                PackItem("p1", "Аптечка", required = true, state = PackState.MISSING),
                PackItem("p2", "Компас", required = true, state = PackState.UNKNOWN),
                PackItem("p3", "Книга", required = false, state = PackState.UNKNOWN),
            ),
        )
        val result = brief(pack = pack)
        val byKey = result.notices.associateBy { it.key }
        assertEquals(ReviewPriority.CHECK_NOW, byKey.getValue("pack:missing").priority)
        assertEquals(ReviewPriority.VERIFY, byKey.getValue("pack:unknown").priority)
        // Optional unknown items do not raise the required-unknown notice.
        assertTrue(byKey.getValue("pack:unknown").message.contains("1"))
    }

    @Test
    fun briefElevatesResourceAndEnergyShortfalls() {
        val resources = listOf(
            ResourceBudget("water", "Вода", ResourceUnit.LITER, available = 5.0, perPersonPerHour = 1.0),
            ResourceBudget("fuel", "Топливо", ResourceUnit.GRAM, available = null, perPersonPerHour = 1.0),
        )
        val energy = EnergyPlan(emptyList(), knownExternalWh = 999.0, unknownDevices = 0, deliverableWh = 100.0, state = BudgetState.SHORTFALL)
        val result = brief(resources = resources, energy = energy)
        val byKey = result.notices.associateBy { it.key }
        // required = 1*2*4 = 8 > 5 → shortfall
        assertEquals(ReviewPriority.CHECK_NOW, byKey.getValue("resource:water").priority)
        // no available → unknown
        assertEquals(ReviewPriority.VERIFY, byKey.getValue("resource:fuel").priority)
        assertEquals(ReviewPriority.CHECK_NOW, byKey.getValue("energy").priority)
        assertTrue(result.resourceProjections.any { it.id == "water" && it.state == BudgetState.SHORTFALL })
    }

    @Test
    fun briefElevatesDueAndOverdueCheckpoints() {
        val checkpoints = listOf(
            Checkpoint("overdue", "Опоздала", now - 100),
            Checkpoint("due", "Скоро", now + 600),
            Checkpoint("upcoming", "Далеко", now + 100_000),
            Checkpoint("confirmed", "Готово", now - 50, confirmedEpochSeconds = now - 10),
        )
        val result = brief(checkpoints = checkpoints)
        val byKey = result.notices.associateBy { it.key }
        assertEquals(ReviewPriority.CHECK_NOW, byKey.getValue("checkpoint:overdue").priority)
        assertEquals(ReviewPriority.VERIFY, byKey.getValue("checkpoint:due").priority)
        assertTrue(byKey.getValue("checkpoint:overdue").message.contains("не отправляет уведомления"))
        assertTrue(result.checkpoints.size == 4)
        assertTrue("upcoming must not raise a notice", byKey.keys.none { it == "checkpoint:upcoming" })
        assertTrue(byKey.keys.none { it == "checkpoint:confirmed" })
    }

    @Test
    fun briefOrdersNoticesByPriorityThenKey() {
        val context = FieldContext(
            batteryPercent = Observation(5, "device", now - 5), // CHECK_NOW
            offlineMap = Observation(true, "user", now - 5), // INFORMATION
            contactPlan = Observation(true, "user", now - 5), // INFORMATION
        )
        val result = brief(context = context, batteryReviewPercent = 20)
        val priorities = result.notices.map { it.priority.ordinal }
        assertEquals(priorities.sorted(), priorities)
        // All CHECK_NOW items come before VERIFY, which come before INFORMATION.
        val firstInfo = priorities.indexOf(ReviewPriority.INFORMATION.ordinal)
        val lastCheckNow = priorities.lastIndexOf(ReviewPriority.CHECK_NOW.ordinal)
        assertTrue(lastCheckNow < firstInfo)
        assertEquals("limits", result.notices.last().key) // INFORMATION disclaimer is last
    }

    @Test(expected = IllegalArgumentException::class)
    fun briefRejectsBatteryReviewPercentOutOfRange() {
        brief(batteryReviewPercent = 101)
    }

    @Test(expected = IllegalArgumentException::class)
    fun tripRejectsZeroHours() {
        Trip(hours = 0.0, distanceKm = 1.0, people = 1, overnight = false, offlineMap = null, backupPower = null, contactPlan = null)
    }

    @Test(expected = IllegalArgumentException::class)
    fun tripRejectsZeroPeople() {
        Trip(hours = 1.0, distanceKm = 1.0, people = 0, overnight = false, offlineMap = null, backupPower = null, contactPlan = null)
    }
}
