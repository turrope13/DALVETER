package ru.dikora.app.data.community

import android.net.Uri
import ru.dikora.app.data.backup.withRestoreDocumentWrite
import java.io.File
import java.util.Locale
import java.util.UUID

class CommunityRepository(
    private val storage: CommunityStorage,
    private val photoStore: CommunityPhotoStore
) {
    fun load(): CommunityLoadResult = storage.load()

    /** Persists the initial guest profile once; update() refuses to replace damaged data. */
    fun initialize(): CommunityWriteResult = storage.update { it }

    fun saveProfile(draft: CommunityProfile): CommunityWriteResult = photoMutation({ CommunityWriteResult.Failure("Запись временно заблокирована операцией восстановления.") }) {
        var before: CommunitySnapshot? = null
        val result = storage.update { latest ->
            before = latest
            val profile = draft.copy(
                id = CommunityProfile.LOCAL_PROFILE_ID,
                displayName = draft.displayName.trim(), bio = draft.bio.trim(), region = draft.region.trim(),
                interests = draft.interests.distinct(), createdAt = latest.profile.createdAt
            )
            latest.copy(profile = profile)
        }
        // Derive both cleanup candidates and persisted changes from the same atomic storage update.
        // On first use, separate reads can synthesize different guest-profile creation timestamps.
        before?.let { finish(result, it) } ?: result
    }

    /** Null means this editor has not confirmed any row for this new draft. */
    internal fun saveEditorDraft(draft: CommunityDraft, expected: CommunityDraft?): CommunityWriteResult =
        saveDraftChecked(draft) { latest ->
            require(draft.id.isNotBlank() && (expected == null || expected.id == draft.id)) {
                "Не удалось подтвердить исходный черновик редактора."
            }
            val matches = latest.drafts.filter { it.id == draft.id }
            require(if (expected == null) matches.isEmpty() else matches.singleOrNull() == expected) {
                "Черновик изменился. Открой актуальную запись перед сохранением."
            }
        }

    fun saveDraft(draft: CommunityDraft): CommunityWriteResult = saveDraftChecked(draft) {}

    private fun saveDraftChecked(draft: CommunityDraft, verify: (CommunitySnapshot) -> Unit): CommunityWriteResult = photoMutation({ CommunityWriteResult.Failure("Запись временно заблокирована операцией восстановления.") }) {
        var before: CommunitySnapshot? = null
        val result = storage.update { latest ->
            verify(latest)
            before = latest
            val old = latest.drafts.singleOrNull { it.id == draft.id }
            require(old?.updatedAt != Long.MAX_VALUE) { "Версия черновика исчерпана." }
            val now = System.currentTimeMillis()
            val saved = draft.copy(
                id = old?.id ?: draft.id.takeIf(String::isNotBlank) ?: UUID.randomUUID().toString(),
                title = draft.title.trim(), body = draft.body.trim(), region = draft.region.trim(),
                tags = draft.tags.map(String::trim).filter(String::isNotEmpty).distinctBy { it.lowercase(Locale.ROOT) },
                status = CommunityDraftStatus.DRAFT, visibility = CommunityVisibility.PERSONAL,
                photoPrivacyConfirmed = false, coordinateDisclosureConfirmed = false,
                serverPostId = null, createdAt = old?.createdAt ?: now,
                updatedAt = maxOf(now, (old?.updatedAt ?: now - 1L) + 1L)
            )
            val rows = if (old == null) listOf(saved) + latest.drafts
                else latest.drafts.map { if (it.id == saved.id) saved else it }
            latest.copy(drafts = rows)
        }
        before?.let { finish(result, it) } ?: result
    }

    fun markReady(id: String, photoPrivacyConfirmed: Boolean, coordinateDisclosureConfirmed: Boolean,
        expectedUpdatedAt: Long? = null): CommunityWriteResult = photoMutation({ CommunityWriteResult.Failure("Запись временно заблокирована операцией восстановления.") }) {
        val before = successfulSnapshotOrNull() ?: return@photoMutation CommunityWriteResult.Failure(loadFailure())
        val matches = before.drafts.filter { it.id == id }
        if (matches.size != 1) return@photoMutation CommunityWriteResult.Failure("Черновик не найден или его ID неоднозначен.")
        val draft = matches.single()
        if (expectedUpdatedAt != null && draft.updatedAt != expectedUpdatedAt)
            return@photoMutation CommunityWriteResult.Failure("Черновик изменился. Повтори проверку приватности.")
        if (draft.updatedAt == Long.MAX_VALUE)
            return@photoMutation CommunityWriteResult.Failure("Версия черновика исчерпана.")
        if (draft.title.isBlank() || draft.body.isBlank()) return@photoMutation CommunityWriteResult.Failure("Для подготовки публикации добавь заголовок и текст.")
        if (draft.photoFileNames.isNotEmpty() && !photoPrivacyConfirmed) return@photoMutation CommunityWriteResult.Failure("Подтверди проверку фотографий: EXIF и геометки могут сохраниться.")
        if (communityDraftContainsCoordinates(draft) && !coordinateDisclosureConfirmed) return@photoMutation CommunityWriteResult.Failure("В тексте обнаружен формат, похожий на координаты. Удали его или отдельно подтверди осознанное раскрытие.")
        val updatedDraft = draft.copy(
            visibility = CommunityVisibility.PREPARED,
            status = CommunityDraftStatus.READY_FOR_PUBLICATION,
            photoPrivacyConfirmed = photoPrivacyConfirmed,
            coordinateDisclosureConfirmed = coordinateDisclosureConfirmed,
            serverPostId = null,
            updatedAt = maxOf(System.currentTimeMillis(), draft.updatedAt + 1L)
        )
        return@photoMutation finish(storage.update { latest ->
            require(latest.drafts.singleOrNull { it.id == id } == draft) { "Черновик изменился. Перечитай его перед подготовкой." }
            latest.copy(drafts = latest.drafts.map { if (it.id == id) updatedDraft else it })
        }, before)
    }

    fun duplicateDraft(id: String): CommunityWriteResult = photoMutation({ CommunityWriteResult.Failure("Запись временно заблокирована операцией восстановления.") }) {
        val before = successfulSnapshotOrNull() ?: return@photoMutation CommunityWriteResult.Failure(loadFailure())
        val original = before.drafts.singleOrNull { it.id == id }
            ?: return@photoMutation CommunityWriteResult.Failure("Черновик не найден или его ID неоднозначен.")
        val now = System.currentTimeMillis()
        val copy = original.copy(
            id = UUID.randomUUID().toString(), status = CommunityDraftStatus.DRAFT, visibility = CommunityVisibility.PERSONAL,
            photoPrivacyConfirmed = false, coordinateDisclosureConfirmed = false, serverPostId = null,
            createdAt = now, updatedAt = now
        )
        return@photoMutation finish(storage.update { latest ->
            require(latest.drafts == before.drafts) { "Список черновиков изменился. Перечитай его перед дублированием." }
            latest.copy(drafts = listOf(copy) + latest.drafts)
        }, before)
    }

    fun deleteDraft(id: String): CommunityWriteResult = photoMutation({ CommunityWriteResult.Failure("Запись временно заблокирована операцией восстановления.") }) {
        val before = successfulSnapshotOrNull() ?: return@photoMutation CommunityWriteResult.Failure(loadFailure())
        val matches = before.drafts.filter { it.id == id }
        if (matches.size != 1) return@photoMutation CommunityWriteResult.Failure("Черновик не найден или его ID неоднозначен.")
        return@photoMutation finish(storage.update { latest ->
            require(latest.drafts.singleOrNull { it.id == id } == matches.single()) { "Черновик изменился. Перечитай список перед удалением." }
            latest.copy(drafts = latest.drafts.filterNot { it.id == id })
        }, before)
    }

    fun updateSettings(transform: (CommunitySettings) -> CommunitySettings): CommunityWriteResult = storage.update { snapshot ->
        val settings = transform(snapshot.settings).let { value ->
            value.copy(
                selectedThemes = value.selectedThemes.distinct(),
                blockedTopics = value.blockedTopics.map(String::trim).filter(String::isNotEmpty).distinctBy { it.lowercase(Locale.ROOT) }
            )
        }
        snapshot.copy(settings = settings)
    }

    fun addPhoto(uri: Uri): Result<String> = runCatching { photoStore.copyFrom(uri) }
    fun photoFile(name: String): File = photoStore.file(name)

    fun discardUnreferencedPhoto(name: String): Boolean = photoMutation({ false }) {
        val snapshot = (storage.load() as? CommunityLoadResult.Success)?.snapshot ?: return@photoMutation false
        if (referencedPhotos(snapshot).contains(name)) false else photoStore.delete(name)
    }

    fun photoBytes(): Long = photoStore.totalBytes()

    private fun finish(result: CommunityWriteResult, before: CommunitySnapshot): CommunityWriteResult {
        if (result is CommunityWriteResult.Saved) {
            val retained = referencedPhotos(result.snapshot)
            (referencedPhotos(before) - retained).forEach(::discardUnreferencedPhoto)
        }
        return result
    }

    // Admission precedes the photo lock and spans metadata, confirmation and cleanup.
    private fun <T> photoMutation(rejected: () -> T, block: () -> T): T =
        withRestoreDocumentWrite(rejected) { synchronized(PHOTO_MUTATION_LOCK) { block() } }

    private companion object {
        val PHOTO_MUTATION_LOCK = Any()
    }

    private fun successfulSnapshotOrNull(): CommunitySnapshot? = (storage.load() as? CommunityLoadResult.Success)?.snapshot
    private fun loadFailure(): String = (storage.load() as? CommunityLoadResult.Failure)?.message ?: "Не удалось загрузить локальные данные COMMUNITY."
    private fun referencedPhotos(snapshot: CommunitySnapshot): Set<String> = buildSet {
        snapshot.profile.avatarFileName?.let(::add)
        snapshot.drafts.forEach { addAll(it.photoFileNames) }
    }

}
