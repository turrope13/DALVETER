package ru.dikora.app.data.knowledge

private fun entry(id: String, title: String, category: KnowledgeCategory = KnowledgeCategory.FISH, scientific: String? = null, subjects: Set<String> = emptySet(), archived: Boolean = false, status: KnowledgeSourceStatus = KnowledgeSourceStatus.NEEDS_VERIFICATION, regions: Set<KnowledgeRegion> = emptySet()) = KnowledgeEntry(
    KnowledgeArticle(id,title,category,"summary","body",null,"","","source",null,status,null,true,1,archived,regions,scientific,subjects=subjects), KnowledgePersonalRecord(id))
fun main() {
    var count = 0
    fun test(name: String, condition: Boolean) { check(condition) { name }; count++; println("PASS $name") }
    val perch = entry("a","Окунь речной",scientific="Perca fluviatilis",subjects=setOf("пресная вода"))
    val pike = entry("b","Щука",subjects=setOf("пресная вода"))
    val bird = entry("c","Сова",KnowledgeCategory.BIRDS)
    val fish = listOf(perch,pike,bird)
    test("substitution", suggestKnowledgeQueries(fish,"окунь речнй").firstOrNull()=="Окунь речной")
    test("transposition", suggestKnowledgeQueries(fish,"щкуа")==listOf("Щука"))
    test("scientific", suggestKnowledgeQueries(fish,"perca fluviatlis")==listOf("Perca fluviatilis"))
    test("short not guessed", suggestKnowledgeQueries(fish,"щу").isEmpty())
    test("exact not suggested", suggestKnowledgeQueries(fish,"Щука").isEmpty())
    test("punctuation", suggestKnowledgeQueries(fish,"!!!").isEmpty())
    test("long bounded", suggestKnowledgeQueries(fish,"x".repeat(81)).isEmpty())
    test("archive excluded", suggestKnowledgeQueries(listOf(pike.copy(article=pike.article.copy(isArchived=true))),"щкуа").isEmpty())
    test("withdrawn excluded", suggestKnowledgeQueries(listOf(pike.copy(article=pike.article.copy(sourceStatus=KnowledgeSourceStatus.WITHDRAWN))),"щкуа").isEmpty())
    test("conflicting id excluded", suggestKnowledgeQueries(listOf(pike,pike.copy(article=pike.article.copy(title="Щуки"))),"щкуа").isEmpty())
    test("limit zero", suggestKnowledgeQueries(fish,"щкуа",0).isEmpty())
    test("no distant guesses", suggestKnowledgeQueries(fish,"медведица").isEmpty())
    val unrelated = entry("d","Акула")
    val cross = entry("e","Водоёмы",KnowledgeCategory.GUIDES,subjects=setOf("пресная вода"))
    val list = listOf(unrelated,perch,pike,bird,cross)
    test("related subject above alphabet", relatedKnowledgeEntries(perch,list,setOf(KnowledgeCategory.GUIDES)).first()==pike)
    test("cross category explicit subject", cross in relatedKnowledgeEntries(perch,list,emptySet()))
    test("unrelated category excluded", bird !in relatedKnowledgeEntries(perch,list,emptySet()))
    test("no self", perch !in relatedKnowledgeEntries(perch,list,emptySet()))
    test("archive excluded from related", relatedKnowledgeEntries(perch,listOf(pike.copy(article=pike.article.copy(isArchived=true))),emptySet()).isEmpty())
    test("withdrawn excluded from related", relatedKnowledgeEntries(perch,listOf(pike.copy(article=pike.article.copy(sourceStatus=KnowledgeSourceStatus.WITHDRAWN))),emptySet()).isEmpty())
    test("related conflicting id excluded", relatedKnowledgeEntries(perch,listOf(pike,pike.copy(article=pike.article.copy(title="Щуки"))),emptySet()).isEmpty())
    test("related stable", relatedKnowledgeEntries(perch,list,emptySet())==relatedKnowledgeEntries(perch,list.reversed(),emptySet()))
    test("related limit", relatedKnowledgeEntries(perch,list,emptySet(),1).size==1)
    test("fungi caution", KnowledgeCategory.FUNGI.riskNotice()?.contains("съедобность") == true)
    test("plant caution", KnowledgeCategory.PLANTS.riskNotice()?.contains("съедобность") == true)
    test("regulation caution", KnowledgeCategory.REGULATIONS.riskNotice()?.contains("официальн") == true)
    test("safety caution", KnowledgeCategory.SAFETY.riskNotice()?.contains("112") == true)
    test("ordinary category no special caution", KnowledgeCategory.FISH.riskNotice() == null)
    val outdated = pike.copy(article=pike.article.copy(sourceStatus=KnowledgeSourceStatus.OUTDATED))
    test("outdated excluded from suggestions", suggestKnowledgeQueries(listOf(outdated),"щкуа").isEmpty())
    test("outdated excluded from related", relatedKnowledgeEntries(perch,listOf(outdated),emptySet()).isEmpty())
    test("outdated duplicate invalidates active", suggestKnowledgeQueries(listOf(outdated,pike),"щкуа").isEmpty())
    val tied = (0 until 700).map { i -> entry("tie-$i", if (i % 2 == 0) "Ёрш" else "Ерш") }
    val expected = tied.sortedBy { it.article.id }.take(50)
    test("related normalized ties and cap", relatedKnowledgeEntries(perch, tied.reversed(), emptySet(), 100) == expected)
    test("related stable large permutation", relatedKnowledgeEntries(perch, tied.shuffled(kotlin.random.Random(42)), emptySet(), 50) == expected)
    test("related zero limit", relatedKnowledgeEntries(perch, tied, emptySet(), 0).isEmpty())
    fun seasonal(id: String, notes: String) = entry(id, id).let { it.copy(article = it.article.copy(seasonalNotes = notes)) }
    val months = listOf("январь","февраль","март","апрель","май","июнь","июль","август","сентябрь","октябрь","ноябрь","декабрь")
    test("all twelve month names match independent of case", months.withIndex().all { (i, month) ->
        val rows = months.mapIndexed { n, name -> seasonal("$n", name.uppercase(java.util.Locale.ROOT)) }
        searchKnowledge(rows, seasonQuery = month).single().article.id == "$i"
    })
    val notes = listOf(seasonal("false", "занимает и понимаем"), seasonal("may", "в мае"), seasonal("wrap", "с ноября по февраль"), seasonal("dash", "апрель\u202F—\u00A0июнь"), seasonal("notRange", "апрель, июнь"))
    test("month forms never match embedded unrelated words", searchKnowledge(notes, seasonQuery="мае").map { it.article.id }.toSet() == setOf("may","dash"))
    test("year wrap and inclusive endpoints", listOf("ноябрь","декабре","январём","февраль").all { searchKnowledge(notes, seasonQuery=it).map { e -> e.article.id } == listOf("wrap") })
    test("arbitrary seasonal text retains substring search", searchKnowledge(notes, seasonQuery="нима").single().article.id == "false")
    test("commas do not create a range", !knowledgeSeasonMentionsMonth("апрель, июнь", 5))
    test("malformed through separator does not create a range", !knowledgeSeasonMentionsMonth("апрель по, июнь", 5))
    test("cancellation during multiple range scan", runCatching {
        var polls = 0
        knowledgeSeasonMentionsMonth("апрель — июнь ".repeat(1000), 1) {
            if (++polls == 30) throw java.util.concurrent.CancellationException()
        }
    }.exceptionOrNull() is java.util.concurrent.CancellationException)
    val budgetKey = "щукарыба"
    val variations = (0 until 990).map { i ->
        val text = "щукарыб" + ('а' + (i % 31 + 1))
        entry("typo-$i", if (i % 3 == 0) text.uppercase(java.util.Locale.ROOT) else text,
            scientific = if (i % 5 == 0) text.uppercase(java.util.Locale.ROOT) else null)
    }
    fun oracle(rows: List<KnowledgeEntry>, cap: Int): List<String> = rows
        .flatMap { listOfNotNull(it.article.title, it.article.scientificName) }
        .map { name -> name to normalizeKnowledgeSearchText(name) }
        .filter { (_, key) -> key != budgetKey && key.startsWith("щукарыб") }
        .sortedWith(compareBy<Pair<String, String>> { it.second }.thenBy { it.first })
        .distinctBy { it.second }.take(cap.coerceAtMost(10)).map { it.first }
    test("adversarial typo output matches full sort", listOf(1, 3, 10, 99).all { cap ->
        val sample = variations.shuffled(kotlin.random.Random(cap))
        suggestKnowledgeQueries(sample, budgetKey, cap) == oracle(sample, cap)
    })
    test("late exact hit suppresses prior suggestions", suggestKnowledgeQueries(
        variations + entry("exact-late", "ЩУКАРЫБА"), budgetKey, 3).isEmpty())
    val retained = KnowledgeSuggestionCandidates(10)
    var peak = 0
    variations.forEach { row ->
        val title = row.article.title
        retained.offer(title, normalizeKnowledgeSearchText(title), 1)
        peak = maxOf(peak, retained.retainedCount)
    }
    println("TYPO_CANDIDATES offered=${variations.size} peak_retained=$peak limit=10")
    test("retained typo candidates bounded by result cap", peak <= 10 && retained.displays() == oracle(variations, 10))
    data class Offered(val display: String, val key: String, val distance: Int)
    val mixed = (0 until 500).map { i ->
        Offered("variant-${i % 71}", "k-${i % 29}", 1 + (i / 9 % 2))
    }
    val mixedComparator = compareBy<Offered> { it.distance }.thenBy { it.key }.thenBy { it.display }
    test("top-K matches distinct mixed ranking and late better duplicate", (1..10).all { cap ->
        val buffer = KnowledgeSuggestionCandidates(cap)
        val sample = mixed.shuffled(kotlin.random.Random(cap))
        sample.forEach { buffer.offer(it.display, it.key, it.distance) }
        buffer.retainedCount <= cap && buffer.displays() ==
            sample.sortedWith(mixedComparator).distinctBy { it.key }.take(cap).map { it.display }
    })
    println("$count knowledge discovery scenarios passed")
}
