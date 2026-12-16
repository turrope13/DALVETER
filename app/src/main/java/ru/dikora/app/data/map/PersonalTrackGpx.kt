package ru.dikora.app.data.map

import ru.dikora.app.data.CoordinateValidator
import java.math.BigDecimal
import java.io.OutputStream

/** Export the accepted geometry, not an inferred route. Monotonic time is not UTC. */
fun encodePersonalTrackGpx(snapshot: PersonalTrackSnapshot, checkCancellation: () -> Unit = {}): ByteArray {
    checkCancellation()
    require(snapshot.pointCount in 1..10_000 && snapshot.segments.size in 1..snapshot.pointCount) {
        "Нет записанных точек или превышен лимит трека"
    }
    require(snapshot.segments.all { it.isNotEmpty() } &&
        snapshot.segments.sumOf { it.size.toLong() } == snapshot.pointCount.toLong()) { "Некорректная структура трека" }
    val out = StringBuilder()
    fun appendBounded(s: String) {
        require(s.length <= MAX_ROUTE_DOCUMENT_BYTES - out.length) { "GPX превышает 4 МиБ" }
        out.append(s)
    }
    fun decimal(v: Double): String = BigDecimal.valueOf(v).stripTrailingZeros().toPlainString()
    appendBounded("<?xml version=\"1.0\" encoding=\"UTF-8\"?><gpx xmlns=\"http://www.topografix.com/GPX/1/1\" version=\"1.1\" creator=\"DALVETER\"><trk><name>DALVETER GPS</name>")
    var last: Long? = null
    for (segment in snapshot.segments) {
        appendBounded("<trkseg>")
        for (fix in segment) {
            checkCancellation()
            val p = fix.coordinates
            require(CoordinateValidator.isValid(p.latitude, p.longitude) && fix.elapsedNanos >= 0L &&
                last?.let { fix.elapsedNanos > it } != false && fix.accuracyMeters.isFinite() &&
                fix.accuracyMeters in 0f..50f) { "Некорректная точка трека" }
            last = fix.elapsedNanos
            // GPX 1.1 uses [-180, 180) for longitude. Keep the equivalent meridian.
            val lon = if (p.longitude == 180.0) -180.0 else p.longitude
            appendBounded("<trkpt lat=\"${decimal(p.latitude)}\" lon=\"${decimal(lon)}\"/>")
        }
        appendBounded("</trkseg>")
    }
    appendBounded("</trk></gpx>")
    // All generated characters are ASCII; the character budget is the byte budget.
    checkCancellation()
    return out.toString().toByteArray(Charsets.UTF_8).also { checkCancellation() }
}

/** Export only the revision explicitly reviewed before opening the destination picker.
 * Validate and encode before opening the destination. The source is read-only; a provider
 * can still leave a partial destination if writing or closing fails.
 */
fun exportReviewedPersonalTrackGpx(
    store: PersonalTrackStore,
    id: String,
    expectedRevision: String,
    openOutput: () -> OutputStream?
) {
    exportReviewedPersonalTrackGpx(store, id, expectedRevision, {}, openOutput)
}

fun exportReviewedPersonalTrackGpx(
    store: PersonalTrackStore,
    id: String,
    expectedRevision: String,
    checkCancellation: () -> Unit,
    openOutput: () -> OutputStream?
) {
    checkCancellation()
    val saved = checkNotNull(store.load(id)) { "Файл трека не найден" }
    check(saved.revision == expectedRevision) { "Трек изменился. Проверьте его повторно" }
    val bytes = encodePersonalTrackGpx(saved.snapshot, checkCancellation)
    checkCancellation()
    checkNotNull(openOutput()) { "Не удалось открыть файл GPX" }.use {
        checkCancellation()
        it.write(bytes)
        checkCancellation()
    }
    checkCancellation()
}
