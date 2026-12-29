package ru.dikora.app.data.community

import android.util.JsonReader
import android.util.JsonToken
import java.io.StringReader
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/** Synthetic test-only protocol fixture. No sockets, endpoint, or production consent. */
internal class FixtureProfileRequest(val path: String, val authorization: String?, val bytes: ByteArray) {
    override fun toString() = "FixtureProfileRequest(redacted)"
}
internal class FixtureProfileReply(val status: Int, val bytes: ByteArray) {
    override fun toString() = "FixtureProfileReply(redacted)"
}
internal class ProfileFixturePost(private val permit: () -> Boolean,
    private val wire: suspend (FixtureProfileRequest) -> FixtureProfileReply,
    private val timeoutMs: Long = 1000): ProfilePost {
    init { require(timeoutMs in 1..7000) }
    private fun allowed() { if (!runCatching { permit() }.getOrDefault(false)) throw ProfileFailure("denied") }
    private fun valid(v: Boolean) { if (!v) throw ProfileFailure("schema") }
    override suspend fun post(path: String, authorization: String?, body: JSONObject): JSONObject {
        allowed()
        val keys = body.keys().asSequence().toSet()
        when (path) {
            "/v1/register", "/v1/login" -> valid(authorization == null && keys == setOf("login", "password") && body.opt("login") is String && body.opt("password") is String)
            "/v1/read", "/v1/logout" -> valid(authorization?.matches(Regex("Bearer [A-Za-z0-9_-]{43}")) == true && keys.isEmpty())
            "/v1/save" -> valid(authorization?.matches(Regex("Bearer [A-Za-z0-9_-]{43}")) == true && keys == setOf("rev", "displayName", "bio") && (body.opt("rev") is Int || body.opt("rev") is Long) && (body.opt("rev") as Number).toLong() >= 0 && body.opt("displayName") is String && body.opt("bio") is String)
            else -> throw ProfileFailure("schema")
        }
        val bytes = body.toString().toByteArray(Charsets.UTF_8)
        valid(bytes.size in 2..8192)
        val reply = try { withTimeoutOrNull(timeoutMs) { allowed(); wire(FixtureProfileRequest(path, authorization, bytes)) } ?: throw ProfileFailure("deadline") }
            catch (e: CancellationException) { throw e }
            catch (e: ProfileFailure) { throw ProfileFailure(if (e.reason in setOf("denied", "deadline")) e.reason else "storage") }
            catch (_: Exception) { throw ProfileFailure("storage") }
        allowed()
        valid(reply.bytes.size in 2..8192)
        val result = try { decode(reply.bytes) } catch (_: Exception) { throw ProfileFailure("schema") }
        val status = reply.status
        val success = if (path == "/v1/register") 202 else 200
        val reason = mapOf(400 to "invalid", 401 to "denied", 408 to "deadline", 409 to "conflict", 429 to "busy", 503 to "storage")[status]
        if (status == success) {
            valid(result.opt("ok") == true)
            val exactKeys = when (path) {
                "/v1/login" -> setOf("ok", "token", "expires")
                "/v1/read", "/v1/save" -> setOf("ok", "rev", "displayName", "bio")
                else -> setOf("ok")
            }
            valid(result.keys().asSequence().toSet() == exactKeys)
        } else valid(reason != null && result.opt("ok") == false && result.opt("reason") == reason && result.keys().asSequence().toSet() == setOf("ok", "reason"))
        return result
    }
    private fun decode(bytes: ByteArray): JSONObject {
        val text = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString()
        val out = JSONObject(); val keys = mutableSetOf<String>()
        JsonReader(StringReader(text)).use { r ->
            r.isLenient = false; r.beginObject()
            while (r.hasNext()) {
                val name = r.nextName(); valid(keys.add(name))
                val value: Any = when (r.peek()) {
                    JsonToken.STRING -> r.nextString()
                    JsonToken.BOOLEAN -> r.nextBoolean()
                    JsonToken.NUMBER -> r.nextString().let { n -> valid(n.matches(Regex("0|[1-9][0-9]*"))); n.toLongOrNull() ?: throw ProfileFailure("schema") }
                    else -> throw ProfileFailure("schema")
                }
                out.put(name, value)
            }; r.endObject(); valid(r.peek() == JsonToken.END_DOCUMENT)
        }; return out
    }
}
