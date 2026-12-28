package ru.dikora.app.data.ai

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.knowledge.KnowledgeCategory
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus

/** The denied-personal fallback must not turn unsupported or risky synthetic body text
 * into field advice. All explicit metadata is synthetic; no sources are contacted. */
class AiDeniedPublicKnowledgeOmissionTest {
    @Test
    fun unsupportedOrRiskyDeniedKnowledgeKeepsSourceButOmitsBody() {
        val partial = KnowledgeSourceStatus.PARTIALLY_VERIFIED.label
        val scope = "Синтетическая ограниченная область проверки SAFETY_GUIDANCE"
        val base = AiLocalRecord(
            module = AiModule.KNOWLEDGE,
            id = "fixture-r59-omission",
            title = "Одежда слоями · синтетический контроль",
            body = "Синтетическое содержимое одежды слоями. SYNTHETIC_OMIT_BODY",
            fields = mapOf(
                "status" to partial,
                "evidenceScope" to scope,
                "category" to KnowledgeCategory.GEAR.label,
                "archived" to "false"
            ),
            verifiedAt = 100L,
            sourceTitle = "Синтетический источник",
            sourceUrl = "https://example.org/r59-synthetic"
        )
        val cases = listOf(
            base.copy(id = "fixture-missing-scope", fields = base.fields - "evidenceScope"),
            base.copy(id = "fixture-missing-source", sourceUrl = null),
            base.copy(id = "fixture-unsupported-status",
                fields = base.fields + ("status" to KnowledgeSourceStatus.NEEDS_VERIFICATION.label)),
            base.copy(id = "fixture-category-risk",
                fields = base.fields + ("category" to KnowledgeCategory.SAFETY.label))
        )
        val engine = AiLocalEngine()
        cases.forEach { row ->
            val answer = engine.answer(
                question = "одежда слоями",
                selectedMode = AiMode.GEAR,
                launch = AiLaunchContext(),
                context = AiContextRead(listOf(row), emptyList(), setOf(AiModule.KNOWLEDGE), false)
            )
            assertEquals(AiMode.GEAR, answer.mode)
            assertTrue(answer.insufficientData)
            assertEquals(AiProviderType.DETERMINISTIC_CORE, answer.providerAttribution)
            assertNull(answer.actionDraft)
            assertEquals(listOf("Открыть настройки приватности", "Открыть KNOWLEDGE"), answer.nextActions)
            assertEquals(listOf(row.citation()), answer.sources)
            assertTrue(answer.text.contains("настройках приватности"))
            assertTrue(answer.text.contains(row.title))
            assertTrue(answer.text.contains(row.fields.getValue("status")))
            assertTrue(answer.text.contains("Выдержка не показана"))
            assertFalse(answer.text.contains("SYNTHETIC_OMIT_BODY"))
            assertFalse(answer.text.contains(row.body))
            assertTrue(answer.text.contains("Это не подтверждённый факт."))
            val expectedScope = row.fields["evidenceScope"]
            if (expectedScope == null) assertTrue(answer.text.contains("Область проверки не указана"))
            else assertTrue(answer.text.contains(expectedScope))
            val risk = AiKnowledgeEvidence.riskNotice(row)
            if (row.id == "fixture-category-risk") {
                assertNotNull(risk)
                assertTrue(answer.text.contains(requireNotNull(risk)))
            } else assertNull(risk)
        }
        println("R59_DENIED_PUBLIC_PARTIAL_OMISSION_OK cases=4 scopeAbsent=1 sourceAbsent=1 unsupportedStatus=1 categoryRisk=1 sourceRetained=1 privacy=1")
    }
}
