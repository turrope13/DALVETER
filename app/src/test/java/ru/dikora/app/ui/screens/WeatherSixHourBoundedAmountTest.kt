package ru.dikora.app.ui.screens

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.weather.WeatherForecast
import ru.dikora.app.data.weather.WeatherForecastPoint
import ru.dikora.app.data.weather.forecastCacheUsable

/** Bounded display of valid, positive, extremely small six-hour accumulations. */
class WeatherSixHourBoundedAmountTest {
    @Test fun tinyPositiveAmountsUseExplicitBoundWithoutZeroOrUnboundedText() {
        val now=1_700_000_000_000L
        val values=listOf(Double.MIN_VALUE,1e-12,0.000999)
        for(value in values){
            val point=WeatherForecastPoint(now,precipitationNext6hMm=value)
            assertTrue(value>0.0&&value.isFinite())
            assertNull(point.precipitationMm)
            val forecast=WeatherForecast("synthetic-tiny",now-1,now+60_000,
                "Тестовый кэш · не реальный прогноз","Без сети",hourly=listOf(point))
            assertTrue(forecastCacheUsable(forecast,now))
        }
        val amounts=values.map(::weatherSixHourPrecipitationAmount)
        val labels=values.map(::weatherSixHourPrecipitationLabel)
        val bounded=amounts.all{it=="< 0,001"}
        val labelsBounded=labels.all{it=="Осадки за следующие 6 часов: < 0,001 мм"}
        val lengthBounded=amounts.all{it.length<=10}
        val neverZero=amounts.none{it=="0"||it=="0,0"||it=="0,00"||it=="0,000"}
        println("WEATHER_SIX_HOUR_TINY_ONLY bounded=$bounded labelsBounded=$labelsBounded lengthBounded=$lengthBounded neverZero=$neverZero")
        assertTrue("WEATHER_SIX_HOUR_TINY_BOUND_REQUIRED bounded=$bounded labelsBounded=$labelsBounded lengthBounded=$lengthBounded neverZero=$neverZero",
            bounded&&labelsBounded&&lengthBounded&&neverZero)
    }

    @Test fun zeroThresholdAndOrdinaryAmountsKeepTheirExactLegacyLabels() {
        val pairs=listOf(0.0 to "0",0.001 to "0,001",1.25 to "1,25",1000.0 to "1000")
        for((value,expected) in pairs){
            assertEquals(expected,weatherSixHourPrecipitationAmount(value))
            assertEquals("Осадки за следующие 6 часов: $expected мм",weatherSixHourPrecipitationLabel(value))
        }
        println("WEATHER_SIX_HOUR_TINY_LEGACY_CONTROL_OK zero=true threshold=true ordinary=true upper=true")
    }
}
