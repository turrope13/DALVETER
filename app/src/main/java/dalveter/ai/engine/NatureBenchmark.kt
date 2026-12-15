package dalveter.ai.engine

/** Evaluation records refer to independently labelled, licensed photos; never user images. */
data class NatureBenchmarkCase(val id:String,val domain:VisionDomain,val expectedId:String?,val photoGroup:String,
    val regionId:String?,val month:Int?,val source:String,val license:String,val split:BenchmarkSplit) {
    init { require(id.matches(Regex("[A-Za-z0-9._-]{1,120}")) && photoGroup.matches(Regex("[A-Za-z0-9._-]{1,120}")))
        require(expectedId==null || expectedId.matches(Regex("[A-Za-z0-9._-]{1,100}")))
        require(regionId==null || regionId.matches(Regex("[A-Za-z0-9._-]{1,100}")))
        require(month==null || month in 1..12);require(source.isNotBlank() && source.length<=512 && license.isNotBlank() && license.length<=120) }
}
enum class BenchmarkSplit { CALIBRATION, HOLDOUT }
data class NatureBenchmarkResult(val byDomain:Map<VisionDomain,VisionMetrics>,val byRegion:Map<String,Map<VisionDomain,VisionMetrics>>,val byMonth:Map<Int,Map<VisionDomain,VisionMetrics>>)
class NatureBenchmark(cases:List<NatureBenchmarkCase>) {
    private val entries=cases.toList()
    init { require(entries.size<=100_000 && entries.map{it.id}.distinct().size==entries.size)
        require(entries.groupBy{it.photoGroup}.values.all{g->g.map{it.split}.distinct().size==1}) }
    /** Missing or extra predictions invalidate the report rather than silently biasing the denominator. */
    fun measure(split:BenchmarkSplit,predictions:Map<String,VisionAssessment>):NatureBenchmarkResult {
        val rows=entries.filter{it.split==split}
        require(rows.map{it.id}.toSet()==predictions.keys)
        fun evaluate(group:List<NatureBenchmarkCase>):Map<VisionDomain,VisionMetrics> = VisionEvaluation.measure(group.map{r->
            val a=predictions.getValue(r.id)
            require(a.candidates.size<=3 && a.candidates.all{it.label.domain==r.domain && it.rawScore.isFinite() && it.rawScore in 0.0..1.0} && a.candidates.map{it.label.id}.distinct().size==a.candidates.size)
            require(if(a.status==VisionStatus.UNKNOWN)a.candidates.isEmpty() else a.candidates.isNotEmpty())
            require(a.candidates.zipWithNext().all{(x,y)->x.rawScore>=y.rawScore})
            VisionCase(r.id,r.domain,r.expectedId,a)
        })
        return NatureBenchmarkResult(evaluate(rows),rows.groupBy{it.regionId?:"(unknown)"}.mapValues{evaluate(it.value)},rows.filter{it.month!=null}.groupBy{it.month!!}.mapValues{evaluate(it.value)})
    }
}
