package ru.dikora.app.data.backup

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.util.Xml
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.util.UUID
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser
import ru.dikora.app.data.gear.*
import ru.dikora.app.data.planner.*

/** Synthetic descriptor decision contract ONLY. No descriptor authority, writer or restore. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PrimaryPilotTargetDescriptorSessionTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun validOwnedTargetAndPinnedPairShouldPinAndReopenBeforePrepared() {
        Fixture().use { f ->
            val preparing = f.begin()
            f.pinActualReferences(preparing)
            f.assertActualEvidence(preparing)
            val observed = f.session.pinBeforePrepared(preparing.id)
            println("PRIMARY_DESCRIPTOR_VALID_OBSERVED $observed actualExclusive=true phase=PREPARING pinnedPair=true ownedXml=true syntheticOnly=true noMutation=true")
            assertEquals(PrimaryPilotTargetDescriptorSession.Decision.PINNED, observed)
            // Only later GREEN may reach these assertions. No valid descriptor is fabricated by the fixture.
            val descriptor = File(f.descriptorRoot, "${preparing.id}.primary-target-v1")
            assertEquals(setOf(descriptor.name), f.descriptorRoot.list()!!.toSet())
            assertTrue(Files.isRegularFile(descriptor.toPath(), LinkOption.NOFOLLOW_LINKS) && descriptor.length() in 1..16384L)
            val pinned = descriptor.readBytes()
            assertEquals(PrimaryPilotTargetDescriptorSession.Decision.EXACT_REOPEN, f.session.inspectPinned(preparing.id))
            val prepared = f.journal.transitionForRecovery(preparing, RestoreJournalPhase.PREPARED)
            assertEquals(prepared, f.journal.readForRecovery())
            f.session.close()
            requireNotNull(f.inspect(preparing.id, f.baseline.target)).use {
                assertEquals(PrimaryPilotTargetDescriptorSession.Decision.EXACT_REOPEN, it.inspectPinned(preparing.id))
                assertEquals(PrimaryPilotTargetDescriptorSession.Decision.DENIED, it.pinBeforePrepared(preparing.id))
                assertArrayEquals(pinned, descriptor.readBytes())
            }
            // Candidate has its own genuine different synthetic owner/namespace; not a fake descriptor.
            requireNotNull(f.inspect(preparing.id, f.candidate.target)).use {
                assertEquals(PrimaryPilotTargetDescriptorSession.Decision.DENIED, it.inspectPinned(preparing.id))
                assertArrayEquals(pinned, descriptor.readBytes())
            }
            assertEquals(prepared, f.journal.readForRecovery())
        }
    }

    @Test fun missingOrWrongPinnedReferenceAndOperationRemainDenied() {
        Fixture().use { f ->
            val preparing = f.begin()
            assertEquals(PrimaryPilotTargetDescriptorSession.Decision.DENIED, f.session.pinBeforePrepared(preparing.id))
            f.pinActualReferences(preparing)
            f.assertActualEvidence(preparing)
            assertEquals(PrimaryPilotTargetDescriptorSession.Decision.DENIED, f.session.pinBeforePrepared(UUID.randomUUID()))
            assertTrue(f.descriptorRoot.listFiles()!!.isEmpty())
        }
    }

    @Test fun wrongTargetNamespaceRootOrOwnerAndExistingPreparedStateRemainDenied() {
        Fixture().use { f ->
            f.session.close()
            assertNull(f.open(f.baseline.target.copy(ownerId = UUID.randomUUID())))
            assertNull(f.open(f.baseline.target.copy(ownerRoot = checkedRestoreRoot(folder.newFolder()))))
            assertNull(f.open(f.baseline.target.copy(preferencesRoot = checkedRestoreRoot(folder.newFolder()))))
            f.session = requireNotNull(f.open(f.baseline.target))
            val preparing = f.begin()
            f.pinActualReferences(preparing)
            f.assertActualEvidence(preparing)
            val prepared = f.journal.transitionForRecovery(preparing, RestoreJournalPhase.PREPARED)
            assertEquals(PrimaryPilotTargetDescriptorSession.Decision.DENIED, f.session.pinBeforePrepared(preparing.id))
            f.session.close()
            assertNull(f.open(f.baseline.target))
            assertEquals(prepared, f.journal.readForRecovery())
            assertTrue(f.descriptorRoot.listFiles()!!.isEmpty())
        }
    }

    @Test fun partialPendingAndConflictingDescriptorAreNeverPromotedOrRewritten() {
        Fixture().use { f ->
            val preparing = f.begin()
            f.pinActualReferences(preparing)
            f.assertActualEvidence(preparing)
            val base = File(f.descriptorRoot, "${preparing.id}.primary-target-v1")
            val pending = File(f.descriptorRoot, "${base.name}.pending")
            val backup = File(f.descriptorRoot, "${base.name}.bak")
            // Owned malformed test records, not a forged valid descriptor or receipt.
            val states = listOf(base to byteArrayOf(1, 2), pending to byteArrayOf(3, 4), backup to byteArrayOf(5, 6))
            for ((file, bytes) in states) {
                assertTrue(file.createNewFile()); file.writeBytes(bytes)
                assertEquals(PrimaryPilotTargetDescriptorSession.Decision.DENIED, f.session.inspectPinned(preparing.id))
                assertEquals(PrimaryPilotTargetDescriptorSession.Decision.DENIED, f.session.pinBeforePrepared(preparing.id))
                for ((existing, expected) in states.filter { it.first.exists() }) assertArrayEquals(expected, existing.readBytes())
            }
            assertEquals(states.map { it.first.name }.toSet(), f.descriptorRoot.list()!!.toSet())
            assertEquals(preparing, f.journal.readForRecovery())
        }
    }

    @Test fun closedOrCompetingExclusiveCannotPinAndOrdinaryWriterStillRejected() {
        Fixture().use { f ->
            val preparing = f.begin()
            f.pinActualReferences(preparing)
            f.assertActualEvidence(preparing)
            assertNull(f.open(f.baseline.target))
            assertNull(LocalRestoreWriteBarrier.instance.tryExclusive())
            assertTrue(f.baseline.gear.update { throw AssertionError("ordinary GEAR transform ran") } is GearUpdateResult.Rejected)
            assertTrue(f.baseline.planner.update { throw AssertionError("ordinary PLANNER transform ran") } is PlannerUpdateResult.Rejected)
            f.session.close()
            assertFalse(f.session.isHeld())
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use { successor ->
                assertTrue(successor.isHeld())
                assertEquals(PrimaryPilotTargetDescriptorSession.Decision.DENIED, f.session.pinBeforePrepared(preparing.id))
                assertEquals(PrimaryPilotTargetDescriptorSession.Decision.DENIED, f.session.inspectPinned(preparing.id))
            }
            assertTrue(f.descriptorRoot.listFiles()!!.isEmpty())
        }
    }

    @Test fun genuinePinnedDescriptorCannotBeRepinnedOrPromotedAfterTamper() {
        Fixture().use { f ->
            val preparing = f.begin()
            f.pinActualReferences(preparing)
            f.assertActualEvidence(preparing)
            assertEquals(PrimaryPilotTargetDescriptorSession.Decision.PINNED, f.session.pinBeforePrepared(preparing.id))
            val file = File(f.descriptorRoot, "${preparing.id}.primary-target-v1")
            val pinned = file.readBytes()
            assertEquals(PrimaryPilotTargetDescriptorSession.Decision.DENIED, f.session.pinBeforePrepared(preparing.id))
            assertArrayEquals(pinned, file.readBytes())
            assertEquals(PrimaryPilotTargetDescriptorSession.Decision.EXACT_REOPEN, f.session.inspectPinned(preparing.id))
            val prepared = f.journal.transitionForRecovery(preparing, RestoreJournalPhase.PREPARED)
            f.session.close()
            // Deliberate corruption of ONLY a genuine test-owned descriptor, no live primary edits.
            val damaged = pinned.copyOf().also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
            file.writeBytes(damaged)
            requireNotNull(f.inspect(preparing.id, f.baseline.target)).use {
                assertEquals(PrimaryPilotTargetDescriptorSession.Decision.DENIED, it.inspectPinned(preparing.id))
                assertArrayEquals(damaged, file.readBytes())
            }
            assertEquals(prepared, f.journal.readForRecovery())
        }
    }

    private inner class Fixture : AutoCloseable {
        val journal = RestoreOperationJournal(folder.newFolder())
        val snapshots = RestoreSnapshotStore(folder.newFolder(), 65536L)
        val refs = RestoreSnapshotReferenceStore(folder.newFolder())
        val descriptorRoot = folder.newFolder()
        val baseline = OwnedPrimary("baseline", folder.newFolder())
        val candidate = OwnedPrimary("candidate", folder.newFolder())
        var session = requireNotNull(open(baseline.target))

        fun open(target: PrimaryPilotTargetDescriptorSession.OwnedTarget) = PrimaryPilotTargetDescriptorSession.openForPreparation(
            journal, snapshots, refs, checkedRestoreRoot(descriptorRoot), target)
        fun inspect(id: UUID, target: PrimaryPilotTargetDescriptorSession.OwnedTarget) = PrimaryPilotTargetDescriptorSession.openForInspection(
            journal, snapshots, refs, checkedRestoreRoot(descriptorRoot), target, id)

        fun begin(): RestoreOperationJournal.Record {
            check(session.isHeld())
            return journal.begin().also { check(it.state == RestoreJournalPhase.PREPARING) }
        }
        fun pinActualReferences(record: RestoreOperationJournal.Record) {
            fun guard() = check(session.isHeld() && journal.readForRecovery() == record)
            guard()
            val before = snapshots.create(record.id, RestoreSnapshotKind.BASELINE, baseline.sources(), ::guard)
            val after = snapshots.create(record.id, RestoreSnapshotKind.CANDIDATE, candidate.sources(), ::guard)
            refs.persist(RestoreSnapshotReferences(before, after), snapshots, ::guard)
            guard()
        }
        fun assertActualEvidence(record: RestoreOperationJournal.Record) {
            assertTrue(session.isHeld())
            assertEquals(RestoreJournalPhase.PREPARING, record.state)
            assertEquals(record, journal.readForRecovery())
            val pair = refs.read(record.id)
            assertEquals(record.id, pair.operationId)
            assertTrue(snapshots.verify(pair.baseline).verified && snapshots.verify(pair.candidate).verified)
            baseline.assertUnchanged(); candidate.assertUnchanged()
        }
        override fun close() {
            session.close()
            baseline.assertUnchanged(); candidate.assertUnchanged()
        }
    }

    private class OwnedPrimary(label: String, ownerRoot: File) {
        private val app = RuntimeEnvironment.getApplication()
        private val preferenceRoot = File(app.applicationInfo.dataDir, "shared_prefs").canonicalFile
        private val ownerId = UUID.randomUUID()
        val target: PrimaryPilotTargetDescriptorSession.OwnedTarget
        var edits = 0
        private val initialGearXml: ByteArray
        private val initialPlannerXml: ByteArray
        private val context: Context
        val gear: SharedPreferencesGearStorage
        val planner: SharedPreferencesPlannerStorage
        val gearReceipt: GearUpdateResult.Updated
        val plannerReceipt: PlannerUpdateResult.Updated
        init {
            check(preferenceRoot.parentFile == File(app.applicationInfo.dataDir).canonicalFile)
            check(preferenceRoot.isDirectory || preferenceRoot.mkdir())
            target = PrimaryPilotTargetDescriptorSession.OwnedTarget(ownerId, checkedRestoreRoot(ownerRoot), checkedRestoreRoot(preferenceRoot))
            val marker = File(ownerRoot, "primary-target-owner-v1")
            check(marker.createNewFile()); marker.writeBytes(target.ownerMarkerBytes())
            check(!gearFile().exists() && !plannerFile().exists())
            context = object : ContextWrapper(app) {
                override fun getApplicationContext(): Context = this
                override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                    check(name in setOf(SharedPreferencesGearStorage.PREFERENCES_NAME, SharedPreferencesPlannerStorage.PREFERENCES_NAME))
                    val prefs = app.getSharedPreferences(target.prefix + name, mode)
                    return object : SharedPreferences by prefs {
                        override fun edit(): SharedPreferences.Editor { edits++; return prefs.edit() }
                    }
                }
            }
            gear = SharedPreferencesGearStorage(context); planner = SharedPreferencesPlannerStorage(context)
            val item = GearItem("descriptor-item", "Synthetic $label", GearCategory.CAMPING, GearDirection.UNIVERSAL,
                null, null, null, null, GearCondition.GOOD, null, 1, "", "", 1L, 2L)
            gearReceipt = gear.update { GearSnapshot(listOf(item), listOf(GearKit("descriptor-kit", "Synthetic kit", listOf(item.id), false))) } as GearUpdateResult.Updated
            val plan = PlannerPlan("descriptor-plan", "Synthetic $label", PlannerTripType.REST, 1000L, 1, null, "", "",
                PlannerStatus.PREPARING, listOf("descriptor-kit"), emptyList(), emptyList(), 1L, 2L)
            plannerReceipt = planner.update { listOf(plan) } as PlannerUpdateResult.Updated
            check(edits == 2)
            initialGearXml = readOwned(gearFile()); initialPlannerXml = readOwned(plannerFile())
            assertUnchanged()
        }
        fun sources() = RestorePrimaryReadbackSources(gear, planner).forReadback(gearReceipt, plannerReceipt)
        private fun gearFile() = File(preferenceRoot, target.gearFile)
        private fun plannerFile() = File(preferenceRoot, target.plannerFile)
        private fun readOwned(file: File): ByteArray {
            check(file.canonicalFile == file.absoluteFile && file.parentFile == preferenceRoot &&
                Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS) && file.length() in 1..131072L)
            return file.readBytes().also { check(it.size in 1..131072) }
        }
        fun assertUnchanged() {
            assertEquals(2, edits)
            assertArrayEquals(initialGearXml, readOwned(gearFile()))
            assertArrayEquals(initialPlannerXml, readOwned(plannerFile()))
            val docs = sources().associate { it.name to it.open().use { stream -> stream.readBytes().toString(Charsets.UTF_8) } }
            assertEquals(docs.getValue(RestorePrimaryReadbackSources.GEAR_PRIMARY_NAME), diskString(initialGearXml, "snapshot_v1"))
            assertEquals(docs.getValue(RestorePrimaryReadbackSources.PLANNER_PRIMARY_NAME), diskString(initialPlannerXml, "plans_v1"))
        }
        private fun diskString(bytes: ByteArray, key: String): String {
            var value: String? = null
            bytes.inputStream().use { input ->
                val parser = Xml.newPullParser(); parser.setInput(input, "UTF-8")
                while (true) when (parser.next()) {
                    XmlPullParser.END_DOCUMENT -> break
                    XmlPullParser.DOCDECL -> error("Unexpected XML doctype")
                    XmlPullParser.START_TAG -> when (parser.name) {
                        "map" -> assertEquals(1, parser.depth)
                        "string" -> {
                            assertEquals(2, parser.depth); assertEquals(key, parser.getAttributeValue(null, "name"))
                            assertNull(value); value = parser.nextText()
                        }
                        else -> error("Unexpected synthetic preference tag")
                    }
                }
            }
            return requireNotNull(value)
        }
    }
}
