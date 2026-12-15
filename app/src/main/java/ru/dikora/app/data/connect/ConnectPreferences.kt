package ru.dikora.app.data.connect

import java.io.*
import java.net.URI

/** A cadence is an interval between completed requests, not a GPS freshness guarantee. */
enum class ConnectCadence(val seconds: Long, val label: String) {
    STANDARD(10,"Обычный"), BALANCED(15,"Баланс"), ECONOMY(20,"Экономия")
}

internal fun traccarOrigin(origin: String): URI {
    require(origin.length in 1..512)
    val uri=URI(origin.trim())
    require(uri.scheme.equals("https", true) && !uri.host.isNullOrBlank() && uri.userInfo == null && uri.query == null && uri.fragment == null)
    require(uri.rawPath.isNullOrEmpty() || uri.rawPath == "/")
    require(uri.port == -1 || uri.port in 1..65535)
    return URI("https",null,uri.host.lowercase(java.util.Locale.ROOT),if(uri.port==443) -1 else uri.port,null,null,null)
}

/** No token, consent, coordinates, recording flags or auto-start state in the schema. */
data class ConnectDevicePreferences(val origin: String, val deviceId: Long, val cadence: ConnectCadence) {
    init { require(origin==traccarOrigin(origin).toASCIIString() && deviceId>0) }
    companion object {
        fun create(origin: String, deviceId: Long, cadence: ConnectCadence) = ConnectDevicePreferences(traccarOrigin(origin).toASCIIString(),deviceId,cadence)
    }
}
internal const val CONNECT_PREFS_MAX_BYTES=1024
internal fun encodeConnectPreferences(p: ConnectDevicePreferences): ByteArray = ByteArrayOutputStream().let { out ->
    DataOutputStream(out).use { it.writeInt(1); it.writeUTF(p.origin); it.writeLong(p.deviceId); it.writeUTF(p.cadence.name) }
    out.toByteArray().also { require(it.size<=CONNECT_PREFS_MAX_BYTES) }
}
internal fun decodeConnectPreferences(bytes: ByteArray): ConnectDevicePreferences {
    require(bytes.size in 1..CONNECT_PREFS_MAX_BYTES)
    return DataInputStream(ByteArrayInputStream(bytes)).use {
        require(it.readInt()==1)
        val p=ConnectDevicePreferences(it.readUTF(),it.readLong(),ConnectCadence.valueOf(it.readUTF()))
        require(it.read()==-1); p
    }
}
/** Group polls share one request. Use only saved IDs belonging to the explicitly selected origin. */
fun compatibleDevicePreferences(origin: String, saved: Map<String,ConnectDevicePreferences>): Map<String,ConnectDevicePreferences> {
    val canonical=traccarOrigin(origin).toASCIIString()
    val candidates=saved.filterValues { it.origin==canonical }
    val counts=candidates.values.groupingBy { it.deviceId }.eachCount()
    return candidates.filterValues { counts[it.deviceId]==1 }
}
