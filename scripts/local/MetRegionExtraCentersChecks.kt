package ru.dikora.app.data.weather

fun main() {
    val expected = mapOf("APP-CRIMEA" to "Симферополь", "APP-DONETSK" to "Донецк",
        "APP-KHERSON" to "Херсон", "APP-LUHANSK" to "Луганск",
        "APP-SEVASTOPOL" to "Севастополь", "APP-ZAPORIZHZHIA" to "Запорожье")
    check(MetRegionCenters.regionIds().size == 83)
    check(MetRegionCenters.regionIds().none { it.startsWith("APP-") })
    for ((id, name) in expected) {
        val place = checkNotNull(MetRegionCenters.find(id)).location()
        check(place.name == name && MetPilotCity.contains(place))
        check(!MetPilotCity.contains(place.copy(longitude = checkNotNull(place.longitude) + 0.0001)))
        check(!MetPilotCity.contains(place.copy(id = "gps-device")))
    }
    check(MetRegionCenters.find("APP-UNKNOWN") == null)
    println("PASS six optional named settlements, separate 83-key ISO roster; modified/GPS inputs denied")
}
