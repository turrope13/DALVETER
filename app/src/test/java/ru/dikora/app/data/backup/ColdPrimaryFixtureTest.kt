package ru.dikora.app.data.backup

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.util.Xml
import java.io.File
import java.io.FileOutputStream
import java.lang.management.ManagementFactory
import java.nio.file.Files
import java.nio.file.LinkOption
import java.security.MessageDigest
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser
import ru.dikora.app.data.gear.*
import ru.dikora.app.data.planner.*

/** Separate JVM synthetic primary document fixture, NOT a restoration or device migration. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ColdPrimaryFixtureTest {
    private val item = GearItem("cold-item", "Synthetic bag", GearCategory.CAMPING, GearDirection.UNIVERSAL,
        null, null, null, null, GearCondition.GOOD, null, 2, "Fixture only", "", 1L, 2L)
    private val gearValue = GearSnapshot(listOf(item), listOf(GearKit("cold-kit", "Synthetic kit", listOf(item.id), false)))
    private val plansValue = listOf(PlannerPlan("cold-plan", "Synthetic outing", PlannerTripType.REST, 1000L, 1,
        null, "Synthetic note", "", PlannerStatus.PREPARING, listOf("cold-kit"), emptyList(), emptyList(), 1L, 2L))
    private val modules = linkedMapOf(
        SharedPreferencesGearStorage.PREFERENCES_NAME to Triple("gear.xml", "snapshot_v1", RestorePrimaryReadbackSources.GEAR_PRIMARY_NAME),
        SharedPreferencesPlannerStorage.PREFERENCES_NAME to Triple("planner.xml", "plans_v1", RestorePrimaryReadbackSources.PLANNER_PRIMARY_NAME)
    )

    @Test fun writeOwnedPrimaryDocumentsAndPinColdFixture() {
        val root = fixtureRoot("A")
        assertTrue(root.listFiles()!!.isEmpty())
        val owned = OwnedPreferences()
        val gear = SharedPreferencesGearStorage(owned.context)
        val planner = SharedPreferencesPlannerStorage(owned.context)
        val gearReceipt = gear.update { gearValue } as GearUpdateResult.Updated
        val plannerReceipt = planner.update { plansValue } as PlannerUpdateResult.Updated
        assertEquals(2, owned.edits)
        owned.forbidEdits = true
        val docs = RestorePrimaryReadbackSources(gear, planner).forReadback(gearReceipt, plannerReceipt)
            .associate { it.name to it.open().use { stream -> stream.readBytes().toString(Charsets.UTF_8) } }
        assertEquals(modules.values.map { it.third }.toSet(), docs.keys)
        val entries = modules.map { (name, spec) ->
            val source = owned.file(name)
            assertEquals(docs.getValue(spec.third), diskString(source, spec.second))
            val bytes = boundedBytes(source)
            writeNew(File(root, spec.first), bytes)
            "${spec.first}=${sha(bytes)}"
        }
        val journalRoot = File(root, "journal")
        assertTrue(journalRoot.mkdir())
        // Independent, scripted journal fixture: not an actual application or checkpoint receipt.
        val journal = RestoreOperationJournal(journalRoot)
        val preparing = journal.begin()
        val prepared = journal.transition(preparing, RestoreJournalPhase.PREPARED)
        val applying = journal.transition(prepared, RestoreJournalPhase.APPLYING)
        assertEquals(RestoreStartupDecision.RECOVERY_REQUIRED, RestoreStartupPolicy.inspect(journal).decision)
        val journalFile = journalRoot.listFiles()!!.single()
        val identity = processIdentity()
        val manifest = (listOf("pid=$identity", "operation=${applying.id}", "journal=${sha(boundedBytes(journalFile))}") + entries).joinToString("\n", postfix="\n")
        writeNew(File(root, "fixture.txt"), manifest.toByteArray(Charsets.UTF_8))
        assertEquals(2, owned.edits)
        println("COLD_PRIMARY_A_OK process=$identity docs=2 confirmedWrites=2 diskMatches=true syntheticJournal=true")
    }

    @Test fun freshJvmReadsExactOwnedPrimaryDocumentsWithoutRestoring() {
        val root = fixtureRoot("B")
        assertEquals(setOf("gear.xml", "planner.xml", "fixture.txt", "journal"), root.list()!!.toSet())
        val manifest = boundedBytes(File(root, "fixture.txt")).toString(Charsets.UTF_8)
        val rows = manifest.trimEnd().lines()
        assertEquals(5, rows.size)
        val entries = rows.associate { it.substringBefore('=') to it.substringAfter('=') }
        assertEquals(setOf("pid", "operation", "journal", "gear.xml", "planner.xml"), entries.keys)
        val process = processIdentity()
        assertNotEquals(entries.getValue("pid"), process)
        val journalRoot = File(root, "journal")
        val journalFile = journalRoot.listFiles()!!.single()
        assertEquals(entries.getValue("journal"), sha(boundedBytes(journalFile)))
        val gate = RestoreStartupPolicy.inspect(RestoreOperationJournal(journalRoot))
        assertEquals(UUID.fromString(entries.getValue("operation")), gate.record?.id)
        assertEquals(RestoreJournalPhase.APPLYING, gate.record?.state)
        assertEquals(RestoreStartupDecision.RECOVERY_REQUIRED, gate.decision)
        // Different fresh synthetic namespace. This is explicit TEST FIXTURE setup, not an app
        // writer or bypass of admission. Only after independently inspecting the unrelated pending
        // journal; no live application or normal startup is invoked.
        val owned = OwnedPreferences()
        owned.forbidEdits = true
        for ((name, spec) in modules) {
            val source = File(root, spec.first)
            val bytes = boundedBytes(source)
            assertEquals(entries.getValue(spec.first), sha(bytes))
            assertTrue(diskString(source, spec.second).isNotBlank())
            writeNew(owned.file(name), bytes)
        }
        assertEquals(0, owned.opens)
        val gear = SharedPreferencesGearStorage(owned.context)
        val planner = SharedPreferencesPlannerStorage(owned.context)
        assertEquals(gearValue, (gear.load() as GearLoadResult.Success).snapshot)
        assertEquals(plansValue, (planner.load() as PlannerLoadResult.Success).plans)
        assertEquals(gearValue.kits.single().id, plansValue.single().gearKitIds.single())
        assertEquals(gearValue.items.single().id, gearValue.kits.single().itemIds.single())
        assertEquals(2, owned.opens)
        assertEquals(0, owned.edits)
        for ((name, spec) in modules) {
            assertEquals(entries.getValue(spec.first), sha(boundedBytes(owned.file(name))))
            assertEquals(entries.getValue(spec.first), sha(boundedBytes(File(root, spec.first))))
        }
        assertEquals(manifest, boundedBytes(File(root, "fixture.txt")).toString(Charsets.UTF_8))
        assertEquals(entries.getValue("journal"), sha(boundedBytes(journalFile)))
        println("COLD_PRIMARY_B_OK process=$process sourceProcess=${entries.getValue("pid")} docs=2 exactLink=true edits=0 startup=RECOVERY_REQUIRED noRestore=true")
    }

    private inner class OwnedPreferences {
        private val app = RuntimeEnvironment.getApplication()
        private val sandbox = File(app.applicationInfo.dataDir).canonicalFile
        private val parent = File(sandbox, "shared_prefs").canonicalFile
        private val prefix = "cold_primary_${UUID.randomUUID().toString().replace("-", "")}_"
        var edits = 0
        var opens = 0
        var forbidEdits = false
        init {
            assertEquals(sandbox, parent.parentFile)
            assertTrue(parent.isDirectory || parent.mkdir())
            require(!Files.isSymbolicLink(parent.toPath()))
            for (name in modules.keys) assertFalse(file(name).exists())
        }
        fun file(name: String): File {
            require(name in modules)
            return File(parent, "$prefix$name.xml").also { check(it.canonicalFile == it.absoluteFile) }
        }
        val context = object : ContextWrapper(app) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                check(name in modules && mode == Context.MODE_PRIVATE)
                opens++
                val prefs = app.getSharedPreferences(prefix + name, mode)
                return object : SharedPreferences by prefs {
                    override fun edit(): SharedPreferences.Editor {
                        check(!forbidEdits) { "Unexpected synthetic preference edit" }
                        edits++
                        return prefs.edit()
                    }
                }
            }
        }
    }

    private fun fixtureRoot(phase: String): File {
        require(System.getenv("DALVETER_COLD_PHASE") == phase)
        val temp = File(requireNotNull(System.getenv("RUNNER_TEMP"))).canonicalFile
        val path = File(requireNotNull(System.getenv("DALVETER_COLD_FIXTURE")))
        require(path.canonicalFile == path.absoluteFile && path.parentFile == temp && path.name == "cold-primary-fixture")
        require(Files.isDirectory(path.toPath(), LinkOption.NOFOLLOW_LINKS))
        return path
    }
    private fun processIdentity(): String = ManagementFactory.getRuntimeMXBean().name.substringBefore('@').also { require(it.matches(Regex("[1-9][0-9]{0,9}"))) }
    private fun boundedBytes(file: File): ByteArray {
        require(file.canonicalFile == file.absoluteFile && Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS) && file.length() in 1..131072L)
        return file.readBytes().also { require(it.size in 1..131072) }
    }
    private fun writeNew(file: File, bytes: ByteArray) {
        require(file.canonicalFile == file.absoluteFile && bytes.size in 1..131072)
        check(file.createNewFile())
        FileOutputStream(file).use { it.write(bytes); it.fd.sync() }
        assertArrayEquals(bytes, boundedBytes(file))
    }
    private fun sha(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private fun diskString(file: File, key: String): String {
        var found: String? = null
        boundedBytes(file).inputStream().use { input ->
            val parser = Xml.newPullParser()
            parser.setInput(input, "UTF-8")
            while (true) {
                when (parser.next()) {
                    XmlPullParser.END_DOCUMENT -> break
                    XmlPullParser.DOCDECL -> error("Unexpected XML declaration")
                    XmlPullParser.START_TAG -> when (parser.name) {
                        "map" -> assertEquals(1, parser.depth)
                        "string" -> {
                            assertEquals(2, parser.depth); assertEquals(key, parser.getAttributeValue(null, "name"))
                            assertNull(found); found = parser.nextText()
                        }
                        else -> error("Unexpected synthetic preference tag")
                    }
                }
            }
        }
        return requireNotNull(found)
    }
}
