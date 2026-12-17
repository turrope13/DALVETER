package ru.dikora.app.data.planner

import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal

class ExpeditionResourcesTest {
    @Test fun durationAndGroupScaleUserRatesWithReserve() {
        val result = estimateExpeditionResources(720, 4, BigDecimal("2"), BigDecimal("0.5"), BigDecimal("100"), 25)!!
        assertEquals(BigDecimal("2.00"), result.participantDays)
        assertEquals(BigDecimal("5.00"), result.waterLiters)
        assertEquals(BigDecimal("1.25"), result.foodKilograms)
        assertEquals(BigDecimal("250.00"), result.budget)
    }
    @Test fun unknownRatesStayUnknownAndExplicitZeroIsPreserved() {
        val result = estimateExpeditionResources(60, 1, null, BigDecimal.ZERO, null, 0)!!
        assertNull(result.waterLiters)
        assertEquals(BigDecimal("0.00"), result.foodKilograms)
        assertNull(result.budget)
    }
    @Test fun fractionalMinutesRoundUpWithoutIntermediateRounding() {
        val result = estimateExpeditionResources(1, 1, BigDecimal("1"), null, null, 0)!!
        assertEquals(BigDecimal("0.01"), result.waterLiters)
    }
    @Test fun invalidInputAndOverflowAreRejected() {
        assertNull(estimateExpeditionResources(0, 1, null, null, null, 0))
        assertNull(estimateExpeditionResources(60, 0, null, null, null, 0))
        assertNull(estimateExpeditionResources(60, 1, BigDecimal("-1"), null, null, 0))
        assertNull(estimateExpeditionResources(60, 1, null, null, null, 101))
        assertNull(plannedExpeditionEnd(Long.MAX_VALUE, 1))
        assertEquals(60_001L, plannedExpeditionEnd(1L, 1)!!)
    }
    @Test fun ratesAcceptDecimalCommaAndRejectNonDecimalSyntax() {
        assertEquals(BigDecimal("1.5"), parseExpeditionRate("1,5"))
        assertNull(parseExpeditionRate("1e3"))
        assertNull(parseExpeditionRate("-1"))
        assertNull(parseExpeditionRate("1000001"))
    }
    @Test fun stockComparisonDistinguishesUnknownFromZero() {
        val target = BigDecimal("15.00")
        assertNull(compareExpeditionStock(target,null))
        assertEquals(target,compareExpeditionStock(target,BigDecimal.ZERO)!!.deficit)
        assertEquals(BigDecimal("5.00"),compareExpeditionStock(target,BigDecimal("10"))!!.deficit)
        assertEquals(BigDecimal("1.00"),compareExpeditionStock(target,BigDecimal("16"))!!.surplus)
    }
    @Test fun editorInputDoesNotTurnInvalidNumbersIntoValidOnes() {
        assertEquals("10000", boundedExpeditionInput("10000"))
        assertEquals("1000", boundedExpeditionInput("1000"))
        assertNull(parseTripResourceProfile(boundedExpeditionInput("10000"), "", "", "", "0", "", "", "", ""))
        assertNull(parseTripResourceProfile("1", "", "", "", boundedExpeditionInput("1000"), "", "", "", ""))
        val oversized = boundedExpeditionInput("1" + " ".repeat(MAX_RESOURCE_INPUT_LENGTH + 10))
        assertEquals(MAX_RESOURCE_INPUT_LENGTH + 1, oversized.length)
        assertNull(parseExpeditionRate(oversized))
        assertEquals(BigDecimal("1000000.0000"), parseExpeditionRate(boundedExpeditionInput("1 000 000,0000")))
        assertNull(parseExpeditionRate(boundedExpeditionInput("1 000 000,00001")))
    }
    @Test fun oversizedResourceInputsAreRejected() {
        val large = " ".repeat(100_000)
        assertNull(parseExpeditionRate(large + "1"))
        assertNull(parseTripResourceProfile("1", large, "", "", "0", "", "", "", ""))
        assertEquals(BigDecimal.ONE, parseExpeditionRate(" ".repeat(63) + "1"))
        assertNull(parseExpeditionRate(" ".repeat(64) + "1"))
    }
}
