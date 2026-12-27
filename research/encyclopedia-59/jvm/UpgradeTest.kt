package ru.dikora.app.data.knowledge
import org.junit.Test
class UpgradeTest {
 @Test fun upgrade(){
 val ctx=android.content.Context()
 val catalog=SharedPreferencesKnowledgeCatalogStorage(ctx)
 val personal=SharedPreferencesKnowledgePersonalStorage(ctx)
 val history=KnowledgeSearchHistoryStore(ctx)
 val current=AssetKnowledgeCatalogProvider(ctx)
 val prior=AssetKnowledgeCatalogProvider(android.content.Context(true))
 val repo=KnowledgeRepository(catalog,personal,prior)
 val id="rules-fishing-basin-baikal"
 repo.load()
 repo.saveNote(id,"проверка").getOrThrow()
 repo.setFavorite(id,true).getOrThrow()
 repo.setSavedOffline(id,true).getOrThrow()
 repo.openArticle(id).getOrThrow()
 val before=repo.loadPersonalRecords().getOrThrow()
 history.remember("Байкальский").getOrThrow()
 history.remember("  байкальский ").getOrThrow()
 val next=KnowledgeRepository(catalog,personal,current)
 next.load()
 check(next.loadPersonalRecords().getOrThrow()==before)
 check(history.load().getOrThrow()==listOf("байкальский"))
 val loaded=(catalog.load() as KnowledgeCatalogLoadResult.Success).catalog!!
 check(loaded.revision==59 && loaded.articles.size==1000)
 val entries=loaded.articles.map { KnowledgeEntry(it,KnowledgePersonalRecord(it.id)) }
 val index=KnowledgeFastSearchIndex(entries)
 check(index.stats().articleCount==999)
 check(index.search("Cortinarius").any { it.article.id=="fungi-deadly-webcap" })
 check(index.search("Альпийский тритон").none { it.article.id=="amphibians-alpine-newt" })
 check(next.loadPersonalRecord(id).getOrThrow().note=="проверка")
 check(next.updateCatalog(prior.load().getOrThrow()).isFailure)
 check(next.loadPersonalRecords().getOrThrow()==before)
 check(searchKnowledge(entries,"Байкальский",category=KnowledgeCategory.REGULATIONS).any{it.article.id==id})
 }
}
