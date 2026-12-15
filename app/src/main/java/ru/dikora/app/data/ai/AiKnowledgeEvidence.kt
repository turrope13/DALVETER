package ru.dikora.app.data.ai

import ru.dikora.app.data.knowledge.KnowledgeCategory
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import ru.dikora.app.data.knowledge.riskNotice
import ru.dikora.app.data.knowledge.isSafeKnowledgeSource
import ru.dikora.app.data.knowledge.hasKnowledgeVerificationMetadata

/** Eligibility and editorial metadata are not independent verification of a claim. */
internal object AiKnowledgeEvidence {
    private val topicalFields = setOf("category", "materialType", "scientificName", "regional", "regions", "seasonal", "subjects", "synonyms", "tags")

    fun topicalMetadata(row: AiLocalRecord): Map<String, String> =
        if (row.module == AiModule.KNOWLEDGE) row.fields.filterKeys { it in topicalFields } else row.fields

    fun eligible(records: List<AiLocalRecord>): List<AiLocalRecord> {
        val valid = records.filter { it.module == AiModule.KNOWLEDGE }
            .groupBy { it.id }.values.mapNotNull { copies ->
                copies.distinct().singleOrNull()?.takeIf { row ->
                    val archived = row.fields["archived"]?.trim()
                    val status = row.fields["status"]?.trim()
                    row.id.isNotBlank() && row.kind == "article" &&
                        (archived == null || archived.equals("false", ignoreCase = true)) &&
                        !status.equals(KnowledgeSourceStatus.WITHDRAWN.label, ignoreCase = true) &&
                        !status.equals(KnowledgeSourceStatus.WITHDRAWN.name, ignoreCase = true) &&
                        !status.equals(KnowledgeSourceStatus.OUTDATED.label, ignoreCase = true) &&
                        !status.equals(KnowledgeSourceStatus.OUTDATED.name, ignoreCase = true)
                }
            }.toSet()
        // Journal event records can intentionally share the outing ID: do not deduplicate other modules.
        val seen = hashSetOf<String>()
        return records.filter { row -> row.module != AiModule.KNOWLEDGE || (row in valid && seen.add(row.id)) }
    }

    fun hasVerificationMetadata(row: AiLocalRecord, nowMillis: Long = System.currentTimeMillis()): Boolean =
        row.module == AiModule.KNOWLEDGE && hasKnowledgeVerificationMetadata(
            row.fields["status"] == KnowledgeSourceStatus.VERIFIED.label, row.verifiedAt,
            row.sourceTitle, isSafeKnowledgeSource(row.sourceUrl), row.body.isNotBlank(), nowMillis)

    fun riskNotice(row: AiLocalRecord): String? = if (row.module == AiModule.KNOWLEDGE) {
        KnowledgeCategory.entries.firstOrNull { it.label == row.fields["category"] }?.riskNotice()
    } else null
}
