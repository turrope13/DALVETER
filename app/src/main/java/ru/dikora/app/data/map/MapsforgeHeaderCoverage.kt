package ru.dikora.app.data.map

/**
 * Reads only magic, remaining-header size, file version and the four microdegree ints.
 * Does not open MapFile, read tiles, or claim renderer coverage.
 */
internal fun readMapsforgeHeaderCoverage(header: ByteArray): OfflineMapCoverage? {
    val magic = MAPSFORGE_MAGIC.toByteArray(Charsets.US_ASCII)
    if (header.size < 60 || !header.copyOfRange(0, magic.size).contentEquals(magic)) return null
    fun beInt(offset: Int): Int =
        (header[offset].toInt() and 0xff shl 24) or
            (header[offset + 1].toInt() and 0xff shl 16) or
            (header[offset + 2].toInt() and 0xff shl 8) or
            (header[offset + 3].toInt() and 0xff)
    val remaining = beInt(20)
    if (remaining !in 70..1_000_000) return null
    val version = beInt(24)
    if (version !in 3..5) return null
    return coverageFromLinearHeaderBounds(
        beInt(44) / 1_000_000.0,
        beInt(48) / 1_000_000.0,
        beInt(52) / 1_000_000.0,
        beInt(56) / 1_000_000.0,
    ).takeIf { it.valid }
}
