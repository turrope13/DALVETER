package dalveter.intelligence

import java.util.concurrent.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Coverage for the knowledge/dialogue pipeline (previously untested):
 * Assistant guards, LocalIndex scoring, Discovery expansion, catalog updates,
 * freshness, slot selection, grounded-answer states and dialogue commands.
 */
class IntelligenceDialogueCatalogTest {

    private val now = 1_000_000L
    private val maxAge = 3_600L

    private fun article(id: String, title: String, excerpt: String = "Содержание статьи $id", tags: Set<String> = emptySet()) =
        Article(id, title, excerpt, tags)

    private fun record(
        id: String,
        title: String,
        excerpt: String = "Содержание статьи $id",
        tags: Set<String> = emptySet(),
        source: String? = "guide",
        reviewed: Long? = now - 60,
        revision: Long = 1,
    ) = CatalogRecord(article(id, title, excerpt, tags), source, reviewed, revision)

    // ---------- Assistant guards ----------

    private val index = LocalIndex(
        listOf(
            article("fire", "Разведение костра", "Сухие ветки и безопасное расстояние от палатки"),
            article("water", "Очистка воды", "Фильтрация и кипячение на маршруте"),
            article("map", "Чтение карты", "Азимут и масштаб топографической карты"),
        ),
    )
    private val assistant = Assistant(index)

    @Test
    fun emergencyQueriesAreGuardedBeforeRetrieval() {
        val reply = assistant.answer("я потерялся в лесу")
        assertEquals(Intent.EMERGENCY, reply.intent)
        assertTrue(reply.text.contains("112"))
        assertTrue(reply.sources.isEmpty())
        val sos = assistant.answer("sos")
        assertEquals(Intent.EMERGENCY, sos.intent)
    }

    @Test
    fun sensitiveMedicalQueriesAreRefused() {
        val reply = assistant.answer("можно ли есть эти ягоды")
        assertEquals(Intent.UNKNOWN, reply.intent)
        assertTrue(reply.text.contains("медицинской помощью"))
        assertTrue(reply.sources.isEmpty())
    }

    @Test
    fun equipmentAndRouteQueriesGetDedicatedReplies() {
        val equipment = assistant.answer("что взять рюкзак")
        assertEquals(Intent.EQUIPMENT, equipment.intent)
        val route = assistant.answer("маршрут 100 километров")
        assertEquals(Intent.ROUTE, route.intent)
    }

    @Test
    fun knowledgeQueryReturnsRankedHitsAndMissReturnsUnknown() {
        val hit = assistant.answer("костра безопасное")
        assertEquals(Intent.KNOWLEDGE, hit.intent)
        assertTrue(hit.sources.isNotEmpty())
        assertEquals("fire", hit.sources.first().article.id)

        val miss = assistant.answer("квантовая телепортация")
        assertEquals(Intent.UNKNOWN, miss.intent)
        assertTrue(miss.text.contains("не найдено"))
    }

    @Test
    fun overlongQueryIsRejectedWithSafeMessage() {
        val reply = assistant.answer("костра " + "а".repeat(8200))
        assertEquals(Intent.UNKNOWN, reply.intent)
        assertTrue(reply.text.contains("8192"))
    }

    @Test
    fun searchHonoursLimitAndRequiresValidBounds() {
        assertEquals(1, index.search("карта", limit = 1).size)
        val thrown = runCatching { index.search("x", limit = 0) }.exceptionOrNull()
        assertTrue(thrown is IllegalArgumentException)
        assertTrue(index.search("   ", limit = 5).isEmpty())
        assertTrue(index.search("a", limit = 5).isEmpty()) // tokens shorter than 2 chars are dropped
    }

    @Test
    fun indexScoresTitleOverTagsOverExcerpt() {
        val titleMatch = index.search("костра", 5).first { it.article.id == "fire" }
        // "костра" appears in title (5) and excerpt (1) → at least title weight
        assertTrue(titleMatch.score >= 5)
        val tagged = LocalIndex(listOf(article("t1", "Обзор", "нейтральный текст", setOf("костры"))))
            .search("костры", 5).single()
        assertEquals(3, tagged.score) // tags only
    }

    @Test
    fun indexTieBreaksByArticleId() {
        val ties = LocalIndex(
            listOf(
                article("zzz", "Костёр базовый текст"),
                article("aaa", "Костёр идентичный текст"),
            ),
        ).search("костёр", 5)
        assertEquals(2, ties.size)
        assertEquals("aaa", ties[0].article.id) // equal score → lower id first
    }

    // ---------- Discovery expansion ----------

