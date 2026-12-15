package ru.dikora.app.data.knowledge

fun main() {
    var count = 0
    fun test(name: String, block: () -> Boolean) { check(block()) { name }; println("PASS $name"); count++ }
    fun meta(marked: Boolean = true, date: Long? = 100L, source: String? = "source", safe: Boolean = true, body: Boolean = true, now: Long = 100L) =
        hasKnowledgeVerificationMetadata(marked, date, source, safe, body, now)
    test("valid metadata inclusive boundary") { meta() && meta(date=1) }
    test("unmarked cannot be counted") { !meta(marked=false) }
    test("missing zero negative and future dates") { listOf(null,0L,-1L,101L).none { meta(date=it) } }
    test("nonpositive clock") { !meta(now=0) && !meta(now=Long.MIN_VALUE) }
    test("blank or missing source title") { listOf(null,"","   ").none { meta(source=it) } }
    test("unsafe source or empty body") { !meta(safe=false) && !meta(body=false) }
    fun row(retired: Boolean = false, outdated: Boolean = false, offline: Boolean = true, metadata: Boolean = true) = KnowledgeReviewRow(retired,outdated,offline,metadata)
    test("empty catalogue") { knowledgeCatalogueOverview(emptyList()) == KnowledgeCatalogueOverview(0,0,0,0,0,0) }
    test("retired excludes all other buckets") { knowledgeCatalogueOverview(listOf(row(retired=true,outdated=true))) == KnowledgeCatalogueOverview(0,1,0,0,0,0) }
    test("outdated overrides metadata") { knowledgeCatalogueOverview(listOf(row(outdated=true))) == KnowledgeCatalogueOverview(1,0,1,1,0,1) }
    test("offline and metadata independent") { knowledgeCatalogueOverview(listOf(row(offline=false),row(metadata=false))) == KnowledgeCatalogueOverview(2,0,1,0,1,1) }
    test("mixed counts") { knowledgeCatalogueOverview(listOf(row(),row(retired=true),row(outdated=true),row(offline=false,metadata=false))) == KnowledgeCatalogueOverview(3,1,2,1,1,2) }
    test("5000 randomized rows against independent filters") {
        val rng = kotlin.random.Random(48)
        val rows = List(5000) { row(rng.nextBoolean(),rng.nextBoolean(),rng.nextBoolean(),rng.nextBoolean()) }
        val active = rows.filterNot { it.retired }
        val verified = active.count { !it.outdated && it.hasVerificationMetadata }
        val expected = KnowledgeCatalogueOverview(active.size, rows.size-active.size, active.count { it.offlineAvailable },active.count { it.outdated },verified,active.size-verified)
        knowledgeCatalogueOverview(rows) == expected && knowledgeCatalogueOverview(rows.shuffled(rng)) == expected
    }
    println("KNOWLEDGE_OVERVIEW_PASS=$count; GENERATED_ROWS=5000")
}
