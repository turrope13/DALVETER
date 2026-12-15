package dalveter.ai.engine

/** Evaluation records use public/licensed test-set IDs, not user photos. Unknown is explicit. */
data class VisionCase(val caseId: String, val domain: VisionDomain, val expectedId: String?, val assessment: VisionAssessment) {
    init { require(caseId.matches(Regex("[A-Za-z0-9._-]{1,120}"))) }
}
data class VisionMetrics(val total:Int,val known:Int,val unknown:Int,val accepted:Int,val correctAccepted:Int,
    val falseAcceptedUnknown:Int,val ambiguous:Int) {
    val coverage:Double? get()=if(total==0)null else accepted.toDouble()/total
    val selectiveAccuracy:Double? get()=if(accepted==0)null else correctAccepted.toDouble()/accepted
    val unknownFalseAcceptance:Double? get()=if(unknown==0)null else falseAcceptedUnknown.toDouble()/unknown
}
object VisionEvaluation {
    fun measure(cases:List<VisionCase>):Map<VisionDomain,VisionMetrics> {
        require(cases.size<=100_000 && cases.map{it.caseId}.toSet().size==cases.size)
        return cases.groupBy{it.domain}.mapValues { (_, rows) ->
            val accepted=rows.filter{it.assessment.status==VisionStatus.HYPOTHESIS}
            VisionMetrics(rows.size,rows.count{it.expectedId!=null},rows.count{it.expectedId==null},accepted.size,
                accepted.count{it.expectedId!=null && it.assessment.candidates.firstOrNull()?.label?.id==it.expectedId},
                accepted.count{it.expectedId==null},rows.count{it.assessment.status==VisionStatus.AMBIGUOUS})
        }
    }
}
