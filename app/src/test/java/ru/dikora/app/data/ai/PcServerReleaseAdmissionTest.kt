package ru.dikora.app.data.ai

import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import org.junit.Assert.*
import org.junit.Test

class PcServerReleaseAdmissionTest {
    private fun pair(): KeyPair = KeyPairGenerator.getInstance("EC").apply {
        initialize(ECGenParameterSpec("secp256r1"))
    }.generateKeyPair()
    private fun key(p: KeyPair) = Base64.getEncoder().encodeToString(p.public.encoded)
    private val owner = pair()
    private val server = pair()
    private val trust = PcReleaseTrust(7, key(owner))
    private fun envelope(revision: Long = 7, start: Long = 100, end: Long = 200,
        directory: String = "https://directory.example/route", authority: String = "directory.example",
        suffix: String = "gateway.example", serverKey: String = key(server), signer: KeyPair = owner): PcReleaseEnvelope {
        val canonical = "DALVETER-PC-RELEASE/v1|ru.dikora.app|$revision|$start|$end|$directory|$authority|$suffix|$serverKey"
        val signed = Signature.getInstance("SHA256withECDSA").run {
            initSign(signer.private); update(canonical.toByteArray(Charsets.UTF_8)); sign()
        }
        return PcReleaseEnvelope(revision,start,end,directory,authority,suffix,serverKey,Base64.getEncoder().encodeToString(signed))
    }
    private fun admit(e: PcReleaseEnvelope?, t: PcReleaseTrust? = trust, now: Long = 150,
        id: String = "ru.dikora.app", debug: Boolean = false) = approvedPcServerReleaseConfig(id,debug,t,e,now)

    @Test fun independentlyPinnedOwnerAndExactReleasePackageRequired() {
        val e = envelope(); val c = requireNotNull(admit(e))
        assertEquals(e.directory,c.directory); assertEquals(e.authority,c.directoryAuthority)
        assertEquals(e.suffix,c.allowedRouteSuffix); assertEquals(e.serverPublicKey,c.serverPublicKey)
        assertNull(admit(null)); assertNull(admit(e,null)); assertNull(admit(e,debug=true))
        assertNull(admit(e,id="ru.dikora.app.acceptancepilot"))
        assertNull(admit(e,id="ru.dikora.app.extra"))
        assertNull(admit(e,PcReleaseTrust(7,key(pair()))))
        assertNull(createPcServerPilotTransport("ru.dikora.app",false))
    }
    @Test fun versionValidityAndRollbackRejected() {
        assertNull(admit(envelope(revision=6))); assertNull(admit(envelope(revision=8)))
        val e = envelope(); assertNull(admit(e,now=99)); assertNull(admit(e,now=200))
        assertNotNull(admit(e,now=100)); assertNotNull(admit(e,now=199))
        assertNull(admit(envelope(end=7_776_101L)))
        assertNull(admit(e,PcReleaseTrust(0,key(owner))))
    }
    @Test fun signedUnsafeRouteAndWrongSignatureStillRejected() {
        for (u in listOf("http://directory.example/path","https://wrong.example/path",
            "https://x@directory.example/path","https://directory.example:443/path",
            "https://directory.example/path#fragment","https://directory.example/path?token=synthetic",
            "https://directory.example")) assertNull(admit(envelope(directory=u)))
        assertNull(admit(envelope(suffix=".gateway.example")))
        assertNull(admit(envelope(serverKey="bad")))
        assertNull(admit(envelope(serverKey=key(owner))))
        assertNull(admit(envelope(signer=server)))
        val e = envelope()
        assertNull(admit(PcReleaseEnvelope(e.revision,e.notBefore,e.expires,e.directory,e.authority,
            "altered.example",e.serverPublicKey,e.proof)))
        assertFalse(e.toString().contains(e.directory))
        assertFalse(trust.toString().contains(trust.ownerPublicKey))
    }
    @Test fun noWiringOrOwnerPinIsImplicit() {
        assertNull(admit(envelope(),null))
        assertNull(admit(envelope(),PcReleaseTrust(7,"")))
        assertNull(createPcServerPilotTransport("ru.dikora.app",false))
        assertNull(createPcServerPilotTransport("ru.dikora.app",true))
    }

    @Test fun canonicalPathDnsKeyAndProofBoundaries() {
        for (u in listOf("https://directory.example/a/../route",
            "https://directory.example/./route",
            "https://directory.example/route%2Fchild",
            "https://directory.example/%2e%2e/route",
            "https://directory.example/" + "a".repeat(2048))) assertNull(admit(envelope(directory=u)))
        assertNull(admit(envelope(suffix="a".repeat(64)+".example")))
        assertNull(admit(envelope(suffix=listOf("a".repeat(63), "b".repeat(63), "c".repeat(63), "d".repeat(63)).joinToString("."))))
        assertNull(admit(envelope(suffix="gateway.123")))
        assertNull(admit(envelope(serverKey=key(server)+"\n")))
        val p384 = KeyPairGenerator.getInstance("EC").apply {
            initialize(ECGenParameterSpec("secp384r1"))
        }.generateKeyPair()
        assertNull(admit(envelope(serverKey=key(p384))))
        val e = envelope()
        assertNull(admit(PcReleaseEnvelope(e.revision,e.notBefore,e.expires,e.directory,e.authority,
            e.suffix,e.serverPublicKey,e.proof+"\n")))
    }

    @Test fun ttlExactBoundaryAndOverflowSafe() {
        val max = 7_776_000L
        val start = Long.MAX_VALUE - max
        val e = envelope(start=start,end=Long.MAX_VALUE)
        assertNotNull(admit(e,now=start))
        assertNotNull(admit(e,now=Long.MAX_VALUE-1))
        assertNull(admit(e,now=Long.MAX_VALUE))
        assertNull(admit(envelope(start=start-1,end=Long.MAX_VALUE),now=start))
        assertNull(admit(envelope(start=Long.MIN_VALUE,end=Long.MAX_VALUE),now=150))
    }
}
