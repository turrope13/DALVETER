import ru.dikora.app.data.core.*
import java.time.LocalDate
import java.net.URI

fun main() {
    var passed = 0
    fun test(name: String, block: () -> Unit) { block(); passed++; println("PASS $name") }
    val today = LocalDate.of(2026, 12, 14)
    test("unique source identities and HTTPS") { check(huntingSources.size == 12 && huntingSources.map { it.id }.distinct().size == 12); check(huntingSources.all { val u=URI(it.url); u.scheme=="https" && u.host!=null && u.userInfo==null }) }
    test("empty query") { check(filterHuntingSources("  ")==huntingSources) }
    test("case and whitespace") { check(filterHuntingSources("  ТОМСКАЯ   ОБЛАСТЬ ").single().id=="tomsk") }
    test("region and agency tokens") { check(filterHuntingSources("биологическим Татарстан").single().id=="tatarstan") }
    test("unknown and oversized query") { check(filterHuntingSources("несуществующий регион").isEmpty()); check(filterHuntingSources("а".repeat(101)).isEmpty()) }
    test("new regional entries") { check(filterHuntingSources("Иркутская").single().id=="irkutsk");check(filterHuntingSources("Карелия").single().id=="karelia");check(filterHuntingSources("Новосибирская охраняемых").single().id=="novosibirsk") }
    test("federal entries") { check(filterHuntingSources("Россия").size==5) }
    test("no recorded date") { check(documentReviewStatus("",today)==DocumentReviewStatus.NOT_RECORDED) }
    test("same day and past day") { check(documentReviewStatus("2026-12-14",today)==DocumentReviewStatus.REVIEW_TODAY);check(documentReviewStatus("2026-12-13",today)==DocumentReviewStatus.REVIEW_AGAIN) }
    test("invalid dates and future") { for(s in listOf("2026-12-15","2026-02-29","2026-13-01","2026-1-01","2026-12-14x","1899-12-31")) check(documentReviewStatus(s,today)==DocumentReviewStatus.INVALID_DATE) }
    test("leap day and year boundary") { check(documentReviewStatus("2024-02-29",today)==DocumentReviewStatus.REVIEW_AGAIN);check(documentReviewStatus("2025-12-31",LocalDate.of(2026,1,1))==DocumentReviewStatus.REVIEW_AGAIN) }
    println("Hunting sources: $passed scenarios passed")
}
