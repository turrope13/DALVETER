package ru.dikora.app.data.weather
import org.junit.Assert.*
import org.junit.Test
class V394WindChillCalculationTest {
    @Test fun historicalKirovAndOfficialReferenceExample() {
        assertEquals(-13, calculateColdWindChillC(-7.78125,kotlin.math.hypot(-1.109375,3.09375)))
        assertEquals(-50, calculateColdWindChillC(-30.0,15.6))
    }
    @Test fun noCalculationOutsideColdAndWindDomain() {
        assertNull(calculateColdWindChillC(10.01,5.0))
        assertNull(calculateColdWindChillC(-2.0,0.0))
        assertNull(calculateColdWindChillC(-2.0,3.0*0.44704))
        assertNull(calculateColdWindChillC(-2.0,-1.0))
    }
    @Test fun missingOrNonfiniteInputsNeverProduceAValue() {
        assertNull(calculateColdWindChillC(null,5.0))
        assertNull(calculateColdWindChillC(-5.0,null))
        assertNull(calculateColdWindChillC(Double.NaN,5.0))
        assertNull(calculateColdWindChillC(-5.0,Double.POSITIVE_INFINITY))
    }
    @Test fun missingSourceOrPointNeverProducesPresentationFallback() {
        assertNull(gfsCalculatedWindChillC(null,null))
    }
}
