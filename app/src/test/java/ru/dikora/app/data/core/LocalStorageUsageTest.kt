package ru.dikora.app.data.core

import java.io.File
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LocalStorageUsageTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun nestedRegularFilesAreCountedByLogicalSize() {
        val root = folder.newFolder("root")
        File(root, "a").writeBytes(ByteArray(5))
        File(root, "sub").mkdir()
        File(root, "sub/b").writeBytes(ByteArray(9))
        val usage = inspectLocalStorage(root)
        assertTrue(usage.complete)
        assertEquals(14L, usage.observedBytes)
        assertEquals(2, usage.regularFiles)
        assertEquals(4, usage.inspectedEntries)
    }

    @Test fun entryBudgetProducesPartialSnapshot() {
        val root = folder.newFolder("limited")
        repeat(5) { File(root, "$it").writeBytes(ByteArray(1)) }
        val usage = inspectLocalStorage(root, maxEntries = 3)
        assertFalse(usage.complete)
        assertEquals(3, usage.inspectedEntries)
        assertEquals(2L, usage.observedBytes)
        assertTrue(usage.entryLimitReached)
        assertFalse(usage.rootUnavailable)
    }

    @Test fun symlinkOutsideRootIsNeverRead() {
        val root = folder.newFolder("links")
        val outside = folder.newFile("outside").apply { writeBytes(ByteArray(123)) }
        Files.createSymbolicLink(File(root, "link").toPath(), outside.toPath())
        val usage = inspectLocalStorage(root)
        assertFalse(usage.complete)
        assertEquals(0L, usage.observedBytes)
        assertEquals(1, usage.skippedEntries)
    }

    @Test fun missingRootIsNotAnEmptySuccessfulScan() {
        val usage = inspectLocalStorage(File(folder.root, "absent"))
        assertTrue(usage.rootUnavailable)
        assertFalse(usage.complete)
        assertEquals(1, usage.skippedEntries)
    }

    @Test fun exactBudgetDoesNotMarkCompleteScanPartial() {
        val root = folder.newFolder("exact")
        File(root, "a").writeBytes(ByteArray(1))
        val usage = inspectLocalStorage(root, maxEntries = 2)
        assertTrue(usage.complete)
        assertFalse(usage.entryLimitReached)
    }

    @Test fun depthLimitIsReportedSeparatelyFromEntryLimit() {
        val root = folder.newFolder("deep")
        var parent = root
        repeat(65) { parent = File(parent, "d").apply { mkdir() } }
        File(parent, "hidden").writeBytes(ByteArray(7))
        val usage = inspectLocalStorage(root)
        assertFalse(usage.complete)
        assertTrue(usage.depthLimitReached)
        assertFalse(usage.entryLimitReached)
        assertFalse(usage.rootUnavailable)
        assertEquals(0L, usage.observedBytes)
    }

    @Test fun symlinkRootIsUnavailableRatherThanEmpty() {
        val outside = folder.newFolder("outside-root")
        val link = File(folder.root, "root-link")
        Files.createSymbolicLink(link.toPath(), outside.toPath())
        val usage = inspectLocalStorage(link)
        assertFalse(usage.complete)
        assertTrue(usage.rootUnavailable)
        assertEquals(0L, usage.observedBytes)
    }

    @Test fun batchSharesBudgetAndDoesNotCountOverlappingRootsTwice() {
        val root = folder.newFolder("batch")
        val nested = File(root, "nested").apply { mkdir() }
        File(nested, "file").writeBytes(ByteArray(7))
        val other = folder.newFolder("other")
        File(other, "file").writeBytes(ByteArray(3))
        val usage = inspectOptionalStorageBatch(listOf("root" to root, "nested" to nested, "other" to other), 3)
        assertEquals(7L, usage[0].second.observedBytes)
        assertTrue(usage[1].second.overlappingRoot)
        assertTrue(usage[2].second.entryLimitReached)
        assertEquals(7L, summarizeStorageUsage(usage.map { it.second }).observedBytes)
        assertFalse(summarizeStorageUsage(usage.map { it.second }).complete)
    }

    @Test fun optionalMissingRootAndSummaryFlagsRemainDistinct() {
        val missing = inspectOptionalStorage(File(folder.root, "missing"))
        assertTrue(missing.complete)
        assertEquals(0, missing.inspectedEntries)
        assertFalse(summarizeStorageUsage(listOf(missing.copy(entryLimitReached = true))).complete)
        assertFalse(summarizeStorageUsage(listOf(missing.copy(overlappingRoot = true))).complete)
    }

    @Test fun cancellationPropagatesAfterLastEntryBeforeReturningSnapshot() {
        val root = folder.newFolder("late-cancel")
        var calls = 0
        val error = runCatching {
            inspectLocalStorage(root) {
                if (++calls == 2) throw java.util.concurrent.CancellationException()
            }
        }.exceptionOrNull()
        assertTrue(error is java.util.concurrent.CancellationException)
    }

    @Test fun cancellationPropagates() {
        val root = folder.newFolder("cancel")
        try {
            inspectLocalStorage(root, checkCancellation = { throw java.util.concurrent.CancellationException() })
            fail("Cancellation must propagate")
        } catch (_: java.util.concurrent.CancellationException) { }
    }
}
