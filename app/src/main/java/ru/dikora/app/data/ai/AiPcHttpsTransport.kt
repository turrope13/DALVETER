package ru.dikora.app.data.ai

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.ByteArrayOutputStream
import java.net.CookieHandler
import java.net.Proxy
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.HttpsURLConnection
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import org.json.JSONTokener

/** Stable directory + pinned public verification key; never a mutable tunnel address or credential. */
internal class PcHttpsRouteConfig(
    val directory: String,
    val directoryAuthority: String,
    val allowedRouteSuffix: String,
    val serverPublicKey: String,
) {
    override fun toString() = "PcHttpsRouteConfig(redacted)"
}

internal class PcHttpsCall(
    val url: String,
    val method: String,
    val body: ByteArray? = null,
    val authorization: String? = null,
    val responseLimit: Int = 8192,
    val timeoutMillis: Long = 7000,
) {
    override fun toString() = "PcHttpsCall(redacted)"
}

internal fun interface PcHttpsIo {
    suspend fun execute(call: PcHttpsCall): PcV2WireResponse
    suspend fun executeAuthorized(call: PcHttpsCall, permit: PcServerPermit): PcV2WireResponse =
        if (permit.stillCurrent()) execute(call) else PcV2WireResponse(403,byteArrayOf())
}

private class PcHttpsAdmissionDenied : Exception()

private fun httpsUri(value: String): URI? = try {
    URI(value).takeIf { it.scheme == "https" && it.host != null && it.rawUserInfo == null &&
        it.port == -1 && it.rawFragment == null && it.host == it.host.lowercase(Locale.ROOT) &&
        it.rawAuthority == it.host && value.length <= 2048 }
} catch (_: Exception) { null }

/** No redirects, no proxy fallback, no caller cookies, default platform TLS and host verification. */
internal class AndroidPcHttpsIo(
    private val open: (URL) -> HttpsURLConnection = { it.openConnection(Proxy.NO_PROXY) as HttpsURLConnection },
) : PcHttpsIo {
    override suspend fun execute(call: PcHttpsCall): PcV2WireResponse = executeInternal(call,null)
    override suspend fun executeAuthorized(call: PcHttpsCall, permit: PcServerPermit): PcV2WireResponse =
        executeInternal(call,permit)

    private suspend fun executeInternal(call: PcHttpsCall, permit: PcServerPermit?): PcV2WireResponse {
        if (permit?.stillCurrent()==false) return PcV2WireResponse(403,byteArrayOf())
        val uri = httpsUri(call.url) ?: return PcV2WireResponse(400,byteArrayOf())
        if (call.method !in setOf("GET","POST") || call.responseLimit !in 1..16384 ||
            call.timeoutMillis !in 1000..35000 || (call.body?.size ?: 0) > 4096 ||
            call.method == "GET" && (call.body != null || call.authorization != null) ||
            call.method == "POST" && call.body == null || call.authorization?.let { it.length > 1024 || !it.startsWith("Dalveter ") || it.any { c -> Character.isISOControl(c.code) } } == true) return PcV2WireResponse(400,byteArrayOf())
        return withTimeoutOrNull(call.timeoutMillis) {
            suspendCancellableCoroutine<PcV2WireResponse> { continuation ->
                val active = AtomicReference<HttpsURLConnection?>(null)
                fun disconnectOnce() {
                    try { active.getAndSet(null)?.disconnect() } catch (_: Exception) {}
                }
                fun admit() {
                    if (permit?.stillCurrent()==false) throw PcHttpsAdmissionDenied()
                }
                val worker = Thread({
                    val result = try {
                        if (!continuation.isActive) return@Thread
                        admit()
                        // A global cookie handler may add unrelated credentials; fail closed instead.
                        if (CookieHandler.getDefault() != null) PcV2WireResponse(503,byteArrayOf())
                        else {
                            val conn = open(uri.toURL())
                            active.set(conn)
                            if (!continuation.isActive) return@Thread
                            admit()
                            conn.instanceFollowRedirects = false
                            conn.useCaches = false
                            conn.allowUserInteraction = false
                            conn.connectTimeout = minOf(3500L,call.timeoutMillis).toInt()
                            conn.readTimeout = call.timeoutMillis.toInt()
                            conn.requestMethod = call.method
                            conn.setRequestProperty("Accept","application/json, application/x-ndjson")
                            conn.setRequestProperty("Accept-Encoding","identity")
                            conn.setRequestProperty("Connection","close")
                            conn.setRequestProperty("User-Agent","DALVETER-PC-Pilot/2")
                            if (call.body != null) {
                                conn.doOutput = true
                                conn.setRequestProperty("Content-Type","application/json; charset=utf-8")
                                call.authorization?.let { conn.setRequestProperty("Authorization",it) }
                                conn.setFixedLengthStreamingMode(call.body.size)
                                if (!continuation.isActive) return@Thread
                                admit()
                                conn.outputStream.use {
                                    admit()
                                    if (continuation.isActive) it.write(call.body)
                                }
                            }
                            if (!continuation.isActive) return@Thread
                            admit()
                            val status = conn.responseCode
                            admit()
                            if (conn.url.toURI() != uri) PcV2WireResponse(503,byteArrayOf())
                            else if (status != 200) PcV2WireResponse(status,byteArrayOf())
                            else {
                                val type = conn.getHeaderField("Content-Type")?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)
                                val encoding = conn.getHeaderField("Content-Encoding")?.trim()?.lowercase(Locale.ROOT)
                                if (type !in setOf("application/json","application/x-ndjson") ||
                                    encoding != null && encoding != "identity" || conn.contentLengthLong > call.responseLimit)
                                    PcV2WireResponse(413,byteArrayOf())
                                else conn.inputStream.use { stream ->
                                    val out = ByteArrayOutputStream()
                                    val buffer = ByteArray(1024)
                                    var tooLarge = false
                                    while (continuation.isActive) {
                                        admit()
                                        val n=stream.read(buffer)
                                        if (n<0) break
                                        if (out.size()+n>call.responseLimit) { tooLarge=true; break }
                                        out.write(buffer,0,n)
                                    }
                                    if (tooLarge) PcV2WireResponse(413,byteArrayOf())
                                    else PcV2WireResponse(200,out.toByteArray())
                                }
                            }
                        }
                    } catch (_: PcHttpsAdmissionDenied) { PcV2WireResponse(403,byteArrayOf()) }
                    catch (_: SocketTimeoutException) { PcV2WireResponse(504,byteArrayOf()) }
                    catch (_: Exception) { PcV2WireResponse(503,byteArrayOf()) }
                    finally { disconnectOnce() }
                    if (continuation.isActive) continuation.resume(result)
                },"DALVETER-PC-HTTPS").apply { isDaemon=true }
                continuation.invokeOnCancellation {
                    disconnectOnce()
                    worker.interrupt()
                }
                try { worker.start() }
                catch (_: Exception) { if (continuation.isActive) continuation.resume(PcV2WireResponse(503,byteArrayOf())) }
            }
        } ?: PcV2WireResponse(504,byteArrayOf())
    }
}

