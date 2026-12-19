package ru.dikora.app.data.planner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlannerSafetyLinkReviewTest {
    @Test fun onePlanReviewDoesNotBuildBothIndexes() {
        var reads = 0
        val rows = object : AbstractList<PlannerTripLink>() {
            override val size = 3000
            override fun get(index: Int): PlannerTripLink {
                reads++
                return if (index == size - 1) PlannerTripLink("plan", PlannerTripLinkType.SAFETY_PLAN, "return")
                else PlannerTripLink("plan-$index", PlannerTripLinkType.KNOWLEDGE_ARTICLE, "book-$index")
            }
        }
        assertEquals(true, confirmedSafetyLink("plan", rows, listOf("return")))
        assertEquals(rows.size, reads)
        assertNull(confirmedSafetyLink("plan", rows, listOf("return", "return")))
    }
}
