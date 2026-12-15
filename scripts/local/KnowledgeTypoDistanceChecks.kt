package ru.dikora.app.data.knowledge

import kotlin.random.Random

// Independent, full-matrix OSA reference; no reuse of the production band logic.
private fun reference(a: String, b: String): Int {
    val d = Array(a.length + 1) { IntArray(b.length + 1) }
    for (i in 0..a.length) d[i][0] = i
    for (j in 0..b.length) d[0][j] = j
    for (i in 1..a.length) for (j in 1..b.length) {
        d[i][j] = minOf(d[i-1][j]+1, d[i][j-1]+1, d[i-1][j-1]+if(a[i-1]==b[j-1]) 0 else 1)
        if(i>1 && j>1 && a[i-1]==b[j-2] && a[i-2]==b[j-1]) d[i][j] = minOf(d[i][j],d[i-2][j-2]+1)
    }
    return d[a.length][b.length]
}
fun main() {
    var comparisons = 0
    fun compare(a: String, b: String) {
        val expected = reference(a,b)
        for (limit in 0..2) {
            check(boundedKnowledgeTypoDistance(a,b,limit)==minOf(expected,limit+1)) { "mismatch lengths ${a.length}/${b.length}, limit $limit" }
            comparisons++
        }
    }
    val strings = mutableListOf("")
    repeat(5) { depth -> strings += strings.filter { it.length == depth }.flatMap { prefix -> listOf('а','б','в').map { prefix + it } } }
    for (a in strings) for (b in strings) compare(a,b)
    val rng = Random(9009)
    repeat(1500) {
        val a = (1..rng.nextInt(0,81)).map { "щукаабв xyzё"[rng.nextInt("щукаабв xyzё".length)] }.joinToString("")
        var b = a
        repeat(rng.nextInt(0,5)) {
            when (rng.nextInt(4)) {
                0 -> if (b.length<80) { val i=rng.nextInt(b.length+1); b=b.substring(0,i)+"я"+b.substring(i) }
                1 -> if (b.isNotEmpty()) { val i=rng.nextInt(b.length); b=b.removeRange(i,i+1) }
                2 -> if (b.isNotEmpty()) { val i=rng.nextInt(b.length); b=b.replaceRange(i,i+1,"я") }
                3 -> if (b.length>1) { val i=rng.nextInt(b.length-1); b=b.replaceRange(i,i+2,"${b[i+1]}${b[i]}") }
            }
        }
        compare(a,b)
    }
    compare("а".repeat(80), "а".repeat(78)+"бв")
    compare("🐟щука", "🐟щкуа")
    var calls=0
    val cancelled=runCatching { boundedKnowledgeTypoDistance("а".repeat(80),"б".repeat(80),2) { if (++calls==5) throw java.util.concurrent.CancellationException() } }.exceptionOrNull()
    check(cancelled is java.util.concurrent.CancellationException)
    check(runCatching { boundedKnowledgeTypoDistance("а".repeat(81),"а",2) }.isFailure)
    check(runCatching { boundedKnowledgeTypoDistance("а","а",3) }.isFailure)
    println("PASS $comparisons independent distance comparisons; 3 cancellation/bounds checks")
}
