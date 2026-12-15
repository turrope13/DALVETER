package dalveter.ai.engine

private fun validId(value:String)=value.matches(Regex("[A-Za-z0-9._-]{1,100}"))
private fun validText(value:String,max:Int)=value.isNotBlank() && value.length<=max && value.none{it.isISOControl() || Character.getType(it)==Character.FORMAT.toInt()}

/** Host-supplied coarse region and local calendar month; no GPS or date inference. */
data class NatureContext(val regionId:String?=null,val month:Int?=null) {
    init { require(regionId==null || validId(regionId)); require(month==null || month in 1..12) }
}
/** Reference to the exact reviewed article revision, never a free-text model citation. */
data class NatureRef(val id:String,val revision:Long) {
    init { require(validId(id) && revision>0) }
}
/** Region/month lists are documented observations, not exhaustive distributions. */
data class NatureProfile(val label:VisionLabel,val article:NatureRef,val features:List<String>,
    val regions:Set<String> = emptySet(),val months:Set<Int> = emptySet()) {
    init { require(features.size<=8 && features.distinct().size==features.size && features.all{validText(it,240)})
        require(regions.size<=100 && regions.all{validId(it)} && months.all{it in 1..12}) }
}
enum class NatureRisk { SIMILAR, POTENTIALLY_HAZARDOUS }
data class NatureRelation(val firstId:String,val secondId:String,val risk:NatureRisk,val evidence:NatureRef) {
    init { require(validId(firstId) && validId(secondId) && firstId!=secondId) }
}
enum class ContextMatch { DOCUMENTED, NOT_DOCUMENTED, UNKNOWN }
data class NatureEvidence(val citation:String,val title:String,val source:String,val reviewedAt:Long,val validUntil:Long)
data class NatureCard(val hypothesis:VisionHypothesis,val evidence:NatureEvidence?,val features:List<String>,
    val region:ContextMatch,val season:ContextMatch)
data class NatureComparison(val first:VisionLabel,val second:VisionLabel,val risk:NatureRisk,val evidence:NatureEvidence)
data class NatureReport(val status:VisionStatus,val cards:List<NatureCard>,val comparisons:List<NatureComparison>,val notices:List<String>)

/** Immutable editorial snapshot. Host must validate real facts and redistribution rights independently. */
class NatureCatalog(profiles:List<NatureProfile>,articles:List<KnowledgeArticle>,relations:List<NatureRelation>) {
    private val byId=profiles.map{it.copy(features=it.features.toList(),regions=it.regions.toSet(),months=it.months.toSet())}.associateBy{it.label.id}
    private val docs=articles.associateBy{it.id}
    private val links=relations.toList()
    init {
        require(profiles.size<=20_000 && byId.size==profiles.size && articles.size<=20_000 && docs.size==articles.size && relations.size<=50_000)
        require(profiles.all{p->docs[p.article.id]?.revision==p.article.revision})
        require(links.all{l->byId[l.firstId]!=null && byId[l.secondId]!=null && byId[l.firstId]?.label?.domain==byId[l.secondId]?.label?.domain && docs[l.evidence.id]?.revision==l.evidence.revision})
        require(links.map{listOf(it.firstId,it.secondId).sorted()}.distinct().size==links.size)
    }
    fun vocabulary()=VisionVocabulary(byId.values.map{it.label})
    private fun evidence(ref:NatureRef,now:Long):NatureEvidence? = docs[ref.id]?.takeIf{it.revision==ref.revision && it.current(now)}?.let{NatureEvidence(it.citation,it.title,it.source,it.reviewedAt,it.validUntil)}
    private fun <T> match(value:T?,known:Set<T>):ContextMatch = when {value==null || known.isEmpty()->ContextMatch.UNKNOWN; value in known->ContextMatch.DOCUMENTED; else->ContextMatch.NOT_DOCUMENTED}
    /** Accept raw scores rather than arbitrary report text. Context never changes scores, order or status. */
    fun assess(domain:VisionDomain,raw:List<SpeciesCandidate>,context:NatureContext,now:Long,
        cancellation:Cancellation=Cancellation(),policy:VisionPolicy=VisionPolicy()):NatureReport {
        fun cancelled(){if(cancellation.isCancelled) throw BackendFailure(ErrorCode.CANCELLED)}
        cancelled()
        val assessment=VisionInterpreter(vocabulary(),policy).assess(domain,raw)
        val cards=assessment.candidates.map{h->
            cancelled(); val p=byId.getValue(h.label.id); val e=evidence(p.article,now)
            NatureCard(h,e,if(e!=null)p.features.toList() else emptyList(),if(e!=null)match(context.regionId,p.regions) else ContextMatch.UNKNOWN,if(e!=null)match(context.month,p.months) else ContextMatch.UNKNOWN)
        }
        val ids=cards.map{it.hypothesis.label.id}.toSet()
        val comparisons=links.asSequence().filter{it.firstId in ids || it.secondId in ids}.mapNotNull{l->
            cancelled(); val e=evidence(l.evidence,now) ?: return@mapNotNull null
            val a=byId.getValue(l.firstId); val b=byId.getValue(l.secondId)
            if(evidence(a.article,now)==null || evidence(b.article,now)==null) return@mapNotNull null
            NatureComparison(a.label,b.label,l.risk,e)
        }.sortedWith(compareByDescending<NatureComparison>{it.risk.ordinal}.thenBy{it.first.id}.thenBy{it.second.id}).take(12).toList()
        val notices=mutableListOf(assessment.notice,"Регион и сезон — справочные наблюдения, не доказательство присутствия или отсутствия вида.","Отсутствие двойника в каталоге не означает безопасность.")
        if(domain==VisionDomain.TRACK) notices.add("След не подтверждает вид, давность, направление движения или отсутствие животного поблизости.")
        if(cards.any{it.evidence==null}) notices.add("Для части гипотез нет актуального проверенного материала.")
        if(comparisons.any{it.risk==NatureRisk.POTENTIALLY_HAZARDOUS}) notices.add("В справочнике отмечены потенциально опасные двойники; не полагайтесь на фотографию для решения о безопасности.")
        cancelled()
        return NatureReport(assessment.status,cards,comparisons,notices.toList())
    }
}
