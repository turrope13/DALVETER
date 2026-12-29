package ru.dikora.app.data.knowledge

import org.junit.Assert.*
import org.junit.Test

class RegionalHuntingReferencesTest {
    private fun entry(id: String): KnowledgeEntry = KnowledgeEntry(
        KnowledgeArticle(
            id = id, title = id, category = KnowledgeCategory.MAMMALS,
            summary = "", body = "", imageAssetPath = null, regionalNotes = "",
            seasonalNotes = "", sourceTitle = "Fixture", sourceUrl = null,
            sourceStatus = KnowledgeSourceStatus.REFERENCE, verifiedAt = null,
            isOfflineAvailable = true, catalogRevision = 59,
        ),
        KnowledgePersonalRecord(id),
    )

    @Test fun exactProfileRegionStablePartitionAndNoHiddenSpecies() {
        val input = listOf(entry("unknown-1"), entry("mammals-wolf"),
            entry("unknown-2"), entry("mammal-red-fox"))
        val result = prioritizeRegionalHuntingReferences(input, "RU-MOS")
        assertEquals(listOf("mammals-wolf", "mammal-red-fox", "unknown-1", "unknown-2"),
            result.map { it.article.id })
        assertEquals(input.size, result.size)
        assertEquals(input.toSet(), result.toSet())
    }

    @Test fun unsetInvalidAndOtherRegionDoNotBorrowNotices() {
        val input = listOf(entry("unknown"), entry("mammals-wolf"))
        listOf(null, "bogus", "RU-MOW").forEach { region ->
            assertEquals(input, prioritizeRegionalHuntingReferences(input, region))
        }
        assertEquals(RegionalHuntingReferenceState.NO_REGION, regionalHuntingReferenceState("mammals-wolf", null))
        assertEquals(RegionalHuntingReferenceState.NO_REGION, regionalHuntingReferenceState("mammals-wolf", "bogus"))
        assertEquals(RegionalHuntingReferenceState.NO_NOTICE, regionalHuntingReferenceState("mammals-wolf", "RU-MOW"))
        assertEquals(RegionalHuntingReferenceState.NO_NOTICE, regionalHuntingReferenceState("Волк", "RU-MOS"))
    }

    @Test fun aPublishedNoticeIsNeverAConfirmedPermission() {
        assertEquals(RegionalHuntingReferenceState.HAS_NOTICE, regionalHuntingReferenceState("mammals-wolf", "RU-MOS"))
        assertEquals(RegionalHuntingReferenceState.NO_NOTICE, regionalHuntingReferenceState("fish-perch-eu", "RU-MOS"))
        assertTrue(RegionalHuntingReferenceState.HAS_NOTICE.label.contains("не разрешение"))
        assertEquals(setOf("NO_REGION", "NO_NOTICE", "HAS_NOTICE"),
            RegionalHuntingReferenceState.entries.map { it.name }.toSet())
    }

    @Test fun partitionRetainsIncomingOrderAndHonorsCancellation() {
        val input = listOf(entry("unknown-2"), entry("mammal-red-fox"), entry("unknown-1"), entry("mammals-wolf"))
        assertEquals(listOf(input[1], input[3], input[0], input[2]), prioritizeRegionalHuntingReferences(input, "RU-MOS"))
        class Abort : RuntimeException()
        try {
            prioritizeRegionalHuntingReferences(input, "RU-MOS") { throw Abort() }
            fail("Cancellation must not be swallowed")
        } catch (_: Abort) { }
    }
}
