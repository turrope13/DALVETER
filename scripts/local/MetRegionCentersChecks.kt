package ru.dikora.app.data.weather

fun main() {
    val iso = MetRegionCenters.regionIds()
    check(iso.size == 83)
    check(iso.all { it.startsWith("RU-") })
    check(MetRegionCenters.find(null) == null)
    check(MetRegionCenters.find("APP-UNKNOWN") == null)
    check(MetRegionCenters.find("RU-UNKNOWN") == null)
    val expected = mapOf("RU-MOW" to "Москва", "RU-MOS" to "Коломна",
        "RU-SPE" to "Санкт-Петербург", "RU-LEN" to "Гатчина",
        "RU-KGD" to "Калининград", "RU-CHU" to "Анадырь", "RU-KAM" to "Петропавловск-Камчатский",
        "RU-DA" to "Махачкала", "RU-KK" to "Абакан")
    expected.forEach { (id, name) -> check(MetRegionCenters.find(id)?.label == name) }
    val all = iso.map { checkNotNull(MetRegionCenters.find(it)).location() }
    check(all.map { it.id }.toSet().size == all.size)
    for (place in all) {
        check(MetPilotCity.contains(place))
        check(place.mapPlaceId == null)
        check(!MetPilotCity.contains(place.copy(latitude = checkNotNull(place.latitude) + 0.0001)))
        check(!MetPilotCity.contains(place.copy(mapPlaceId = "user-private-place")))
        check(!MetPilotCity.contains(place.copy(id = "gps-device")))
    }
    check(checkNotNull(MetRegionCenters.find("RU-CHU")).longitude > 170)
    check(checkNotNull(MetRegionCenters.find("RU-KGD")).longitude < 22)
    println("PASS 83 ISO RU subdivisions; no fallback; western/eastern centers; arbitrary and GPS-derived places denied")
}
