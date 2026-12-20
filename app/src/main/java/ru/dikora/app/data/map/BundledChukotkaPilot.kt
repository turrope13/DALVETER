package ru.dikora.app.data.map

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.security.MessageDigest
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.tan

internal object BundledChukotkaPilot {
    private const val PACKAGE = "ru.dikora.app.chukotkapilot"
    private const val ACCEPTANCE_PACKAGE = "ru.dikora.app.acceptancepilot"
    const val ASSET_DIRECTORY = "map/chukotka-pilot"
    const val ATTRIBUTION = "© OpenStreetMap contributors · ODbL 1.0"
    private const val TILE_COUNT = 8192 // z13; only allow tiles with observed highway data.

    data class Point(val latitude: Double, val longitude: Double)
    data class Bounds(val south: Double, val west: Double, val north: Double, val east: Double)

    enum class Sample(
        val id: String,
        val title: String,
        val center: Point,
        val bounds: Bounds,
        val bytes: Int,
        val sha256: String,
        val occupiedZ13: Set<Pair<Int, Int>>,
    ) {
        ANADYR(
            "anadyr", "Анадырь", Point(64.734, 177.518), Bounds(64.64, 177.30, 64.83, 177.64),
            39353, "b9f78fa3b7d7a6dd7e72f1d4af9675949fbba0288dfd132cd24d219046438ecc",
            setOf(8134 to 2145, 8134 to 2146, 8134 to 2147, 8135 to 2145, 8135 to 2146, 8136 to 2145),
        ),
        PROVIDENIYA(
            "provideniya", "Провидения", Point(64.423, -173.225), Bounds(64.36, -173.38, 64.52, -173.10),
            21733, "962e24315876b84d492d2a82e2949c8937c52d8d9df10c6b4eb651f6e3fc8b0d",
            setOf(153 to 2162, 153 to 2163, 154 to 2161, 154 to 2162, 154 to 2163, 155 to 2161, 155 to 2162, 155 to 2163),
        ),
        UELEN(
            "uelen", "Уэлен", Point(66.159, -169.810), Bounds(66.09, -169.95, 66.23, -169.67),
            8645, "cb528445d59541b7082d76ffbd2498a70a06744c319c4bde493601c506d79063",
            setOf(230 to 2067, 230 to 2069, 231 to 2067, 231 to 2068, 231 to 2069, 232 to 2068, 232 to 2069),
        );

        val filename: String get() = "$id-roads-pilot.map"

        fun hasVerifiedTile(point: Point): Boolean {
            val (lat, lon) = point
            // No longitude wrapping: each fixture is independent and on only one side.
            if (lat !in bounds.south..bounds.north || lon !in bounds.west..bounds.east) return false
            val x = floor((lon + 180.0) / 360.0 * TILE_COUNT).toInt()
            val y = floor((1.0 - ln(tan(PI / 4.0 + Math.toRadians(lat) / 2.0)) / PI) / 2.0 * TILE_COUNT).toInt()
            return (x to y) in occupiedZ13
        }
    }

    /** Before the first explicit selection the screen renders its existing starter overview. */
    fun choices(
        debug: Boolean, applicationId: String, region: String?, starterAvailable: Boolean,
        userMapRequested: Boolean, foundPlace: Point?,
    ): List<Sample> {
        if (!debug || (applicationId != PACKAGE && applicationId != ACCEPTANCE_PACKAGE) || region != "RU-CHU" || !starterAvailable || userMapRequested) {
            return emptyList()
        }
        return if (foundPlace == null) Sample.entries else Sample.entries.filter { it.hasVerifiedTile(foundPlace) }
    }

    /** Only explicit pilot entry calls this, on IO. Never uses the installed-map catalog or viewport store. */
    @Synchronized
    @Throws(IOException::class)
    fun materialize(sample: Sample, directory: File, openAsset: () -> InputStream): File {
        val content = ByteArray(sample.bytes)
        openAsset().use { source ->
            var offset = 0
            while (offset < content.size) {
                val count = source.read(content, offset, content.size - offset)
                if (count <= 0) throw IOException("Incomplete bundled map")
                offset += count
            }
            if (source.read() != -1) throw IOException("Oversized bundled map")
        }
        if (digest(content) != sample.sha256) throw IOException("Unverified bundled map")

        if ((!directory.isDirectory && !directory.mkdirs()) || Files.isSymbolicLink(directory.toPath())) {
            throw IOException("Pilot cache unavailable")
        }
        val target = directory.resolve(sample.filename).toPath()
        val staging = directory.resolve(".${sample.filename}.new").toPath()
        // A killed process may leave one bounded staging file per fixture, never an installed map.
        Files.deleteIfExists(staging)
        if (Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS) && Files.size(target) == content.size.toLong() &&
            Files.readAllBytes(target).contentEquals(content)
        ) return target.toFile()
        try {
            Files.write(staging, content, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)
            Files.move(staging, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } finally {
            Files.deleteIfExists(staging)
        }
        return target.toFile()
    }

    private fun digest(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(it.toInt() and 0xff) }
}
