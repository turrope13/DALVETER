package ru.dikora.app.data.community

import org.junit.Assert.assertEquals
import org.junit.Test

class CommunityDraftSectionFilterTest {
    private val statuses = listOf(
        CommunityDraftStatus.DRAFT,
        CommunityDraftStatus.READY_FOR_PUBLICATION,
        CommunityDraftStatus.PUBLISHED
    )

    private fun visible(filter: CommunityDraftStatusFilter, readyOnly: Boolean) =
        statuses.filter { matchesCommunityDraftStatus(it, filter, readyOnly) }

    @Test fun preparedSectionShowsLocalReadyByDefault() {
        assertEquals(listOf(CommunityDraftStatus.READY_FOR_PUBLICATION),
            visible(CommunityDraftStatusFilter.DRAFT, readyOnly = true))
    }

    @Test fun regularDraftSectionRetainsItsSavedStatusFilter() {
        assertEquals(listOf(CommunityDraftStatus.DRAFT),
            visible(CommunityDraftStatusFilter.DRAFT, readyOnly = false))
        assertEquals(listOf(CommunityDraftStatus.READY_FOR_PUBLICATION),
            visible(CommunityDraftStatusFilter.READY, readyOnly = false))
        assertEquals(statuses.dropLast(1),
            visible(CommunityDraftStatusFilter.ALL, readyOnly = false))
    }

    @Test fun preparedSectionNeverIncludesPublishedOrUnpreparedEvenWithAllSelected() {
        assertEquals(listOf(CommunityDraftStatus.READY_FOR_PUBLICATION),
            visible(CommunityDraftStatusFilter.ALL, readyOnly = true))
    }
}
