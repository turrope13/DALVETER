package ru.dikora.app.data.community

/** One open editor's confirmed local row. Failure is never a new baseline. */
internal class CommunityEditorDraftBaseline(
    val draftId: String,
    var committed: CommunityDraft?
) {
    fun observeConfirmed(result: CommunityWriteResult): CommunityDraft? {
        val next = (result as? CommunityWriteResult.Saved)?.snapshot?.drafts
            ?.singleOrNull { it.id == draftId } ?: return null
        committed = next
        return next
    }
}
