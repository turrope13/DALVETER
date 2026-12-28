package ru.dikora.app.data.ai

import java.net.URI
import java.security.MessageDigest
import java.util.Base64
import org.junit.Assert.*
import org.junit.Test

/** Only verifies pinned public configuration and lazy graph factory; no live endpoint. */
class PcServerPilotConfigTest {
    @Test fun ordinaryAndReleasePackagesRemainDisconnected() {
        for (id in listOf("ru.dikora.app","ru.dikora.app.weatherpilot","ru.dikora.app.acceptancepilot.extra")) {
            assertNull(approvedPcServerPilotConfig(id,true))
            assertNull(createPcServerPilotTransport(id,true))
        }
        assertNull(approvedPcServerPilotConfig("ru.dikora.app.acceptancepilot",false))
        assertNull(createPcServerPilotTransport("ru.dikora.app.acceptancepilot",false))
    }

    @Test fun acceptancePilotPinsPublicDirectoryAndExactP256Key() {
        val config=requireNotNull(approvedPcServerPilotConfig("ru.dikora.app.acceptancepilot",true))
        val directory=URI(config.directory)
        assertEquals("https",directory.scheme)
        assertEquals(config.directoryAuthority,directory.host)
        assertNull(directory.rawUserInfo)
        assertEquals(-1,directory.port)
        assertNull(directory.rawFragment)
        assertEquals("app.lhr.life",config.allowedRouteSuffix)
        val der=Base64.getDecoder().decode(config.serverPublicKey)
        val digest=MessageDigest.getInstance("SHA-256").digest(der).joinToString(""){"%02x".format(it.toInt() and 255)}
        assertEquals("3ca3572ab038ee2bb331ebbdc2d32a98da1ced84d1a36935eef4daa2732a952b",digest)
        assertNotNull(PcV2Codec.publicKey(config.serverPublicKey))
        assertFalse(config.toString().contains(config.directory))
    }

    @Test fun acceptancePilotFactoryIsLazyAndHasNoMandatoryLocalModel() {
        val transport=createPcServerPilotTransport("ru.dikora.app.acceptancepilot",true)
        assertTrue(transport is AiPcHttpsTransport)
    }
}
