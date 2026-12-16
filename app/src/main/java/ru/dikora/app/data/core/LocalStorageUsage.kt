package ru.dikora.app.data.core

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.attribute.BasicFileAttributes

data class LocalStorageUsage(val observedBytes: Long, val regularFiles: Int, val inspectedEntries: Int,
    val skippedEntries: Int, val complete: Boolean,
    val entryLimitReached: Boolean = false, val depthLimitReached: Boolean = false,
    val rootUnavailable: Boolean = false, val overlappingRoot: Boolean = false)

/** A bounded, read-only snapshot of logical file sizes; skips symbolic link entries.
 * Ancestors of the supplied root may be platform directory aliases. This is not a
 * security boundary against concurrent filesystem changes.
 * The root itself is included in the entry budget. A partial result is only an observed subtotal.
 */
fun inspectLocalStorage(root: File, maxEntries: Int = 20_000, checkCancellation: () -> Unit = {}): LocalStorageUsage {
    require(maxEntries in 1..100_000)
    var bytes = 0L
    var files = 0
    var visited = 0
    var skipped = 0
    var complete = true
    var entryLimitReached = false
    var depthLimitReached = false
    var rootUnavailable = false

    fun visit(file: File, depth: Int) {
        checkCancellation()
        if (visited >= maxEntries) { complete = false; entryLimitReached = true; return }
        visited++
        val attributes = try {
            Files.readAttributes(file.toPath(), BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
        } catch (_: java.io.IOException) { skipped++; complete = false; if (depth == 0) rootUnavailable = true; return }
          catch (_: SecurityException) { skipped++; complete = false; if (depth == 0) rootUnavailable = true; return }
        when {
            attributes.isSymbolicLink -> { skipped++; complete = false; if (depth == 0) rootUnavailable = true }
            attributes.isRegularFile -> {
                val size = attributes.size()
                if (size < 0 || bytes > Long.MAX_VALUE - size) { skipped++; complete = false }
                else { bytes += size; files++ }
            }
            attributes.isDirectory -> {
                if (depth >= 64) { skipped++; complete = false; depthLimitReached = true; return }
                try {
                    Files.newDirectoryStream(file.toPath()).use { children ->
                        for (child in children) {
                            checkCancellation()
                            if (visited >= maxEntries) { complete = false; entryLimitReached = true; break }
                            visit(child.toFile(), depth + 1)
                        }
                    }
                } catch (_: java.io.IOException) { skipped++; complete = false; if (depth == 0 && visited == 1) rootUnavailable = true }
                  catch (_: java.nio.file.DirectoryIteratorException) { skipped++; complete = false; if (depth == 0 && visited == 1) rootUnavailable = true }
                  catch (_: SecurityException) { skipped++; complete = false; if (depth == 0 && visited == 1) rootUnavailable = true }
            }
            else -> { skipped++; complete = false; if (depth == 0) rootUnavailable = true }
        }
    }

    visit(root, 0)
    checkCancellation()
    return LocalStorageUsage(bytes, files, visited, skipped, complete, entryLimitReached, depthLimitReached, rootUnavailable)
}

/** A missing optional directory is different from an unreadable directory. */
fun inspectOptionalStorage(root: File, maxEntries: Int = 20_000, checkCancellation: () -> Unit = {}): LocalStorageUsage {
    require(maxEntries in 1..100_000)
    checkCancellation()
    try {
        Files.readAttributes(root.toPath(), BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
    } catch (_: java.nio.file.NoSuchFileException) {
        checkCancellation()
        return LocalStorageUsage(0, 0, 0, 0, true)
    }
    catch (_: java.io.IOException) { return LocalStorageUsage(0, 0, 0, 1, false, rootUnavailable = true) }
    catch (_: SecurityException) { return LocalStorageUsage(0, 0, 0, 1, false, rootUnavailable = true) }
    return inspectLocalStorage(root, maxEntries, checkCancellation)
}
data class StorageUsageSummary(val observedBytes: Long, val complete: Boolean, val incompleteRoots: Int)
/** For disjoint roots only; partial totals are not full application size. */
fun summarizeStorageUsage(roots: List<LocalStorageUsage>): StorageUsageSummary {
    var total = 0L
    var incomplete = 0
    for (root in roots) {
        val invalidSize = root.observedBytes < 0 || root.observedBytes > Long.MAX_VALUE - total
        if (!root.complete || root.rootUnavailable || root.overlappingRoot ||
            root.entryLimitReached || root.depthLimitReached || root.skippedEntries > 0 || invalidSize) incomplete++
        if (!invalidSize) total += root.observedBytes
    }
    return StorageUsageSummary(total, roots.isNotEmpty() && incomplete == 0, incomplete)
}

/** Existing roots can have aliases in their ancestors (including Android data directories).
 * Resolve those aliases for overlap checks, but never resolve a symbolic-link root itself.
 * Missing roots resolve the nearest existing ancestor, so an alias cannot
 * hide an overlap. Unreadable roots retain their lexical identity.
 */
private fun storageRootIdentity(root: File): java.nio.file.Path {
    val path = root.toPath().toAbsolutePath()
    return try {
        val attributes = Files.readAttributes(path, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
        if (attributes.isSymbolicLink) path.normalize() else path.toRealPath()
    } catch (_: java.nio.file.NoSuchFileException) {
        // Resolve existing ancestors before appending missing components.
        // Do not normalize before resolution: alias/.. can differ physically.
        var ancestor = path.parent
        while (ancestor != null) {
            try {
                val real = ancestor.toRealPath()
                return real.resolve(ancestor.relativize(path)).normalize()
            } catch (_: java.nio.file.NoSuchFileException) {
                ancestor = ancestor.parent
            } catch (_: java.io.IOException) { break }
              catch (_: SecurityException) { break }
        }
        path.normalize()
    } catch (_: java.io.IOException) { path.normalize() }
      catch (_: SecurityException) { path.normalize() }
}

/** Shared entry budget across disjoint optional roots. Unvisited roots remain explicitly incomplete. */
fun <T> inspectOptionalStorageBatch(roots: List<Pair<T, File>>, maxEntries: Int = 20_000,
    checkCancellation: () -> Unit = {}): List<Pair<T, LocalStorageUsage>> {
    require(maxEntries in 1..100_000)
    var remaining = maxEntries
    val previousRoots = mutableListOf<java.nio.file.Path>()
    return roots.map { (label, root) ->
        checkCancellation()
        // Existing aliases must not make the same directory count twice.
        val path = storageRootIdentity(root)
        val overlap = previousRoots.any { path.startsWith(it) || it.startsWith(path) }
        val usage = when {
            overlap -> LocalStorageUsage(0, 0, 0, 0, false, overlappingRoot = true)
            remaining == 0 -> LocalStorageUsage(0, 0, 0, 0, false, entryLimitReached = true)
            else -> inspectOptionalStorage(root, remaining, checkCancellation)
        }
        if (!overlap) previousRoots.add(path)
        remaining -= usage.inspectedEntries
        label to usage
    }.also { checkCancellation() }
}
