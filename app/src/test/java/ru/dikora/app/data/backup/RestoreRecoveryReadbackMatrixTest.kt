package ru.dikora.app.data.backup

import java.io.File
import java.security.MessageDigest
import java.util.UUID
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RestoreRecoveryReadbackMatrixTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun reopenedRollingBackRejectsPartialBaselineReadbackAndNeverReplaysCandidate() {
        val fixture = Fixture(folder.root)
        val interrupted = fixture.interruptRollback()
        val journal = RestoreOperationJournal(folder.root)
        val startup = RestoreStartupPolicy.inspect(journal)
        assertEquals(interrupted, startup.record)
        assertEquals(RestoreStartupDecision.RECOVERY_REQUIRED, startup.decision)

        // The adapter returns normally, but the second synthetic store does not persist its write.
        val incomplete = fixture.session(interrupted.id, journal, skipSecondStore = true)
        val failed = RestoreTransactionCoordinator(journal).execute(incomplete)
        assertTrue(failed is RestoreExecutionOutcome.Blocked)
        assertEquals(listOf(RestoreCheckpointRole.BASELINE), incomplete.attempted)
        assertEquals(listOf(RestoreCheckpointRole.BASELINE), incomplete.liveChecks)
        assertEquals("baseline-notes", fixture.live("notes"))
        assertEquals("candidate-settings", fixture.live("settings"))

        val reopened = RestoreOperationJournal(folder.root)
        val required = RestoreStartupPolicy.inspect(reopened)
        assertEquals(interrupted.id, required.record?.id)
        assertEquals(RestoreJournalPhase.RECOVERY_REQUIRED, required.record?.state)
        assertEquals(RestoreStartupDecision.RECOVERY_REQUIRED, required.decision)

        // With the synthetic writer repaired, an explicit later invocation may restore baseline only.
        val repaired = fixture.session(interrupted.id, reopened)
        val recovered = RestoreTransactionCoordinator(reopened).execute(repaired)
        assertTrue(recovered is RestoreExecutionOutcome.Terminal)
        assertEquals(listOf(RestoreCheckpointRole.BASELINE), repaired.attempted)
        assertEquals(listOf(RestoreCheckpointRole.BASELINE), repaired.liveChecks)
        assertEquals("baseline-notes", fixture.live("notes"))
        assertEquals("baseline-settings", fixture.live("settings"))
        val afterRecovery = RestoreStartupPolicy.inspect(RestoreOperationJournal(folder.root))
        assertEquals(RestoreJournalPhase.ROLLED_BACK, afterRecovery.record?.state)
        assertEquals(RestoreStartupDecision.NO_PENDING_OPERATION, afterRecovery.decision)
    }

    @Test fun reopenedRollingBackWithMismatchedBaselineSourcePerformsNoLiveWrite() {
        val fixture = Fixture(folder.root)
        val interrupted = fixture.interruptRollback()
        fixture.corruptBaselineSettings()

        val reopened = RestoreOperationJournal(folder.root)
        val session = fixture.session(interrupted.id, reopened)
        assertFalse(session.verifyCheckpoint(RestoreCheckpointRole.BASELINE).verified)
        assertTrue(session.verifyCheckpoint(RestoreCheckpointRole.CANDIDATE).verified)
        val result = RestoreTransactionCoordinator(reopened).execute(session)
        assertTrue(result is RestoreExecutionOutcome.Blocked)
        assertTrue(session.attempted.isEmpty())
        assertTrue(session.liveChecks.isEmpty())
        assertEquals("candidate-notes", fixture.live("notes"))
        assertEquals("candidate-settings", fixture.live("settings"))

        val required = RestoreStartupPolicy.inspect(RestoreOperationJournal(folder.root))
        assertEquals(interrupted.id, required.record?.id)
        assertEquals(RestoreJournalPhase.RECOVERY_REQUIRED, required.record?.state)
        assertEquals(RestoreStartupDecision.RECOVERY_REQUIRED, required.decision)
    }

    // Plain temporary files, not application Room, SharedPreferences, or user data.
    private class Fixture(private val root: File) {
        private val stores = listOf("notes", "settings")
        private val source = RestoreCheckpointRole.values().associateWith { role ->
            stores.associateWith { store ->
                File(root, "${role.name.lowercase()}-$store.fixture").apply {
                    writeText("${role.name.lowercase()}-$store")
                }
            }
        }
        private val expected = source.mapValues { (_, files) -> files.mapValues { (_, file) -> digest(file) } }
        private val live = stores.associateWith { store ->
            File(root, "live-$store.fixture").apply { writeText("candidate-$store") }
        }

        fun interruptRollback(): RestoreOperationJournal.Record {
            val journal = RestoreOperationJournal(root)
            val prepared = journal.transition(journal.begin(), RestoreJournalPhase.PREPARED)
            val applying = journal.transition(prepared, RestoreJournalPhase.APPLYING)
            return journal.transition(applying, RestoreJournalPhase.ROLLING_BACK)
        }

        fun live(store: String): String = live.getValue(store).readText()

        fun corruptBaselineSettings() {
            source.getValue(RestoreCheckpointRole.BASELINE).getValue("settings").writeText("baseline-not-confirmed")
        }

        fun session(id: UUID, journal: RestoreOperationJournal, skipSecondStore: Boolean = false) =
            Session(id, journal, skipSecondStore)

        inner class Session(
            override val operationId: UUID,
            private val journal: RestoreOperationJournal,
            private val skipSecondStore: Boolean
        ) : RestoreExecutionSession {
            val attempted = mutableListOf<RestoreCheckpointRole>()
            val liveChecks = mutableListOf<RestoreCheckpointRole>()

            override fun isolationStillHeld() = true

            override fun verifyCheckpoint(role: RestoreCheckpointRole): RestoreCheckpointVerification =
                RestoreCheckpointVerification(stores.all { store ->
                    digest(source.getValue(role).getValue(store)).contentEquals(expected.getValue(role).getValue(store))
                })

            override fun applyCheckpoint(role: RestoreCheckpointRole) {
                assertEquals(RestoreCheckpointRole.BASELINE, role)
                assertEquals(RestoreJournalPhase.ROLLING_BACK, journal.read()?.state)
                attempted += role
                stores.forEach { store ->
                    if (!skipSecondStore || store != "settings") {
                        live.getValue(store).writeBytes(source.getValue(role).getValue(store).readBytes())
                    }
                }
            }

            override fun verifyLiveAgainst(role: RestoreCheckpointRole): Boolean {
                liveChecks += role
                return stores.all { store ->
                    digest(live.getValue(store)).contentEquals(expected.getValue(role).getValue(store))
                }
            }
        }

        private fun digest(file: File): ByteArray = MessageDigest.getInstance("SHA-256").digest(file.readBytes())
    }
}
