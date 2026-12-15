package dalveter.ai.engine

import java.io.InputStream
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/** No automatic downloads; consent must be obtained for the exact artifact and revision. */
data class DownloadConsent(val modelId: String, val revision: String, val sha256: String, val source: String) {
    fun matches(a: Artifact) = modelId == a.modelId && revision == a.revision && sha256 == a.sha256 && source == a.source
}
fun interface DownloadTransport { fun open(a: Artifact): InputStream }
/** Explicit HTTPS GET, no redirects, no credentials, no retries, bounded socket waits.
 * Host must supply trusted public source URLs, not arbitrary user-controlled endpoints. */
class HttpsModelTransport(private val connectMs: Int = 10_000, private val readMs: Int = 15_000): DownloadTransport {
    init { require(connectMs in 1..60_000 && readMs in 1..60_000) }
    override fun open(a: Artifact): InputStream {
        val connection = URL(a.source).openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = connectMs; connection.readTimeout = readMs
            connection.requestMethod = "GET"; connection.useCaches = false
            connection.setRequestProperty("Accept-Encoding", "identity")
            if (connection.responseCode != 200) throw StoreFailure(StoreCode.NETWORK)
            val encoding = connection.contentEncoding
            if (encoding != null && !encoding.equals("identity", true)) throw StoreFailure(StoreCode.NETWORK)
            val length = connection.getHeaderField("Content-Length")
            if (length != null && length.toLongOrNull() != a.bytes) throw StoreFailure(StoreCode.SIZE)
            val input = connection.inputStream
            return object : InputStream() {
                override fun read() = input.read()
                override fun read(b: ByteArray, off: Int, len: Int) = input.read(b,off,len)
                override fun close() { try { input.close() } finally { connection.disconnect() } }
            }
        } catch (e: Exception) {
            connection.disconnect(); if (e is StoreFailure) throw e
            throw StoreFailure(StoreCode.NETWORK)
        }
    }
}
class ModelInstaller(private val store: PrivateModelStore, private val transport: DownloadTransport? = null) {
    /** Android host obtains the stream using SAF ContentResolver; never uses URI as a filesystem path. */
    fun import(a: Artifact, budget: RunBudget, open: () -> InputStream) = store.install(a,budget,open)
    fun download(a: Artifact, consent: DownloadConsent?, budget: RunBudget): InstalledArtifact {
        if (consent?.matches(a) != true) throw StoreFailure(StoreCode.CONSENT)
        val source = transport ?: throw StoreFailure(StoreCode.NETWORK)
        return store.install(a,budget) { source.open(a) }
    }
}
/** An integrity result is not runtime or legal evidence. Host supplies separate exact-revision review. */
fun InstalledArtifact.evidence(a: Artifact, reviewed: Evidence?): Evidence {
    val match = sha256 == a.sha256 && bytes == a.bytes
    val exact = reviewed?.sha256 == sha256 && reviewed.bytes == bytes && reviewed.testedRevision == a.revision
    return Evidence(sha256,bytes,match,exact && reviewed?.licenseReviewed == true,
        if (exact) reviewed?.testedBackend else null, if (exact) reviewed?.testedRevision else null,
        if (exact) reviewed?.testedCapabilities.orEmpty().toSet() else emptySet())
}
