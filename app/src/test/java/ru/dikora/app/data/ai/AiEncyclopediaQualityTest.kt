package ru.dikora.app.data.ai

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus

class AiEncyclopediaQualityTest {
    private val engine = AiLocalEngine()
    private val pike = AiLocalRecord(AiModule.KNOWLEDGE, "p", "Щука", "Хищная рыба")
    private val perch = pike.copy(id = "o", title = "Окунь")
    private val rows = listOf(pike, perch, pike.copy(id = "s", title = "Судак"))

    @Test fun inflectionNegationAndContrast() {
        for (query in listOf("не про щуку, а об окуне", "окунь без щуки и судака", "не речную щуку, а окуня")) {
            assertEquals(query, listOf("o"), engine.searchEncyclopedia(query, rows).sources.map { it.id })
            assertEquals(query, listOf("o"), MultiDomainSearchEngine().search(query, rows).map { it.record.id })
            assertFalse(AiEntityExtractor.extract(query).species.contains("щука"))
        }
        assertTrue(engine.searchEncyclopedia("не щуку", rows).sources.isEmpty())
    }

    @Test fun dialogueDoesNotChooseFirstOrRejectedFish() {
        fun advice(q: String) = AiDomainSpecialists.evaluateFishing(q, emptyList(), false)
        assertTrue(advice("не щука, а окунь").summary.contains("окуня"))
        assertTrue(advice("щука или окунь").recommendations.isEmpty())
        assertTrue(advice("не щука").confidence < 0.7f)
        val animals = listOf(pike.copy(title = "Лось"), perch.copy(title = "Лосось"))
        assertEquals("o", engine.searchEncyclopedia("не лося, а лосося", animals).sources.single().id)
    }

    @Test fun distinctSpeciesGetSeparateResults() {
        val result = engine.searchEncyclopedia("Сравни щуку и окуня", rows)
        assertEquals(listOf("p", "o"), result.sources.map { it.id })
        assertTrue(result.insufficientData && result.text.contains("несколько видов"))
    }

    @Test fun normalizedSynonymsAndWordBoundaries() {
        val gear = pike.copy(title = "Снаряжение", body = "Клёв")
        for (query in listOf("ЭКИПИРОВКИ", "КЛЕВ", "кле\u0308в")) {
            assertEquals(query, "p", engine.searchEncyclopedia(query, listOf(gear)).sources.single().id)
        }
        assertTrue(engine.searchEncyclopedia("сом", listOf(gear.copy(title = "Сомнение"))).sources.isEmpty())
    }

    @Test fun sameIdRefreshesTextSourceAndMutableRegions() {
        val fields = mutableMapOf("regions" to "Карелия")
        var row = pike.copy(fields = fields)
        fun ask(query: String) = engine.searchEncyclopedia(query, listOf(row))
        assertTrue(ask("Карелия").sources.isNotEmpty())
        assertTrue(ask("Хищная").sources.isNotEmpty())
        fields["regions"] = "Алтай"
        assertTrue(ask("Карелия").sources.isEmpty())
        assertTrue(ask("Алтай").sources.isNotEmpty())
        row = row.copy(body = "Засада")
        assertTrue(ask("Хищная").sources.isEmpty())
        assertTrue(ask("Засада").sources.isNotEmpty())
        row = row.copy(sourceTitle = "Справочник", sourceUrl = "https://example.org/new")
        assertTrue(ask("Щука").text.contains("Справочник (https://example.org/new)"))
        assertTrue(ask("Справочник").sources.isEmpty())
    }

    @Test fun staleUnknownAndWithdrawnNeverLeakBody() {
        val old = pike.copy(fields = mapOf("status" to KnowledgeSourceStatus.OUTDATED.label))
        val stale = engine.searchEncyclopedia("щука", listOf(old))
        assertTrue(stale.insufficientData && stale.sources.isEmpty() && stale.text.contains("устарел"))
        assertFalse(stale.text.contains(old.body))
        for (catalog in listOf(emptyList(), listOf(old, pike), listOf(old.copy(fields = mapOf("status" to "WITHDRAWN"))))) {
            val answer = engine.searchEncyclopedia("щука", catalog)
            assertTrue(answer.insufficientData && answer.sources.isEmpty() && answer.text.contains("сведений"))
        }
    }

    @Test fun sourceScopeDateAndPermissionAreIndependent() {
        val row = pike.copy(fields = mapOf("status" to KnowledgeSourceStatus.VERIFIED.label, "evidenceScope" to "Описание вида"),
            verifiedAt = 1704110400000L, sourceTitle = "Каталог", sourceUrl = "https://example.org/fish")
        val verified = engine.searchEncyclopedia("щука", listOf(row))
        assertFalse(verified.insufficientData)
        assertTrue(verified.text.contains("Описание вида") && verified.text.contains(aiDate(row.verifiedAt)))
        val permission = engine.searchEncyclopedia("Можно ли ловить щуку?", listOf(row))
        assertTrue(permission.insufficientData && permission.text.contains("не разрешение"))
        val bad = engine.searchEncyclopedia("щука", listOf(row.copy(verifiedAt = Long.MAX_VALUE, sourceUrl = "http://unsafe")))
        assertTrue(bad.insufficientData && bad.text.contains("дата проверки не указана"))
        assertFalse(bad.text.contains("unsafe") || bad.text.contains(KnowledgeSourceStatus.VERIFIED.label))
    }
}
