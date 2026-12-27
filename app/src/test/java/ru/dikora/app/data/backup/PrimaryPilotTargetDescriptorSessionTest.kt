package ru.dikora.app.data.backup

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.util.Xml
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.security.MessageDigest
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

    @Test fun exactPinnedPrimaryDocumentsShouldBeReadableByRoleAndModule() {
        Fixture().use { f ->
            val preparing = f.prepareGenuineDescriptor()
            val expected = f.stagedExpectations(preparing.id)
            assertEquals(4, expected.size)
            val first = expected.first()
            val observed = f.session.readStagedPrimary(first.first)
            val decision = if (observed is PrimaryPilotTargetDescriptorSession.StagedReadResult.Verified) "VERIFIED" else "UNAVAILABLE"
            println("PRIMARY_STAGED_VALID_OBSERVED $decision actualExclusive=true phase=PREPARING descriptorPinned=true pinnedPair=true ownedXml=true syntheticOnly=true noMutation=true")
            // Sole intended B0b behavioral RED. All genuine descriptor prerequisites already passed.
            assertTrue("Verified staged primary document must be available", observed is PrimaryPilotTargetDescriptorSession.StagedReadResult.Verified)
            assertStaged(first, observed)
            for (entry in expected.drop(1)) assertStaged(entry, f.session.readStagedPrimary(entry.first))
            val prepared = f.journal.transitionForRecovery(preparing, RestoreJournalPhase.PREPARED)
            f.session.close()
            requireNotNull(f.inspect(preparing.id, f.baseline.target)).use { reopened ->
                assertEquals(PrimaryPilotTargetDescriptorSession.Decision.EXACT_REOPEN, reopened.inspectPinned(preparing.id))
                for (entry in expected) assertStaged(entry, reopened.readStagedPrimary(entry.first))
            }
            assertEquals(prepared, f.journal.readForRecovery())
        }
    }

    @Test fun wrongOperationRoleModuleReferenceOrEntryHashNeverPublishesDocument() {
        Fixture().use { f ->
            val preparing = f.prepareGenuineDescriptor()
            val expected = f.stagedExpectations(preparing.id)
            val request = expected.first().first
            val otherReference = f.refs.read(preparing.id).candidate
            val wrongRequests = listOf(
                request.copy(operationId = UUID.randomUUID()),
                request.copy(role = RestoreCheckpointRole.CANDIDATE),
                request.copy(module = PrimaryPilotTargetDescriptorSession.PrimaryModule.PLANNER),
                request.copy(selectedReference = otherReference),
                request.copy(expectedEntrySha256 = "0".repeat(64)),
                request.copy(expectedEntryLength = request.expectedEntryLength + 1),
            )
            for (bad in wrongRequests) assertEquals(PrimaryPilotTargetDescriptorSession.StagedReadResult.Unavailable, f.session.readStagedPrimary(bad))
            assertEquals(PrimaryPilotTargetDescriptorSession.Decision.EXACT_REOPEN, f.session.inspectPinned(preparing.id))
        }
    }

    @Test fun missingOrTamperedDescriptorAndStagedEntryNeverPublishDocument() {
        Fixture().use { f ->
            val preparing = f.begin()
            f.pinActualReferences(preparing)
            f.assertActualEvidence(preparing)
            val request = f.stagedExpectations(preparing.id).first().first
            assertEquals(PrimaryPilotTargetDescriptorSession.StagedReadResult.Unavailable, f.session.readStagedPrimary(request))
            assertTrue(f.descriptorRoot.listFiles()!!.isEmpty())
        }
        Fixture().use { f ->
            val preparing = f.prepareGenuineDescriptor()
            val request = f.stagedExpectations(preparing.id).first().first
            val descriptor = File(f.descriptorRoot, "${preparing.id}.primary-target-v1")
            val damaged = descriptor.readBytes().also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
            descriptor.writeBytes(damaged) // only the genuine owned test descriptor, not a live primary document
            assertEquals(PrimaryPilotTargetDescriptorSession.StagedReadResult.Unavailable, f.session.readStagedPrimary(request))
            assertArrayEquals(damaged, descriptor.readBytes())
        }
        for (remove in listOf(false, true)) {
            Fixture().use { f ->
                val preparing = f.prepareGenuineDescriptor()
                val request = f.stagedExpectations(preparing.id).first().first
                val root = f.snapshots.storageRoot().toFile()
                val data = File(File(File(root, preparing.id.toString()), "BASELINE"), "data")
                val staged = File(data, RestorePrimaryReadbackSources.GEAR_PRIMARY_NAME)
                check(staged.canonicalFile == staged.absoluteFile && staged.parentFile == data && staged.toPath().startsWith(root.toPath()))
                check(Files.isRegularFile(staged.toPath(), LinkOption.NOFOLLOW_LINKS))
                val damaged = staged.readBytes().also { it[0] = (it[0].toInt() xor 1).toByte() }
                if (remove) assertTrue(staged.delete()) else staged.writeBytes(damaged)
                assertFalse(f.snapshots.verify(f.refs.read(preparing.id).baseline).verified)
                assertEquals(PrimaryPilotTargetDescriptorSession.StagedReadResult.Unavailable, f.session.readStagedPrimary(request))
                if (remove) assertFalse(staged.exists()) else assertArrayEquals(damaged, staged.readBytes())
            }
        }
    }

    @Test fun closedOrJournalChangedAdmissionAndForeignTargetDenyWithoutLiveEdits() {
        Fixture().use { f ->
            val preparing = f.prepareGenuineDescriptor()
            val request = f.stagedExpectations(preparing.id).first().first
            val prepared = f.journal.transitionForRecovery(preparing, RestoreJournalPhase.PREPARED)
            f.session.close()
            requireNotNull(f.inspect(preparing.id, f.candidate.target)).use { foreign ->
                assertEquals(PrimaryPilotTargetDescriptorSession.Decision.DENIED, foreign.inspectPinned(preparing.id))
                assertEquals(PrimaryPilotTargetDescriptorSession.StagedReadResult.Unavailable, foreign.readStagedPrimary(request))
                assertEquals(PrimaryPilotTargetDescriptorSession.StagedReadResult.Unavailable, f.session.readStagedPrimary(request))
            }
            requireNotNull(f.inspect(preparing.id, f.baseline.target)).use { reopened ->
                assertEquals(PrimaryPilotTargetDescriptorSession.Decision.EXACT_REOPEN, reopened.inspectPinned(preparing.id))
                val applying = f.journal.transitionForRecovery(prepared, RestoreJournalPhase.APPLYING)
                assertEquals(applying, f.journal.readForRecovery())
                assertEquals(PrimaryPilotTargetDescriptorSession.StagedReadResult.Unavailable, reopened.readStagedPrimary(request))
                assertEquals(RestoreStartupDecision.RECOVERY_REQUIRED, RestoreStartupPolicy.inspect(f.journal).decision)
            }
            assertNull(f.inspect(preparing.id, f.baseline.target))
        }
    }

    private fun assertStaged(expected: Pair<PrimaryPilotTargetDescriptorSession.StagedReadRequest, String>,
        result: PrimaryPilotTargetDescriptorSession.StagedReadResult) {
        val verified = result as PrimaryPilotTargetDescriptorSession.StagedReadResult.Verified
        val request = expected.first
        assertEquals(request.operationId, verified.operationId)
        assertEquals(request.role, verified.role)
        assertEquals(request.module, verified.module)
        assertEquals(request.selectedReference, verified.selectedReference)
        assertEquals(request.expectedEntrySha256, verified.entrySha256)
        assertEquals(request.expectedEntryLength, verified.entryLength)
        assertEquals(expected.second, verified.canonicalUtf8)
    }

    @Test fun genuinePinnedDescriptorAndFourVerifiedEntriesShouldBindBeforePrepared() {
        Fixture(binding = true).use { f ->
            val preparing = f.prepareGenuineDescriptor()
            val expected = f.stagedExpectations(preparing.id)
            assertEquals(4, expected.size)
            for (entry in expected) assertStaged(entry, f.session.readStagedPrimary(entry.first))
            f.assertActualEvidence(preparing)
            val root = requireNotNull(f.bindingRoot)
            assertTrue(root.listFiles()!!.isEmpty())
            val observed = f.session.pinOperationBindingBeforePrepared(preparing.id)
            println("PRIMARY_BINDING_VALID_OBSERVED $observed actualExclusive=true phase=PREPARING descriptorPinned=true fourVerifiedEntries=true syntheticOnly=true noMutation=true")
            assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.BOUND, observed)
            val bindingFile = File(root, "${preparing.id}.primary-operation-binding-v1")
            assertEquals(setOf(bindingFile.name), root.list()!!.toSet())
            assertTrue(Files.isRegularFile(bindingFile.toPath(), LinkOption.NOFOLLOW_LINKS) && bindingFile.length() in 1..16384L)
            val pinned = bindingFile.readBytes()
            assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.EXACT_REOPEN, f.session.inspectOperationBinding(preparing.id))
            val prepared = f.journal.transitionForRecovery(preparing, RestoreJournalPhase.PREPARED)
            f.session.close()
            requireNotNull(f.inspect(preparing.id, f.baseline.target)).use {
                assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.EXACT_REOPEN, it.inspectOperationBinding(preparing.id))
                assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.DENIED, it.pinOperationBindingBeforePrepared(preparing.id))
                assertArrayEquals(pinned, bindingFile.readBytes())
            }
            requireNotNull(f.inspect(preparing.id, f.candidate.target)).use {
                assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.DENIED, it.inspectOperationBinding(preparing.id))
                assertArrayEquals(pinned, bindingFile.readBytes())
            }
            assertEquals(prepared, f.journal.readForRecovery())
        }
    }

    @Test fun missingDescriptorWrongOperationOrPreparedPhaseCannotBind() {
        Fixture(binding = true).use { f ->
            val preparing = f.begin()
            f.pinActualReferences(preparing)
            f.assertActualEvidence(preparing)
            assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.DENIED, f.session.pinOperationBindingBeforePrepared(preparing.id))
            assertEquals(PrimaryPilotTargetDescriptorSession.Decision.PINNED, f.session.pinBeforePrepared(preparing.id))
            assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.DENIED, f.session.pinOperationBindingBeforePrepared(UUID.randomUUID()))
            val prepared = f.journal.transitionForRecovery(preparing, RestoreJournalPhase.PREPARED)
            assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.DENIED, f.session.pinOperationBindingBeforePrepared(preparing.id))
            assertEquals(prepared, f.journal.readForRecovery())
            assertTrue(requireNotNull(f.bindingRoot).listFiles()!!.isEmpty())
        }
    }

    @Test fun partialPendingOrConflictingBindingNeverPromotedOrRewritten() {
        Fixture(binding = true).use { f ->
            val preparing = f.prepareGenuineDescriptor()
            val root = requireNotNull(f.bindingRoot)
            val base = File(root, "${preparing.id}.primary-operation-binding-v1")
            val states = listOf(base to byteArrayOf(1,2), File(root, "${base.name}.pending") to byteArrayOf(3,4), File(root, "${base.name}.bak") to byteArrayOf(5,6))
            for ((file, bytes) in states) {
                assertTrue(file.createNewFile()); file.writeBytes(bytes)
                assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.DENIED, f.session.pinOperationBindingBeforePrepared(preparing.id))
                assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.DENIED, f.session.inspectOperationBinding(preparing.id))
                for ((existing, expected) in states.filter { it.first.exists() }) assertArrayEquals(expected, existing.readBytes())
            }
            assertEquals(states.map { it.first.name }.toSet(), root.list()!!.toSet())
        }
    }

    @Test fun closedLeaseForeignScopeOrCompetingOwnerCannotBind() {
        Fixture(binding = true).use { f ->
            val preparing = f.prepareGenuineDescriptor()
            assertNull(f.open(f.baseline.target))
            assertNull(LocalRestoreWriteBarrier.instance.tryExclusive())
            val prepared = f.journal.transitionForRecovery(preparing, RestoreJournalPhase.PREPARED)
            f.session.close()
            requireNotNull(f.inspect(preparing.id, f.candidate.target)).use { foreign ->
                assertEquals(PrimaryPilotTargetDescriptorSession.Decision.DENIED, foreign.inspectPinned(preparing.id))
                assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.DENIED, foreign.inspectOperationBinding(preparing.id))
                assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.DENIED, f.session.pinOperationBindingBeforePrepared(preparing.id))
            }
            assertEquals(prepared, f.journal.readForRecovery())
            assertTrue(requireNotNull(f.bindingRoot).listFiles()!!.isEmpty())
        }
    }

    @Test fun genuineBindingCannotBeRepinnedOrPromotedAfterTamper() {
        Fixture(binding = true).use { f ->
            val preparing = f.prepareGenuineDescriptor()
            assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.BOUND, f.session.pinOperationBindingBeforePrepared(preparing.id))
            val file = File(requireNotNull(f.bindingRoot), "${preparing.id}.primary-operation-binding-v1")
            val pinned = file.readBytes()
            assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.DENIED, f.session.pinOperationBindingBeforePrepared(preparing.id))
            assertArrayEquals(pinned, file.readBytes())
            assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.EXACT_REOPEN, f.session.inspectOperationBinding(preparing.id))
            val prepared = f.journal.transitionForRecovery(preparing, RestoreJournalPhase.PREPARED)
            f.session.close()
            val damaged = pinned.copyOf().also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
            file.writeBytes(damaged)
            requireNotNull(f.inspect(preparing.id, f.baseline.target)).use {
                assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.DENIED, it.inspectOperationBinding(preparing.id))
                assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.DENIED, it.pinOperationBindingBeforePrepared(preparing.id))
                assertArrayEquals(damaged, file.readBytes())
            }
            assertEquals(prepared, f.journal.readForRecovery())
        }
    }

    @Test fun replacingPinnedDescriptorOrIndependentReferenceCannotReopenBinding() {
        for (replaceDescriptor in listOf(true, false)) {
            Fixture(binding = true).use { f ->
                val preparing = f.prepareGenuineDescriptor()
                assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.BOUND, f.session.pinOperationBindingBeforePrepared(preparing.id))
                val binding = File(requireNotNull(f.bindingRoot), "${preparing.id}.primary-operation-binding-v1")
                val pinned = binding.readBytes()
                val prepared = f.journal.transitionForRecovery(preparing, RestoreJournalPhase.PREPARED)
                f.session.close()
                val root = if (replaceDescriptor) f.descriptorRoot else f.refs.storageRoot().toFile()
                val original = root.listFiles()!!.single()
                check(original.canonicalFile == original.absoluteFile && original.parentFile == root.canonicalFile &&
                    Files.isRegularFile(original.toPath(), LinkOption.NOFOLLOW_LINKS))
                val originalBytes = original.readBytes()
                val damaged = originalBytes.copyOf().also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
                val retained = File(folder.newFolder(), "original-pinned-fixture")
                Files.move(original.toPath(), retained.toPath())
                assertTrue(original.createNewFile()); original.writeBytes(damaged)
                requireNotNull(f.inspect(preparing.id, f.baseline.target)).use {
                    assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.DENIED, it.inspectOperationBinding(preparing.id))
                    assertArrayEquals(damaged, original.readBytes())
                    assertArrayEquals(originalBytes, retained.readBytes())
                    assertArrayEquals(pinned, binding.readBytes())
                }
                assertEquals(prepared, f.journal.readForRecovery())
            }
        }
    }

    @Test fun replacingBindingRootWithIdenticalBytesCannotReopenInSameOrFreshLease() {
        Fixture(binding = true).use { f ->
            val preparing = f.prepareGenuineDescriptor()
            assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.BOUND, f.session.pinOperationBindingBeforePrepared(preparing.id))
            val root = requireNotNull(f.bindingRoot)
            val file = root.listFiles()!!.single()
            val pinned = file.readBytes()
            val oldRoot = File(folder.root, "retained-binding-${UUID.randomUUID()}")
            check(!oldRoot.exists() && root.canonicalFile.parentFile == folder.root.canonicalFile)
            Files.move(root.toPath(), oldRoot.toPath())
            assertTrue(root.mkdir())
            val replacement = File(root, file.name)
            assertTrue(replacement.createNewFile()); replacement.writeBytes(pinned)
            assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.DENIED, f.session.inspectOperationBinding(preparing.id))
            assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.DENIED, f.session.pinOperationBindingBeforePrepared(preparing.id))
            assertArrayEquals(pinned, replacement.readBytes())
            assertArrayEquals(pinned, File(oldRoot, file.name).readBytes())
            // The journal remains PREPARING; no transition may be inferred from copied bytes.
            f.session.close()
            requireNotNull(f.inspect(preparing.id, f.baseline.target)).use {
                assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.DENIED, it.inspectOperationBinding(preparing.id))
                assertArrayEquals(pinned, replacement.readBytes())
                assertArrayEquals(pinned, File(oldRoot, file.name).readBytes())
            }
            assertEquals(preparing, f.journal.readForRecovery())
        }
    }

    @Test fun genuineBoundFreshPreparedSessionShouldIssueAndConsumeDiagnosticHandle() {
        Fixture(binding = true).use { f ->
            val preparing = f.prepareGenuineDescriptor()
            val expected = f.stagedExpectations(preparing.id)
            assertEquals(4, expected.size)
            for (entry in expected) assertStaged(entry, f.session.readStagedPrimary(entry.first))
            assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.BOUND, f.session.pinOperationBindingBeforePrepared(preparing.id))
            assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.EXACT_REOPEN, f.session.inspectOperationBinding(preparing.id))
            val prepared = f.journal.transitionForRecovery(preparing, RestoreJournalPhase.PREPARED)
            assertEquals(prepared, f.journal.readForRecovery())
            assertTrue(f.session.isHeld())
            assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.EXACT_REOPEN, f.session.inspectOperationBinding(preparing.id))
            val bindingFile = requireNotNull(f.bindingRoot).listFiles()!!.single()
            val pinned = bindingFile.readBytes()
            val handle = f.session.issueDiagnosticHandle(preparing.id)
            println("PRIMARY_DIAGNOSTIC_VALID_OBSERVED ${if (handle == null) "UNAVAILABLE" else "AVAILABLE"} actualExclusive=true samePrepared=true bindingPinned=true fourVerifiedEntries=true syntheticOnly=true noWriter=true")
            assertNotNull("Fresh bound diagnostic handle must be available", handle)
            // Future GREEN only; this handle is not a permit and no writer receives it.
            val issued = requireNotNull(handle)
            assertNull(f.session.issueDiagnosticHandle(preparing.id))
            assertEquals(PrimaryPilotTargetDescriptorSession.DiagnosticCheck.CONSUMED, f.session.consumeDiagnosticHandle(issued))
            assertEquals(PrimaryPilotTargetDescriptorSession.DiagnosticCheck.DENIED, f.session.consumeDiagnosticHandle(issued))
            assertNull(f.session.issueDiagnosticHandle(preparing.id))
            assertArrayEquals(pinned, bindingFile.readBytes())
            f.session.close()
            assertEquals(PrimaryPilotTargetDescriptorSession.DiagnosticCheck.DENIED, f.session.consumeDiagnosticHandle(issued))
            requireNotNull(f.inspect(preparing.id, f.baseline.target)).use {
                assertNull(it.issueDiagnosticHandle(preparing.id))
                assertEquals(PrimaryPilotTargetDescriptorSession.DiagnosticCheck.DENIED, it.consumeDiagnosticHandle(issued))
            }
            assertEquals(prepared, f.journal.readForRecovery())
        }
    }

    @Test fun missingBindingOrWrongOperationPhaseCannotIssue() {
        Fixture(binding = true).use { f ->
            val preparing = f.prepareGenuineDescriptor()
            assertNull(f.session.issueDiagnosticHandle(preparing.id))
            assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.BOUND, f.session.pinOperationBindingBeforePrepared(preparing.id))
            assertNull(f.session.issueDiagnosticHandle(preparing.id))
            val prepared = f.journal.transitionForRecovery(preparing, RestoreJournalPhase.PREPARED)
            assertNull(f.session.issueDiagnosticHandle(UUID.randomUUID()))
            val applying = f.journal.transitionForRecovery(prepared, RestoreJournalPhase.APPLYING)
            assertNull(f.session.issueDiagnosticHandle(preparing.id))
            assertEquals(applying, f.journal.readForRecovery())
        }
    }

    @Test fun reopenedPreparedOrForeignOwnerCannotIssue() {
        Fixture(binding = true).use { f ->
            val preparing = f.prepareGenuineDescriptor()
            assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.BOUND, f.session.pinOperationBindingBeforePrepared(preparing.id))
            val prepared = f.journal.transitionForRecovery(preparing, RestoreJournalPhase.PREPARED)
            val file = requireNotNull(f.bindingRoot).listFiles()!!.single()
            val pinned = file.readBytes()
            f.session.close()
            requireNotNull(f.inspect(preparing.id, f.baseline.target)).use {
                assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.EXACT_REOPEN, it.inspectOperationBinding(preparing.id))
                assertNull(it.issueDiagnosticHandle(preparing.id))
            }
            requireNotNull(f.inspect(preparing.id, f.candidate.target)).use {
                assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.DENIED, it.inspectOperationBinding(preparing.id))
                assertNull(it.issueDiagnosticHandle(preparing.id))
            }
            assertEquals(prepared, f.journal.readForRecovery())
            assertArrayEquals(pinned, file.readBytes())
        }
    }

    @Test fun closedCompetingOrChangedBindingScopeCannotIssue() {
        Fixture(binding = true).use { f ->
            val preparing = f.prepareGenuineDescriptor()
            assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.BOUND, f.session.pinOperationBindingBeforePrepared(preparing.id))
            val prepared = f.journal.transitionForRecovery(preparing, RestoreJournalPhase.PREPARED)
            assertNull(LocalRestoreWriteBarrier.instance.tryExclusive())
            assertNull(f.open(f.baseline.target))
            val file = requireNotNull(f.bindingRoot).listFiles()!!.single()
            val damaged = file.readBytes().also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
            file.writeBytes(damaged)
            assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.DENIED, f.session.inspectOperationBinding(preparing.id))
            assertNull(f.session.issueDiagnosticHandle(preparing.id))
            f.session.close()
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use { successor ->
                assertTrue(successor.isHeld())
                assertNull(f.session.issueDiagnosticHandle(preparing.id))
            }
            assertArrayEquals(damaged, file.readBytes())
            assertEquals(prepared, f.journal.readForRecovery())
        }
    }

    @Test fun issuedDiagnosticDeniesTamperedBindingDescriptorOrReferenceEvenAfterBytesRestored() {
        for (kind in listOf("binding", "descriptor", "reference")) {
            Fixture(binding = true).use { f ->
                val (prepared, handle) = f.prepareIssuedDiagnostic()
                val root = when (kind) {
                    "binding" -> requireNotNull(f.bindingRoot)
                    "descriptor" -> f.descriptorRoot
                    else -> f.refs.storageRoot().toFile()
                }
                val file = root.listFiles()!!.single()
                check(file.canonicalFile == file.absoluteFile && file.parentFile == root.canonicalFile &&
                    Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS))
                val original = file.readBytes()
                val damaged = original.copyOf().also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
                file.writeBytes(damaged)
                assertEquals(PrimaryPilotTargetDescriptorSession.DiagnosticCheck.DENIED, f.session.consumeDiagnosticHandle(handle))
                assertArrayEquals(damaged, file.readBytes())
                // Restore only the test-owned fixture bytes to prove denial consumed the handle permanently.
                file.writeBytes(original)
                assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.EXACT_REOPEN, f.session.inspectOperationBinding(prepared.id))
                assertEquals(PrimaryPilotTargetDescriptorSession.DiagnosticCheck.DENIED, f.session.consumeDiagnosticHandle(handle))
                assertNull(f.session.issueDiagnosticHandle(prepared.id))
                assertArrayEquals(original, file.readBytes())
                assertEquals(prepared, f.journal.readForRecovery())
            }
        }
    }

    @Test fun issuedDiagnosticDeniesChangedPhaseOrBindingRootAndCannotBeReplayed() {
        Fixture(binding = true).use { f ->
            val (prepared, handle) = f.prepareIssuedDiagnostic()
            val applying = f.journal.transitionForRecovery(prepared, RestoreJournalPhase.APPLYING)
            assertEquals(PrimaryPilotTargetDescriptorSession.DiagnosticCheck.DENIED, f.session.consumeDiagnosticHandle(handle))
            assertEquals(PrimaryPilotTargetDescriptorSession.DiagnosticCheck.DENIED, f.session.consumeDiagnosticHandle(handle))
            assertNull(f.session.issueDiagnosticHandle(prepared.id))
            assertEquals(applying, f.journal.readForRecovery())
        }
        Fixture(binding = true).use { f ->
            val (prepared, handle) = f.prepareIssuedDiagnostic()
            val root = requireNotNull(f.bindingRoot)
            val file = root.listFiles()!!.single()
            val pinned = file.readBytes()
            val originalRoot = File(folder.root, "retained-diagnostic-${UUID.randomUUID()}")
            val replacementRoot = File(folder.root, "replaced-diagnostic-${UUID.randomUUID()}")
            check(!originalRoot.exists() && !replacementRoot.exists() && root.canonicalFile.parentFile == folder.root.canonicalFile)
            Files.move(root.toPath(), originalRoot.toPath())
            assertTrue(root.mkdir())
            val replacement = File(root, file.name)
            assertTrue(replacement.createNewFile()); replacement.writeBytes(pinned)
            assertEquals(PrimaryPilotTargetDescriptorSession.DiagnosticCheck.DENIED, f.session.consumeDiagnosticHandle(handle))
            assertArrayEquals(pinned, replacement.readBytes())
            assertArrayEquals(pinned, File(originalRoot, file.name).readBytes())
            Files.move(root.toPath(), replacementRoot.toPath())
            Files.move(originalRoot.toPath(), root.toPath())
            assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.EXACT_REOPEN, f.session.inspectOperationBinding(prepared.id))
            assertEquals(PrimaryPilotTargetDescriptorSession.DiagnosticCheck.DENIED, f.session.consumeDiagnosticHandle(handle))
            assertNull(f.session.issueDiagnosticHandle(prepared.id))
            assertArrayEquals(pinned, file.readBytes())
            assertArrayEquals(pinned, File(replacementRoot, file.name).readBytes())
            assertEquals(prepared, f.journal.readForRecovery())
        }
    }

    @Test fun activeUnconsumedDiagnosticCannotSurviveCloseOrForeignOrFreshLease() {
        Fixture(binding = true).use { f ->
            val (prepared, handle) = f.prepareIssuedDiagnostic()
            val file = requireNotNull(f.bindingRoot).listFiles()!!.single()
            val pinned = file.readBytes()
            f.session.close()
            assertEquals(PrimaryPilotTargetDescriptorSession.DiagnosticCheck.DENIED, f.session.consumeDiagnosticHandle(handle))
            requireNotNull(f.inspect(prepared.id, f.candidate.target)).use {
                assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.DENIED, it.inspectOperationBinding(prepared.id))
                assertEquals(PrimaryPilotTargetDescriptorSession.DiagnosticCheck.DENIED, it.consumeDiagnosticHandle(handle))
                assertNull(it.issueDiagnosticHandle(prepared.id))
            }
            requireNotNull(f.inspect(prepared.id, f.baseline.target)).use {
                assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.EXACT_REOPEN, it.inspectOperationBinding(prepared.id))
                assertEquals(PrimaryPilotTargetDescriptorSession.DiagnosticCheck.DENIED, it.consumeDiagnosticHandle(handle))
                assertNull(it.issueDiagnosticHandle(prepared.id))
            }
            assertArrayEquals(pinned, file.readBytes())
            assertEquals(prepared, f.journal.readForRecovery())
        }
    }

    private inner class Fixture(binding: Boolean = false) : AutoCloseable {
        val bindingRoot = if (binding) folder.newFolder() else null
        val journal = RestoreOperationJournal(folder.newFolder())
        val snapshots = RestoreSnapshotStore(folder.newFolder(), 65536L)
        val refs = RestoreSnapshotReferenceStore(folder.newFolder())
        val descriptorRoot = folder.newFolder()
        val baseline = OwnedPrimary("baseline", folder.newFolder())
        val candidate = OwnedPrimary("candidate", folder.newFolder())
        var session = requireNotNull(open(baseline.target))

        fun open(target: PrimaryPilotTargetDescriptorSession.OwnedTarget) =
            if (bindingRoot == null) PrimaryPilotTargetDescriptorSession.openForPreparation(journal, snapshots, refs, checkedRestoreRoot(descriptorRoot), target)
            else PrimaryPilotTargetDescriptorSession.openForBindingPreparation(journal, snapshots, refs, checkedRestoreRoot(descriptorRoot), target, checkedRestoreRoot(bindingRoot))
        fun inspect(id: UUID, target: PrimaryPilotTargetDescriptorSession.OwnedTarget) =
            if (bindingRoot == null) PrimaryPilotTargetDescriptorSession.openForInspection(journal, snapshots, refs, checkedRestoreRoot(descriptorRoot), target, id)
            else PrimaryPilotTargetDescriptorSession.openForBindingInspection(journal, snapshots, refs, checkedRestoreRoot(descriptorRoot), target, id, checkedRestoreRoot(bindingRoot))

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
        fun prepareGenuineDescriptor(): RestoreOperationJournal.Record {
            val record = begin()
            pinActualReferences(record)
            assertActualEvidence(record)
            assertEquals(PrimaryPilotTargetDescriptorSession.Decision.PINNED, session.pinBeforePrepared(record.id))
            assertEquals(PrimaryPilotTargetDescriptorSession.Decision.EXACT_REOPEN, session.inspectPinned(record.id))
            assertEquals(setOf("${record.id}.primary-target-v1"), descriptorRoot.list()!!.toSet())
            return record
        }
        fun stagedExpectations(id: UUID): List<Pair<PrimaryPilotTargetDescriptorSession.StagedReadRequest, String>> {
            val pair = refs.read(id)
            return listOf(RestoreCheckpointRole.BASELINE to baseline, RestoreCheckpointRole.CANDIDATE to candidate).flatMap { (role, source) ->
                val reference = if (role == RestoreCheckpointRole.BASELINE) pair.baseline else pair.candidate
                val docs = source.sources().associate { it.name to it.open().use { stream -> stream.readBytes().toString(Charsets.UTF_8) } }
                PrimaryPilotTargetDescriptorSession.PrimaryModule.values().map { module ->
                    val text = docs.getValue(module.logicalName)
                    val bytes = text.toByteArray(Charsets.UTF_8)
                    val hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
                    PrimaryPilotTargetDescriptorSession.StagedReadRequest(id, role, module, reference, hash, bytes.size.toLong()) to text
                }
            }
        }
        fun prepareIssuedDiagnostic(): Pair<RestoreOperationJournal.Record, PrimaryPilotTargetDescriptorSession.DiagnosticHandle> {
            val preparing = prepareGenuineDescriptor()
            val expected = stagedExpectations(preparing.id)
            assertEquals(4, expected.size)
            for (entry in expected) assertStaged(entry, session.readStagedPrimary(entry.first))
            assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.BOUND, session.pinOperationBindingBeforePrepared(preparing.id))
            val prepared = journal.transitionForRecovery(preparing, RestoreJournalPhase.PREPARED)
            assertTrue(session.isHeld())
            assertEquals(PrimaryPilotTargetDescriptorSession.BindingDecision.EXACT_REOPEN, session.inspectOperationBinding(prepared.id))
            val handle = requireNotNull(session.issueDiagnosticHandle(prepared.id))
            return prepared to handle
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
