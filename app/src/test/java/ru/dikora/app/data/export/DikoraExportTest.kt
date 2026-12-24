package ru.dikora.app.data.export

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.fail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.json.JSONObject
import android.graphics.Bitmap
import ru.dikora.app.data.journal.JournalEventEntity
import ru.dikora.app.data.journal.JournalEventType
import ru.dikora.app.data.journal.JournalEventWithPhotos
import ru.dikora.app.data.journal.JournalPhotoEntity
import ru.dikora.app.data.journal.OutingEntity
import ru.dikora.app.data.journal.OutingKind
import ru.dikora.app.data.journal.OutingWithEvents
import ru.dikora.app.ui.components.ExportRequestGate
import ru.dikora.app.ui.components.launchSafAfterConfirmation
import ru.dikora.app.ui.components.privacySummaryLines
import ru.dikora.app.ui.components.EXPORT_PRIVACY_WARNING
import ru.dikora.app.ui.components.EXPORT_CONFIRM_BUTTON
import ru.dikora.app.ui.components.EXPORT_CANCEL_BUTTON
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.time.Instant
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DikoraExportTest {
    @Test fun writesVersionedManifestWithExplicitMimeTypesAndStableRecordId() {
        val photo = Files.createTempFile("dikora-manifest-photo", ".jpg").toFile().apply { writeBytes(jpegBytes()) }
        try {
            val archive = write(record(listOf(attachment(photo, "photos/0001.jpg"))))
            val files = unzip(archive)
            val manifest = files.getValue("manifest.json").toString(StandardCharsets.UTF_8)
            assertTrue(manifest.contains("\"format\": \"DIKORA Export\""))
            assertTrue(manifest.contains("\"formatVersion\": 1"))
            assertTrue(manifest.contains("\"module\": \"MAP\""))
            assertTrue(manifest.contains("\"recordType\": \"PLACE\""))
            assertTrue(manifest.contains("\"recordId\": \"stable-place-id\""))
            assertTrue(manifest.contains("\"exportedAt\": \"2026-12-05T00:00:00Z\""))
            assertTrue(manifest.contains("\"mimeType\": \"application/json\""))
            assertTrue(manifest.contains("\"mimeType\": \"image/jpeg\""))
            val recordJson = files.getValue("record.json").toString(StandardCharsets.UTF_8)
            assertTrue(recordJson.contains("\"path\":\"photos/0001.jpg\""))
        } finally { photo.delete() }
    }

    @Test fun acceptsOnlySafeGeneratedZipPaths() {
        assertTrue(DikoraExportFormat.isSafeArchivePath("photos/0001.jpg"))
        assertFalse(DikoraExportFormat.isSafeArchivePath("../private.jpg"))
        assertFalse(DikoraExportFormat.isSafeArchivePath("photos/../../secret"))
        assertFalse(DikoraExportFormat.isSafeArchivePath("/absolute/file"))
        assertFalse(DikoraExportFormat.isSafeArchivePath("photos\\..\\secret"))
        val output = CloseTrackingOutputStream()
        val unsafe = record(listOf(attachment(File("unused"), "photos/../secret.jpg")))
        runCatching { DikoraExportFormat.write(output, unsafe) }
        assertTrue(output.closed)
    }

    @Test fun writesRecordWhenThereAreNoPhotos() {
        val files = unzip(write(record().copy(attachments = emptyList())))
        assertEquals(setOf("manifest.json", "record.json"), files.keys)
        assertFalse(files.getValue("manifest.json").toString(StandardCharsets.UTF_8).contains("photos/"))
    }

    @Test fun exportsMultiplePhotosWithIndependentSafeNames() {
        val temp = Files.createTempDirectory("dikora-export-test").toFile()
        try {
            val first = File(temp, "one.jpg").apply { writeBytes(jpegBytes()) }
            val second = File(temp, "two.png").apply { writeBytes(pngBytes()) }
            val value = record(listOf(
                DikoraExportAttachment(first, "photos/0001.jpg", "image/jpeg"),
                DikoraExportAttachment(second, "photos/0002.png", "image/png")
            ))
            val files = unzip(write(value))
            assertEquals(setOf("manifest.json", "record.json", "photos/0001.jpg", "photos/0002.png"), files.keys)
            val manifestEntries = JSONObject(files.getValue("manifest.json").toString(StandardCharsets.UTF_8))
                .getJSONArray("entries")
            val declared = (0 until manifestEntries.length()).map { manifestEntries.getJSONObject(it).getString("path") }.toSet()
            assertEquals(files.keys - "manifest.json", declared)
            assertTrue(files.getValue("photos/0001.jpg").take(3).toByteArray().contentEquals(byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte())))
            assertTrue(files.getValue("photos/0002.png").take(8).toByteArray().contentEquals(pngBytes().take(8).toByteArray()))
        } finally { temp.deleteRecursively() }
    }

    @Test fun missingPhotoIsReportedAndDestinationStreamIsClosed() {
        val output = CloseTrackingOutputStream()
        val missing = File("/definitely-not-a-dikora-export-photo.jpg")
        try {
            DikoraExportFormat.write(output, record(listOf(attachment(missing, "photos/0001.jpg"))))
            throw AssertionError("expected missing source failure")
        } catch (_: MissingExportFileException) {
            assertTrue(output.closed)
        }
    }

    @Test fun rejectsEmptyUnknownAndMismatchedPhotoContentBeforeArchiveEntries() {
        val emptySource = object : DikoraExportSource {
            override fun isAvailable() = true
            override fun open(): InputStream = ByteArrayInputStream(byteArrayOf())
        }
        val emptyOutput = CloseTrackingOutputStream()
        try {
            DikoraExportFormat.write(emptyOutput, record(listOf(DikoraExportAttachment(emptySource, "photos/0001.jpg", "image/jpeg"))))
            throw AssertionError("expected empty photo failure")
        } catch (_: EmptyExportPhotoException) {
            assertTrue(emptyOutput.closed)
        }
        val unknownSource = object : DikoraExportSource {
            override fun isAvailable() = true
            override fun open(): InputStream = ByteArrayInputStream("not an image".toByteArray())
        }
        try {
            DikoraExportFormat.preflight(record(listOf(DikoraExportAttachment(unknownSource, "photos/0001.jpg", "image/jpeg"))))
            throw AssertionError("expected unsupported signature failure")
        } catch (_: UnsupportedExportImageException) { }

        val temp = Files.createTempFile("dikora-mime-mismatch", ".png").toFile().apply { writeBytes(jpegBytes()) }
        try {
            runCatching {
                DikoraExportFormat.preflight(record(listOf(DikoraExportAttachment(temp, "photos/0001.png", "image/png"))))
            }.onSuccess { throw AssertionError("expected MIME/signature mismatch") }
        } finally { temp.delete() }
    }

    @Test
    @Config(sdk = [26])
    fun refusesImageExportOnApi26WithoutAttemptingFallbackDecode() {
        val failure = runCatching { ExportImageVerifier.validate(source(jpegBytes()), "image/jpeg", "photos/0001.jpg") }.exceptionOrNull()
        assertTrue(failure is UnsupportedExportImageException)
        assertTrue(failure?.message.orEmpty().contains("API 26-27"))
    }

    @Test
    @Config(sdk = [27])
    fun refusesImageExportOnApi27WithoutAttemptingFallbackDecode() {
        val failure = runCatching { ExportImageVerifier.validate(source(jpegBytes()), "image/jpeg", "photos/0001.jpg") }.exceptionOrNull()
        assertTrue(failure is UnsupportedExportImageException)
        assertTrue(failure?.message.orEmpty().contains("API 26-27"))
    }

    @Test fun probesRejectTruncatedRasterHeadersAndInvalidBmffLengths() {
        assertProbeRejects(byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte()))
        assertRejected(byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a), "image/png", "photos/0001.png")
        assertRejected("GIF89a".toByteArray(), "image/gif", "photos/0001.gif")
        assertProbeRejects("RIFF\u0004\u0000\u0000\u0000WEBP".toByteArray(Charsets.US_ASCII))
        assertProbeRejects("BM".toByteArray(Charsets.US_ASCII))
        assertRejected(byteArrayOf('I'.code.toByte(), 'I'.code.toByte(), 42, 0), "image/tiff", "photos/0001.tif")

        val invalidBox = byteArrayOf(0, 0, 1, 0, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte())
        assertProbeRejects(invalidBox)
    }

    @Test fun isoBmffBrandSelectionDoesNotConfuseAvifMif1OrAllowAmbiguousBrands() {
        val avifWithGenericHeifCompatibleBrand = source(isoFtyp("avif", "avif", "mif1"))
        assertEquals(ExportImageFormat.AVIF, ExportImageVerifier.probe(avifWithGenericHeifCompatibleBrand))
        val ambiguous = source(isoFtyp("avif", "mif1", "heic"))
        assertRejectedProbe(ambiguous)
        val genericMajorWithAvif = source(isoFtyp("mif1", "avif"))
        assertRejectedProbe(genericMajorWithAvif)
    }

    @Test fun rejectsAttachmentSetThatDoesNotMatchRecordJsonAndManifest() {
        val temp = Files.createTempFile("dikora-path-mismatch", ".jpg").toFile().apply { writeBytes(jpegBytes()) }
        try {
            val mismatched = record(listOf(attachment(temp, "photos/0002.jpg"))).copy(
                json = "{\"name\":\"Пример\",\"photos\":[{\"path\":\"photos/0001.jpg\",\"mimeType\":\"image/jpeg\"}]}"
            )
            runCatching { DikoraExportFormat.preflight(mismatched) }
                .onSuccess { throw AssertionError("expected record/manifest path mismatch") }
        } finally { temp.delete() }
    }

    @Test fun journalExportIncludesPhotosWithNullAndDanglingEventIds() {
        val outing = OutingEntity(id = "outing-1", kind = OutingKind.FISHING, title = "Выезд", startedAt = 1L)
        val event = JournalEventEntity(id = "event-1", outingId = outing.id, type = JournalEventType.NOTE, title = "Заметка")
        val photos = listOf(
            JournalPhotoEntity(id = "linked", outingId = outing.id, eventId = event.id, localFileName = "linked.jpg", mimeType = "image/jpeg"),
            JournalPhotoEntity(id = "orphan", outingId = outing.id, eventId = null, localFileName = "orphan.png", mimeType = "image/png"),
            JournalPhotoEntity(id = "dangling", outingId = outing.id, eventId = "removed-event", localFileName = "dangling.gif", mimeType = "image/gif")
        )
        val record = journalExportRecord(
            OutingWithEvents(outing, listOf(JournalEventWithPhotos(event, emptyList()))),
            gear = null,
            photoFile = { File(it) },
            allPhotos = photos
        )
        assertEquals(3, record.attachments.size)
        val json = JSONObject(record.json)
        assertEquals(2, json.getJSONArray("unassignedPhotos").length())
        assertEquals(1, json.getJSONArray("events").getJSONObject(0).getJSONArray("photos").length())
    }

    @Test fun applicationCoordinatorGateRejectsSecondScreenAndReleasesByRequestToken() {
        var savedPickerToken: String? = null
        val gate = ExportRequestGate(null) { savedPickerToken = it }
        val first = LocalExportRequest("MAP", "PLACE", "place-1", "MAP-place")
        val secondScreen = LocalExportRequest("SAFETY", "PLAN", "plan-2", "SAFETY-plan")
        val firstToken = gate.begin(first)
        assertTrue(firstToken != null)
        assertEquals(null, savedPickerToken)
        assertEquals(null, gate.begin(secondScreen))
        assertTrue(gate.isActive)
        var launcherCalls = 0
        assertFalse(launchSafAfterConfirmation(gate, requireNotNull(firstToken)) { launcherCalls++ })
        assertEquals(0, launcherCalls)
        assertTrue(gate.acceptConfirmation(requireNotNull(firstToken)))
        assertTrue(launchSafAfterConfirmation(gate, requireNotNull(firstToken)) { launcherCalls++ })
        assertEquals(1, launcherCalls)
        assertEquals(firstToken, savedPickerToken)
        assertTrue(gate.markResultReceived(requireNotNull(firstToken), "content://saf/result-1"))
        assertFalse(gate.markResultReceived(requireNotNull(firstToken), "content://saf/result-1"))
        assertTrue(gate.isClaimedResult(requireNotNull(firstToken), "content://saf/result-1"))
        assertFalse(gate.isClaimedResult(requireNotNull(firstToken), "content://saf/other"))
        assertEquals(null, savedPickerToken)
        assertTrue(gate.isActive)
        gate.complete("stale-token")
        assertTrue(gate.isActive)
        gate.complete(firstToken)
        assertFalse(gate.isActive)
        val nextToken = gate.begin(secondScreen)
        assertTrue(nextToken != null)
        assertFalse(gate.markResultReceived(requireNotNull(firstToken)))
        gate.complete(firstToken)
        assertTrue(gate.isActive)
        gate.complete(nextToken)
    }

    @Test fun longNameKeepsExportRequestUsableAfterThePicker() {
        var persisted: String? = null
        val gate = ExportRequestGate(null) { persisted = it }
        val request = LocalExportRequest("PLANNER", "PLAN", "plan-123", "PLANNER-" + "Ж".repeat(300))
        val token = requireNotNull(gate.begin(request))
        assertTrue(gate.acceptConfirmation(token))
        assertTrue(launchSafAfterConfirmation(gate, token) {})
        assertEquals(token, persisted)
        assertTrue(gate.markResultReceived(token, "content://saf/long-title"))
        assertEquals(request.copy(suggestedFileName = request.suggestedFileName.take(160)),
            LocalExportRequest.decode(requireNotNull(gate.currentToken())))

        val unicode = request.copy(suggestedFileName = "n".repeat(159) + "🧭" + "tail")
        assertEquals("n".repeat(159), LocalExportRequest.decode(unicode.encode())?.suggestedFileName)
    }

    @Test fun repeatedExportOfSameRecordUsesIndependentOperationTokens() {
        var persisted: String? = null
        val gate = ExportRequestGate(null) { persisted = it }
        val request = LocalExportRequest("MAP", "PLACE", "same-place", "MAP-place")
        val first = requireNotNull(gate.begin(request))
        gate.complete(first)
        val second = requireNotNull(gate.begin(request))
        assertTrue(first != second)
        assertEquals(request, LocalExportRequest.decode(second))
        gate.complete(first)
        assertTrue(gate.isActive)
        assertFalse(gate.acceptConfirmation(first))
        assertTrue(gate.acceptConfirmation(second))
        assertTrue(launchSafAfterConfirmation(gate, second) {})
        assertEquals(second, persisted)
        assertFalse(gate.markResultReceived(first, "content://saf/stale"))
        assertTrue(gate.markResultReceived(second, "content://saf/new"))
        gate.complete(second)
        assertFalse(gate.isActive)
    }

    @Test fun privacyConfirmationTextNamesPlaintextPrivateDataCoordinatesAndBothActions() {
        assertTrue(EXPORT_PRIVACY_WARNING.contains("не зашифрован"))
        assertTrue(EXPORT_PRIVACY_WARNING.contains("личные записи"))
        assertTrue(EXPORT_PRIVACY_WARNING.contains("точные координаты"))
        assertTrue(EXPORT_PRIVACY_WARNING.contains("контролируется уже не только"))
        assertEquals("Продолжить экспорт", EXPORT_CONFIRM_BUTTON)
        assertEquals("Отмена", EXPORT_CANCEL_BUTTON)
    }

    @Test fun cancelingPrivacyConfirmationReleasesGateWithoutLaunchingSaf() {
        var persistedPickerToken: String? = null
        var launcherCalls = 0
        val gate = ExportRequestGate(null) { persistedPickerToken = it }
        val token = requireNotNull(gate.begin(LocalExportRequest("MAP", "PLACE", "place-cancel", "MAP-place")))

        assertTrue(gate.cancelConfirmation(token))
        assertFalse(gate.isActive)
        assertEquals(null, persistedPickerToken)
        assertFalse(launchSafAfterConfirmation(gate, token) { launcherCalls++ })
        assertEquals(0, launcherCalls)
    }

    @Test fun coordinatorRestoresPendingPickerTokenAfterActivityRecreation() {
        var persisted: String? = null
        val request = LocalExportRequest("JOURNAL", "OUTING", "outing-restore", "JOURNAL-trip")
        val original = ExportRequestGate(null) { persisted = it }
        val token = original.begin(request)
        assertTrue(original.acceptConfirmation(requireNotNull(token)))
        assertTrue(launchSafAfterConfirmation(original, requireNotNull(token)) { })
        val recreated = ExportRequestGate(persisted) { persisted = it }
        assertTrue(recreated.isActive)
        assertEquals(request, LocalExportRequest.decode(recreated.currentToken().orEmpty()))
        assertTrue(recreated.markResultReceived(requireNotNull(token)))
        assertFalse(recreated.markResultReceived(requireNotNull(token)))
        assertEquals(null, persisted)
        recreated.complete(token)
        assertFalse(recreated.isActive)
    }

    @Test fun compactRequestSurvivesSerializationWithoutCarryingPayload() {
        val original = LocalExportRequest("KNOWLEDGE", "PERSONAL_RECORD", "retired-article", "KNOWLEDGE-retired", true)
        assertEquals(original, LocalExportRequest.decode(original.encode()))
        assertEquals(null, LocalExportRequest.decode("{malformed"))
    }

    @Test fun safCancellationIsNotReportedAsExportSuccess() {
        assertEquals(SafExportOutcome.CANCELLED, DikoraExportFormat.safOutcome(false))
        assertEquals(SafExportOutcome.DESTINATION_SELECTED, DikoraExportFormat.safOutcome(true))
    }

    @Test fun writeFailureClosesDestination() {
        val output = FailingOutputStream()
        runCatching { DikoraExportFormat.write(output, record()) }
        assertTrue(output.closed)
    }

    @Test fun successfulExportClosesDestinationAndDoesNotChangeSourceData() {
        val temp = Files.createTempDirectory("dikora-export-test").toFile()
        try {
            val source = File(temp, "source.jpg").apply { writeBytes(jpegBytes()) }
            val before = source.readBytes()
            val output = CloseTrackingOutputStream()
            DikoraExportFormat.write(output, record(listOf(attachment(source, "photos/0001.jpg"))))
            assertTrue(output.closed)
            assertTrue(before.contentEquals(source.readBytes()))
            assertEquals(before.toList(), unzip(output.toByteArray()).getValue("photos/0001.jpg").toList())
        } finally { temp.deleteRecursively() }
    }

    @Test fun sourceMutationAfterPreflightIsDetectedDuringZipCopy() {
        val directory = Files.createTempDirectory("dikora-source-mutation").toFile()
        val source = File(directory, "source.jpg").apply { writeBytes(jpegBytes()) }
        try {
            val record = record(listOf(attachment(source, "photos/0001.jpg")))
            val prepared = DikoraExportFormat.prepare(record)
            source.appendBytes(byteArrayOf(0x01, 0x02, 0x03))
            val output = CloseTrackingOutputStream()
            runCatching { DikoraExportFormat.writePrepared(output, prepared) }
                .onSuccess { throw AssertionError("Expected changed source bytes to be rejected.") }
            assertTrue(output.closed)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test fun sourceReadFailureDoesNotLeaveOutputOpen() {
        val output = CloseTrackingOutputStream()
        val valid = jpegBytes()
        var opens = 0
        val brokenDuringCopy = object : DikoraExportSource {
            override fun isAvailable() = true
            override fun open(): InputStream {
                opens++
                if (opens < 2) return ByteArrayInputStream(valid)
                return object : InputStream() {
                    var offset = 0
                    override fun read(): Int {
                        if (offset >= minOf(valid.size, 24)) throw IOException("synthetic mid-copy failure")
                        return valid[offset++].toInt() and 0xff
                    }
                    override fun read(buffer: ByteArray, start: Int, length: Int): Int {
                        if (offset >= minOf(valid.size, 24)) throw IOException("synthetic mid-copy failure")
                        val count = minOf(length, 24 - offset)
                        valid.copyInto(buffer, start, offset, offset + count)
                        offset += count
                        return count
                    }
                }
            }
        }
        try {
            DikoraExportFormat.write(output, record(listOf(DikoraExportAttachment(brokenDuringCopy, "photos/0001.jpg", "image/jpeg"))))
            throw AssertionError("expected source read failure")
        } catch (_: ExportSourceReadException) {
            assertTrue(output.closed)
        }
    }

    private fun record(attachments: List<DikoraExportAttachment> = emptyList()): DikoraExportRecord {
        val photos = attachments.joinToString(",", prefix = "[", postfix = "]") {
            "{\"path\":\"${it.archivePath}\",\"mimeType\":\"${it.mimeType}\"}"
        }
        val json = if (attachments.isEmpty()) "{\"name\":\"Пример\"}" else "{\"name\":\"Пример\",\"photos\":$photos}"
        return DikoraExportRecord("MAP", "PLACE", "stable-place-id", json, attachments)
    }

    private fun attachment(file: File, path: String) = DikoraExportAttachment(file, path, "image/jpeg")

    @Test
    fun structuralDecodeAndReceiptUseTheFirstOrdinaryPhotoOnly() {
        val first = jpegBytes()
        val later = pngBytes()
        var opens = 0
        val changing = object : DikoraExportSource {
            override fun isAvailable() = true
            override fun lengthBytes(): Long? = null
            override fun open(): java.io.InputStream = ByteArrayInputStream(if (++opens == 1) first else later)
        }
        val receipt = ExportImageVerifier.validate(changing, "image/jpeg", "photos/0001.jpg")
        assertEquals(1, opens)
        assertEquals(ExportImageFormat.JPEG, receipt.format)
        assertEquals(first.size.toLong(), receipt.byteCount)
        assertArrayEquals(java.security.MessageDigest.getInstance("SHA-256").digest(first), receipt.sha256)
        val copied = ByteArrayOutputStream()
        ExportImageVerifier.copyIfUnchanged(source(first), receipt, copied)
        assertArrayEquals(first, copied.toByteArray())
        try {
            ExportImageVerifier.copyIfUnchanged(changing, receipt, ByteArrayOutputStream())
            fail("A different ordinary photo must not satisfy the receipt.")
        } catch (_: java.io.IOException) { /* expected */ }
        assertEquals(2, opens)
    }

    @Test
    fun cancelledSnapshotClosesTheOnlySourceStream() {
        val bytes = jpegBytes()
        var closed = false
        var opened = false
        val cancellable = object : DikoraExportSource {
            override fun isAvailable() = true
            override fun lengthBytes(): Long? = null
            override fun open(): java.io.InputStream {
                opened = true
                return object : ByteArrayInputStream(bytes) {
                    override fun close() { closed = true; super.close() }
                }
            }
        }
        try {
            ExportImageVerifier.validate(cancellable, "image/jpeg", "photos/0001.jpg") {
                if (opened) throw java.util.concurrent.CancellationException("synthetic cancellation")
            }
            fail("Expected the original cancellation.")
        } catch (_: java.util.concurrent.CancellationException) { /* expected */ }
        assertTrue(closed)
    }

    private fun source(bytes: ByteArray) = object : DikoraExportSource {
        override fun isAvailable() = true
        override fun lengthBytes() = bytes.size.toLong()
        override fun open(): InputStream = ByteArrayInputStream(bytes)
    }

    @Test
    fun webpProbeRequiresSingleLeadingExtendedHeader() {
        val image = webpChunk("VP8 ", vp8Keyframe(2, 2))
        val extended = webpChunk("VP8X", vp8xCanvas(2, 2))
        val animated = webpChunk("VP8X", byteArrayOf(0x02) + ByteArray(9))
        assertEquals(ExportImageFormat.WEBP, ExportImageVerifier.probe(source(webpFile(image))))
        assertEquals(ExportImageFormat.WEBP, ExportImageVerifier.probe(source(webpFile(extended + image))))
        assertProbeRejects(webpFile(image + extended))
        assertProbeRejects(webpFile(extended + extended + image))
        assertProbeRejects(webpFile(animated + image))
    }

    @Test
    fun webpProbeRejectsOversizedCanvasAndReservedFlags() {
        val image = webpChunk("VP8 ", vp8Keyframe(2, 2))
        val huge = ByteArray(10)
        huge[4] = 0xff.toByte()
        huge[5] = 0xff.toByte()
        huge[6] = 0xff.toByte()
        assertProbeRejects(webpFile(webpChunk("VP8X", huge) + image))
        val reserved = ByteArray(10)
        reserved[0] = 0x80.toByte()
        assertProbeRejects(webpFile(webpChunk("VP8X", reserved) + image))
    }

    @Test
    fun webpProbeRejectsUnsafeBitstreamGeometry() {
        assertEquals(
            ExportImageFormat.WEBP,
            ExportImageVerifier.probe(source(webpFile(webpChunk("VP8 ", vp8Keyframe(2, 2))))),
        )
        assertEquals(
            ExportImageFormat.WEBP,
            ExportImageVerifier.probe(source(webpFile(webpChunk("VP8L", vp8lFrame(2, 2))))),
        )
        assertProbeRejects(webpFile(webpChunk("VP8 ", byteArrayOf(1, 2, 3, 4))))
        assertProbeRejects(webpFile(webpChunk("VP8 ", vp8Keyframe(16383, 16383))))
        assertProbeRejects(webpFile(webpChunk("VP8L", vp8lFrame(16383, 16383))))
    }

    @Test
    fun webpProbeRejectsCanvasThatDoesNotMatchTheFrame() {
        val image = webpChunk("VP8 ", vp8Keyframe(2, 2))
        val lossless = webpChunk("VP8L", vp8lFrame(2, 2))
        assertEquals(
            ExportImageFormat.WEBP,
            ExportImageVerifier.probe(source(webpFile(webpChunk("VP8X", vp8xCanvas(2, 2)) + image))),
        )
        assertEquals(
            ExportImageFormat.WEBP,
            ExportImageVerifier.probe(source(webpFile(webpChunk("VP8X", vp8xCanvas(2, 2)) + lossless))),
        )
        assertProbeRejects(webpFile(webpChunk("VP8X", vp8xCanvas(4, 2)) + image))
    }

    @Test
    fun webpProbeKeepsChunkAlignmentAfterOddMetadataAndLosslessFrame() {
        val extended = webpChunk("VP8X", vp8xCanvas(3, 2))
        val leading = webpChunk("JUNK", byteArrayOf(7))
        val frame = webpChunk("VP8L", vp8lFrame(3, 2))
        val trailing = webpChunk("JUNK", byteArrayOf(1, 2, 3))
        val image = source(webpFile(extended + leading + frame + trailing))
        assertEquals(ExportImageFormat.WEBP, ExportImageVerifier.probe(image))
    }

    private fun vp8xCanvas(width: Int, height: Int): ByteArray {
        val canvasWidth = width - 1
        val canvasHeight = height - 1
        return byteArrayOf(
            0, 0, 0, 0,
            canvasWidth.toByte(), (canvasWidth ushr 8).toByte(), (canvasWidth ushr 16).toByte(),
            canvasHeight.toByte(), (canvasHeight ushr 8).toByte(), (canvasHeight ushr 16).toByte(),
        )
    }

    private fun vp8Keyframe(width: Int, height: Int): ByteArray = byteArrayOf(
        0, 0, 0, 0x9d.toByte(), 1, 0x2a,
        width.toByte(), (width ushr 8).toByte(),
        height.toByte(), (height ushr 8).toByte(),
    )

    private fun vp8lFrame(width: Int, height: Int): ByteArray {
        val packed = (width - 1) or ((height - 1) shl 14)
        return byteArrayOf(
            0x2f,
            packed.toByte(), (packed ushr 8).toByte(), (packed ushr 16).toByte(), (packed ushr 24).toByte(),
        )
    }

    private fun webpChunk(type: String, data: ByteArray): ByteArray {
        val padded = data.size + (data.size and 1)
        val out = ByteArray(8 + padded)
        type.toByteArray(Charsets.US_ASCII).copyInto(out, 0)
        val size = data.size
        out[4] = size.toByte()
        out[5] = (size ushr 8).toByte()
        out[6] = (size ushr 16).toByte()
        out[7] = (size ushr 24).toByte()
        data.copyInto(out, 8)
        return out
    }

    private fun webpFile(chunks: ByteArray): ByteArray {
        val payload = "WEBP".toByteArray(Charsets.US_ASCII) + chunks
        val out = ByteArray(8 + payload.size)
        "RIFF".toByteArray(Charsets.US_ASCII).copyInto(out, 0)
        val size = payload.size
        out[4] = size.toByte()
        out[5] = (size ushr 8).toByte()
        out[6] = (size ushr 16).toByte()
        out[7] = (size ushr 24).toByte()
        payload.copyInto(out, 8)
        return out
    }


    private fun assertProbeRejects(bytes: ByteArray) = assertRejectedProbe(source(bytes))
    private fun assertRejectedProbe(source: DikoraExportSource) {
        runCatching { ExportImageVerifier.probe(source) }
            .onSuccess { throw AssertionError("Expected malformed or ambiguous image to be rejected.") }
    }

    private fun assertRejected(bytes: ByteArray, mime: String, path: String) {
        runCatching { ExportImageVerifier.validate(source(bytes), mime, path) }
            .onSuccess { throw AssertionError("Expected truncated or unsupported image to be rejected.") }
    }

    private fun isoFtyp(major: String, vararg compatible: String): ByteArray {
        val size = 16 + compatible.size * 4
        return ByteArray(size).also { box ->
            box[0] = (size ushr 24).toByte(); box[1] = (size ushr 16).toByte()
            box[2] = (size ushr 8).toByte(); box[3] = size.toByte()
            "ftyp".toByteArray(Charsets.US_ASCII).copyInto(box, 4)
            major.toByteArray(Charsets.US_ASCII).copyInto(box, 8)
            compatible.forEachIndexed { index, brand -> brand.toByteArray(Charsets.US_ASCII).copyInto(box, 16 + index * 4) }
        }
    }
    private fun jpegBytes() = encodedBitmap(Bitmap.CompressFormat.JPEG)
    private fun pngBytes() = encodedBitmap(Bitmap.CompressFormat.PNG)
    private fun encodedBitmap(format: Bitmap.CompressFormat): ByteArray {
        val bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        return try {
            ByteArrayOutputStream().also { output ->
                check(bitmap.compress(format, 92, output)) { "Could not create an image test fixture." }
            }.toByteArray()
        } finally {
            bitmap.recycle()
        }
    }

    private fun write(record: DikoraExportRecord): ByteArray {
        val output = ByteArrayOutputStream()
        DikoraExportFormat.write(output, record, Instant.parse("2026-12-05T00:00:00Z"))
        return output.toByteArray()
    }

    private fun unzip(archive: ByteArray): Map<String, ByteArray> = ZipInputStream(ByteArrayInputStream(archive), StandardCharsets.UTF_8).use { zip ->
        buildMap {
            while (true) {
                val entry = zip.nextEntry ?: break
                put(entry.name, zip.readBytes())
                zip.closeEntry()
            }
        }
    }

    private open class CloseTrackingOutputStream : ByteArrayOutputStream() {
        var closed = false
        override fun close() { closed = true; super.close() }
    }

    private class FailingOutputStream : OutputStream() {
        var closed = false
        override fun write(value: Int) { throw IOException("synthetic write failure") }
        override fun write(buffer: ByteArray, offset: Int, length: Int) { throw IOException("synthetic write failure") }
        override fun close() { closed = true }
    }

    @Test fun bmpProbeRejectsUnsafeGeometryAndCompression() {
        val valid = bmpFile(width = 2, height = 2, compression = 0)
        assertEquals(ExportImageFormat.BMP, ExportImageVerifier.probe(source(valid)))
        assertProbeRejects(bmpFile(width = 200_000, height = 2, compression = 0))
        assertProbeRejects(bmpFile(width = 2, height = 2, compression = 1))
    }

    @Test fun jpegProbeRejectsOversizedFrame() {
        assertEquals(ExportImageFormat.JPEG, ExportImageVerifier.probe(source(jpegFrame(2, 2))))
        assertProbeRejects(jpegFrame(20_000, 20_000))
        assertProbeRejects(jpegFrame(0, 2))
        assertEquals(ExportImageFormat.JPEG, ExportImageVerifier.probe(source(jpegFrame(256, 128))))
    }

    @Test fun jpegProbeRequiresACompletedScan() {
        val image = jpegBytes()
        assertEquals(ExportImageFormat.JPEG, ExportImageVerifier.probe(source(image)))
        assertProbeRejects(image.copyOf(image.size - 1))
        assertProbeRejects(image + byteArrayOf(0))
        assertProbeRejects(byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte(), 0xd9.toByte()))
    }

    @Test fun jpegProbeRejectsTrailingBytesEvenWhenSourceUnderreportsLength() {
        val jpeg = byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte(), 0xda.toByte(),
            0, 2, 1, 0xff.toByte(), 0xd9.toByte())
        val misleading = object : DikoraExportSource {
            override fun isAvailable() = true
            override fun lengthBytes(): Long = jpeg.size.toLong()
            override fun open(): java.io.InputStream = (jpeg + byteArrayOf(1)).inputStream()
        }
        org.junit.Assert.assertThrows(UnsupportedExportImageException::class.java) {
            ExportImageVerifier.probe(misleading)
        }
    }

    @Test fun pngProbeRejectsUnsafeIhdrGeometry() {
        val original = pngBytes()
        assertEquals(ExportImageFormat.PNG, ExportImageVerifier.probe(source(original)))
        val huge = original.copyOf()
        // IHDR width is the first 4 payload bytes after the 8-byte signature and 8-byte chunk header.
        huge[16] = 0; huge[17] = 0x01; huge[18] = 0x86.toByte(); huge[19] = 0xa1.toByte()
        val crc = java.util.zip.CRC32()
        crc.update(huge, 12, 4 + 13)
        val value = crc.value.toInt()
        huge[29] = (value ushr 24).toByte(); huge[30] = (value ushr 16).toByte()
        huge[31] = (value ushr 8).toByte(); huge[32] = value.toByte()
        assertProbeRejects(huge)
    }

    @Test fun pngProbeVerifiesEveryChunkCrc() {
        val original = pngBytes()
        assertEquals(ExportImageFormat.PNG, ExportImageVerifier.probe(source(original)))
        var offset = 8
        var tested = 0
        while (offset + 12 <= original.size) {
            val length = java.nio.ByteBuffer.wrap(original, offset, 4).int
            require(length >= 0 && length <= original.size - offset - 12)
            val crcOffset = offset + 8 + length
            val corrupt = original.copyOf()
            corrupt[crcOffset] = (corrupt[crcOffset].toInt() xor 1).toByte()
            assertProbeRejects(corrupt)
            tested++
            offset = crcOffset + 4
        }
        assertTrue(tested >= 3)
        assertEquals(original.size, offset)
    }

    @Test fun pngProbeRejectsSeparatedImageDataAndAnimationChunks() {
        fun chunk(type: String, data: ByteArray): ByteArray {
            val name = type.toByteArray(Charsets.US_ASCII)
            val crc = java.util.zip.CRC32().apply { update(name); update(data) }
            return java.nio.ByteBuffer.allocate(data.size + 12).putInt(data.size)
                .put(name).put(data).putInt(crc.value.toInt()).array()
        }
        val signature = pngBytes().copyOf(8)
        val header = chunk("IHDR", ByteArray(13))
        val data = chunk("IDAT", byteArrayOf(1))
        val end = chunk("IEND", ByteArray(0))
        assertProbeRejects(signature + header + data + chunk("tEXt", byteArrayOf(1)) + data + end)
        for (type in listOf("acTL", "fcTL", "fdAT")) {
            assertProbeRejects(signature + header + chunk(type, ByteArray(0)) + data + end)
        }
    }

    @Test fun heifProbeRequiresOneMetaAndRejectsVideo() {
        val image = stillImage(isoFtyp("heic", "heic", "mif1"))
        assertEquals(ExportImageFormat.HEIC, ExportImageVerifier.probe(source(image)))
        assertProbeRejects(isoFtyp("heic", "heic", "mif1"))
        val video = image + byteArrayOf(0, 0, 0, 8, 'm'.code.toByte(), 'o'.code.toByte(), 'o'.code.toByte(), 'v'.code.toByte())
        assertProbeRejects(video)
    }

    @Test fun validationUsesOneSnapshotForStructureDecodeAndDigest() {
        val original = jpegBytes()
        var opens = 0
        val changing = object : DikoraExportSource {
            override fun isAvailable() = true
            override fun open(): InputStream {
                opens++
                return ByteArrayInputStream(if (opens == 1) original else byteArrayOf(1))
            }
        }
        val result = ExportImageVerifier.validate(changing, "image/jpeg", "photos/0001.jpg")
        assertEquals(1, opens)
        assertEquals(original.size.toLong(), result.byteCount)
        assertTrue(result.sha256.contentEquals(java.security.MessageDigest.getInstance("SHA-256").digest(original)))
    }

    private fun bmpFile(width: Int, height: Int, compression: Int): ByteArray {
        val dib = 40
        val pixelOffset = 14 + dib
        val size = pixelOffset + 4
        val out = ByteArray(size)
        out[0] = 'B'.code.toByte(); out[1] = 'M'.code.toByte()
        out[2] = size.toByte(); out[3] = (size ushr 8).toByte()
        out[4] = (size ushr 16).toByte(); out[5] = (size ushr 24).toByte()
        out[10] = pixelOffset.toByte(); out[11] = (pixelOffset ushr 8).toByte()
        out[14] = dib.toByte()
        out[18] = width.toByte(); out[19] = (width ushr 8).toByte()
        out[20] = (width ushr 16).toByte(); out[21] = (width ushr 24).toByte()
        out[22] = height.toByte(); out[23] = (height ushr 8).toByte()
        out[24] = (height ushr 16).toByte(); out[25] = (height ushr 24).toByte()
        out[26] = 1
        out[28] = 24
        out[30] = compression.toByte()
        return out
    }

    private fun jpegFrame(width: Int, height: Int): ByteArray {
        val sof = byteArrayOf(
            0xff.toByte(), 0xc0.toByte(), 0x00, 0x0b, 0x08,
            (height ushr 8).toByte(), height.toByte(),
            (width ushr 8).toByte(), width.toByte(),
            0x01, 0x01, 0x11, 0x00,
        )
        val sos = byteArrayOf(0xff.toByte(), 0xda.toByte(), 0x00, 0x08, 0x01, 0x01, 0x00, 0x00, 0x3f, 0x00)
        return byteArrayOf(0xff.toByte(), 0xd8.toByte()) + sof + sos + byteArrayOf(0xff.toByte(), 0xd9.toByte())
    }

    private fun stillImage(ftyp: ByteArray): ByteArray {
        val meta = ByteArray(8)
        meta[3] = 8
        "meta".toByteArray(Charsets.US_ASCII).copyInto(meta, 4)
        return ftyp + meta
    }

    @Test fun heifProbeRequiresOneMetaAndRejectsVideo() {
        val image = stillImage(isoFtyp("heic", "heic", "mif1"))
        assertEquals(ExportImageFormat.HEIC, ExportImageVerifier.probe(source(image)))
        assertProbeRejects(isoFtyp("heic", "heic", "mif1"))
        val video = image + byteArrayOf(0, 0, 0, 8, 'm'.code.toByte(), 'o'.code.toByte(), 'o'.code.toByte(), 'v'.code.toByte())
        assertProbeRejects(video)
    }
}
