import ru.dikora.app.data.core.*
import ru.dikora.app.ui.screens.*
import android.graphics.BitmapFactory as Decoder
import android.graphics.Bitmap
import java.io.File
import java.util.concurrent.CancellationException

private fun test(label:String, run:()->Unit) {
    run()
    println("PASS $label")
}
fun main(args:Array<String>) {
    test("invalid dimensions") { check(previewSample(0,30,128)==null && previewSample(30,-1,128)==null) }
    test("edge outside policy") { check(previewSample(1,1,63)==null && previewSample(1,1,2049)==null) }
    test("no enlargement") { check(previewSample(8,16,128)==1 && previewSample(128,128,128)==1) }
    test("portrait and landscape rounding") { check(previewSample(513,1,256)==4 && previewSample(1,513,256)==4) }
    test("large dimensions without overflow") { check(previewSample(Int.MAX_VALUE,1,64)==33554432) }
    test("smallest sufficient power of two") {
        for(edge in listOf(64,256,384,1024,2048)) for(w in 1..16000) {
            val sample=checkNotNull(previewSample(w,1,edge))
            check((sample and (sample-1))==0 && w<=sample*edge && (sample==1 || w>sample*edge/2))
        }
    }
    val rows=listOf("a1","a2","a3","b1","c1","c2")
    fun take(limit:Int)=balancedPreview(rows,limit){it.first()}
    test("interleaved groups") { check(take(4)==listOf("a1","b1","c1","a2")) }
    test("exhausted groups") { check(take(100)==listOf("a1","b1","c1","a2","c2","a3")) }
    test("empty groups") { check(take(0).isEmpty() && balancedPreview(emptyList<Int>(),8){it}.isEmpty()) }
    test("unsupported limits") { check(runCatching{take(-1)}.isFailure && runCatching{take(101)}.isFailure) }
    test("bounded preview matches full grouping reference") {
        val rng=java.util.Random(1010)
        repeat(500) {
            val input=List(rng.nextInt(300)){ rng.nextInt(150) to it }
            val limit=rng.nextInt(101)
            val groups=input.groupBy{it.first}.values
            val expected=(0 until input.size).asSequence().flatMap { idx -> groups.asSequence().mapNotNull{it.getOrNull(idx)} }.take(limit).toList()
            check(balancedPreview(input,limit){it.first}==expected)
        }
    }
    test("stop grouping when first round fills preview") {
        var calls=0
        check(balancedPreview((0..100_000).toList(),16){calls++;it}==(0..15).toList())
        check(calls==16)
    }
    val file=File(args.single(),"sample")
    test("missing file skips decoder") { check(readLocalPreview(256){file}==LocalPreview.Unavailable && Decoder.calls==0) }
    file.createNewFile()
    test("empty file skips decoder") { check(readLocalPreview(256){file}==LocalPreview.Unavailable && Decoder.calls==0) }
    file.writeText("fake")
    test("unreadable header skips pixels") {
        Decoder.width=-1
        check(readLocalPreview(256){file}==LocalPreview.Unavailable && Decoder.calls==1)
        Decoder.width=4096
    }
    test("small preview requests sampled RGB") {
        val image=(readLocalPreview(384){file} as LocalPreview.Ready).bitmap
        check(image.width==256 && image.height==192 && !image.recycled)
        check(Decoder.options!!.inPreferredConfig==Bitmap.Config.RGB_565 && !Decoder.options!!.inScaled)
    }
    test("large preview retains default config") {
        check((readLocalPreview(1024){file} as LocalPreview.Ready).bitmap.width==1024)
        check(Decoder.options!!.inPreferredConfig==null)
    }
    test("oversized decoder result released") {
        Decoder.ignoreSample=true
        check(readLocalPreview(256){file}==LocalPreview.Unavailable && Decoder.last!!.recycled)
        Decoder.ignoreSample=false
    }
    test("failed pixel decode") { Decoder.fail=true; check(readLocalPreview(256){file}==LocalPreview.Unavailable) }
    test("refused path") { check(readLocalPreview(256){throw IllegalArgumentException()}==LocalPreview.Unavailable) }
    test("I/O failure") { check(readLocalPreview(256){throw java.io.IOException()}==LocalPreview.Unavailable) }
    test("cancellation propagates") { check(runCatching{readLocalPreview(256){throw CancellationException()}}.exceptionOrNull() is CancellationException) }
}
