package ru.dikora.app.data.ai

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.knowledge.KnowledgeCategory
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus

/** Strict synthetic regression for the denied-personal-module public Knowledge fallback.
 * No actual catalogue text, model, transport, external source or personal record is used. */
class AiDeniedPublicKnowledgeEvidenceTest {
    @Test
    fun privacyDeniedPublicKnowledgeExcerptKeepsPartialStatusAndScope() {
        val engine = AiLocalEngine()
        val partialStatus = KnowledgeSourceStatus.PARTIALLY_VERIFIED.label
        val scope = "Синтетическая ограниченная проверка SAFETY_GUIDANCE"
        val bodyMarker = "Синтетическая выдержка о послойной одежде."
        val record = AiLocalRecord(
            module = AiModule.KNOWLEDGE,
            id = "fixture-r59-gear-partial",
            title = "Одежда слоями · синтетический материал",
            body = bodyMarker,
            kind = "article",
            fields = mapOf(
                "status" to partialStatus,
                "evidenceScope" to scope,
                "category" to KnowledgeCategory.GEAR.label,
                "archived" to "false"
            ),
            verifiedAt = 100L,
            sourceTitle = "Синтетический источник",
            sourceUrl = "https://example.org/r59-synthetic"
        )
        val privateMarker = "SYNTHETIC_PRIVATE_GEAR_SENTINEL"
        val privateRecord = AiLocalRecord(AiModule.GEAR, "fixture-gear-private", "Одежда слоями", privateMarker, "item")
        val archived = record.copy(id = "fixture-r59-archived", body = "SYNTHETIC_ARCHIVED_SENTINEL",
            fields = record.fields + ("archived" to "true"))
        val withdrawn = record.copy(id = "fixture-r59-withdrawn", body = "SYNTHETIC_WITHDRAWN_SENTINEL",
            fields = record.fields + ("status" to KnowledgeSourceStatus.WITHDRAWN.label))
        val context = AiContextRead(
            records = listOf(privateRecord, archived, withdrawn, record),
            warnings = emptyList(),
            usedModules = setOf(AiModule.KNOWLEDGE),
            isPersonalDataEnabled = false
        )
        val question = "одежда слоями"

        // Existing selected-article route is a positive control for honest partial metadata.
        val selected = engine.answer(
            question = question,
            selectedMode = AiMode.KNOWLEDGE,
            launch = AiLaunchContext(AiModule.KNOWLEDGE, record.id),
            context = context
        )
        assertTrue(selected.insufficientData)
        assertEquals(listOf(record.citation()), selected.sources)
        assertTrue(selected.text.contains(bodyMarker))
        assertTrue(selected.text.contains(partialStatus))
        assertTrue(selected.text.contains(scope))
        assertTrue(selected.text.contains("не подтверждённый факт", ignoreCase = true))
        assertFalse(selected.text.contains(privateMarker))

        // Actual denied GEAR branch: public knowledge remains available, but not private GEAR.
        val answer = engine.answer(
            question = question,
            selectedMode = AiMode.GEAR,
            launch = AiLaunchContext(),
            context = context
        )
        assertEquals(AiMode.GEAR, answer.mode)
        assertTrue(answer.insufficientData)
        assertEquals(AiProviderType.DETERMINISTIC_CORE, answer.providerAttribution)
        assertNull(answer.actionDraft)
        assertEquals(listOf("Открыть настройки приватности", "Открыть KNOWLEDGE"), answer.nextActions)
        assertEquals(listOf(record.citation()), answer.sources)
        assertTrue(answer.text.contains("настройках приватности"))
        assertTrue(answer.text.contains(record.title))
        assertFalse(answer.text.contains(privateMarker))
        assertFalse(answer.text.contains("SYNTHETIC_ARCHIVED_SENTINEL"))
        assertFalse(answer.text.contains("SYNTHETIC_WITHDRAWN_SENTINEL"))
        println("R59_DENIED_PUBLIC_PARTIAL_CONTROLS_OK privacy=1 source=1 selectedControl=1 privateExcluded=1 archivedExcluded=1 withdrawnExcluded=1 deterministic=1")

        // If a public body is quoted, status and evidence scope must be in the actual answer
        // text, with an explicit knowledge-verification caveat. The generic privacy/insufficiency
        // warning alone and a possibly ellipsized source chip are not substitutes.
        val bodyShown = answer.text.contains(bodyMarker)
        val statusShown = answer.text.contains(partialStatus)
        val scopeShown = answer.text.contains(scope)
        val caveatShown = answer.text.contains("не подтверждённый факт", ignoreCase = true) ||
            answer.text.contains("требуют отдельной сверки", ignoreCase = true) ||
            answer.text.contains("не является подтверждением", ignoreCase = true)
        println("R59_DENIED_PUBLIC_PARTIAL_OBSERVED body=${if (bodyShown) 1 else 0} status=${if (statusShown) 1 else 0} scope=${if (scopeShown) 1 else 0} caveat=${if (caveatShown) 1 else 0}")
        // An implementation may safely omit the synthetic body instead of making an
        // unsupported factual excerpt; retained title/source and privacy controls above still apply.
        assertTrue("R59_DENIED_PUBLIC_PARTIAL_PROVENANCE_ONLY",
            !bodyShown || (statusShown && scopeShown && caveatShown))
    }
}
