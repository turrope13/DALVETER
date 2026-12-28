package ru.dikora.app.data.backup

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.Comparator
import org.junit.Assert.*
import org.junit.Test

class MapPhotoFileStageTest {
    private val a = byteArrayOf(1, 2, 3)
    private val b = byteArrayOf(4, 5, 6)
    private fun digest(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }
    private fun intent(name: String, data: ByteArray, existing: Boolean = false) =
        MapPhotoRestoreIntent("media/photos/map/fixture/$name", "fixture", 0, name, digest(data), data.size, existing)
    private fun names(dir: Path): Set<String> = Files.newDirectoryStream(dir).use { it.map { p -> p.fileName.toString() }.toSet() }
    private fun temp(block: (Path) -> Unit) {
        val root = Files.createTempDirectory("dalveter-photo-stage-test-").toRealPath()
        val dir = Files.createDirectory(root.resolve("photos"))
        try { block(dir) } finally {
            Files.walk(root).use { paths -> paths.sorted(Comparator.reverseOrder()).forEach { Files.delete(it) } }
        }
    }
    private fun reject(block: () -> Unit): Exception {
        try { block() } catch (failure: Exception) { return failure }
        throw AssertionError("Expected staging rejection")
    }

    @Test fun stagePublishFinishAndMatchingReplay() = temp { dir ->
        val i = intent("a.jpg", a)
        val stage = MapPhotoFileStage.create(dir, listOf(i), listOf(i.archivePath to a))
        assertFalse(Files.exists(dir.resolve(i.localName)))
        assertEquals(1, names(dir).size)
        stage.publish()
        assertArrayEquals(a, Files.readAllBytes(dir.resolve(i.localName)))
        stage.finish()
        assertEquals(setOf(i.localName), names(dir))
        val modified = Files.getLastModifiedTime(dir.resolve(i.localName))
        val replay = MapPhotoFileStage.create(dir, listOf(i.copy(targetAlreadyMatches = true)), listOf(i.archivePath to a))
        replay.publish { throw AssertionError("Matching existing file must not publish") }
        replay.finish()
        assertEquals(setOf(i.localName), names(dir))
        assertEquals(modified, Files.getLastModifiedTime(dir.resolve(i.localName)))
        assertArrayEquals(a, Files.readAllBytes(dir.resolve(i.localName)))
        println("MAP_PHOTO_FILE_STAGE finish=1 matchingReplay=1")
    }

    @Test fun explicitRollbackRetainsMatchingPreimage() = temp { dir ->
        val i = intent("a.jpg", a, existing = true)
        val j = intent("b.jpg", b)
        Files.write(dir.resolve(i.localName), a)
        val stage = MapPhotoFileStage.create(dir, listOf(i, j), listOf(i.archivePath to a, j.archivePath to b))
        stage.publish()
        assertArrayEquals(b, Files.readAllBytes(dir.resolve(j.localName)))
        stage.rollback()
        assertEquals(setOf(i.localName), names(dir))
        assertArrayEquals(a, Files.readAllBytes(dir.resolve(i.localName)))
        println("MAP_PHOTO_FILE_STAGE rollback=1 matchedPreimageRetained=1")
    }

    @Test fun partialPublicationFailureRollsBackOwnedLink() = temp { dir ->
        val i = intent("a.jpg", a)
        val j = intent("b.jpg", b)
        val stage = MapPhotoFileStage.create(dir, listOf(i, j), listOf(i.archivePath to a, j.archivePath to b))
        val failure = reject {
            stage.publish { index ->
                if (index == 1) {
                    assertArrayEquals(a, Files.readAllBytes(dir.resolve(i.localName)))
                    throw IOException("synthetic-second-link-failure")
                }
            }
        }
        assertEquals("synthetic-second-link-failure", failure.message)
        assertTrue(failure.suppressed.isEmpty())
        assertTrue(names(dir).isEmpty())
        println("MAP_PHOTO_FILE_STAGE partialLinkObserved=1 failureRollback=1")
    }

    @Test fun collisionAfterStageNeverOverwrites() = temp { dir ->
        val i = intent("a.jpg", a)
        val stage = MapPhotoFileStage.create(dir, listOf(i), listOf(i.archivePath to a))
        Files.write(dir.resolve(i.localName), b)
        reject { stage.publish() }
        assertEquals(setOf(i.localName), names(dir))
        assertArrayEquals(b, Files.readAllBytes(dir.resolve(i.localName)))
        println("MAP_PHOTO_FILE_STAGE postStageCollisionRetained=1")
    }

    @Test fun rollbackConflictPreservesForeignFileAndStageEvidence() = temp { dir ->
        val i = intent("a.jpg", a)
        val stage = MapPhotoFileStage.create(dir, listOf(i), listOf(i.archivePath to a))
        stage.publish()
        Files.delete(dir.resolve(i.localName))
        Files.write(dir.resolve(i.localName), b)
        val failure = reject { stage.rollback() }
        assertEquals("MAP_PHOTO_STAGE_ROLLBACK_CONFLICT", failure.message)
        assertArrayEquals(b, Files.readAllBytes(dir.resolve(i.localName)))
        val staged = names(dir).single { it.startsWith(".dalveter-photo-stage-") }
        assertArrayEquals(a, Files.readAllBytes(dir.resolve(staged).resolve(i.localName)))
        println("MAP_PHOTO_FILE_STAGE rollbackConflictRetained=1 evidenceRetained=1")
    }

    @Test fun unsafeNameChangedBytesAndInitialCollisionFailClosed() = temp { dir ->
        val i = intent("a.jpg", a)
        reject { MapPhotoFileStage.create(dir, listOf(i.copy(localName = "../bad.jpg")), listOf(i.archivePath to a)) }
        reject { MapPhotoFileStage.create(dir, listOf(i), listOf(i.archivePath to b)) }
        assertTrue(names(dir).isEmpty())
        assertFalse(Files.exists(dir.parent.resolve("bad.jpg")))
        Files.write(dir.resolve(i.localName), b)
        reject { MapPhotoFileStage.create(dir, listOf(i), listOf(i.archivePath to a)) }
        assertEquals(setOf(i.localName), names(dir))
        assertArrayEquals(b, Files.readAllBytes(dir.resolve(i.localName)))
        println("MAP_PHOTO_FILE_STAGE unsafeNameRejected=1 changedBytesRejected=1 initialCollisionRetained=1")
    }
}
