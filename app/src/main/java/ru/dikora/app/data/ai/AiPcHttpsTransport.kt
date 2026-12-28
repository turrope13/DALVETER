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
}

/** Closed stub until exact signed fake transport tests pass. */
internal class AndroidPcHttpsIo(
    private val open: (URL) -> HttpsURLConnection = { it.openConnection(Proxy.NO_PROXY) as HttpsURLConnection },
) : PcHttpsIo {
    override suspend fun execute(call: PcHttpsCall): PcV2WireResponse = PcV2WireResponse(503,byteArrayOf())
}
internal class AndroidPcDeviceIdentity : PcV2Identity {
    override fun publicKey(): String = error("PC transport disabled")
    override fun sign(message: ByteArray): String = error("PC transport disabled")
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
    override suspend fun ask(question: String, permit: PcServerPermit): PcServerOutcome = PcServerOutcome.Unavailable
}
