package ru.dikora.app.data.backup

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.util.Xml
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardCopyOption
import java.util.UUID
import java.util.concurrent.CancellationException
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode
import org.xmlpull.v1.XmlPullParser

/**
 * Real coordinator, journal, immutable snapshots, reference evidence and live readback
 * composed with three test-owned heterogeneous stores. No production schema, repository,
 * public restore, user record, device process kill or claim of migration.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class RestoreHeterogeneousDurableJourneyTest {
    @Test fun interruptedApplyingThenFailedRollbackAndReopenedRetryRestoresBaseline() {
        Fixture.create().use { fixture ->
            fixture.isolated {
                val prepared = fixture.prepare()
                assertEquals(RestoreJournalPhase.PREPARED, prepared.state)
                assertEquals(fixture.baseline, fixture.observe())
                val before = fixture.session(prepared.id, Fault.INTERRUPT_AFTER_TWO)
                val failure = runCatching {
                    RestoreTransactionCoordinator(before.journal).execute(before, recoverInterrupted = false)
                }.exceptionOrNull()
                assertTrue(failure is CancellationException)
                assertEquals(listOf(RestoreCheckpointRole.CANDIDATE), before.attempted)
                assertTrue(before.readbackChecks.isEmpty())
                assertEquals(fixture.candidate.copy(media = fixture.baseline.media), fixture.observe())

                // Entire coordinator, journal, references, snapshots, adapter and every
                // SQLite read handle are reopened. This is interruption/reopen, not OS kill.
                val reopened = fixture.session(prepared.id, Fault.OMIT_PREFS_ON_BASELINE)
                val interrupted = RestoreStartupPolicy.inspect(reopened.journal)
                assertEquals(prepared.id, interrupted.record?.id)
                assertEquals(RestoreJournalPhase.APPLYING, interrupted.record?.state)
                assertEquals(RestoreStartupDecision.RECOVERY_REQUIRED, interrupted.decision)
                assertEquals(fixture.candidate.copy(media = fixture.baseline.media), fixture.observe())
                println("RESTORE_HETERO_INTERRUPT_OK durableApplying=true committedStores=2 mediaUnchanged=true reopen=true")

                val blocked = RestoreTransactionCoordinator(reopened.journal).execute(reopened)
                assertTrue(blocked is RestoreExecutionOutcome.Blocked)
                assertEquals(listOf(RestoreCheckpointRole.BASELINE), reopened.attempted)
                assertEquals(listOf(RestoreCheckpointRole.BASELINE to false), reopened.readbackChecks)
                assertEquals(fixture.baseline.copy(preference = fixture.candidate.preference), fixture.observe())
                val stillBlocked = fixture.session(prepared.id, Fault.NONE)
                val assessment = RestoreStartupPolicy.inspect(stillBlocked.journal)
                assertEquals(RestoreJournalPhase.RECOVERY_REQUIRED, assessment.record?.state)
                assertEquals(prepared.id, assessment.record?.id)
                assertEquals(RestoreStartupDecision.RECOVERY_REQUIRED, assessment.decision)
                println("RESTORE_HETERO_PARTIAL_ROLLBACK_OK actualReadback=false recoveryRequired=true noCandidateReplay=true mixedState=true")

                val recovered = RestoreTransactionCoordinator(stillBlocked.journal).execute(stillBlocked)
                assertTrue(recovered is RestoreExecutionOutcome.Terminal)
                val terminal = recovered as RestoreExecutionOutcome.Terminal
                assertEquals(RestoreJournalPhase.ROLLED_BACK, terminal.record.state)
                assertEquals(prepared.id, terminal.record.id)
                assertEquals(listOf(RestoreCheckpointRole.BASELINE), stillBlocked.attempted)
                assertEquals(listOf(RestoreCheckpointRole.BASELINE to true), stillBlocked.readbackChecks)
                assertEquals(listOf(RestoreCheckpointRole.CANDIDATE, RestoreCheckpointRole.BASELINE, RestoreCheckpointRole.BASELINE),
                    before.attempted + reopened.attempted + stillBlocked.attempted)
                assertEquals(fixture.baseline, fixture.observe())
                val final = RestoreStartupPolicy.inspect(fixture.newJournal())
                assertEquals(RestoreJournalPhase.ROLLED_BACK, final.record?.state)
                assertEquals(prepared.id, final.record?.id)
                assertEquals(RestoreStartupDecision.NO_PENDING_OPERATION, final.decision)
                fixture.assertPinnedPairStillVerified(prepared.id)
                println("RESTORE_HETERO_ROLLBACK_OK baselineStores=3 exactLogicalReadback=true candidateAttempts=1 baselineAttempts=2 terminal=ROLLED_BACK")
            }
        }
    }

    @Test fun preparedHeterogeneousCandidateCommitsOnlyAfterExactLiveReadback() {
        Fixture.create().use { fixture ->
            fixture.isolated {
                val prepared = fixture.prepare()
                assertEquals(fixture.baseline, fixture.observe())
                val execution = fixture.session(prepared.id, Fault.NONE)
                val result = RestoreTransactionCoordinator(execution.journal).execute(execution, recoverInterrupted = false)
                assertTrue(result is RestoreExecutionOutcome.Terminal)
                val terminal = result as RestoreExecutionOutcome.Terminal
                assertEquals(prepared.id, terminal.record.id)
                assertEquals(RestoreJournalPhase.COMMITTED, terminal.record.state)
                assertEquals(listOf(RestoreCheckpointRole.CANDIDATE), execution.attempted)
                assertEquals(listOf(RestoreCheckpointRole.CANDIDATE to true), execution.readbackChecks)
                assertEquals(fixture.candidate, fixture.observe())
                val final = RestoreStartupPolicy.inspect(fixture.newJournal())
                assertEquals(prepared.id, final.record?.id)
                assertEquals(RestoreJournalPhase.COMMITTED, final.record?.state)
                assertEquals(RestoreStartupDecision.NO_PENDING_OPERATION, final.decision)
                fixture.assertPinnedPairStillVerified(prepared.id)
                println("RESTORE_HETERO_COMMIT_OK candidateStores=3 exactLogicalReadback=true candidateAttempts=1 terminal=COMMITTED")
            }
        }
    }

    private enum class Fault { NONE, INTERRUPT_AFTER_TWO, OMIT_PREFS_ON_BASELINE }

    private data class Values(val sqlite: String, val preference: String, val media: String) {
        fun byName(name: String): String = when (name) {
            SQLITE_DOC -> sqlite
            PREFS_DOC -> preference
            MEDIA_DOC -> media
            else -> error("Unknown synthetic module")
        }
    }

    private class Fixture(
        private val app: Application,
        private val sandbox: File,
        private val root: File,
        private val prefName: String
    ) : AutoCloseable {
        private val externalIsolation = ReentrantLock()
        private val journalRoot = child("journal")
        private val snapshotRoot = child("snapshots")
        private val referenceRoot = child("references")
        private val liveRoot = child("live")
        private val dbFile = File(liveRoot, "synthetic-restore.db")
        private val mediaFile = File(liveRoot, "synthetic-media.bin")
        private val prefFile = File(File(app.applicationInfo.dataDir, "shared_prefs"), "$prefName.xml")
        private val prefs = app.getSharedPreferences(prefName, Context.MODE_PRIVATE)
        val baseline = Values("baseline-sqlite", "baseline-preference", "baseline-media")
        val candidate = Values("candidate-sqlite", "candidate-preference", "candidate-media")

        init {
            require(prefName.matches(Regex("restore_heterogeneous_[0-9a-f]{32}")))
            check(root.canonicalFile.parentFile == app.cacheDir.canonicalFile)
            check(root.toPath().startsWith(sandbox.toPath()))
            check(prefFile.canonicalFile.toPath().startsWith(sandbox.toPath()))
            check(prefFile.name == "$prefName.xml" && prefs.all.isEmpty() && !prefFile.exists())
            check(!dbFile.exists() && !mediaFile.exists())
            requireDisjointRestoreRoots(checkedRestoreRoot(journalRoot), checkedRestoreRoot(snapshotRoot), checkedRestoreRoot(referenceRoot), checkedRestoreRoot(liveRoot))
            isolated {
                writeSqlite(baseline.sqlite, create = true)
                writePreference(baseline.preference)
                writeMedia(baseline.media)
                assertEquals(baseline, observe())
            }
        }

        fun <T> isolated(block: () -> T): T = externalIsolation.withLock(block)
        private fun guard() = check(externalIsolation.isHeldByCurrentThread) { "Synthetic external isolation lost" }

        private fun child(name: String): File {
            require(name in setOf("journal", "snapshots", "references", "live"))
            val f = File(root, name)
            check(f.mkdir() && f.canonicalFile.parentFile == root)
            check(Files.isDirectory(f.toPath(), LinkOption.NOFOLLOW_LINKS))
            return f
        }

        fun newJournal(): RestoreOperationJournal = RestoreOperationJournal(journalRoot)
        private fun newSnapshots() = RestoreSnapshotStore(snapshotRoot, 64 * 1024L)
        private fun newReferences() = RestoreSnapshotReferenceStore(referenceRoot)

        fun prepare(): RestoreOperationJournal.Record {
            guard()
            val lease = requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive())
            return lease.use {
                val record = RestorePreparationCoordinator(newJournal(), newSnapshots(), newReferences())
                    .prepare(liveSources(), names.map { name ->
                        RestoreSnapshotSource(name) { guard(); candidate.byName(name).byteInputStream(Charsets.UTF_8) }
                    }, isolationStillHeld = { externalIsolation.isHeldByCurrentThread && lease.isHeld() })
                assertTrue(lease.isHeld())
                assertPinnedPairStillVerified(record.id)
                record
            }
        }

        fun assertPinnedPairStillVerified(id: UUID) {
            guard()
            val pair = RestoreReferenceEvidenceReader(newReferences(), newSnapshots()).inspect(id)
            assertEquals(id, pair.first.operationId); assertEquals(id, pair.second.operationId)
            assertEquals(RestoreCheckpointRole.BASELINE, pair.first.role)
            assertEquals(RestoreCheckpointRole.CANDIDATE, pair.second.role)
            assertTrue(pair.first.verification.verified && pair.second.verification.verified)
        }

        fun observe(): Values {
            guard()
            return Values(readSqlite(), readPreferenceFromDisk(), readMedia())
        }

        private fun liveSources(): List<RestoreSnapshotSource> {
            guard()
            return listOf(
                RestoreSnapshotSource(SQLITE_DOC) { guard(); readSqlite().byteInputStream(Charsets.UTF_8) },
                RestoreSnapshotSource(PREFS_DOC) { guard(); readPreferenceFromDisk().byteInputStream(Charsets.UTF_8) },
                RestoreSnapshotSource(MEDIA_DOC) { guard(); readMedia().byteInputStream(Charsets.UTF_8) }
            )
        }

        private fun ownedRegular(file: File, expectedParent: File) {
            require(file.canonicalFile == file.absoluteFile && file.parentFile.canonicalFile == expectedParent.canonicalFile)
            require(file.canonicalFile.toPath().startsWith(sandbox.toPath()))
            require(Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS) && file.length() in 1..131072L)
        }

        private fun writeSqlite(value: String, create: Boolean = false) {
            guard()
            require(dbFile.canonicalFile.parentFile == liveRoot && !Files.isSymbolicLink(dbFile.toPath()))
            if (!create) ownedRegular(dbFile, liveRoot)
            // This database and table are created only by this synthetic test fixture.
            val db = if (create) SQLiteDatabase.openOrCreateDatabase(dbFile, null)
                else SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READWRITE)
            db.use {
                if (create) it.execSQL("CREATE TABLE fixture_state (id INTEGER PRIMARY KEY, value TEXT NOT NULL)")
                it.beginTransaction()
                try {
                    it.execSQL("INSERT OR REPLACE INTO fixture_state(id,value) VALUES(1,?)", arrayOf<Any>(value))
                    it.setTransactionSuccessful()
                } finally { it.endTransaction() }
            }
            assertEquals(value, readSqlite())
        }

        private fun readSqlite(): String {
            guard()
            ownedRegular(dbFile, liveRoot)
            return SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                db.rawQuery("SELECT id,value FROM fixture_state ORDER BY id", null).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals(1, cursor.getInt(0))
                    val value = cursor.getString(1)
                    assertFalse(cursor.moveToNext())
                    value
                }
            }
        }

        private fun writePreference(value: String) {
            guard()
            // Unique synthetic namespace, never a DALVETER domain preferences file.
            check(prefs.edit().putString("fixture-value", value).commit())
            assertEquals(value, readPreferenceFromDisk())
        }

        private fun readPreferenceFromDisk(): String {
            guard()
            val parent = File(app.applicationInfo.dataDir, "shared_prefs").canonicalFile
            ownedRegular(prefFile, parent)
            require(prefFile.name == "$prefName.xml")
            // Re-read the actual committed XML, never SharedPreferences in-memory cache.
            var found: String? = null
            var strings = 0
            prefFile.inputStream().use { input ->
                val parser = Xml.newPullParser()
                parser.setInput(input, "UTF-8")
                while (true) {
                    val event = parser.next()
                    if (event == XmlPullParser.END_DOCUMENT) break
                    if (event == XmlPullParser.DOCDECL) error("Unexpected synthetic preference doctype")
                    if (event == XmlPullParser.START_TAG) {
                        when (parser.name) {
                            "map" -> assertEquals(1, parser.depth)
                            "string" -> {
                                assertEquals(2, parser.depth)
                                assertEquals("fixture-value", parser.getAttributeValue(null, "name"))
                                assertNull(found)
                                found = parser.nextText()
                                strings++
                            }
                            else -> error("Unexpected synthetic preference tag")
                        }
                    }
                }
            }
            assertEquals(1, strings)
            return requireNotNull(found)
        }

        private fun writeMedia(value: String) {
            guard()
            require(mediaFile.canonicalFile.parentFile == liveRoot && !Files.isSymbolicLink(mediaFile.toPath()))
            val pending = File(liveRoot, "synthetic-media.pending")
            require(Files.notExists(pending.toPath(), LinkOption.NOFOLLOW_LINKS))
            FileOutputStream(pending).use { out ->
                out.write(value.toByteArray(Charsets.UTF_8)); out.fd.sync()
            }
            Files.move(pending.toPath(), mediaFile.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            assertEquals(value, readMedia())
        }

        private fun readMedia(): String {
            guard()
            ownedRegular(mediaFile, liveRoot)
            return mediaFile.readText(Charsets.UTF_8)
        }

        fun session(id: UUID, fault: Fault): Session {
            guard()
            return Session(id, fault, newJournal(), newSnapshots(), newReferences())
        }

        inner class Session(
            override val operationId: UUID,
            private val fault: Fault,
            val journal: RestoreOperationJournal,
            private val snapshots: RestoreSnapshotStore,
            private val references: RestoreSnapshotReferenceStore
        ) : RestoreExecutionSession {
            val attempted = mutableListOf<RestoreCheckpointRole>()
            val readbackChecks = mutableListOf<Pair<RestoreCheckpointRole, Boolean>>()
            override fun isolationStillHeld(): Boolean = externalIsolation.isHeldByCurrentThread

            override fun verifyCheckpoint(role: RestoreCheckpointRole): RestoreCheckpointVerification {
                guard()
                val pair = RestoreReferenceEvidenceReader(references, snapshots).inspect(operationId) { guard() }
                val evidence = if (role == RestoreCheckpointRole.BASELINE) pair.first else pair.second
                assertEquals(operationId, evidence.operationId); assertEquals(role, evidence.role)
                return evidence.verification
            }

            override fun applyCheckpoint(role: RestoreCheckpointRole) {
                guard()
                val ordinary = LocalRestoreWriteBarrier.instance.tryWriter()
                if (ordinary != null) { ordinary.close(); error("Coordinator did not hold exclusive admission") }
                val record = requireNotNull(journal.readForRecovery())
                assertEquals(operationId, record.id)
                assertEquals(if (role == RestoreCheckpointRole.CANDIDATE) RestoreJournalPhase.APPLYING else RestoreJournalPhase.ROLLING_BACK, record.state)
                check(verifyCheckpoint(role).verified)
                val pair = references.read(operationId) { guard() }
                val checkpoint = if (role == RestoreCheckpointRole.BASELINE) pair.baseline else pair.candidate
                val directory = File(File(File(snapshotRoot, checkpoint.operationId.toString()), checkpoint.kind.name), "data")
                check(directory.canonicalFile == directory.absoluteFile && directory.toPath().startsWith(snapshotRoot.toPath()))
                fun readStaged(name: String): String {
                    check(name in names)
                    val file = File(directory, name)
                    ownedRegular(file, directory)
                    return file.readText(Charsets.UTF_8)
                }
                // Read exactly the addressed, independently verified generation.
                val staged = Values(readStaged(SQLITE_DOC), readStaged(PREFS_DOC), readStaged(MEDIA_DOC))
                assertEquals(if (role == RestoreCheckpointRole.BASELINE) baseline else candidate, staged)
                attempted += role
                writeSqlite(staged.sqlite)
                if (!(fault == Fault.OMIT_PREFS_ON_BASELINE && role == RestoreCheckpointRole.BASELINE)) {
                    writePreference(staged.preference)
                }
                if (fault == Fault.INTERRUPT_AFTER_TWO && role == RestoreCheckpointRole.CANDIDATE) {
                    throw CancellationException("Synthetic interruption after two committed stores")
                }
                writeMedia(staged.media)
            }

            override fun verifyLiveAgainst(role: RestoreCheckpointRole): Boolean {
                guard()
                val record = requireNotNull(journal.readForRecovery())
                val result = RestoreLiveReadbackVerifier(references, snapshots).verify(
                    record, role, currentOperation = journal::readForRecovery,
                    isolationStillHeld = ::isolationStillHeld, readbackSources = this@Fixture::liveSources,
                    checkCancellation = { guard() })
                readbackChecks += role to result.verified
                return result.verified
            }
        }

        override fun close() {
            isolated {
                check(prefName.matches(Regex("restore_heterogeneous_[0-9a-f]{32}")))
                check(prefs.edit().clear().commit())
                app.deleteSharedPreferences(prefName)
                check(root.canonicalFile.parentFile == app.cacheDir.canonicalFile && !Files.isSymbolicLink(root.toPath()))
                check(root.deleteRecursively())
            }
        }

        companion object {
            fun create(): Fixture {
                val app = RuntimeEnvironment.getApplication()
                check(app.javaClass == Application::class.java)
                val sandbox = RuntimeEnvironment.getTempDirectory().basePath.toFile().canonicalFile
                val cache = app.cacheDir.canonicalFile
                check(cache != sandbox && cache.toPath().startsWith(sandbox.toPath()))
                check(Files.isDirectory(cache.toPath(), LinkOption.NOFOLLOW_LINKS))
                val root = Files.createTempDirectory(cache.toPath(), "dalveter-restore-heterogeneous-").toFile().canonicalFile
                check(root.parentFile == cache && Files.isDirectory(root.toPath(), LinkOption.NOFOLLOW_LINKS))
                val prefName = "restore_heterogeneous_" + UUID.randomUUID().toString().replace("-", "")
                return try {
                    Fixture(app, sandbox, root, prefName)
                } catch (failure: Throwable) {
                    try {
                        app.deleteSharedPreferences(prefName)
                        if (root.canonicalFile.parentFile == cache && !Files.isSymbolicLink(root.toPath())) root.deleteRecursively()
                    } catch (cleanup: Exception) { failure.addSuppressed(cleanup) }
                    throw failure
                }
            }
        }
    }

    private companion object {
        const val SQLITE_DOC = "sqlite.fixture"
        const val PREFS_DOC = "preferences.fixture"
        const val MEDIA_DOC = "media.fixture"
        val names = listOf(SQLITE_DOC, PREFS_DOC, MEDIA_DOC)
    }
}
