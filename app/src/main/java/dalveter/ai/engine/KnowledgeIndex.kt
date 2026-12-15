package dalveter.ai.engine

import java.text.Normalizer
import java.util.Locale
import kotlin.math.ln

/** Host attests redistribution rights and editorial review; these fields are not proof by themselves. */
data class KnowledgeArticle(val id: String, val revision: Long, val title: String, val excerpt: String,
    val source: String, val license: String, val reviewedAt: Long, val validUntil: Long,
    val approved: Boolean) {
    init {
        require(id.matches(Regex("[A-Za-z0-9._-]{1,80}")) && revision > 0)
        require(title.isNotBlank() && title.length <= 160 && excerpt.isNotBlank() && excerpt.length <= 2000)
        require(source.isNotBlank() && source.length <= 512 && license.isNotBlank() && license.length <= 120)
        require(reviewedAt > 0 && validUntil > reviewedAt)
        require(listOf(title,excerpt,source,license).all { s -> s.none { c -> (c.isISOControl() && c !in listOf('\n','\t')) || Character.getType(c)==Character.FORMAT.toInt() } })
    }
    val citation get() = "$id@$revision"
    fun current(now: Long) = approved && now >= reviewedAt && now < validUntil
}

data class KnowledgeHit(val article: KnowledgeArticle, val score: Double, val coverage: Double)

/** Deliberately modest suffix heuristic, not a Russian morphological analyzer. */
object RussianTerms {
    private val words = Regex("[а-яa-z0-9]+")
    private val stop = setOf("и","в","во","на","с","со","к","по","о","об","у","от","до","за","из","для","как","что","это","где","ли","или","же","а","но","мне","можно","так","про","the","a","of","to")
    private val endings = listOf("иями","ями","ами","ого","ему","ыми","ими","ией","иях","ение","ений","иями","ость","ости","ая","яя","ое","ее","ые","ие","ой","ей","ый","ий","ую","юю","ом","ем","ам","ям","ах","ях","ов","ев","а","я","ы","и","у","ю","е","о","ь")
    fun tokens(text: String): List<String> = words.findAll(Normalizer.normalize(text,Normalizer.Form.NFKC).lowercase(Locale.ROOT).replace('ё','е'))
        .map { it.value }.filter { it.length in 2..64 && it !in stop }.toList()
    fun stem(token: String): String {
        if (token.any { it !in 'а'..'я' }) return token
        val ending = endings.firstOrNull { token.endsWith(it) && token.length-it.length >= 4 }
        return if (ending == null) token else token.dropLast(ending.length)
    }
}

/** Optional local reranker returns only ordered candidate IDs. No embeddings shipped. */
fun interface SemanticReranker {
    fun rank(question: String, candidates: List<KnowledgeHit>, cancellation: Cancellation): List<String>
}

/** Immutable snapshot. Rebuild on a host worker; no network, disk, model or global mutable cache. */
class KnowledgeIndex(articles: List<KnowledgeArticle>) {
    private val docs: Map<String,KnowledgeArticle>
    private val postings: Map<String,Map<String,Int>>
    init {
        require(articles.size <= 2000 && articles.sumOf { it.title.length.toLong()+it.excerpt.length } <= 4_000_000)
        require(articles.map { it.id }.distinct().size == articles.size)
        docs = articles.filter { it.approved }.associateBy { it.id }
        val index = mutableMapOf<String,MutableMap<String,Int>>()
        for (a in docs.values) {
            fun add(text: String, weight: Int) {
                for (term in RussianTerms.tokens(text).distinct()) {
                    for (key in listOf("e:$term","s:${RussianTerms.stem(term)}")) {
                        val p=index.getOrPut(key){mutableMapOf()}; p[a.id]=(p[a.id] ?: 0)+weight
                    }
                }
            }
            add(a.title,3); add(a.excerpt,1)
        }
        postings=index
    }
    fun search(question: String, now: Long, cancellation: Cancellation = Cancellation(), limit: Int = 5,
        reranker: SemanticReranker? = null): List<KnowledgeHit> {
        require(limit in 1..16)
        if (question.length > 4096 || cancellation.isCancelled || now <= 0) return emptyList()
        val terms=RussianTerms.tokens(question).distinct()
        if(terms.isEmpty() || terms.size > 32) return emptyList()
        val scores=mutableMapOf<String,Double>(); val counts=mutableMapOf<String,Int>()
        for (term in terms) {
            if(cancellation.isCancelled) return emptyList()
            val exact=postings["e:$term"].orEmpty(); val stem=postings["s:${RussianTerms.stem(term)}"].orEmpty()
            val keys=exact.keys+stem.keys
            val idf=ln(1.0+(docs.size+1.0)/(keys.size+1.0))
            for (id in keys) {
                if (docs.getValue(id).current(now)) {
                    val w=exact[id]?.toDouble() ?: (stem.getValue(id)*0.45)
                    scores[id]=(scores[id]?:0.0)+w*idf; counts[id]=(counts[id]?:0)+1
                }
            }
        }
        val ranked=scores.mapNotNull { (id,score) ->
            val n=counts.getValue(id); val coverage=n.toDouble()/terms.size
            if(coverage >= 0.67 || n==terms.size) KnowledgeHit(docs.getValue(id),score,coverage) else null
        }.sortedWith(compareByDescending<KnowledgeHit>{it.coverage}.thenByDescending{it.score}.thenBy{it.article.id}).take(limit)
        if(cancellation.isCancelled) return emptyList()
        if(reranker==null || ranked.size<2) return ranked
        val ids=try { reranker.rank(question,ranked.toList(),cancellation).toList() } catch (_:Exception) { emptyList() }
        if(cancellation.isCancelled) return emptyList()
        val byId=ranked.associateBy{it.article.id}
        return if(ids.size==ranked.size && ids.toSet()==byId.keys) ids.map{byId.getValue(it)} else ranked
    }
}
