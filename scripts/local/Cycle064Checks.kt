package ru.dikora.app.data.knowledge

import java.io.DataInputStream
import java.io.File

private fun DataInputStream.catalog(): KnowledgeCatalog {
    fun optional(): String? {
        val n=readInt()
        if (n == -1) return null
        require(n in 0..4_000_000)
        return ByteArray(n).also { readFully(it) }.decodeToString(throwOnInvalidSequence=true)
    }
    fun text()=requireNotNull(optional())
    val revision=readInt()
    return KnowledgeCatalog(revision,List(readInt()) {
        val id=text(); val title=text(); val category=KnowledgeCategory.valueOf(text())
        val summary=text(); val body=text(); val photo=optional(); val regional=text(); val season=text()
        val source=text(); val url=optional(); val status=KnowledgeSourceStatus.valueOf(text())
        val verified=readLong().takeIf { it>0 }; val offline=readBoolean(); val archive=readBoolean()
        val version=readInt(); val latin=optional()
        val regions=List(readInt()) { KnowledgeRegion.valueOf(text()) }.toSet()
        val subjects=List(readInt()) { text() }.toSet()
        val evidence=List(readInt()) { KnowledgeEvidence(KnowledgeEvidenceKind.valueOf(text()),text(),text()) }
        KnowledgeArticle(id,title,category,summary,body,photo,regional,season,source,url,status,verified,offline,version,
            archive,regions,latin,evidence,subjects)
    })
}

private class CatalogMemory(var value: KnowledgeCatalog, var fail: Boolean=false) : KnowledgeCatalogStorage {
    var writes=0
    override fun load()=KnowledgeCatalogLoadResult.Success(value)
    override fun replace(catalog: KnowledgeCatalog): KnowledgeWriteResult {
        writes++
        if (fail) return KnowledgeWriteResult.Failure("simulated write error")
        validateCatalog(catalog)
        value=catalog
        return KnowledgeWriteResult.Updated
    }
}

fun main(args: Array<String>) {
    var n=0
    fun test(label:String, action:()->Unit) { action();n++;println("PASS $label") }
    val (target,before)=DataInputStream(File(args.single()).inputStream().buffered()).use { stream ->
        val current=stream.catalog()
        val previous=if (stream.available()>0) stream.catalog() else null
        check(stream.read()==-1)
        current to previous
    }
    test("064 production validation on bundled catalog") { validateCatalog(target) }
    val personalRows=target.articles.map { KnowledgePersonalRecord(it.id,true,"Контрольная заметка "+it.id,true,101L) }
    val personal=object : KnowledgePersonalStorage {
        override fun load()=KnowledgePersonalLoadResult.Success(personalRows)
        override fun update(transform:(List<KnowledgePersonalRecord>)->List<KnowledgePersonalRecord>): KnowledgeWriteResult =
            error("Catalog update must not write personal data")
    }
    val entries=target.articles.zip(personalRows,::KnowledgeEntry)
    val active=knowledgeBrowseScope(entries)
    test("064 every active article in exactly one link group") {
        check(active.all { KnowledgeSourceFilter.LINK.accepts(it.article) xor KnowledgeSourceFilter.NONE.accepts(it.article) })
    }
    test("064 accepted name finds intended ID") {
        for (row in active.filter { it.article.catalogRevision==34 && it.article.category==KnowledgeCategory.PLANTS }) {
            check(searchKnowledge(active,row.article.scientificName!!).first().article.id==row.article.id)
        }
    }
    test("064 evidence domain finds all twelve tree cards") {
        val trees=searchKnowledge(active,"powo.science.kew.org").map { it.article.id }.toSet()
        check(trees.containsAll(listOf("pine","spruce","oak","ash","maple","lime","grey-alder","black-alder",
            "goat-willow","aspen","silver-birch","downy-birch").map { "plants-$it" }))
    }
    val single=target.articles.first()
    val memory=CatalogMemory(target)
    val repo=KnowledgeRepository(memory,personal,KnowledgeCatalogProvider { Result.success(target) })
    fun reject(row: KnowledgeArticle) {
        check(repo.updateCatalog(KnowledgeCatalog(target.revision+1,listOf(row))).isFailure)
        check(memory.writes==0 && memory.value==target)
    }
    test("064 reject malformed URL before storage") { reject(single.copy(sourceUrl="https:///bad")) }
    test("064 reject unbacked verified article") { reject(single.copy(sourceStatus=KnowledgeSourceStatus.VERIFIED,verifiedAt=null)) }
    test("064 reject future revision before storage") { reject(single.copy(catalogRevision=target.revision+2)) }
    val e=KnowledgeEvidence(KnowledgeEvidenceKind.TAXONOMY,"2026-03-01","https://example.org")
    test("064 reject repeated evidence type") { reject(single.copy(evidence=listOf(e,e))) }
    test("064 reject impossible calendar date") { reject(single.copy(evidence=listOf(e.copy(checkedOn="2026-02-29")))) }
    if (before!=null) {
        test("064 production validation on previous catalog") { validateCatalog(before);check(before.revision<target.revision) }
        val store=CatalogMemory(before)
        val migration=KnowledgeRepository(store,personal,KnowledgeCatalogProvider { Result.success(target) })
        val result=migration.load() as KnowledgeLoadResult.Success
        test("064 automatic migration one write and exact revisions") { check(store.writes==1 && store.value==target && result.catalogWarning==null) }
        test("064 all original IDs retained") { check(target.articles.map { it.id }.containsAll(before.articles.map { it.id })) }
        test("064 all personal flags notes and views survive") {
            check(result.entries.associate { it.article.id to it.personal }==personalRows.associateBy { it.articleId })
        }
        test("064 migration idempotent") { check(migration.load() is KnowledgeLoadResult.Success && store.writes==1) }
        test("064 damaged write leaves previous catalog readable") {
            val broken=CatalogMemory(before,true)
            val read=KnowledgeRepository(broken,personal,KnowledgeCatalogProvider { Result.success(target) }).load() as KnowledgeLoadResult.Success
            check(read.catalogWarning!=null && broken.value==before && read.entries.size==before.articles.size)
        }
    }
    println("$n scenarios passed")
}
