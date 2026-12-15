package ru.dikora.app.data.core

import java.math.BigDecimal
import org.junit.Assert.*
import org.junit.Test

class FieldCalculationsTest {
    private fun decimal(value: String) = BigDecimal(value)
    @Test fun travelIncludesBreaksAndRoundsUp() {
        assertEquals(FieldTravelEstimate(121, 151), estimateFieldTravel(decimal("10.01"), decimal("5"), 30))
    }
    @Test fun invalidSpeedAndNegativeInputsAreRejected() {
        assertNull(estimateFieldTravel(decimal("10"), BigDecimal.ZERO, 0))
        assertNull(estimateFieldTravel(decimal("-1"), decimal("5"), 0))
        assertNull(estimateFieldTravel(decimal("1"), decimal("5"), -1))
        assertEquals(FieldTravelEstimate(0, 0), estimateFieldTravel(BigDecimal.ZERO, decimal("1"), 0))
    }
    @Test fun paperMapScaleUsesCentimetersAndMeters() {
        assertEquals("1250", mapScaleDistanceMeters(decimal("2.5"), 50000)?.toPlainString())
        assertNull(mapScaleDistanceMeters(decimal("1"), 0))
        assertNull(mapScaleDistanceMeters(decimal("-1"), 50000))
    }
    @Test fun decimalCommaAcceptedButExponentRejected() {
        assertEquals(decimal("2.5"), parseFieldDecimal(" 2,5 "))
        assertNull(parseFieldDecimal("1e3"))
        assertNull(parseFieldDecimal("NaN"))
    }
    @Test fun fuelRoundsOnlyAfterReserveIsApplied() {
        assertEquals(FieldFuelEstimate(decimal("0.01"), decimal("0.01")), estimateFieldFuel(decimal("0.1"), decimal("5"), 50))
        assertEquals(FieldFuelEstimate(decimal("24.00"), decimal("30.00")), estimateFieldFuel(decimal("300"), decimal("8"), 25))
        assertNull(estimateFieldFuel(decimal("300"), decimal("0"), 25))
        assertNull(estimateFieldFuel(decimal("300"), decimal("8"), 101))
    }
    @Test fun powerDoesNotRoundRuntimeUp() {
        assertEquals(FieldPowerEstimate(decimal("80.00"), decimal("26.66")), estimateFieldPower(decimal("100"), decimal("3"), 80))
        assertNull(estimateFieldPower(decimal("100"), decimal("0"), 80))
        assertNull(estimateFieldPower(decimal("100"), decimal("1"), 0))
    }
    @Test fun routeBudgetCombinesDistanceTimeAndFuel() {
        val result = estimateFieldRouteBudget(100000.0,decimal("1.5"),decimal("60"),30,decimal("8"),25)!!
        assertEquals(decimal("150.000"),result.estimatedKm)
        assertEquals(FieldTravelEstimate(150,180),result.travel)
        assertEquals(FieldFuelEstimate(decimal("12.00"),decimal("15.00")),result.fuel)
    }
    @Test fun unknownRouteAndInvalidMultiplierRejectCalculation() {
        assertNull(estimateFieldRouteBudget(null,decimal("1"),decimal("5"),0,null,0))
        assertNull(estimateFieldRouteBudget(1000.0,decimal("0.9"),decimal("5"),0,null,0))
        assertNull(estimateFieldRouteBudget(1000.0,decimal("1"),decimal("5"),0,BigDecimal.ZERO,0))
    }
}
