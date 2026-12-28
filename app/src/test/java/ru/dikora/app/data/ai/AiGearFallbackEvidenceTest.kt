package ru.dikora.app.data.ai

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.knowledge.KnowledgeCategory
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus

/** Strict synthetic provenance check for the actual allowed-but-empty GEAR fallback.
 * No model, network, real personal record, external source or action application. */
class AiGearFallbackEvidenceTest {
    @Test
    fun gearFallbackWithoutVerifiedEvidenceDoesNotDeclareVerifiedKnowledge() {
        val engine = AiLocalEngine()
        val partialStatus = KnowledgeSourceStatus.PARTIALLY_VERIFIED.label
        val scope = "Синтетическая ограниченная область проверки SAFETY_GUIDANCE"
        val record = AiLocalRecord(
            module = AiModule.KNOWLEDGE,
            id = "fixture-r59-gear-partial-fallback",
            title = "Обслуживание катушки · синтетический материал",
            body = "Синтетический контроль: как обслужить катушку.",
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
        val privateMarker = "SYNTHETIC_UNAUTHORIZED_JOURNAL_SENTINEL"
        val decoy = AiLocalRecord(AiModule.JOURNAL, "fixture-journal-denied",
            "Обслуживание катушки", privateMarker, "outing")
        val question = "как обслужить катушку"
        fun answer(rows: List<AiLocalRecord>, modules: Set<AiModule>, personal: Boolean) =
            engine.answer(question, AiMode.GEAR, AiLaunchContext(), AiContextRead(rows, emptyList(), modules, personal))

        // Actual GEAR is allowed, but there are no GEAR records; a private unrelated
        // synthetic decoy may never be used. This enters the actual Gear specialist fallback.
        val allowed = setOf(AiModule.GEAR, AiModule.KNOWLEDGE)
        val empty = answer(listOf(decoy), allowed, true)
        val partial = answer(listOf(decoy, record), allowed, true)
        for (result in listOf(empty, partial)) {
            assertEquals(AiMode.GEAR, result.mode)
            assertTrue(result.insufficientData)
            assertEquals(AiProviderType.DETERMINISTIC_CORE, result.providerAttribution)
            assertTrue(result.text.contains("В модуле GEAR локальных записей нет"))
            assertFalse(result.text.contains(privateMarker))
            assertTrue(result.sources.none { it.id == decoy.id || it.module == AiModule.JOURNAL })
            assertTrue(result.epistemicBreakdown.any { it.category == EpistemicCategory.PRACTICAL_HEURISTIC })
            assertTrue(result.text.contains(EpistemicCategory.PRACTICAL_HEURISTIC.badge))
            val draft = requireNotNull(result.actionDraft as? AiActionDraft.GearKit)
            assertEquals("GEAR_KIT", draft.type)
            assertEquals("Набор для полевого ремонта", draft.title)
            assertEquals(ActionDraftStatus.PENDING, draft.status)
            assertTrue(draft.items.isNotEmpty())
            assertTrue(result.nextActions.isNotEmpty())
        }
        assertTrue(empty.sources.isEmpty())
        assertEquals("Связанные локальные источники не найдены", empty.evidenceSummary)
        assertEquals(listOf(record.citation()), partial.sources)
        assertTrue(partial.text.contains(partialStatus))
        assertTrue(partial.text.contains("материалы без подтверждённой проверки"))
        assertFalse(AiKnowledgeEvidence.hasVerificationMetadata(record))

        // The already accepted denied-personal branch is a separate positive control.
        val denied = answer(listOf(decoy, record), setOf(AiModule.KNOWLEDGE), false)
        assertEquals(AiMode.GEAR, denied.mode)
        assertTrue(denied.insufficientData)
        assertNull(denied.actionDraft)
        assertEquals(listOf(record.citation()), denied.sources)
        assertTrue(denied.text.contains("настройках приватности"))
        assertTrue(denied.text.contains(partialStatus))
        assertTrue(denied.text.contains(scope))
        assertTrue(denied.text.contains("Это не подтверждённый факт."))
        assertFalse(denied.text.contains(privateMarker))
        assertEquals(listOf("Открыть настройки приватности", "Открыть KNOWLEDGE"), denied.nextActions)
        println("R59_GEAR_FALLBACK_CONTROLS_OK allowedEmpty=1 allowedPartial=1 partialCaveat=1 sources=1 privateExcluded=1 draftPending=2 heuristics=2 deniedControl=1 deterministic=1")

        // No independently verified record backs either fallback. Do not present a fixed
        // specialist assertion as VERIFIED or cite the old generic unsupported reference.
        fun verified(a: AiAnswer) = a.epistemicBreakdown.count { it.category == EpistemicCategory.VERIFIED_KNOWLEDGE }
        fun badge(a: AiAnswer) = if (a.text.contains(EpistemicCategory.VERIFIED_KNOWLEDGE.badge)) 1 else 0
        fun genericReference(a: AiAnswer) = if (a.epistemicBreakdown.any { it.sourceReference == "Регламент обслуживания" } ||
            a.text.contains("Регламент обслуживания")) 1 else 0
        val observed = listOf(verified(empty), verified(partial), badge(empty), badge(partial),
            genericReference(empty), genericReference(partial))
        println("R59_GEAR_FALLBACK_EVIDENCE_OBSERVED emptyVerified=" + observed[0] + " partialVerified=" + observed[1] +
            " emptyBadge=" + observed[2] + " partialBadge=" + observed[3] +
            " emptyGenericRef=" + observed[4] + " partialGenericRef=" + observed[5])
        assertEquals("R59_GEAR_FALLBACK_UNSUPPORTED_VERIFIED_ONLY", List(6) { 0 }, observed)
    }
}
