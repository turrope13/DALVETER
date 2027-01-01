package ru.dikora.app.data.weather

import android.content.Context
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.Base64
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Approximate, offline Natural Earth 1:50m technical forecast coverage.
 * Not a legal boundary, navigation aid, or location store. Raw checks stay in memory.
 */
internal class GfsRussiaCoverage private constructor(private val rings: List<Ring>) {
    private class Ring(val xy: IntArray, val minX: Int, val maxX: Int, val minY: Int, val maxY: Int)

    fun contains(latitude: Double, longitude: Double): Boolean {
        if (!latitude.isFinite() || !longitude.isFinite() || latitude !in -90.0..90.0 || longitude !in -180.0..180.0)
            return false
        val y=latitude*100_000.0
        // Natural Earth splits polygons at the antimeridian. Both sides must be inside
        // before admitting a point exactly on the artificial seam.
        if (longitude == -180.0 || longitude == 180.0)
            return containsScaled(-17_999_999.9,y) && containsScaled(17_999_999.9,y)
        return containsScaled(longitude*100_000.0,y)
    }

    private fun containsScaled(x: Double, y: Double): Boolean {
        var inside=false
        val eps=0.001 // scaled-coordinate tolerance, reject an actual polygon edge
        for (ring in rings) {
            if (x < ring.minX-eps || x > ring.maxX+eps || y < ring.minY-eps || y > ring.maxY+eps) continue
            val v=ring.xy
            var i=0
            while (i+3 < v.size) {
                val x1=v[i].toDouble()
                val y1=v[i+1].toDouble()
                val x2=v[i+2].toDouble()
                val y2=v[i+3].toDouble()
                val dx=x2-x1
                val dy=y2-y1
                if (x >= min(x1,x2)-eps && x <= max(x1,x2)+eps &&
                    y >= min(y1,y2)-eps && y <= max(y1,y2)+eps) {
                    if (abs((x-x1)*dy-(y-y1)*dx) <= eps*(abs(dx)+abs(dy)+1.0)) return false
                }
                if ((y1 > y) != (y2 > y) && x < x1+(y-y1)*dx/dy) inside=!inside
                i+=2
            }
        }
        return inside
    }

    companion object {
        private const val ASSET="weather/ru_gfs_polygon_v1.b64"
        private const val ENCODED_BYTES=80_029
        private const val RAW_BYTES=60_020
        private const val RINGS=101
        private const val POINTS=7_450
        private const val SHA256="6b67e6b0f4637f33b2620e0bc218f4baabc4240e02302d26fa90cc470d18b9ec"
        private val MAGIC="DVGFSRU1".toByteArray(Charsets.US_ASCII)

        fun load(context: Context): GfsRussiaCoverage? = runCatching {
            val encoded=ByteArray(ENCODED_BYTES+1)
            var size=0
            context.applicationContext.assets.open(ASSET).use { input ->
                while (size < encoded.size) {
                    val n=input.read(encoded,size,encoded.size-size)
                    if (n<0) break
                    require(n>0)
                    size+=n
                }
            }
            require(size==ENCODED_BYTES && encoded[size-1]==10.toByte())
            fromVerifiedBytes(Base64.getDecoder().decode(encoded.copyOf(size-1)))
        }.getOrNull()

        fun fromVerifiedBytes(bytes: ByteArray): GfsRussiaCoverage? = runCatching {
            require(bytes.size==RAW_BYTES)
            val actual=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }
            require(actual==SHA256)
            val b=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val header=ByteArray(MAGIC.size)
            b.get(header)
            require(header.contentEquals(MAGIC) && b.int==RINGS && b.int==POINTS)
            var total=0
            val rings=ArrayList<Ring>(RINGS)
            repeat(RINGS) {
                val count=b.int
                require(count in 4..POINTS && total+count<=POINTS && b.remaining()>=count*8)
                val xy=IntArray(count*2)
                var minX=Int.MAX_VALUE; var maxX=Int.MIN_VALUE
                var minY=Int.MAX_VALUE; var maxY=Int.MIN_VALUE
                repeat(count) { i ->
                    val x=b.int; val y=b.int
                    require(x in -18_000_000..18_000_000 && y in -9_000_000..9_000_000)
                    if (i>0) require(abs(x-xy[2*(i-1)])<=18_000_000)
                    xy[2*i]=x; xy[2*i+1]=y
                    minX=min(minX,x); maxX=max(maxX,x)
                    minY=min(minY,y); maxY=max(maxY,y)
                }
                require(xy[0]==xy[xy.size-2] && xy[1]==xy[xy.size-1])
                rings+=Ring(xy,minX,maxX,minY,maxY)
                total+=count
            }
            require(total==POINTS && !b.hasRemaining())
            GfsRussiaCoverage(rings)
        }.getOrNull()
    }
}
