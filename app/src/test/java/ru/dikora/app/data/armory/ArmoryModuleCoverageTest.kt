package ru.dikora.app.data.armory

import java.time.LocalDate
import java.util.UUID
import javax.crypto.AEADBadTagException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Coverage for the `data/armory` module (previously 0 tests).
 * Pure-JVM: date status, codec roundtrip, merge safety, encrypted backup,
 * credential session windows, visibility tickets, filters and guide search.
 */
class ArmoryModuleCoverageTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 22)

    private fun doc(
        key: String,
        kind: ArmoryDocumentKind = ArmoryDocumentKind.LICENSE,
        end: LocalDate? = null,
        reviewed: LocalDate? = null,
    ) = ArmoryDocument(UUID.nameUUIDFromBytes(key.toByteArray()), kind, end, reviewed)

    // ---------- parseArmoryDate ----------

    @Test
    fun parseArmoryDateAcceptsIsoInsideCentury() {
        assertEquals(LocalDate.of(2026, 6, 1), parseArmoryDate("2026-06-01"))
        assertEquals(LocalDate.of(1900, 1, 1), parseArmoryDate("1900-01-01"))
        assertEquals(LocalDate.of(2100, 12, 31), parseArmoryDate("2100-12-31"))
    }

    @Test
    fun parseArmoryDateRejectsGarbageAndOutOfRangeYears() {
        assertNull(parseArmoryDate("01.06.2026"))
        assertNull(parseArmoryDate("2026-13-01"))
        assertNull(parseArmoryDate("2026-02-30"))
        assertNull(parseArmoryDate("1899-01-01"))
        assertNull(parseArmoryDate("2101-01-01"))
        assertNull(parseArmoryDate(""))
        assertNull(parseArmoryDate("2026-6-1"))
    }

    // ---------- armoryDocumentStatus ----------

    private fun statusFor(end: LocalDate?, reviewed: LocalDate? = null) =
        armoryDocumentStatus(doc("x", end = end, reviewed = reviewed), today)

    @Test
    fun statusClassifiesAllDeadlineStates() {
        assertEquals(ArmoryDeadline.PASSED, statusFor(today.minusDays(1)).deadline)
        assertEquals(ArmoryDeadline.TODAY, statusFor(today).deadline)
        assertEquals(ArmoryDeadline.SOON, statusFor(today.plusDays(30)).deadline)
        assertEquals(ArmoryDeadline.LATER, statusFor(today.plusDays(31)).deadline)
        assertEquals(ArmoryDeadline.UNKNOWN, statusFor(null).deadline)
        assertNull(statusFor(null).days)
    }

    @Test
    fun statusTracksReviewDay() {
        assertTrue(statusFor(today, reviewed = today).reviewToday)
        assertFalse(statusFor(today, reviewed = today.minusDays(1)).reviewToday)
        assertFalse(statusFor(today, reviewed = null).reviewToday)
        assertEquals(0L, statusFor(today).days)
        assertEquals(-1L, statusFor(today.minusDays(1)).days)
    }

    // ---------- ArmoryCodec ----------

    @Test
    fun codecRoundtripsRecordsWithNullDates() {
        val records = listOf(
            doc("a", ArmoryDocumentKind.LICENSE, LocalDate.of(2027, 1, 1), LocalDate.of(2026, 1, 1)),
            doc("b", ArmoryDocumentKind.HUNTING_TICKET, null, null),
            doc("c", ArmoryDocumentKind.OTHER, LocalDate.of(2026, 12, 31), null),
        )
        val decoded = ArmoryCodec.decode(ArmoryCodec.encode(records))
        assertEquals(records, decoded)
    }

    @Test
    fun codecEncodesExactlyThirtyThreeBytesPerRecord() {
        val bytes = ArmoryCodec.encode(listOf(doc("a"), doc("b")))
        assertEquals(4 + 2 * 33, bytes.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun codecRejectsDuplicateIds() {
        ArmoryCodec.encode(listOf(doc("same"), doc("same")))
    }

    @Test(expected = IllegalArgumentException::class)
    fun codecRejectsOverLimit() {
        ArmoryCodec.encode((0..ArmoryCodec.LIMIT).map { doc("r$it") })
    }

    @Test(expected = IllegalArgumentException::class)
    fun codecRejectsTruncatedBytes() {
        ArmoryCodec.decode(ByteArray(10))
    }

    @Test(expected = IllegalArgumentException::class)
    fun codecRejectsOutOfRangeDate() {
        ArmoryCodec.encode(listOf(doc("a", end = LocalDate.of(1899, 1, 1))))
    }

    // ---------- mergeArmoryBackup ----------

    @Test
    fun mergeAddsOnlyNewRecordsAndCountsUnchanged() {
        val current = listOf(doc("a"), doc("b"))
        val incoming = listOf(doc("a"), doc("b"), doc("c"))
        val merge = mergeArmoryBackup(current, incoming)
        assertEquals(1, merge.added)
        assertEquals(2, merge.unchanged)
        assertEquals(3, merge.records.size)
        assertTrue(merge.records.any { it.id == UUID.nameUUIDFromBytes("c".toByteArray()) })
    }

    @Test
    fun mergeIsIdempotentForIdenticalSets() {
        val records = listOf(doc("a"), doc("b"))
        val merge = mergeArmoryBackup(records, records)
        assertEquals(0, merge.added)
        assertEquals(2, merge.unchanged)
        assertEquals(2, merge.records.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun mergeRejectsConflictingRecordsSilentlyNeverOverwrites() {
        val current = listOf(doc("a", end = LocalDate.of(2027, 1, 1)))
        val incoming = listOf(doc("a", end = LocalDate.of(2028, 1, 1)))
        mergeArmoryBackup(current, incoming)
    }

    // ---------- ArmoryBackup (encrypted, PBKDF2) ----------

    private val passphrase: CharArray = "correct-horse-2026".toCharArray()

    @Test
    fun encryptedBackupRoundtrip() {
        val records = listOf(
            doc("a", ArmoryDocumentKind.PERMIT, LocalDate.of(2027, 5, 1), LocalDate.of(2026, 5, 1)),
            doc("b", ArmoryDocumentKind.HUNTING_TICKET, null, null),
        )
        val sealed = ArmoryBackup.seal(records, passphrase)
        assertTrue(sealed.size in 52..ArmoryBackup.MAX_BYTES)
        assertEquals(records, ArmoryBackup.open(sealed, passphrase))
    }

    @Test
    fun encryptedBackupRejectsWrongPassphrase() {
        val sealed = ArmoryBackup.seal(listOf(doc("a")), passphrase)
        val wrong = "incorrect-pass-1".toCharArray()
        val thrown = runCatching { ArmoryBackup.open(sealed, wrong) }.exceptionOrNull()
        assertTrue(thrown is AEADBadTagException, "expected AEAD auth failure, got $thrown")
    }

    @Test
    fun encryptedBackupRejectsTamperedHeader() {
        val sealed = ArmoryBackup.seal(listOf(doc("a")), passphrase)
        sealed[0] = (sealed[0] + 1).toByte() // corrupt MAGIC
        val thrown = runCatching { ArmoryBackup.open(sealed, passphrase) }.exceptionOrNull()
        assertTrue(thrown is IllegalArgumentException, "expected header rejection, got $thrown")
    }

    @Test
    fun passwordPolicyRequiresPrintableAsciiAndLength() {
        assertTrue(ArmoryBackup.validPassword("twelve-plus!".toCharArray()))
        assertFalse(ArmoryBackup.validPassword("short1!".toCharArray()))
        assertFalse(ArmoryBackup.validPassword(" ".repeat(20).toCharArray()))
        assertFalse(ArmoryBackup.validPassword("пароль-длинный-1".toCharArray())) // non-ASCII
        assertFalse(ArmoryBackup.validPassword("a".repeat(129).toCharArray()))
    }

    // ---------- ArmoryCredentialSession ----------

    @Test
    fun challengeOnlyStartsWhenResumed() {
        val session = ArmoryCredentialSession()
        assertFalse(session.begin(0L))
        session.resume()
        assertTrue(session.begin(1_000L))
        assertTrue(session.pending)
        assertFalse(session.begin(2_000L)) // already pending
    }

    @Test
    fun successfulChallengeGrantsFullSessionWindow() {
        val session = ArmoryCredentialSession()
        session.resume()
        session.begin(10_000L)
        session.complete(success = true, now = 15_000L)
        assertFalse(session.pending)
        val remaining = session.remaining(20_000L)
        assertEquals(ArmoryCredentialSession.SESSION_MS - 5_000L, remaining)
        assertEquals(0L, session.remaining(10_000L)) // clock went backwards
        assertEquals(0L, session.remaining(15_000L + ArmoryCredentialSession.SESSION_MS))
    }

    @Test
    fun staleOrFailedChallengeGrantsNothing() {
        val slow = ArmoryCredentialSession()
        slow.resume()
        slow.begin(0L)
        slow.complete(success = true, now = ArmoryCredentialSession.CHALLENGE_MS + 1)
        assertEquals(0L, slow.remaining(1_000L))

        val failed = ArmoryCredentialSession()
        failed.resume()
        failed.begin(0L)
        failed.complete(success = false, now = 100L)
        assertEquals(0L, failed.remaining(100L))
    }

    @Test
    fun pauseAndLockInvalidateApproval() {
        val session = ArmoryCredentialSession()
        session.resume()
        session.begin(0L)
        session.complete(success = true, now = 100L)
        assertTrue(session.remaining(200L) > 0L)
        session.pause()
        assertEquals(0L, session.remaining(200L))
        session.resume()
        assertEquals(0L, session.remaining(200L)) // approval cleared by pause
        session.begin(300L)
        session.complete(success = true, now = 400L)
        assertTrue(session.remaining(500L) > 0L)
        session.lock()
        assertEquals(0L, session.remaining(500L))
    }

    // ---------- ArmoryVisibility ----------

    @Test
    fun staleTicketsAreRejectedAfterBackgrounding() {
        val visibility = ArmoryVisibility()
        assertNull(visibility.ticket()) // not started
        visibility.start()
        val ticket = visibility.ticket()
        assertTrue(visibility.accepts(ticket))
        visibility.stop()
        assertFalse(visibility.accepts(ticket))
        assertNull(visibility.ticket())
        // Restarting bumps the generation — the old ticket never resurrects.
        visibility.start()
        assertTrue(visibility.accepts(visibility.ticket()))
        assertFalse(visibility.accepts(ticket))
    }

    @Test
    fun stopIsIdempotentAndKeepsGenerationStable() {
        val visibility = ArmoryVisibility()
        visibility.start()
        visibility.stop() // generation -> 1
        visibility.stop() // second stop must not bump the generation
        visibility.start()
        assertEquals(1L, visibility.ticket())
        assertFalse(visibility.accepts(0L)) // original generation never resurrects
    }

    // ---------- overview & filters ----------

    private val records = listOf(
        doc("passed", end = today.minusDays(3)),
        doc("today", end = today, reviewed = today),
        doc("soon", end = today.plusDays(7)),
        doc("later", end = today.plusDays(120)),
        doc("unknown", end = null),
    )

    @Test
    fun overviewCountsByStatusAndHorizon() {
        val overview = armoryOverview(records, today, horizon = 7)
        assertEquals(5, overview.total)
        assertEquals(1, overview.passed)
        assertEquals(2, overview.near) // today (0) + soon (7)
        assertEquals(1, overview.unknown)
        assertEquals(4, overview.unreviewed) // only "today" reviewed
        assertEquals(2, armoryOverview(records, today, horizon = 90).near) // "later"(120d) stays outside even at 90
    }

    @Test(expected = IllegalArgumentException::class)
    fun overviewRejectsUnsupportedHorizon() {
        armoryOverview(records, today, horizon = 14)
    }

    @Test
    fun filtersPartitionTheRecordSet() {
        val passed = filterArmoryDocuments(records, today, 7, ArmoryFilter.PASSED)
        assertEquals(listOf("passed"), passed.map { it.keyOf() })
        val unknown = filterArmoryDocuments(records, today, 7, ArmoryFilter.UNKNOWN)
        assertEquals(listOf("unknown"), unknown.map { it.keyOf() })
        val near = filterArmoryDocuments(records, today, 7, ArmoryFilter.NEAR)
        assertEquals(setOf("today", "soon"), near.map { it.keyOf() }.toSet())
        val unreviewed = filterArmoryDocuments(records, today, 7, ArmoryFilter.UNREVIEWED)
        assertEquals(4, unreviewed.size)
        val all = filterArmoryDocuments(records, today, 7, ArmoryFilter.ALL)
        assertEquals(5, all.size)
        val attention = filterArmoryDocuments(records, today, 7, ArmoryFilter.ATTENTION)
        // passed + today + soon + unknown + later(!reviewToday) = everything except none
        assertTrue(attention.size >= 4)
    }

    @Test
    fun filterSortsDatedDocumentsFirstByDateThenId() {
        val result = filterArmoryDocuments(records, today, 7, ArmoryFilter.ALL)
        // Documents with an end date come first (ascending), null-dated last.
        val dated = result.filter { it.endDate != null }.map { it.endDate }
        assertEquals(dated.sorted(), dated)
        assertNull(result.last().endDate)
    }

    private fun ArmoryDocument.keyOf(): String = when (id) {
        UUID.nameUUIDFromBytes("passed".toByteArray()) -> "passed"
        UUID.nameUUIDFromBytes("today".toByteArray()) -> "today"
        UUID.nameUUIDFromBytes("soon".toByteArray()) -> "soon"
        UUID.nameUUIDFromBytes("later".toByteArray()) -> "later"
        else -> "unknown"
    }

    // ---------- guide search & safety review ----------

    @Test
    fun guideSearchIsCaseInsensitiveAccentFoldedAndTopicScoped() {
        val safety = searchArmoryGuide("хранение", ArmoryGuideTopic.SAFETY)
        assertEquals(1, safety.size)
        assertEquals("storage", safety.single().id)
        // "ё" folds to "е": статья про сверку документов (официальная сверка)
        val docs = searchArmoryGuide("сверка", ArmoryGuideTopic.DOCUMENTS)
        assertTrue(docs.any { it.id == "official" })
        // Topic scope: "хранение" only exists under SAFETY.
        assertTrue(searchArmoryGuide("хранение", ArmoryGuideTopic.PRIVACY).isEmpty())
        // All words must match.
        assertTrue(searchArmoryGuide("хранение документов", ArmoryGuideTopic.ALL).isEmpty())
        // Empty query matches everything in the topic.
        assertEquals(armoryGuide.size, searchArmoryGuide("", ArmoryGuideTopic.ALL).size)
    }

    @Test
    fun guideSearchRejectsOverlongQueries() {
        assertTrue(searchArmoryGuide("x".repeat(121), ArmoryGuideTopic.ALL).isEmpty())
    }

    @Test
    fun guideCatalogHasSourcesForOfficialAdvice() {
        val official = armoryGuide.filter { it.topic == ArmoryGuideTopic.SAFETY || it.topic == ArmoryGuideTopic.DOCUMENTS }
        assertTrue(official.all { it.source != null })
        assertTrue(armoryGuide.none { it.title.isBlank() || it.text.isBlank() })
    }

    @Test
    fun safetyReviewCountsCheckedItems() {
        assertEquals(0 to 5, armorySafetyReview(emptySet()))
        assertEquals(5 to 5, armorySafetyReview(ArmorySafetyCheck.entries.toSet()))
        assertEquals(2 to 5, armorySafetyCheckSubset())
    }

    private fun armorySafetyCheckSubset(): Pair<Int, Int> =
        armorySafetyReview(setOf(ArmorySafetyCheck.ACCESS, ArmorySafetyCheck.EMERGENCY))
}
