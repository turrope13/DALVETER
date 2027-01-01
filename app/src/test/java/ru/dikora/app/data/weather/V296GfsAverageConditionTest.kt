package ru.dikora.app.data.weather

import org.junit.Assert.*
import org.junit.Test

class V296GfsAverageConditionTest {
    @Test fun actualModelAverageCloudShowsExplicitAverageNotInstantWeather() {
        val raw=requireNotNull(javaClass.getResourceAsStream("/v273/gfs-kirov-horizon-envelope-v3.json")).bufferedReader(Charsets.UTF_8).use { it.readText() }
        val model=GfsGatewayDecoder.decode("RU-KIR",raw,1798766465771L)
        val point=requireNotNull(model.nearbySample(1798766465771L)).point
        assertNull(point.cloudCoverPercent)
        assertEquals(100.0,point.cloudCoverPreviousIntervalPercent!!,0.0)
        val result=WeatherConditionClassifier.classify(point)
        assertEquals("V296_GFS_AVERAGE_CONDITION",WeatherConditionIcon.CLOUDY,result.icon)
        assertEquals("Облачно в среднем",result.label)
        assertTrue(result.confirmedByMetrics)
        val low=WeatherConditionClassifier.classify(point.copy(cloudCoverPreviousIntervalPercent=0.0))
        assertEquals(WeatherConditionIcon.CLEAR,low.icon)
        assertEquals("Мало облаков в среднем",low.label)
        val mid=WeatherConditionClassifier.classify(point.copy(cloudCoverPreviousIntervalPercent=50.0))
        assertEquals(WeatherConditionIcon.PARTLY_CLOUDY,mid.icon)
        assertEquals("Переменно в среднем",mid.label)
    }

    @Test fun actualInstantCloudAndPrecipitationKeepPriorityAndMissingStaysUnknown() {
        val point=WeatherForecastPoint(time=1798766465771L,cloudCoverPercent=0,cloudCoverPreviousIntervalPercent=100.0)
        assertEquals("Ясно",WeatherConditionClassifier.classify(point).label)
        val precipitation=WeatherConditionClassifier.classify(point.copy(precipitationMm=1.0))
        assertEquals(WeatherConditionIcon.PRECIPITATION,precipitation.icon)
        assertTrue(precipitation.label.contains("тип не указан"))
        val empty=WeatherConditionClassifier.classify(WeatherForecastPoint(time=point.time))
        assertEquals(WeatherConditionIcon.UNKNOWN,empty.icon)
        assertFalse(empty.confirmedByMetrics)
    }
}
