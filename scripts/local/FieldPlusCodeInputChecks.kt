package ru.dikora.app.data.map

import ru.dikora.app.data.PlaceCoordinates

fun main() {
    val code = "8FVC2222+22"
    val malformed = code + " ".repeat(21) + "trailing-token"
    check(FieldPlusCode.decode(boundedFieldPlusCode(malformed)) == null) { "Overlong paste must not decode a valid prefix" }
    check(boundedFieldPlusCode(malformed).length == 33)
    check(FieldPlusCode.decode(boundedFieldPlusCode(code + " ".repeat(21))) != null)
    check(FieldPlusCode.decode(boundedFieldPlusCode(" ${code.lowercase()} ")) != null)
    check(FieldPlusCode.decode(boundedFieldPlusCode("2222+22")) == null)
    check(fieldPlusCoordinates("", "") == FieldPlusCoordinates())
    check(fieldPlusCoordinates("47,1", "").longitudeIssue == PlusCoordinateIssue.LONGITUDE_REQUIRED)
    val invalid = fieldPlusCoordinates("90,00000000000000001", "oops")
    check(invalid.latitudeIssue == PlusCoordinateIssue.LATITUDE_INVALID &&
        invalid.longitudeIssue == PlusCoordinateIssue.LONGITUDE_INVALID && invalid.coordinates == null)
    check(fieldPlusCoordinates("47,1", "+8,2").coordinates == PlaceCoordinates(47.1, 8.2))
    check(fieldPlusCoordinates("-90", "+180").coordinates == PlaceCoordinates(-90.0, 180.0))
    println("Field Plus Code input: 10/10 assertions")
}