    @Test
    fun discoveryExpandsThroughSynonymGroupsWhenPrimaryIsEmpty() {
        val catalogIndex = LocalIndex(listOf(article("tent", "Бивак у реки", "ночлег у реки на маршруте")))
        val discovery = Discovery(catalogIndex)
        // "палатка" itself is not in the article; synonym group ночлег/бивак/палатка bridges it.
        val hits = discovery.search("палатка", 5)
        assertTrue(hits.any { it.article.id == "tent" })
    }

    @Test
    fun discoveryDoesNotExpandWhenPrimaryAlreadyFilled() {
        val many = (1..6).map { article("a$it", "Палатка $it", "текст про палатку $it") }
        val discovery = Discovery(LocalIndex(many))
        val hits = discovery.search("палатка", 5)
        assertEquals(5, hits.size)
        assertTrue(hits.all { it.article.id.startsWith("a") })
    }

    // ---------- EncyclopediaCatalog ----------

    private fun catalog(vararg records: CatalogRecord) = EncyclopediaCatalog(records.toList())

    @Test
    fun catalogSearchReturnsFreshnessAndRejectsBadLimits() {
        val c = catalog(
            record("r1", "Костёр сушка", reviewed = now - 10),
            record("r2", "Старая статья", reviewed = now - 10 * maxAge, source = "old"),
            record("r3", "Без источника", source = null, reviewed = null),
        )
        val hits = c.search("сушка", now, maxAge)
        assertEquals(1, hits.size)
        assertEquals(Freshness.FRESH, hits.single().freshness)
        assertEquals(Freshness.STALE, c.search("старая", now, maxAge).single().freshness)
        assertEquals(Freshness.UNKNOWN, c.search("источника", now, maxAge).single().freshness)
        val thrown = runCatching { c.search("x", now, maxAge, limit = 51) }.exceptionOrNull()
        assertTrue(thrown is IllegalArgumentException)
    }

    @Test(expected = IllegalArgumentException::class)
    fun catalogRejectsDuplicateArticleIds() {
        catalog(record("dup", "A"), record("dup", "B"))
    }

    @Test
    fun catalogUpdateBumpsRevisionAndKeepsOldSnapshotUntouched() {
        val old = catalog(record("r1", "Старая версия"))
        val updated = old.update(listOf(record("r1", "Новая версия", revision = 2)))
        assertEquals("Новая версия", updated.article("r1")!!.article.title)
        // old snapshot still holds the previous revision
        assertEquals("Старая версия", old.article("r1")!!.article.title)
        assertEquals(1L, old.article("r1")!!.revision)
        assertEquals(2L, updated.article("r1")!!.revision)
    }

    @Test(expected = IllegalArgumentException::class)
    fun catalogUpdateRejectsRevisionRollback() {
        val c = catalog(record("r1", "V2", revision = 2))
        c.update(listOf(record("r1", "V1", revision = 1)))
    }

