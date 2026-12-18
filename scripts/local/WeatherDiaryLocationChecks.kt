package ru.dikora.app.data.weather

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

fun main() {
    val zone = ZoneId.of("Europe/Moscow")
    val whenObserved = Instant.parse("2026-12-15T21:15:00Z").toEpochMilli()
    val lake = WeatherLocation("lake", "Озеро", lastUsedAt = 1)
    val observation = WeatherObservation(id = "entry", observedAt = whenObserved,
        locationName = " озеро ", comment = "ветер сильный", isFavorite = true)
    var count = 0
    fun scenario(name: String, condition: Boolean) {
        check(condition) { name }
        count++
        println("PASS $name")
    }
    fun select(places: List<WeatherLocation>, id: String? = lake.id,
        rows: List<WeatherObservation> = listOf(observation), query: String = "",
        from: LocalDate? = null, to: LocalDate? = null, favorites: Boolean = false) =
        filterWeatherDiary(rows, places, query, id, from, to, favorites, zone)
    if (System.getProperty("dalveter.base") == "true") {
        scenario("BASELINE_REPRODUCED", select(listOf(lake, lake.copy(id = "second", name = " ОЗЕРО "))) == listOf(observation))
        return
    }
    val sameName = lake.copy(id = "second", name = " ОЗЕРО ")
    val linked = sameName.copy(mapPlaceId = "map-2")
    val mappedRow = observation.copy(id = "mapped", locationName = "Другое имя", mapPlaceId = "map-2")
    scenario("unique manual name", select(listOf(lake)) == listOf(observation))
    scenario("ambiguous manual names", select(listOf(lake, sameName)).isEmpty())
    scenario("linked names also make name-only attribution ambiguous", select(listOf(lake, linked)).isEmpty())
    scenario("linked coordinates still make name-only attribution ambiguous",
        select(listOf(lake, linked.copy(latitude = 55.0, longitude = 37.0))).isEmpty())
    scenario("valid GPS-only same-name place does not create name ambiguity",
        select(listOf(lake, lake.copy(id = "gps-only", latitude = 55.0, longitude = 37.0))) == listOf(observation))
    scenario("invalid coordinates cannot be ignored for name attribution",
        select(listOf(lake, lake.copy(id = "invalid-gps", latitude = Double.NaN, longitude = 37.0))).isEmpty())
    scenario("coordinates alone cannot identify a diary observation",
        select(listOf(lake.copy(latitude = 55.0, longitude = 37.0))).isEmpty())
    scenario("unnamed location does not capture unnamed observation",
        select(listOf(lake.copy(name = " ")), rows = listOf(observation.copy(locationName = " "))).isEmpty())
    scenario("linked selection uses map ID despite renamed display label",
        select(listOf(lake, linked), linked.id, listOf(observation, mappedRow)) == listOf(mappedRow))
    scenario("unfiltered history still contains the ambiguous row",
        select(listOf(lake, sameName), null) == listOf(observation))
    scenario("duplicate location IDs fail closed",
        select(listOf(lake, sameName.copy(id = lake.id, name = "Река"))).isEmpty())
    scenario("conflicting rows cannot become unique via location selection",
        select(listOf(lake), rows = listOf(observation, observation.copy(locationName = "Река"))).isEmpty())
    val day = LocalDate.parse("2026-12-16")
    scenario("local inclusive dates, multi-term search and favorites still work",
        select(listOf(lake), query = "сильный озеро", from = day, to = day, favorites = true) == listOf(observation))
    scenario("non-favorites remain excluded",
        select(listOf(lake), rows = listOf(observation.copy(isFavorite = false)), favorites = true).isEmpty())
    println("Weather diary: $count scenarios passed")
}
