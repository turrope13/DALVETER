package ru.dikora.app.ui.map

import android.graphics.BitmapFactory as Decoder
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs

private suspend fun test(label:String, run:suspend () -> Unit) {
    run()
    println("PASS $label")
}

suspend fun main() {
    val levels=listOf(4,8,11,15)
    val first=OnlineTileCoordinates(4,12,5)
    val target=OnlineMapProjection.Location(55.7558,37.6173)
    test("skip missing zoom levels in both directions") {
        check(nextRasterLevel(4,true,levels)==8 && nextRasterLevel(15,false,levels)==11)
    }
    test("clamp file extremes") {
        check(nextRasterLevel(4,false,levels)==4 && nextRasterLevel(15,true,levels)==15)
    }
    test("online levels unchanged") {
        for(z in 0..19) {
            check(nextRasterLevel(z,true,null)==minOf(z+1,19))
            check(nextRasterLevel(z,false,null)==maxOf(z-1,0))
        }
    }
    test("unordered zoom levels") { check(nextRasterLevel(5,true,listOf(20,12,9,10,9))==9) }
    test("coordinate target wins") {
        val start=chooseRasterStart(levels,first,target,11) { it==OnlineTileCoordinates.fromLocation(55.7558,37.6173,11) }
        check(start==RasterStart(11,target,false))
    }
    test("nearby zoom fallback keeps center") {
        val attempts=mutableListOf<Int>()
        val start=chooseRasterStart(levels,first,target,10) { attempts+=it.zoom; it.zoom==8 }
        check(start==RasterStart(8,target,false) && attempts==listOf(11,8))
    }
    test("bounded alternatives then first tile") {
        var count=0
        val start=checkNotNull(chooseRasterStart((0..19).toList(),first,target,12) { count++; it==first })
        check(count==4 && start.fallback && start.zoom==4)
        check(OnlineTileCoordinates.fromLocation(start.center.latitude,start.center.longitude,start.zoom)==first)
    }
    test("no target starts on declared first tile") {
        val start=checkNotNull(chooseRasterStart(levels,first,null,null){it==first})
        check(!start.fallback && start.zoom==4)
    }
    test("reject invalid target without projection") {
        var calls=0
        val start=chooseRasterStart(levels,first,target.copy(latitude=Double.NaN),4){calls++;true}
        check(calls==1 && start?.fallback==true)
    }
    test("invalid start does not fabricate coverage") { check(chooseRasterStart(levels,first,target,8){false}==null) }
    test("failed tile not reprobed") {
        var n=0
        val only=OnlineTileCoordinates.fromLocation(55.7558,37.6173,4)
        check(chooseRasterStart(listOf(4),only,target,4){n++;false}==null && n==1)
    }
    test("cancellation of startup propagates") {
        check(runCatching{chooseRasterStart(levels,first,target,11){throw CancellationException()}}.exceptionOrNull() is CancellationException)
    }
    test("TMS row involution incl. zoom 19") {
        for(z in 0..19) for(row in listOf(0,(1 shl z)/2,(1 shl z)-1)) {
            check(mbTilesRow(z,mbTilesRow(z,row,false),false)==row && mbTilesRow(z,row,true)==row)
        }
    }
    test("pinch anchor across antimeridian and sparse zoom steps") {
        for(lon in listOf(-179.999,37.6173,179.999)) for(z in listOf(5,9,12)) for(next in listOf(z-2,z+3)) {
            val center=OnlineMapProjection.project(55.0,lon,z)
            val anchor=OnlineMapProjection.unproject(OnlineMapProjection.Pixel(center.x+117,center.y-41),z)
            val after=rasterZoomCenter(center,z,next,117.0,-41.0)
            val rel=OnlineMapProjection.relative(OnlineMapProjection.project(anchor.latitude,anchor.longitude,next),
                OnlineMapProjection.project(after.latitude,after.longitude,next),next)
            check(abs(rel.x-117)<0.00001 && abs(rel.y+41)<0.00001)
        }
    }
    test("pinch center remains finite for large wrapped values") {
        for (z in listOf(0,8,19)) for (next in listOf(0,8,19)) {
            val p=rasterZoomCenter(OnlineMapProjection.Pixel(Double.MAX_VALUE,-Double.MAX_VALUE),z,next,Double.MAX_VALUE,Double.MAX_VALUE)
            check(p.latitude.isFinite() && p.longitude.isFinite() && p.latitude in -85.05112879..85.05112879 && p.longitude in -180.0..180.0)
        }
    }
    test("pinch rejects invalid zoom and nonfinite offset") {
        val p=OnlineMapProjection.Pixel(0.0,0.0)
        check(runCatching{rasterZoomCenter(p,-1,1,0.0,0.0)}.isFailure && runCatching{rasterZoomCenter(p,0,1,Double.NaN,0.0)}.isFailure)
    }
    test("pinch periodic across both zoom directions") {
        for (z in listOf(3,10)) for (next in listOf(0,5,12)) {
            val p=OnlineMapProjection.project(56.0,179.5,z)
            val a=rasterZoomCenter(p,z,next,117.0,-41.0)
            val b=rasterZoomCenter(p.copy(x=p.x+1000*OnlineMapProjection.worldSize(z)),z,next,117.0,-41.0)
            check(abs(a.latitude-b.latitude)<1e-8 && abs(a.longitude-b.longitude)<1e-8)
        }
    }
    test("wrapped worlds share one tile") {
        val tiles=visibleOnlineTiles(OnlineMapProjection.Pixel(0.0,128.0),0,1000,256)
        check(tiles.size>1 && selectVisibleOnlineTiles(tiles,1000,256).keys.size==1)
    }
    test("visible image cap") {
        val tiles=visibleOnlineTiles(OnlineMapProjection.project(56.0,45.0,8),8,8192,8192)
        val selected=selectVisibleOnlineTiles(tiles,8192,8192)
        check(selected.limited && selected.keys.size==96)
    }
    test("missing data separate from decoding error") {
        val label=rasterFailureLabel(true,8,4,3)
        check("нет в файле — 3" in label && "прочитать — 1" in label && "онлайн" !in label)
    }
    test("successful retry clears error") { check(rasterFailureLabel(true,8,0,0).isEmpty()) }
    test("online warning stays separate") { check("онлайн" in rasterFailureLabel(false,8,1,1)) }
    test("encoded limit before decoder") {
        for(bytes in listOf(byteArrayOf(),ByteArray(1048577))) check(runCatching{decodeRasterTile(bytes)}.isFailure)
        check(Decoder.calls==0)
    }
    test("wrong mime or size skips full decoder") {
        for(mode in 1..2) check(runCatching{decodeRasterTile(byteArrayOf(mode.toByte()))}.isFailure)
        check(Decoder.calls==2)
    }
    test("truncated pixels rejected") { check(runCatching{decodeRasterTile(byteArrayOf(3))}.isFailure) }
    test("unexpected decoded height releases memory") {
        check(runCatching{decodeRasterTile(byteArrayOf(4))}.isFailure && Decoder.last!!.recycled)
    }
    test("allocation cap enforced") {
        check(runCatching{decodeRasterTile(byteArrayOf(5))}.isFailure && Decoder.last!!.recycled)
    }
    test("permitted header and allocation") {
        for(mode in listOf(0,6,7)) check(!decodeRasterTile(byteArrayOf(mode.toByte())).recycled)
    }
}