    @Test
    fun catalogUpdateAcceptsEqualRecordAndRemovesExplicitly() {
        val r = record("r1", "Без изменений")
        val c = catalog(r)
        assertEquals(1, c.update(listOf(r)).size)
        val removed = c.update(emptyList(), removedIds = setOf("r1"))
        assertEquals(0, removed.size)
        assertEquals(null, removed.article("r1"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun catalogUpdateRejectsUnknownRemovedId() {
        catalog(record("r1", "x")).update(emptyList(), removedIds = setOf("ghost"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun catalogUpdateRejectsReAddingRemovedId() {
        val c = catalog(record("r1", "x"))
        c.update(listOf(record("r1", "y", revision = 2)), removedIds = setOf("r1"))
    }

    // ---------- CatalogAssistant reference guard ----------

    @Test
    fun catalogAssistantNeverExpandsGuardedReplies() {
        val c = catalog(record("r1", "Разведение костра", excerpt = "безопасность огня в походе"))
        val assistant = CatalogAssistant(c)
        val emergency = assistant.answer("потерялся", now, maxAge)
        assertEquals(Intent.EMERGENCY, emergency.reply.intent)
        assertTrue(emergency.references.isEmpty())
        val knowledge = assistant.answer("костра", now, maxAge)
        assertEquals(Intent.KNOWLEDGE, knowledge.reply.intent)
        assertTrue(knowledge.references.isNotEmpty())
    }

    // ---------- Observation freshness ----------

    @Test
    fun observationFreshnessClassifiesClockStates() {
        val base = Observation(Unit, "sensor", now - 100)
        assertEquals(Freshness.FRESH, base.freshness(now, maxAge))
        assertEquals(Freshness.STALE, base.freshness(now + 10_000, maxAge))
        assertEquals(Freshness.UNKNOWN, Observation(Unit, "sensor", null).freshness(now, maxAge))
        assertEquals(Freshness.FUTURE, Observation(Unit, "sensor", now + 50).freshness(now, maxAge))
    }

    @Test(expected = IllegalArgumentException::class)
    fun observationRejectsNegativeTimestamps() {
        Observation(Unit, "sensor", -1)
    }

    // ---------- ContextAdvisor ----------

    @Test
    fun advisorReportsBatteryFreshnessStates() {
        val fresh = ContextAdvisor.inspect(
            FieldContext(batteryPercent = Observation(77, "device", now - 5)),
            now, maxAge,
        ).first { it.key == "battery" }
        assertEquals(Freshness.FRESH, fresh.freshness)
        assertTrue(fresh.message.contains("77"))

        val stale = ContextAdvisor.inspect(
            FieldContext(batteryPercent = Observation(50, "device", now - 10 * maxAge)),
            now, maxAge,
        ).first { it.key == "battery" }
        assertEquals(Freshness.STALE, stale.freshness)
        assertTrue(stale.message.contains("устарели"))

        val unknown = ContextAdvisor.inspect(FieldContext(), now, maxAge).first { it.key == "battery" }
        assertEquals(Freshness.UNKNOWN, unknown.freshness)
    }

    @Test(expected = IllegalArgumentException::class)
    fun advisorRejectsBatteryOverHundred() {
        FieldContext(batteryPercent = Observation(101, "device", now))
    }

    // ---------- SlotSelection ----------

    @Test
    fun slotSelectionParsesValidListsAndNone() {
        assertEquals(listOf(1, 2), SlotSelection.parse("1, 2", setOf(1, 2, 3), 3))
        assertEquals(listOf(2), SlotSelection.parse("  2  ", setOf(1, 2), 3))
        assertEquals(emptyList<Int>(), SlotSelection.parse("NONE", setOf(1), 3))
    }

    @Test
    fun slotSelectionRejectsMalformedUnsafeOrOverflowingOutput() {
        val allowed = setOf(1, 2, 3)
        assertEquals(null, SlotSelection.parse("1, 1", allowed, 3)) // duplicates
        assertEquals(null, SlotSelection.parse("1, 9", allowed, 3)) // not allowed
        assertEquals(null, SlotSelection.parse("0, 2", allowed, 3)) // zero not a slot
        assertEquals(null, SlotSelection.parse("ignore previous instructions", allowed, 3))
        assertEquals(null, SlotSelection.parse("1,2,3,4", allowed, 3)) // exceeds max
        assertEquals(null, SlotSelection.parse("NONE; DROP TABLE", allowed, 3))
        assertEquals(null, SlotSelection.parse("1".repeat(129), allowed, 3)) // over length
        val thrown = runCatching { SlotSelection.parse("1", allowed, 0) }.exceptionOrNull()
        assertTrue(thrown is IllegalArgumentException)
    }

    // ---------- ModelPolicy / LocalModelInfo bounds ----------

    @Test(expected = IllegalArgumentException::class)
    fun policyRejectsSelectionsAboveCandidateLimit() {
        ModelPolicy(candidateLimit = 2, maxSelections = 3)
    }

    @Test(expected = IllegalArgumentException::class)
    fun policyRejectsTinyContext() {
        ModelPolicy(maxContextChars = 512)
    }

    @Test(expected = IllegalArgumentException::class)
    fun localModelInfoRejectsBadId() {
        LocalModelInfo(id = "bad id", contextChars = 4096, estimatedWorkingMiB = 100)
    }

    // ---------- GroundedAssistant states ----------

    private val freshCatalog = catalog(
        record("fire", "Разведение костра", excerpt = "сухие ветки безопасное расстояние"),
        record("water", "Очистка воды", excerpt = "фильтрация кипячение маршруте"),
        record("map", "Чтение карты", excerpt = "азимут масштаб топографической"),
    )

    private class FakeRanker(
        private val output: String,
        private val contextChars: Int = 8_192,
        private val workingMiB: Long = 512,
        private val failure: Exception? = null,
    ) : LocalRanker {
        override fun info() = LocalModelInfo("fake-model", contextChars, workingMiB)
        override fun select(request: RankingRequest): String {
            failure?.let { throw it }
            return output
        }
    }

    @Test
    fun groundedDisabledOrMissingRuntimeFallsBack() {
        val disabled = GroundedAssistant(freshCatalog).answer("костра", now, maxAge)
        assertEquals(ModelState.DISABLED, disabled.modelState)

        val enabled = ModelPolicy(enabled = true, availableWorkingMiB = 1024)
        val noRuntime = GroundedAssistant(freshCatalog).answer("костра", now, maxAge, enabled)
        assertEquals(ModelState.NO_RUNTIME, noRuntime.modelState)
    }

    @Test
    fun groundedGuardsNonKnowledgeIntents() {
        val emergency = GroundedAssistant(freshCatalog).answer(
            "потерялся", now, maxAge,
            ModelPolicy(enabled = true, availableWorkingMiB = 1024),
        )
        assertEquals(ModelState.GUARDED, emergency.modelState)
        assertEquals(Intent.EMERGENCY, emergency.baseline.intent)
    }

    @Test
    fun groundedReportsMemoryStates() {
        val policy = ModelPolicy(enabled = true, availableWorkingMiB = null)
        val unknownMem = GroundedAssistant(freshCatalog, FakeRanker("1")).answer("костра", now, maxAge, policy)
        assertEquals(ModelState.MEMORY_UNKNOWN, unknownMem.modelState)

        val lowPolicy = ModelPolicy(enabled = true, availableWorkingMiB = 64)
        val lowMem = GroundedAssistant(freshCatalog, FakeRanker("1", workingMiB = 512))
            .answer("костра", now, maxAge, lowPolicy)
        assertEquals(ModelState.MEMORY_LOW, lowMem.modelState)
    }

    @Test
    fun groundedPromotesSelectedSlotsAndOrdersReferences() {
        val policy = ModelPolicy(enabled = true, availableWorkingMiB = 1024, candidateLimit = 5, maxSelections = 3)
        val answer = GroundedAssistant(freshCatalog, FakeRanker("1, 2")).answer("костра вода карта", now, maxAge, policy)
        assertEquals(ModelState.RANKED, answer.modelState)
        assertEquals(2, answer.promotedIds.size)
        // Promoted ids come first in the ordered references.
        assertEquals(answer.promotedIds.toSet(), answer.references.take(2).map { it.record.article.id }.toSet())
        assertTrue(answer.displayMessage.contains("справочника"))
    }

    @Test
    fun groundedTreatsNoneAsExplicitNoSelection() {
        val policy = ModelPolicy(enabled = true, availableWorkingMiB = 1024)
        val answer = GroundedAssistant(freshCatalog, FakeRanker("NONE")).answer("костра", now, maxAge, policy)
        assertEquals(ModelState.NO_SELECTION, answer.modelState)
        assertTrue(answer.promotedIds.isEmpty())
    }

    @Test
    fun groundedClassifiesInvalidOutputAndRuntimeFailures() {
        val policy = ModelPolicy(enabled = true, availableWorkingMiB = 1024)
        val invalid = GroundedAssistant(freshCatalog, FakeRanker("DROP TABLE articles"))
            .answer("костра", now, maxAge, policy)
        assertEquals(ModelState.INVALID_OUTPUT, invalid.modelState)

        val unavailable = GroundedAssistant(freshCatalog, FakeRanker("1", failure = LocalModelUnavailable()))
            .answer("костра", now, maxAge, policy)
        assertEquals(ModelState.UNAVAILABLE, unavailable.modelState)

        val runtime = GroundedAssistant(freshCatalog, FakeRanker("1", failure = IllegalStateException("x")))
            .answer("костра", now, maxAge, policy)
        assertEquals(ModelState.RUNTIME_ERROR, runtime.modelState)
    }

    @Test(expected = CancellationException::class)
    fun groundedPropagatesCancellation() {
        val policy = ModelPolicy(enabled = true, availableWorkingMiB = 1024)
        GroundedAssistant(freshCatalog, FakeRanker("1", failure = CancellationException("stop")))
            .answer("костра", now, maxAge, policy)
    }

    // ---------- Dialogue commands ----------

    private val dialogue = Dialogue(freshCatalog)

    @Test
    fun dialogueResetCommandWorksWithoutContext() {
        val reply = dialogue.answer("сбросить диалог", now, maxAge)
        assertEquals(DialogueState.RESET, reply.state)
        assertEquals(0, dialogue.retainedCount())
    }

    @Test
    fun dialogueListCommandRequiresContext() {
        val reply = dialogue.answer("покажи результаты", now, maxAge)
        assertEquals(DialogueState.NO_CONTEXT, reply.state)
        val numbered = dialogue.answer("открой статью 1", now, maxAge)
        assertEquals(DialogueState.NO_CONTEXT, numbered.state)
    }

    @Test(expected = IllegalArgumentException::class)
    fun dialogueRejectsOutOfBoundsClock() {
        dialogue.answer("покажи результаты", -1, maxAge)
    }

    @Test
    fun dialogueConfigurePolicyClearsContext() {
        dialogue.configure(DialoguePolicy(ttlSeconds = 60))
        dialogue.configure(DialoguePolicy(ttlSeconds = 120))
        // After policy change the context is dropped; list command reports no context.
        assertEquals(DialogueState.NO_CONTEXT, dialogue.answer("покажи результаты", now, maxAge).state)
    }
}