/** Per-installation key possession, not account identity or hardware attestation. */
internal class AndroidPcDeviceIdentity : PcV2Identity {
    private val alias = "dalveter.pc.v2.device"
    private val lock = Any()
    private fun store(): KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    private fun ready(): KeyStore {
        val ks=store()
        if (!ks.containsAlias(alias)) {
            KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC,"AndroidKeyStore").run {
                initialize(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
                    .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                    .setDigests(KeyProperties.DIGEST_SHA256)
                    .setUserAuthenticationRequired(false)
                    .build())
                generateKeyPair()
            }
        }
        return store()
    }
    override fun publicKey(): String = synchronized(lock) {
        val encoded = Base64.getEncoder().encodeToString(ready().getCertificate(alias).publicKey.encoded)
        check(PcV2Codec.publicKey(encoded)!=null)
        encoded
    }
    override fun sign(message: ByteArray): String = synchronized(lock) {
        check(message.size in 1..8192)
        val key=ready().getKey(alias,null) as PrivateKey
        Base64.getEncoder().encodeToString(Signature.getInstance("SHA256withECDSA").run {
            initSign(key);update(message);sign()
        })
    }
    override fun toString() = "AndroidPcDeviceIdentity(redacted)"
}

private fun strictObject(response: PcV2WireResponse): JSONObject? = try {
    if (response.status != 200 || response.body.isEmpty() || response.body.size > 8192) null else {
        val text=Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(response.body)).toString()
        val tok=JSONTokener(text)
        val obj=tok.nextValue() as? JSONObject
        obj?.takeIf { tok.nextClean().code==0 }
    }
} catch (_: Exception) { null }

