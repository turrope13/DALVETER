package ru.dikora.app.data.ai

import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import org.junit.Assert.*
import org.junit.Test

class PcReleaseRequestGateTest {
    private fun pair(): KeyPair = KeyPairGenerator.getInstance("EC").apply {
        initialize(ECGenParameterSpec("secp256r1"))
    }.generateKeyPair()
    private fun key(p: KeyPair) = Base64.getEncoder().encodeToString(p.public.encoded)
    private val owner = pair()
    private val server = pair()
    private val directory = "https://directory.example/route"
    private var time = 150L
    private fun policy(revision: Long = 7, signer: KeyPair = owner, epoch: Long = 1,
        allowed: Boolean = true, start: Long = 100, end: Long = 200): PcReleaseRequestPolicy {
        val canonical = "DALVETER-PC-RELEASE/v1|ru.dikora.app|$revision|$start|$end|$directory|directory.example|gateway.example|${key(server)}"
        val proof = Signature.getInstance("SHA256withECDSA").run {
            initSign(signer.private); update(canonical.toByteArray(Charsets.UTF_8)); sign()
        }
        return PcReleaseRequestPolicy(PcReleaseTrust(revision,key(signer)),
            PcReleaseEnvelope(revision,start,end,directory,"directory.example","gateway.example",key(server),Base64.getEncoder().encodeToString(proof)),allowed,epoch)
    }
    private var live: PcReleaseRequestPolicy? = policy()
    private fun gate(id: String = "ru.dikora.app", debug: Boolean = false) = PcReleaseRequestGate(id,debug,{ live },{ time })
    private fun lease(g: PcReleaseRequestGate = gate()): PcReleaseRequestLease {
        val obtained = g.begin()
        assertNotNull("expected current independently signed policy", obtained)
        return obtained!!
    }

    @Test fun currentRouteAndCommitAreSingleUseWithMultipleNetworkChecks() {
        val l = lease()
        assertFalse(l.beforeNetwork())
        assertFalse(l.beforeCommit())
        val route = l.routeForRequest()
        assertNotNull(route); assertEquals(directory,route!!.directory)
        assertNull(l.routeForRequest())
        assertTrue(l.beforeNetwork()); assertTrue(l.beforeNetwork())
        assertTrue(l.beforeCommit())
        assertFalse(l.beforeNetwork()); assertFalse(l.beforeCommit()); assertNull(l.routeForRequest())
    }
    @Test fun expiryAndClockRollbackBlockFurtherNetworkAndCommit() {
        val l = lease(); assertNotNull(l.routeForRequest()); assertTrue(l.beforeNetwork())
        time = 200; assertFalse(l.beforeNetwork()); assertFalse(l.beforeCommit())
        time = 150; assertFalse(l.beforeCommit())
        val next = lease(); assertNotNull(next.routeForRequest()); assertTrue(next.beforeNetwork())
        time = 149; assertFalse(next.beforeNetwork()); assertFalse(next.beforeCommit())
    }
    @Test fun consentEpochChangeAndRegrantCannotResurrectOldLease() {
        val old = live!!; val l = lease(); assertNotNull(l.routeForRequest()); assertTrue(l.beforeNetwork())
        live = PcReleaseRequestPolicy(old.trust,old.envelope,false,2)
        assertFalse(l.beforeNetwork())
        live = PcReleaseRequestPolicy(old.trust,old.envelope,true,3)
        assertFalse(l.beforeCommit())
        val fresh = lease(); assertNotNull(fresh.routeForRequest()); assertTrue(fresh.beforeNetwork()); assertTrue(fresh.beforeCommit())
        val epochOnly = lease(); assertNotNull(epochOnly.routeForRequest()); assertTrue(epochOnly.beforeNetwork())
        live = PcReleaseRequestPolicy(old.trust,old.envelope,true,4)
        assertFalse(epochOnly.beforeCommit())
    }
    @Test fun ownerRevisionReplacementAndNewEnvelopeRequireNewLease() {
        val original = live; val g = gate(); val l = lease(g); assertNotNull(l.routeForRequest()); assertTrue(l.beforeNetwork())
        live = policy(revision=8,signer=pair())
        assertFalse(l.beforeCommit())
        val fresh = lease(g); assertNotNull(fresh.routeForRequest()); assertTrue(fresh.beforeNetwork()); assertTrue(fresh.beforeCommit())
        live = original; val newEnvelope = lease(g); assertNotNull(newEnvelope.routeForRequest()); assertTrue(newEnvelope.beforeNetwork())
        live = policy(end=201); assertFalse(newEnvelope.beforeNetwork()); assertFalse(newEnvelope.beforeCommit())
    }
    @Test fun initialDenialsRemainFailClosed() {
        assertNull(gate(debug=true).begin()); assertNull(gate(id="ru.dikora.app.acceptancepilot").begin())
        val old = live!!; live = null; assertNull(gate().begin())
        live = PcReleaseRequestPolicy(old.trust,old.envelope,false,2); assertNull(gate().begin())
        live = PcReleaseRequestPolicy(old.trust,old.envelope,true,-1); assertNull(gate().begin())
        live = old; time = 200; assertNull(gate().begin())
    }
}
