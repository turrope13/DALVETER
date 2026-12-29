package ru.dikora.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.dikora.app.data.community.CommunityPhotoStore
import ru.dikora.app.data.community.CommunityReference
import ru.dikora.app.data.community.CommunityReferenceKind
import ru.dikora.app.data.community.CommunityRepository
import ru.dikora.app.data.community.SharedPreferencesCommunityStorage
import ru.dikora.app.data.knowledge.KnowledgeCategory
import ru.dikora.app.data.knowledge.KnowledgeEntry
import ru.dikora.app.data.knowledge.KnowledgeLoadResult
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus

/** Only references to species exposed by this release. Personal knowledge records are never copied. */
internal fun releaseV102CommunityReferences(entries: List<KnowledgeEntry>): List<CommunityReference> {
    val categories = setOf(KnowledgeCategory.FISH, KnowledgeCategory.MAMMALS, KnowledgeCategory.BIRDS,
        KnowledgeCategory.INSECTS, KnowledgeCategory.ARACHNIDS, KnowledgeCategory.AMPHIBIANS, KnowledgeCategory.REPTILES)
    return entries.asSequence().map { it.article }
        .filter { it.category in categories && it.isOfflineAvailable && !it.isArchived && it.sourceStatus != KnowledgeSourceStatus.WITHDRAWN }
        .map { CommunityReference(CommunityReferenceKind.KNOWLEDGE_ARTICLE, it.id, it.title, it.sourceStatus.label) }
        .toList()
}

/** Top-level Community tab, using the existing local-only repository, storage and privacy gates. */
@Composable
internal fun ReleaseV102CommunityTab(knowledgeRepository: KnowledgeRepository, onBack: () -> Unit) {
    val appContext = LocalContext.current.applicationContext
    val repository = remember(appContext) {
        CommunityRepository(SharedPreferencesCommunityStorage(appContext), CommunityPhotoStore(appContext))
    }
    val catalog by produceState<KnowledgeLoadResult?>(null, knowledgeRepository) {
        value = withContext(Dispatchers.IO) { knowledgeRepository.loadPublicCatalog() }
    }
    val references = remember(catalog) {
        (catalog as? KnowledgeLoadResult.Success)?.entries?.let(::releaseV102CommunityReferences).orEmpty()
    }
    val sourceWarnings = remember(catalog) {
        when (val loaded = catalog) {
            is KnowledgeLoadResult.Failure -> listOf("Справочник временно недоступен. Старые ссылки остаются в черновиках.")
            is KnowledgeLoadResult.Success -> if (loaded.catalogWarning != null)
                listOf("Показан доступный каталог; обновление не подтверждено.") else emptyList()
            null -> emptyList()
        }
    }
    CommunityScreen(repository = repository, references = references, sourceWarnings = sourceWarnings, onBack = onBack)
}
