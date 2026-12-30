package ru.dikora.app.research.profilelab

import java.security.MessageDigest
import java.util.Base64
import org.junit.Assert.*
import org.junit.Test

class ProfileLab8ConsumerTest {
    private val lab = ProfileLab8
    private fun bytes(name: String): ByteArray =
        requireNotNull(javaClass.getResourceAsStream("/profile-lab-c008/$name")).use { it.readBytes() }

    private val fixture by lazy { lab.obj(lab.parse(bytes("golden.json"), 65536)) }
    private val now get() = fixture["now"] as Long
    private val valid get() = (fixture["valid"] as List<*>).map(lab::obj)
    private val invalid get() = (fixture["invalid"] as List<*>).map(lab::obj)
    private fun row(name: String) = valid.single { it["name"] == name }
    private fun request(name: String) = lab.encodeFixture(row(name)["request"])
    private fun response(name: String) = lab.encodeFixture(row(name)["response"])

    private fun refusal(block: () -> Unit) {
        try {
            block()
            fail("malformed fixture accepted")
        } catch (e: ProfileLab8.Rejected) {
            assertEquals("invalid frame", e.message)
            assertNull(e.cause)
        }
    }

    @Test fun exactFrozenFixtureHashes() {
        val pins = mapOf(
            "golden.json" to "e95a171384367f1c6ba7541549117bd396a4741b1b8541774bdf271bdc544bfa",
            "request.schema.json" to "d23ca013dbdcdea4a1cdce786584b84dbb774ac8b26a09d4c52867399bc93c37",
            "response.schema.json" to "eef75593e6034e5893f66a044222c9fff079b4ce4006cd605244771b3c1bfe26"
        )
        for ((name, hash) in pins) {
            val actual = MessageDigest.getInstance("SHA-256").digest(bytes(name)).joinToString("") {
                "%02x".format(it.toInt() and 255)
            }
            assertEquals(name, hash, actual)
        }
    }

    @Test fun acceptsExactSixteenGoldenPairs() {
        assertEquals(16, valid.size)
        assertEquals(16, valid.map { it["name"] }.toSet().size)
        for (r in valid) {
            val q = lab.encodeFixture(r["request"])
            val b = lab.encodeFixture(r["response"])
            assertEquals(r["request"], lab.request(q))
            assertEquals(r["response"], lab.response(b, q, now))
        }
    }

    @Test fun rejectsExactFortyNineGoldenFrames() {
        assertEquals(49, invalid.size)
        assertEquals(49, invalid.map { it["side"] to it["name"] }.toSet().size)
        for (r in invalid) {
            val q = request(r["base"] as String)
            val bad = Base64.getDecoder().decode(r["bytes64"] as String)
            when (r["side"]) {
                "request" -> refusal { lab.request(bad) }
                "response" -> refusal { lab.response(bad, q, now) }
                else -> fail("unknown fixture side")
            }
        }
    }

    @Test fun sixIndependentLexicalRejectionsOnSave() {
        val raw = request("save").toString(Charsets.UTF_8)
        // Explicitly build a rev=0 frame rather than assume the donor sample revision.
        val q = lab.request(raw.toByteArray(Charsets.UTF_8))
        val fixed = lab.encodeFixture(q + ("body" to (lab.obj(q["body"]) + ("rev" to 0L))))
            .toString(Charsets.UTF_8)
        assertTrue(fixed.contains("\"rev\":0"))
        val bad = listOf(
            fixed.replace("\"rev\":0", "\"rev\":0.0").toByteArray(),
            fixed.replace("\"rev\":0", "\"rev\":0e0").toByteArray(),
            fixed.replace("\"rev\":0", "\"rev\":false").toByteArray(),
            fixed.replace("\"rev\":0", "\"rev\":0,\"r\\u0065v\":0").toByteArray(),
            (fixed + "{}").toByteArray(),
            byteArrayOf(0xef.toByte(), 0xbb.toByte(), 0xbf.toByte()) + fixed.toByteArray()
        )
        assertEquals(6, bad.size)
        bad.forEach { refusal { lab.request(it) } }
        assertEquals(0L, lab.obj(lab.request(fixed.toByteArray())["body"])["rev"])
    }

    @Test fun frameBoundsUnicodeAndGenericInvalid() {
        val q = request("request")
        val b = response("request")
        fun padded(raw: ByteArray, size: Int) = raw + ByteArray(size - raw.size) { 32 }
        assertEquals(lab.request(q), lab.request(padded(q,8192)))
        assertEquals(lab.response(b,q,now), lab.response(padded(b,8192),q,now))
        refusal { lab.request(padded(q,8193)) }
        refusal { lab.response(padded(b,8193),q,now) }
        val nested = ("[".repeat(1500) + "]".repeat(1500)).toByteArray()
        refusal { lab.request(nested) }
        refusal { lab.response(nested,q,now) }
        refusal { lab.request("{\"version\":\"\\ud800\"}".toByteArray()) }
        refusal { lab.response("{\"version\":\"\\ud800\"}".toByteArray(),q,now) }
        assertEquals(fixture["rejection"], lab.response(lab.encodeFixture(fixture["rejection"]),q,now))
    }

    @Test fun responseFirstReplayDeniedAreConsumerOnly() {
        val expected = mapOf(
            "request" to "accepted", "request_repeat" to "accepted", "confirm" to "accepted",
            "wrong_code" to "denied", "login" to "ok", "login_repeat" to "unknown",
            "read" to "ok", "save" to "ok", "save_repeat" to "already_applied",
            "save_conflict" to "conflict", "save_pending" to "pending", "logout" to "ok",
            "busy" to "busy", "unavailable" to "unavailable", "bad_backend" to "protocol_error",
            "bad_request" to "invalid"
        )
        for ((name, status) in expected) {
            val r = lab.response(response(name), request(name), now)
            assertEquals(status, r["status"])
            val d = lab.obj(r["data"])
            if (status != "ok" || name == "logout") assertTrue(d.isEmpty())
        }
        for ((first, repeat) in listOf("request" to "request_repeat", "login" to "login_repeat", "save" to "save_repeat")) {
            assertEquals(lab.request(request(first)), lab.request(request(repeat)))
        }
        val denied = lab.response(response("wrong_code"), request("wrong_code"), now)
        assertEquals(denied, lab.response(response("wrong_code"), request("wrong_code"), now))
        assertTrue(lab.obj(denied["data"]).isEmpty())
    }
}