/** Resolves only the approved signed directory, then proves a fresh tunnel origin. No address fallback. */
internal class PcHttpsRouteResolver(
    private val config: PcHttpsRouteConfig,
    private val io: PcHttpsIo,
    private val now: () -> Long,
    private val probeNonce: () -> String,
) {
    private val label = Regex("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?")
    private val noncePattern = Regex("[a-f0-9]{32}")
    private val suffix = Regex("(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?")
    suspend fun resolve(permit: PcServerPermit): String? {
        val directory = httpsUri(config.directory) ?: return null
        val key = PcV2Codec.publicKey(config.serverPublicKey) ?: return null
        if (directory.host != config.directoryAuthority || !suffix.matches(config.allowedRouteSuffix) ||
            !permit.stillCurrent()) return null
        val obj = strictObject(io.executeAuthorized(PcHttpsCall(config.directory,"GET"),permit)) ?: return null
        currentCoroutineContext().ensureActive()
        if (!permit.stillCurrent()) return null
        val message = obj.opt("message") as? String ?: return null
        val fields = message.split('|')
        if (fields.size != 3 || message.length > 1024) return null
        val origin = fields[0]
        val uri = httpsUri(origin) ?: return null
        val hostSuffix = "." + config.allowedRouteSuffix
        val expires = fields[1].toLongOrNull() ?: return null
        val current = now()
        if (!uri.host.endsWith(hostSuffix) || !label.matches(uri.host.removeSuffix(hostSuffix)) ||
            origin != "https://" + uri.host || expires.toString()!=fields[1] ||
            current < 0 || expires < current || expires-current !in 5L..1260L ||
            !PcV2Codec.verify(key,"$origin|$expires".toByteArray(),fields[2])) return null
        val n=probeNonce()
        if (!noncePattern.matches(n)) return null
        val path="/v1/probe/$n"
        if (!permit.stillCurrent()) return null
        val probe = strictObject(io.executeAuthorized(PcHttpsCall(origin+path,"GET"),permit)) ?: return null
        currentCoroutineContext().ensureActive()
        val after=now()
        if (!permit.stillCurrent() || after<current || after>=expires || probe.length()!=1) return null
        val proof=probe.opt("proof") as? String ?: return null
        if (!PcV2Codec.verify(key,"$origin|$path".toByteArray(),proof)) return null
        return origin
    }
}

/** Concrete bounded HTTPS adapter; construction alone does not access the network or make a key. */
internal class AiPcHttpsTransport(
    private val config: PcHttpsRouteConfig?,
    private val io: PcHttpsIo = AndroidPcHttpsIo(),
    private val identity: PcV2Identity = AndroidPcDeviceIdentity(),
    private val now: () -> Long = { System.currentTimeMillis()/1000 },
    private val nonce: () -> String = { UUID.randomUUID().toString().replace("-","") },
    private val probeNonce: () -> String = { UUID.randomUUID().toString().replace("-","") },
) : AiPcServerTransport {
    private val mutex=Mutex()
    override suspend fun ask(question: String, permit: PcServerPermit): PcServerOutcome {
        val approved=config ?: return PcServerOutcome.Unavailable
        if (!PcV2Codec.validQuestion(question) || !permit.stillCurrent()) return PcServerOutcome.Denied
        if(!mutex.tryLock()) return PcServerOutcome.Busy
        return try {
            withTimeoutOrNull(45_000L) {
                val origin=PcHttpsRouteResolver(approved,io,now,probeNonce).resolve(permit)
                    ?: return@withTimeoutOrNull PcServerOutcome.Unavailable
                currentCoroutineContext().ensureActive()
                if(!permit.stillCurrent()) return@withTimeoutOrNull PcServerOutcome.Denied
                val exchangeFactory=PcV2ExchangeFactory {
                    object : PcV2Exchange {
                        override suspend fun challenge(body: ByteArray): PcV2WireResponse =
                            if (!permit.stillCurrent()) PcV2WireResponse(403,byteArrayOf())
                            else io.executeAuthorized(PcHttpsCall(origin+"/v2/challenge","POST",body,responseLimit=16384),permit)
                        override suspend fun ask(body: ByteArray, authorization: String): PcV2WireResponse =
                            if (!permit.stillCurrent()) PcV2WireResponse(403,byteArrayOf())
                            else io.executeAuthorized(PcHttpsCall(origin+"/v2/ask","POST",body,authorization,16384,35000),permit)
                        override fun close() { /* each HTTP call closes its own bounded connection */ }
                    }
                }
                withContext(Dispatchers.IO) { AiPcV2Client(exchangeFactory,identity,approved.serverPublicKey,now,nonce).ask(question,permit) }
            } ?: PcServerOutcome.TimedOut
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { PcServerOutcome.Unavailable }
        finally { mutex.unlock() }
    }
}
