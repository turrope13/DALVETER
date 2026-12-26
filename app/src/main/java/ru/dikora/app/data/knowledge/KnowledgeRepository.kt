package ru.dikora.app.data.knowledge


class KnowledgeRepository(
    private val catalogStorage: KnowledgeCatalogStorage,
    private val personalStorage: KnowledgePersonalStorage,
    private val catalogProvider: KnowledgeCatalogProvider
) {
    private val articleOrder = KnowledgeArticleOrder()

    fun load(): KnowledgeLoadResult = load(includePersonalRecords = true)

    /** Public offline reference data must not read saved notes, favourites or viewing history. */
    internal fun loadPublicCatalog(): KnowledgeLoadResult = load(includePersonalRecords = false)

    private fun load(includePersonalRecords: Boolean): KnowledgeLoadResult {
        return try {
        var syncWarning: String? = null
        val (storedCatalogState, syncedCatalog) = synchronized(catalogUpdateLock) {
            val stored = catalogStorage.load()
            stored to syncBundledCatalog(stored) { syncWarning = it }
        }
        val catalog = when (val synced = syncedCatalog) {
            is KnowledgeCatalogLoadResult.Success -> synced.catalog
            is KnowledgeCatalogLoadResult.Failure -> return KnowledgeLoadResult.Failure(synced.message)
        } ?: return KnowledgeLoadResult.Failure("Встроенный каталог знаний пуст.")
        val personalResult = if (includePersonalRecords) personalStorage.load()
            else KnowledgePersonalLoadResult.Success(emptyList())
        val personalRecords = (personalResult as? KnowledgePersonalLoadResult.Success)?.records.orEmpty()
        val personalInvalid = personalRecords.any { it.articleId.isBlank() || (it.lastViewedAt != null && it.lastViewedAt <= 0L) } ||
            personalRecords.map { it.articleId }.toSet().size != personalRecords.size
        // Do not select an arbitrary copy of a personal record. Keep the raw document for diagnostics.
        val personal = if (personalInvalid) emptyMap() else personalRecords.associateBy { it.articleId }
        val entries = articleOrder.sorted(catalog).map { article ->
            KnowledgeEntry(article, personal[article.id] ?: KnowledgePersonalRecord(articleId = article.id))
        }
        KnowledgeLoadResult.Success(
            entries = entries,
            catalogRevision = catalog.revision,
            personalWarning = (personalResult as? KnowledgePersonalLoadResult.Failure)?.message
                ?: if (personalInvalid) "Личное хранилище содержит неоднозначные или неверные записи. Изменения отключены." else null,
            catalogWarning = listOfNotNull((storedCatalogState as? KnowledgeCatalogLoadResult.Failure)?.message,
                syncWarning).distinct().joinToString(" ").ifBlank { null },
            personalRecords = personalRecords
        )
    } catch (cancelled: java.util.concurrent.CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        KnowledgeLoadResult.Failure("Не удалось загрузить библиотеку: ${error.message ?: "непредвиденная ошибка чтения каталога."}")
    }

    }

    /** Reads raw personal rows independently of the catalogue, preserving retired article IDs. */
    fun loadPersonalRecords(): Result<List<KnowledgePersonalRecord>> = when (val loaded = personalStorage.load()) {
        is KnowledgePersonalLoadResult.Success -> Result.success(loaded.records)
        is KnowledgePersonalLoadResult.Failure -> Result.failure(IllegalStateException(loaded.message))
    }

    /** Reads the raw personal record by stable ID, including records whose article left the catalogue. */
    fun loadPersonalRecord(articleId: String): Result<KnowledgePersonalRecord> {
        if (articleId.isBlank()) return Result.failure(IllegalArgumentException("ID статьи указан неверно."))
        return when (val loaded = personalStorage.load()) {
            is KnowledgePersonalLoadResult.Success -> {
                val matches = loaded.records.filter { it.articleId == articleId }
                if (matches.size > 1) Result.failure(IllegalStateException("Личная запись имеет неоднозначный ID."))
                else Result.success(matches.singleOrNull() ?: KnowledgePersonalRecord(articleId))
            }
            is KnowledgePersonalLoadResult.Failure -> Result.failure(IllegalStateException(loaded.message))
        }
    }

    fun openArticle(articleId: String): Result<KnowledgeEntry> {
        val article = when (val loaded = syncBundledCatalog()) {
            is KnowledgeCatalogLoadResult.Success -> loaded.catalog?.articles?.singleOrNull { articleId.isNotBlank() && it.id == articleId }
                ?: return Result.failure(IllegalArgumentException("Материал не найден."))
            is KnowledgeCatalogLoadResult.Failure -> return Result.failure(IllegalStateException(loaded.message))
        }
        // The article was already resolved above; avoid loading/sorting the whole catalogue again.
        val viewed = updateKnownPersonal(articleId) {
            val previous = it.lastViewedAt ?: 0L
            val next = if (previous == Long.MAX_VALUE) previous else previous + 1L
            it.copy(lastViewedAt = maxOf(System.currentTimeMillis(), next))
        }
        val personal = viewed.getOrElse {
            // Reading reference material must not depend on a successful history write.
            loadPersonalRecord(articleId).getOrElse { KnowledgePersonalRecord(articleId) }
        }
        return Result.success(KnowledgeEntry(article, personal))
    }

    fun setFavorite(articleId: String, favorite: Boolean, expectedFavorite: Boolean? = null): Result<KnowledgePersonalRecord> =
        updatePersonal(articleId) {
            require(expectedFavorite == null || it.isFavorite == expectedFavorite) { STALE_PERSONAL }
            it.copy(isFavorite = favorite)
        }

    fun saveNote(articleId: String, note: String, expectedNote: String? = null): Result<KnowledgePersonalRecord> =
        updatePersonal(articleId) {
            require(expectedNote == null || it.note == expectedNote) { STALE_PERSONAL }
            it.copy(note = note.trim())
        }

    fun setSavedOffline(articleId: String, saved: Boolean, expectedSaved: Boolean? = null): Result<KnowledgePersonalRecord> =
        updatePersonal(articleId) {
            require(expectedSaved == null || it.isSavedOffline == expectedSaved) { STALE_PERSONAL }
            it.copy(isSavedOffline = saved)
        }

    /** Replaces catalogue content by stable ID while retaining retired content as archived entries. */
    fun updateCatalog(incoming: KnowledgeCatalog): Result<Unit> = updateCatalogSnapshot(incoming).map { Unit }

    /** Return precisely the merged snapshot accepted by the storage's confirmed replace. */
    private fun updateCatalogSnapshot(incoming: KnowledgeCatalog): Result<KnowledgeCatalog> = synchronized(catalogUpdateLock) {
        val current = when (val loaded = catalogStorage.load()) {
            is KnowledgeCatalogLoadResult.Success -> loaded.catalog
            is KnowledgeCatalogLoadResult.Failure -> return Result.failure(IllegalStateException(loaded.message))
        }
        if (current != null && incoming.revision <= current.revision) {
            return Result.failure(IllegalArgumentException("Новая версия каталога должна быть выше текущей."))
        }
        if (incoming.revision <= 0 || incoming.articles.isEmpty()) {
            return Result.failure(IllegalArgumentException("Новая версия каталога должна содержать материалы."))
        }
        if (current != null && !hasUniqueArticleIds(current)) {
            return Result.failure(IllegalStateException("Сохранённый каталог содержит неоднозначные ID. Обновление отклонено."))
        }
        try {
            validateCatalog(incoming)
        } catch (error: IllegalArgumentException) {
            return Result.failure(error)
        }
        val incomingIds = incoming.articles.mapTo(mutableSetOf()) { it.id }
        val merged = incoming.copy(
            articles = incoming.articles +
                current?.articles.orEmpty().filterNot { it.id in incomingIds }.map { it.copy(isArchived = true, relatedIds = emptySet()) }
        )
        return when (val write = catalogStorage.replace(merged)) {
            KnowledgeWriteResult.Updated -> Result.success(merged)
            is KnowledgeWriteResult.Failure -> Result.failure(IllegalStateException(write.message))
        }
    }

    private fun syncBundledCatalog(stored: KnowledgeCatalogLoadResult? = null,
        onWarning: (String) -> Unit = {}): KnowledgeCatalogLoadResult = synchronized(catalogUpdateLock) {
        val rawCurrent = stored ?: catalogStorage.load()
        val current = if (rawCurrent is KnowledgeCatalogLoadResult.Success && rawCurrent.catalog?.let { !hasUniqueArticleIds(it) } == true)
            KnowledgeCatalogLoadResult.Failure("Сохранённый каталог содержит пустые или повторяющиеся ID. Исходные данные не изменены.")
        else rawCurrent
        val bundledResult = catalogProvider.load().mapCatching { catalog ->
            require(catalog.revision > 0 && catalog.articles.isNotEmpty() && hasUniqueArticleIds(catalog)) {
                "Встроенный каталог содержит пустые или повторяющиеся ID либо неверную версию."
            }
            catalog
        }
        if (current is KnowledgeCatalogLoadResult.Failure) {
            // Keep the damaged stored document untouched, but still make bundled offline articles readable.
            onWarning(current.message)
            return bundledResult.fold(
                onSuccess = { KnowledgeCatalogLoadResult.Success(it) },
                onFailure = { KnowledgeCatalogLoadResult.Failure(current.message) }
            )
        }
        if (bundledResult.isFailure) {
            val existing = (current as KnowledgeCatalogLoadResult.Success).catalog
            if (existing != null) {
                onWarning("Не удалось проверить встроенный каталог. Используется сохранённая версия ${existing.revision}.")
                return KnowledgeCatalogLoadResult.Success(existing)
            }
            return KnowledgeCatalogLoadResult.Failure(bundledResult.exceptionOrNull()?.message ?: "Не удалось открыть встроенную библиотеку.")
        }
        val bundled = bundledResult.getOrThrow()
        val existing = (current as KnowledgeCatalogLoadResult.Success).catalog
        if (existing == null) {
            return when (val write = catalogStorage.replace(bundled)) {
                KnowledgeWriteResult.Updated -> KnowledgeCatalogLoadResult.Success(bundled)
                is KnowledgeWriteResult.Failure -> {
                    // The bundled catalogue is readable even when its initial cache cannot be committed.
                    // Do not retry destructive operations or claim that persistence succeeded.
                    onWarning("Не удалось сохранить встроенный каталог. Материалы доступны из приложения. ${write.message}")
                    KnowledgeCatalogLoadResult.Success(bundled)
                }
            }
        }
        if (bundled.revision <= existing.revision) return KnowledgeCatalogLoadResult.Success(existing)
        val result = updateCatalogSnapshot(bundled)
        return if (result.isSuccess) {
            // Updated already means the merged snapshot was committed and read back.
            // Don't invalidate a confirmed offline upgrade with a redundant independent read.
            KnowledgeCatalogLoadResult.Success(result.getOrThrow())
        } else {
            // Preserve readable offline data when an app-bundled catalogue upgrade cannot be committed.
            onWarning("Не удалось сохранить обновление каталога до версии ${bundled.revision}. Используется сохранённая версия ${existing.revision}.")
            KnowledgeCatalogLoadResult.Success(existing)
        }
    }

    private companion object {
        val catalogUpdateLock = Any()
        const val STALE_PERSONAL = "Личные данные изменились. Обнови материал перед повторным сохранением."
        fun hasUniqueArticleIds(catalog: KnowledgeCatalog): Boolean {
            val ids = HashSet<String>(catalog.articles.size)
            return catalog.articles.all { it.id.isNotBlank() && ids.add(it.id) }
        }
    }

    private fun updatePersonal(articleId: String, transform: (KnowledgePersonalRecord) -> KnowledgePersonalRecord): Result<KnowledgePersonalRecord> {
        val articles = when (val loaded = syncBundledCatalog()) {
            is KnowledgeCatalogLoadResult.Success -> loaded.catalog?.articles.orEmpty()
            is KnowledgeCatalogLoadResult.Failure -> return Result.failure(IllegalStateException(loaded.message))
        }
        if (articles.count { articleId.isNotBlank() && it.id == articleId } != 1) return Result.failure(IllegalArgumentException("Материал больше не существует."))
        return updateKnownPersonal(articleId, transform)
    }

    private fun updateKnownPersonal(articleId: String, transform: (KnowledgePersonalRecord) -> KnowledgePersonalRecord): Result<KnowledgePersonalRecord> {
        var updatedRecord: KnowledgePersonalRecord? = null
        return when (val write = personalStorage.update { records ->
            require(records.map { it.articleId }.toSet().size == records.size &&
                records.all { it.articleId.isNotBlank() && (it.lastViewedAt == null || it.lastViewedAt > 0L) }) {
                "Личное хранилище содержит неоднозначные или неверные записи."
            }
            val matches = records.filter { it.articleId == articleId }
            val existing = matches.singleOrNull() ?: KnowledgePersonalRecord(articleId)
            val changed = transform(existing).copy(articleId = articleId)
            updatedRecord = changed
            when {
                matches.isEmpty() -> records + changed
                changed == existing -> records
                else -> records.map { if (it.articleId == articleId) changed else it }
            }
        }) {
            KnowledgeWriteResult.Updated -> Result.success(requireNotNull(updatedRecord))
            is KnowledgeWriteResult.Failure -> Result.failure(IllegalStateException(write.message))
        }
    }
}
