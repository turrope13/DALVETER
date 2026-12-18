package ru.dikora.app.data.connect

import java.io.InputStream
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/** Unverified inputs are deliberately not DogFix LIVE and never enter session/geofence logic. */
data class ProtocolSample(val point: ConnectPoint, val device: String? = null, val batteryPercent: Int? = null)
enum class GpsProtocol { NMEA_RMC, DALVETER_JSON_V1 }
interface GpsProtocolDecoder { fun decode(line: String): ProtocolSample? }

/** RMC subset: checksum mandatory, valid fix only, WGS84, UTC. Years 1980–2079. */
object NmeaRmcDecoder : GpsProtocolDecoder {
    override fun decode(line: String): ProtocolSample? = try {
        require(line.length in 10..256 && line.all { it in ' '..'~' } && line.startsWith('$'))
        val star = line.lastIndexOf('*')
        require(star == line.length - 3 && star > 1 && line.substring(star+1).matches(Regex("[0-9A-Fa-f]{2}")))
        val body = line.substring(1,star)
        require(body.fold(0) { sum,c -> sum xor c.code } == line.substring(star+1).toInt(16))
        val p = body.split(',')
        require(p.size in 10..14 && p[0].matches(Regex("(?:GP|GN|GL|GA|GB|BD|GQ)RMC")) && p[2] == "A")
        // If a mode is supplied, accept real autonomous/differential/RTK fixes only.
        require(p.getOrNull(12).orEmpty() in setOf("", "A", "D", "F", "R", "P"))
        require(p[1].matches(Regex("[0-9]{6}(?:\\.[0-9]{1,9})?")) && p[9].matches(Regex("[0-9]{6}")))
        val utc = p[1]; val date = p[9]; val yy = date.substring(4,6).toInt()
        val day = LocalDate.of(if(yy>=80) 1900+yy else 2000+yy,date.substring(2,4).toInt(),date.substring(0,2).toInt())
        val time = LocalTime.of(utc.substring(0,2).toInt(),utc.substring(2,4).toInt(),utc.substring(4,6).toInt(),utc.substringAfter('.', "").padEnd(9,'0').toInt())
        ProtocolSample(ConnectPoint(coordinate(p[3],p[4],2,"NS",90),coordinate(p[5],p[6],3,"EW",180),day.atTime(time).toInstant(ZoneOffset.UTC)))
    } catch (_: IllegalArgumentException) { null } catch (_: java.time.DateTimeException) { null }
    private fun coordinate(value: String, hemisphere: String, degrees: Int, allowed: String, limit: Int): Double {
        require(value.matches(Regex("[0-9]{${degrees+2}}(?:\\.[0-9]{1,12})?")) && hemisphere.length==1 && hemisphere[0] in allowed)
        val d=value.take(degrees).toInt(); val m=value.drop(degrees).toDouble()
        require(d<=limit && m>=0 && m<60 && (d<limit || m==0.0))
        return (d+m/60) * if(hemisphere in setOf("S","W")) -1 else 1
    }
}

/** Restricted, documented flat JSON v1; no nested values, escaping or duplicate keys. */
object DalveterJsonDecoder : GpsProtocolDecoder {
    private val field=Regex("\\s*\"([A-Za-z]+)\"\\s*:\\s*(\"[A-Za-z0-9_:.+\\-]+\"|-?(?:0|[1-9][0-9]*)(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?)\\s*")
    private val required=setOf("version","device","latitude","longitude","fixTime")
    override fun decode(line: String): ProtocolSample? = try {
        require(line.length in 2..1024 && line.all{it in ' '..'~'})
        val s=line.trim(); require(s.startsWith('{') && s.endsWith('}'))
        val values=mutableMapOf<String,String>()
        val contents=s.substring(1,s.length-1)
        for(part in contents.split(',')) {
            val m=requireNotNull(field.matchEntire(part)); val (key,value)=m.destructured
            require(key in required || key=="batteryPercent"); require(values.put(key,value)==null)
        }
        require(values.keys.containsAll(required) && values["version"]=="1")
        fun quoted(key:String):String { val v=requireNotNull(values[key]); require(v.startsWith('"') && v.endsWith('"')); return v.substring(1,v.length-1) }
        fun number(key:String):Double { val v=requireNotNull(values[key]); require(!v.startsWith('"')); return v.toDouble() }
        val device=quoted("device"); require(device.matches(Regex("[A-Za-z0-9_-]{1,80}")))
        val stamp=quoted("fixTime"); require(stamp.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}(?:\\.[0-9]{1,9})?Z")))
        val battery=values["batteryPercent"]?.let{require(it.matches(Regex("(?:0|[1-9][0-9]{0,2})"))); it.toInt().also{n->require(n in 0..100)}}
        // java.time Instant normalizes leap seconds; reject rather than alter the receiver time.
        require(stamp.substring(11,13).toInt()<24 && stamp.substring(14,16).toInt()<60 && stamp.substring(17,19).toInt()<60)
        ProtocolSample(ConnectPoint(number("latitude"),number("longitude"),Instant.parse(stamp)),device,battery)
    } catch (_: IllegalArgumentException) { null } catch (_: java.time.DateTimeException) { null }
}

fun decoderFor(protocol: GpsProtocol): GpsProtocolDecoder = when(protocol) {
    GpsProtocol.NMEA_RMC -> NmeaRmcDecoder
    GpsProtocol.DALVETER_JSON_V1 -> DalveterJsonDecoder
}

data class ProtocolReport(val accepted: Int, val rejected: Int, val ignored: Int, val freshTimestamp: Int, val last: ProtocolSample?)
/** Bounded diagnostics; no coordinate persistence, no background tasks, no live source registration. */
fun inspectProtocol(input: InputStream, protocol: GpsProtocol, now: Instant, checkCancelled: () -> Unit = {}): ProtocolReport {
    val decoder=decoderFor(protocol); val line=StringBuilder(); var invalid=false; var bytes=0
    var accepted=0; var rejected=0; var ignored=0; var fresh=0; var last:ProtocolSample?=null
    val limit=if(protocol==GpsProtocol.NMEA_RMC) 256 else 1024
    fun finish() {
        if(invalid) rejected++ else if(line.isNotEmpty()) {
            val text=line.toString()
            if(protocol==GpsProtocol.NMEA_RMC && text.matches(Regex("\\$[A-Z]{5}[^\\r\\n]*")) && !text.substring(3,6).equals("RMC")) ignored++
            else {
                val sample=decoder.decode(text)
                if(sample==null) rejected++ else { accepted++; last=sample; val t=sample.point.time!!; if(!t.isAfter(now) && !t.isBefore(now.minusSeconds(30))) fresh++ }
            }
        }
        line.setLength(0); invalid=false
    }
    val buffer=ByteArray(4096); var pendingCr=false
    while(true) {
        checkCancelled(); val n=input.read(buffer); checkCancelled(); if(n<0) break; require(n>0)
        bytes+=n; require(bytes<=1024*1024) { "Diagnostic file exceeds 1 MiB" }
        for(i in 0 until n) {
            val b=buffer[i].toInt() and 255
            if(b==10) { finish(); pendingCr=false; continue }
            if(pendingCr) { invalid=true; pendingCr=false }
            if(b==13) { pendingCr=true; continue }
            if(b !in 32..126 || line.length>=limit) invalid=true else if(!invalid) line.append(b.toChar())
        }
    }
    // A CR not followed by LF is malformed even when it is the final byte.
    if(pendingCr) { invalid=true; pendingCr=false }
    if(line.isNotEmpty() || invalid) finish()
    return ProtocolReport(accepted,rejected,ignored,fresh,last)
}
