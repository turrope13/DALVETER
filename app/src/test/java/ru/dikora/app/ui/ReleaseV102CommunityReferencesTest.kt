package ru.dikora.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.dikora.app.data.community.CommunityReference
import ru.dikora.app.data.community.CommunityReferenceKind
import ru.dikora.app.data.knowledge.KnowledgeArticle
import ru.dikora.app.data.knowledge.KnowledgeCategory
import ru.dikora.app.data.knowledge.KnowledgeEntry
import ru.dikora.app.data.knowledge.KnowledgePersonalRecord
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import ru.dikora.app.ui.screens.releaseV102CommunityReferences

class ReleaseV102CommunityReferencesTest {
    private fun entry(id: String, archived: Boolean = false, offline: Boolean = true,
                      status: KnowledgeSourceStatus = KnowledgeSourceStatus.REFERENCE,
                      category: KnowledgeCategory = KnowledgeCategory.FISH): KnowledgeEntry = KnowledgeEntry(
        KnowledgeArticle(id = id, title = "Вид $id", category = category, summary = "", body = "",
            imageAssetPath = null, regionalNotes = "", seasonalNotes = "", sourceTitle = "Источник", sourceUrl = null,
            sourceStatus = status, verifiedAt = null, isOfflineAvailable = offline, catalogRevision = 1,
            isArchived = archived),
        KnowledgePersonalRecord(articleId = id, note = "ЛИЧНАЯ ТЕСТОВАЯ ЗАПИСЬ", isFavorite = true)
    )

    @Test fun onlyActiveOfflineSpeciesAreOfferedAndNoPersonalNoteIsCopied() {
        val actual = releaseV102CommunityReferences(listOf(entry("fish-ok"),
            entry("bird-ok", category = KnowledgeCategory.BIRDS),
            entry("archived", archived = true), entry("online-only", offline = false),
            entry("withdrawn", status = KnowledgeSourceStatus.WITHDRAWN),
            entry("plant-hidden", category = KnowledgeCategory.PLANTS)))
        assertEquals(listOf("fish-ok", "bird-ok").map { id ->
            CommunityReference(CommunityReferenceKind.KNOWLEDGE_ARTICLE, id, "Вид $id", KnowledgeSourceStatus.REFERENCE.label)
        }, actual)
    }
}
