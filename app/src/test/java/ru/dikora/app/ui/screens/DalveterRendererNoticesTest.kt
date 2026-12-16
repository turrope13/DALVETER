package ru.dikora.app.ui.screens

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DalveterRendererNoticesTest {
    private val assets get() = ApplicationProvider.getApplicationContext<Context>().assets

    @Test
    fun licensedRendererTextsKeepExactUpstreamBytesAndPreserveExistingFiles() {
        val expected = mapOf(
            "mapsforge_0_25_0_gpl.txt" to "94a9ed024d3859793618152ea559a168bbcbb5e2",
            "mapsforge_0_25_0_lgpl.txt" to "65c5ca88a67c30becee01c5a8816d964b03862f9",
            "androidsvg_1_4_apache.txt" to "2f6599bc6145a483121ce9d8f27731785dbd1ddd"
        )
        val previous = setOf(
            "inter-ofl.txt", "llama-cpp-b4445-mit.txt", "manrope-ofl.txt",
            "material_icons_0_14_15.txt", "material_icons_0_14_15_attribution.txt",
            "meteocons_2_0_0.txt", "open-location-code-apache-2.0.txt",
            "open-location-code-notice.txt", "phosphor_icons_2_1_1.txt", "sol-mit.txt",
            "tabler_icons_3_34_1.txt"
        )
        val names = assets.list("licenses").orEmpty().toSet()
        assertTrue("Existing local license files disappeared", names.containsAll(previous))
        expected.forEach { (name, expectedHash) ->
            assertTrue("Missing exact renderer license asset: $name", name in names)
            val bytes = assets.open("licenses/$name").use { it.readBytes() }
            val git = MessageDigest.getInstance("SHA-1")
            git.update("blob ${bytes.size}\u0000".encodeToByteArray())
            val actualHash = git.digest(bytes).joinToString("") { "%02x".format(it) }
            assertEquals(name, expectedHash, actualHash)
        }
    }

    @Test
    fun noticeIndexDistinguishesRuntimeVersionsAndUpstreamReleaseIdentities() {
        val path = "map_renderer_licenses_notice.txt"
        assertTrue("Missing renderer licensing index", path in assets.list("licenses").orEmpty())
        val notice = assets.open("licenses/$path").bufferedReader().use { it.readText() }
        listOf(
            "org.mapsforge:mapsforge-themes:0.25.0", "com.caverock:androidsvg:1.4",
            "4f81014aa238797c5c0999234da1b462bcf75b7c",
            "9490d751d91033051efc6a4a9835ceff6082e9ff", "Paul LeBeau",
            "mapsforge_0_25_0_gpl.txt", "mapsforge_0_25_0_lgpl.txt", "androidsvg_1_4_apache.txt"
        ).forEach { assertTrue("Missing notice identity: $it", it in notice) }
    }
}
