package dalveter.intelligence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Coverage for `dalveter.intelligence` (previously 0 tests):
 * route planning arithmetic, packing checklist summaries, bounded opt-in memory
 * with CAS semantics, memory codec roundtrip and dialogue/preference bounds.
 */
class IntelligencePlanningMemoryTest {

    // ---------- Leg invariants ----------

    @Test
    fun legAcceptsZeroDistanceWithoutMovingTime() {
        val leg = Leg("l1", "Привал", 0.0, 0)
        assertEquals(0.0, leg.distanceKm, 0.0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun legRejectsMovingTimeWithoutDistance() {
        Leg("l1", "x", distanceKm = 0.5, movingMinutes = 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun legRejectsBlankId() {
        Leg("  ", "label", 1.0, 10)
    }

    @Test(expected = IllegalArgumentException::class)
    fun legRejectsNonFiniteDistance() {
        Leg("l1", "label", Double.NaN, 10)
    }

    @Test(expected = IllegalArgumentException::class)
    fun legRejectsDistanceOverThreeThousand() {
        Leg("l1", "label", 3000.1, 10)
    }

    @Test(expected = IllegalArgumentException::class)
    fun legRejectsNegativePause() {
        Leg("l1", "label", 1.0, 10, pauseMinutes = -1)
    }

    // ---------- RoutePlanner.summarize ----------

    private val legA = Leg("a", "A", 10.0, 60, pauseMinutes = 10)
    private val legB = Leg("b", "B", 5.0, 30, pauseMinutes = 0)

    @Test
    fun summarizeTotalsSpeedAndEndEpoch() {
        val schedule = RoutePlanner.summarize(listOf(legA, legB), startEpochSeconds = 1_000_000L)
        assertEquals(15.0, schedule.distanceKm, 1e-9)
        assertEquals(90L, schedule.movingMinutes)
        assertEquals(10L, schedule.pauseMinutes)
        assertEquals(100L, schedule.totalMinutes)
        // speed = distance / (moving / 60) = 15 / 1.5
        assertEquals(10.0, schedule.movingSpeedKmh!!, 1e-9)
        assertEquals(1_000_000L + 100 * 60L, schedule.endEpochSeconds)
        assertNull(schedule.remainingMinutes)
        assertEquals(1, schedule.notes.size)
        assertFalse(schedule.notes.single().isEmpty())
    }

    @Test
    fun summarizeComputesRemainingAgainstDeadline() {
        val start = 0L
        val end = 100 * 60L // 6000
        val onTime = RoutePlanner.summarize(listOf(legA, legB), start, deadlineEpochSeconds = end + 120)
        assertEquals(2L, onTime.remainingMinutes)
        val exact = RoutePlanner.summarize(listOf(legA, legB), start, deadlineEpochSeconds = end)
        assertEquals(0L, exact.remainingMinutes)
        val late = RoutePlanner.summarize(listOf(legA, legB), start, deadlineEpochSeconds = end - 1)
        // delta = -1 → floor-division semantics: 0 - 1 = -1
        assertEquals(-1L, late.remainingMinutes)
        assertTrue(late.notes.any { it.contains("за заданный срок") })
    }

    @Test
    fun summarizeWithZeroMovingTimeHasNoSpeed() {
        val idle = Leg("i", "Стоянка", 0.0, 0, pauseMinutes = 30)
        val schedule = RoutePlanner.summarize(listOf(idle), startEpochSeconds = 0)
        assertNull(schedule.movingSpeedKmh)
        assertEquals(30L, schedule.totalMinutes)
        assertEquals(60L * 30, schedule.endEpochSeconds)
    }

    @Test(expected = IllegalArgumentException::class)
    fun summarizeRejectsEmptyLegs() {
        RoutePlanner.summarize(emptyList())
    }

    @Test(expected = IllegalArgumentException::class)
    fun summarizeRejectsDuplicateLegIds() {
        RoutePlanner.summarize(listOf(legA, legA.copy(label = "другой")))
    }

    @Test(expected = IllegalArgumentException::class)
    fun deadlineRequiresStartEpoch() {
        RoutePlanner.summarize(listOf(legA), startEpochSeconds = null, deadlineEpochSeconds = 10L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun startBeforeEpochZeroIsRejected() {
        RoutePlanner.summarize(listOf(legA), startEpochSeconds = -1L)
    }

    // ---------- PackList ----------

    private val pack = PackList(
        listOf(
            PackItem("p1", "Аптечка", required = true, state = PackState.PACKED, grams = 300),
            PackItem("p2", "Спички", required = true, state = PackState.MISSING),
            PackItem("p3", "Компас", required = true, state = PackState.UNKNOWN),
            PackItem("p4", "Книга", required = false, state = PackState.PACKED, grams = 150),
            PackItem("p5", "Фонарь", required = false, state = PackState.PACKED), // no weight
        ),
    )

    @Test
    fun packSummaryCountsRequiredStatesAndWeights() {
        val summary = pack.summary()
        assertEquals(3, summary.requiredCount)
        assertEquals(1, summary.packedRequired)
        assertEquals(listOf("p2"), summary.missingRequired)
        assertEquals(listOf("p3"), summary.unknownRequired)
        // packed items: p1 300g + p4 150g + p5 no weight
        assertEquals(450L, summary.knownPackedGrams)
        assertEquals(1, summary.packedWithoutWeight)
    }

    @Test
    fun packUpdateReturnsNewListWithChangedState() {
        val updated = pack.update("p3", PackState.PACKED)
        assertEquals(2, updated.summary().packedRequired)
        // original stays untouched (immutable value semantics)
        assertEquals(1, pack.summary().packedRequired)
        assertEquals(PackState.UNKNOWN, pack.items.first { it.id == "p3" }.state)
    }

    @Test(expected = IllegalArgumentException::class)
    fun packUpdateUnknownIdFails() {
        pack.update("ghost", PackState.PACKED)
    }

    @Test(expected = IllegalArgumentException::class)
    fun packItemsMustHaveUniqueIds() {
        PackList(listOf(PackItem("x", "a", true), PackItem("x", "b", false)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun requiredItemCannotBeNotApplicable() {
        PackItem("x", "a", required = true, state = PackState.NOT_APPLICABLE)
    }

    @Test
    fun packItemsListIsUnmodifiable() {
        val thrown = runCatching { (pack.items as MutableList).add(PackItem("z", "z", false)) }.exceptionOrNull()
        assertTrue("items must be unmodifiable, got $thrown", thrown is UnsupportedOperationException)
    }

    // ---------- MemorySnapshot bounds ----------

    @Test(expected = IllegalArgumentException::class)
    fun snapshotRejectsNegativeRevision() {
        MemorySnapshot(revision = -1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun snapshotRejectsInvalidBookmarkIds() {
        MemorySnapshot(settings = MemorySettings(enabled = true), bookmarks = listOf("bad id!"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun snapshotRejectsBookmarksWhileDisabled() {
        MemorySnapshot(settings = MemorySettings(enabled = false), bookmarks = listOf("article-1"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun snapshotRejectsOverFiveHundredBookmarks() {
        MemorySnapshot(
            settings = MemorySettings(enabled = true),
            bookmarks = (0 until 501).map { "b$it" },
        )
    }

    // ---------- InMemoryStore CAS ----------

    @Test
    fun storeCompareAndSetFollowsRevisionChain() {
        val store = InMemoryStore()
        assertEquals(0L, store.load().revision)
        val next = MemorySnapshot(revision = 1, settings = MemorySettings(enabled = true))
        assertTrue(store.compareAndSet(0, next))
        assertEquals(1L, store.load().revision)
        // Stale expected revision → conflict, no exception.
        assertFalse(store.compareAndSet(0, MemorySnapshot(revision = 1)))
        // Non-successor revision on a live expectation → require fires.
        val thrown = runCatching { store.compareAndSet(1, MemorySnapshot(revision = 5)) }.exceptionOrNull()
        assertTrue(thrown is IllegalArgumentException)
    }

    // ---------- PersonalMemory ----------

    @Test
    fun memoryIsDisabledByDefaultAndBlocksBookmarks() {
        val memory = PersonalMemory(InMemoryStore())
        assertEquals(MemoryChange.DISABLED, memory.bookmark("a-1", saved = true))
        assertEquals(0, memory.snapshot().bookmarks.size)
    }

    @Test
    fun configureEnableThenBookmarkAndRemove() {
        val memory = PersonalMemory(InMemoryStore())
        assertEquals(MemoryChange.APPLIED, memory.configure(MemorySettings(enabled = true)))
        assertEquals(MemoryChange.APPLIED, memory.bookmark("a-1", saved = true))
        assertEquals(setOf("a-1"), memory.snapshot().bookmarks)
        // Saving the same id again is idempotent for content (revision still advances).
        assertEquals(MemoryChange.APPLIED, memory.bookmark("a-1", saved = true))
        assertEquals(setOf("a-1"), memory.snapshot().bookmarks)
        assertEquals(MemoryChange.APPLIED, memory.bookmark("a-1", saved = false))
        assertTrue(memory.snapshot().bookmarks.isEmpty())
    }

    @Test
    fun configureDisablePurgesBookmarks() {
        val memory = PersonalMemory(InMemoryStore())
        memory.configure(MemorySettings(enabled = true))
        memory.bookmark("a-1", saved = true)
        assertEquals(MemoryChange.APPLIED, memory.configure(MemorySettings(enabled = false)))
        assertTrue(memory.snapshot().bookmarks.isEmpty())
        assertFalse(memory.snapshot().settings.enabled)
    }

    @Test
    fun bookmarkLimitIsEnforcedAtFiveHundred() {
        val store = InMemoryStore()
        val memory = PersonalMemory(store)
        memory.configure(MemorySettings(enabled = true))
        val seeded = MemorySnapshot(
            revision = store.load().revision + 1,
            settings = MemorySettings(enabled = true),
            bookmarks = (0 until 500).map { "b$it" },
        )
        assertTrue(store.compareAndSet(store.load().revision, seeded))
        assertEquals(MemoryChange.LIMIT, memory.bookmark("one-more", saved = true))
        assertEquals(500, memory.snapshot().bookmarks.size)
    }

    @Test
    fun resetClearsEverythingAndDisables() {
        val memory = PersonalMemory(InMemoryStore())
        memory.configure(MemorySettings(enabled = true))
        memory.bookmark("a-1", saved = true)
        assertEquals(MemoryChange.APPLIED, memory.reset())
        val snapshot = memory.snapshot()
        assertFalse(snapshot.settings.enabled)
        assertTrue(snapshot.bookmarks.isEmpty())
        // Every successful change advances the CAS revision.
        assertTrue(snapshot.revision >= 3) // configure + bookmark + reset
    }

    @Test
    fun bookmarkRejectsMalformedIds() {
        val memory = PersonalMemory(InMemoryStore())
        memory.configure(MemorySettings(enabled = true))
        val thrown = runCatching { memory.bookmark("has spaces", saved = true) }.exceptionOrNull()
        assertTrue(thrown is IllegalArgumentException)
    }

    // ---------- MemoryCodec ----------

    @Test
    fun codecRoundtripPreservesRevisionSettingsAndSortedBookmarks() {
        val original = MemorySnapshot(
            revision = 7,
            settings = MemorySettings(enabled = true, preferences = AssistantPreferences(compact = true, resultLimit = 3)),
            bookmarks = listOf("zeta", "alpha", "mid"),
        )
        val decoded = MemoryCodec.decode(MemoryCodec.encode(original))
        assertEquals(7L, decoded.revision)
        assertTrue(decoded.settings.enabled)
        assertTrue(decoded.settings.preferences.compact)
        assertEquals(3, decoded.settings.preferences.resultLimit)
        assertEquals(setOf("alpha", "mid", "zeta"), decoded.bookmarks)
    }

    @Test(expected = IllegalArgumentException::class)
    fun codecRejectsForeignHeader() {
        MemoryCodec.decode("OTHER-HEADER\n0\nfalse\nfalse\n5\n")
    }

    @Test(expected = IllegalArgumentException::class)
    fun codecRejectsMissingTrailingNewline() {
        MemoryCodec.decode("DALVETER-MEMORY-1\n0\nfalse\nfalse\n5")
    }

    @Test(expected = IllegalArgumentException::class)
    fun codecRejectsDuplicateBookmarks() {
        MemoryCodec.decode("DALVETER-MEMORY-1\n1\ntrue\nfalse\n5\nsame\nsame\n")
    }

    @Test(expected = IllegalArgumentException::class)
    fun codecRejectsMalformedBoolean() {
        MemoryCodec.decode("DALVETER-MEMORY-1\n0\nyes\nfalse\n5\n")
    }

    // ---------- AssistantPreferences / DialoguePolicy bounds ----------

    @Test(expected = IllegalArgumentException::class)
    fun preferencesRejectZeroResultLimit() {
        AssistantPreferences(resultLimit = 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun preferencesRejectResultLimitOverTwenty() {
        AssistantPreferences(resultLimit = 21)
    }

    @Test
    fun dialoguePolicyBoundsTtlAndCompactsResultLimit() {
        DialoguePolicy(ttlSeconds = 30)
        DialoguePolicy(ttlSeconds = 3600)
        assertEquals(5, DialoguePolicy().resultLimit)
        assertEquals(2, DialoguePolicy(preferences = AssistantPreferences(compact = true, resultLimit = 9)).resultLimit)
        assertEquals(1, DialoguePolicy(preferences = AssistantPreferences(compact = true, resultLimit = 1)).resultLimit)
    }

    @Test(expected = IllegalArgumentException::class)
    fun dialoguePolicyRejectsShortTtl() {
        DialoguePolicy(ttlSeconds = 29)
    }

    @Test(expected = IllegalArgumentException::class)
    fun dialoguePolicyRejectsLongTtl() {
        DialoguePolicy(ttlSeconds = 3601)
    }
}
