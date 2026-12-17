package ru.dikora.app.data.knowledge

fun main() {
    var count = 0
    fun scenario(name: String, run: () -> Unit) { run(); count++; println("PASS $name") }
    val start = KnowledgeQueueSession().show(regionAvailable = true)
        .chooseRevisit(true).editQuery("синица").changePage(3)
    scenario("confirmed article keeps the exact queue for Back while related navigation leaves it suspended") {
        val reading = start.articleOpened(true)
        check(reading.phase == KnowledgeQueuePhase.READER) { "Confirmed open must retain the queue until Reader Back" }
        check(reading.query == "синица" && reading.regionalOnly && reading.revisit && reading.page == 3)
        check(reading.returnFromReader() == start)
        check(start.returnFromReader() == start)
        check(KnowledgeQueueSession().articleOpened(true).phase == KnowledgeQueuePhase.CLOSED)
    }
    scenario("failed article keeps queue available with feedback and allows retry") {
        val failed = start.articleOpened(false)
        check(failed == start.copy(articleFailure = true))
        check(failed.articleOpened(true).returnFromReader() == start)
    }
    scenario("explicit dismissal resets only the temporary queue and reopening chooses regional default") {
        val closed = start.close()
        check(closed == KnowledgeQueueSession())
        val reopened = closed.show(regionAvailable = false)
        check(reopened.phase == KnowledgeQueuePhase.QUEUE && !reopened.regionalOnly && !reopened.revisit &&
            reopened.query.isEmpty() && reopened.page == 0)
    }
    scenario("editing filters invalidates old page and prior open feedback") {
        val failed = start.articleOpened(false)
        check(failed.editQuery("").page == 0 && !failed.editQuery("").articleFailure)
        check(failed.chooseRevisit(false).page == 0 && !failed.chooseRevisit(false).articleFailure)
        check(failed.chooseRegionalOnly(false).page == 0 && !failed.chooseRegionalOnly(false).articleFailure)
        check(failed.changePage(-3).page == 0)
        check(failed.editQuery("я".repeat(900)).query.length == 128)
    }
    scenario("saved state roundtrip guards projection against malformed phases and oversized inputs") {
        check(restoreKnowledgeQueueSession(start.articleOpened(true).toSavedFields()) == start.articleOpened(true))
        check(restoreKnowledgeQueueSession(start.articleOpened(false).toSavedFields()) == start.articleOpened(false))
        val row = start.toSavedFields()
        for ((index,value) in listOf(0 to "GARBAGE", 1 to "TRUE", 3 to "я".repeat(129), 4 to "-1", 5 to "yes")) {
            val invalid = row.toMutableList().apply { this[index] = value }
            check(restoreKnowledgeQueueSession(invalid) == KnowledgeQueueSession())
        }
        check(restoreKnowledgeQueueSession(row.drop(1)) == KnowledgeQueueSession())
    }
    println("$count queue scenarios")
}
