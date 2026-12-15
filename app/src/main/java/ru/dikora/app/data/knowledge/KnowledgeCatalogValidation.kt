package ru.dikora.app.data.knowledge

/** Shared by Android persistence, direct updates and host catalogue regression tests. */
internal fun validateCatalog(catalog: KnowledgeCatalog) {
    require(catalog.revision > 0) { "Версия каталога должна быть положительной." }
    require(catalog.articles.isNotEmpty()) { "Каталог должен содержать материалы." }
    require(catalog.articles.map { it.id }.distinct().size == catalog.articles.size) { "В каталоге повторяются ID статей." }
    catalog.articles.forEach { article ->
        require(article.id.isNotBlank() && article.title.isNotBlank() && article.summary.isNotBlank() && article.body.isNotBlank()) { "В статье отсутствуют ID или содержание." }
        require(article.sourceTitle.isNotBlank()) { "У каждой статьи должен быть указан источник." }
        require(article.sourceUrl == null || isSafeKnowledgeSource(article.sourceUrl)) { "Ссылка источника должна использовать HTTPS." }
        require(article.catalogRevision in 1..catalog.revision) { "Версия статьи не соответствует каталогу." }
        require(article.verifiedAt == null || article.verifiedAt > 0L) { "Дата проверки источника указана неверно." }
        require(article.evidence.map { it.kind }.distinct().size == article.evidence.size) { "Повторяются проверки материала." }
        for (row in article.evidence) {
            require(runCatching { java.time.LocalDate.parse(row.checkedOn) }.isSuccess) { "Неверная дата предметной проверки." }
            require(isSafeKnowledgeSource(row.sourceUrl)) { "Ссылка проверки должна использовать HTTPS." }
        }
        if (article.sourceStatus == KnowledgeSourceStatus.VERIFIED) {
            require(article.sourceUrl != null && article.verifiedAt != null) { "Проверенный материал должен иметь ссылку на источник и дату проверки." }
        }
    }
}

