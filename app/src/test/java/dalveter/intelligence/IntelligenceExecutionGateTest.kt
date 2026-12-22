package dalveter.intelligence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Coverage for the UI execution contract (previously untested):
 * presentation labels/cards, delivery gate compatibility, execution lifecycle
 * (delivered/superseded/failed), review snapshot states and quick actions.
 */
class IntelligenceExecutionGateTest {

    private val now = 1_000_000L

    private val catalog = EncyclopediaCatalog(
        listOf(
            CatalogRecord(Article("fire", "Разведение костра", "безопасность огня"), "guide", now - 60, 1),
        ),
    )

    private fun record(id: String) = CatalogRecord(Article(id, "T$id", "E$id"), "src", now - 60, 1)

    // ---------- AssistantPresentation labels ----------

    @Test
    fun presentationLabelsCoverEveryEnumBranch() {
        assertEquals("Дата проверки актуальна", AssistantPresentation.freshnessLabel(Freshness.FRESH))
        assertEquals("Дата проверки устарела", AssistantPresentation.freshnessLabel(Freshness.STALE))
        assertEquals("Актуальность не подтверждена", AssistantPresentation.freshnessLabel(Freshness.UNKNOWN))
        assertEquals("Дата проверки в будущем", AssistantPresentation.freshnessLabel(Freshness.FUTURE))

        assertEquals("Нет снимка", AssistantPresentation.snapshotLabel(SnapshotState.MISSING))
        assertEquals("Время снимка неизвестно", AssistantPresentation.snapshotLabel(SnapshotState.UNKNOWN_TIME))
        assertEquals("Снимок датирован будущим", AssistantPresentation.snapshotLabel(SnapshotState.FUTURE))
        assertEquals("Снимок устарел", AssistantPresentation.snapshotLabel(SnapshotState.STALE))
        assertTrue(AssistantPresentation.snapshotLabel(SnapshotState.CURRENT).contains("актуален"))

        assertEquals("Проверить сейчас", AssistantPresentation.priorityLabel(ReviewPriority.CHECK_NOW))
        assertEquals("Уточнить", AssistantPresentation.priorityLabel(ReviewPriority.VERIFY))
        assertEquals("Информация", AssistantPresentation.priorityLabel(ReviewPriority.INFORMATION))
    }

    @Test
    fun presentationDropsArticlesAndModelForEmergency() {
        val reply = DialogueReply(
            state = DialogueState.ANSWER,
            message = "звоните 112",
            intent = Intent.EMERGENCY,
            references = listOf(CatalogHit(record("x"), 9, Freshness.FRESH)),
            modelState = ModelState.RANKED,
            selectedNumber = 1,
        )
        val card = AssistantPresentation.answer(reply)
        assertTrue(card.urgent)
        assertTrue(card.articles.isEmpty())
        assertNull(card.modelState)
        assertNull(card.selectedNumber)
        assertEquals("звоните 112", card.message)
    }

    @Test
    fun presentationMapsKnowledgeReferencesToArticleCards() {
        val reply = DialogueReply(
            state = DialogueState.ANSWER,
            message = "найдены материалы",
            intent = Intent.KNOWLEDGE,
            references = listOf(CatalogHit(record("fire"), 7, Freshness.FRESH)),
            modelState = ModelState.DISABLED,
            selectedNumber = 2,
        )
        val card = AssistantPresentation.answer(reply)
        assertFalse(card.urgent)
        val article = card.articles.single()
        assertEquals("fire", article.id)
        assertEquals("Дата проверки актуальна", article.freshnessLabel)
        assertEquals(ModelState.DISABLED, card.modelState)
        assertEquals(2, card.selectedNumber)
    }

    @Test
    fun presentationReviewSortsNoticesAndCountsOnlyWhenCurrent() {
        val notices = listOf(
            ReviewNotice("b", ReviewPriority.INFORMATION, "i"),
            ReviewNotice("a", ReviewPriority.CHECK_NOW, "c"),
            ReviewNotice("c", ReviewPriority.VERIFY, "v"),
        )
        val current = AssistantPresentation.review(
            ReviewPage(SnapshotState.CURRENT, ReviewScope.ALL, notices, 3, 1, 1, 0, "msg"),
        )
        assertEquals(listOf("a", "c", "b"), current.notices.map { it.key })
        assertEquals(3, current.counts!!.total)
        assertEquals(1, current.counts!!.checkNow)
        assertEquals(1, current.counts!!.verify)
        assertTrue(current.statusLabel.contains("актуален"))

        val stale = AssistantPresentation.review(
            ReviewPage(SnapshotState.STALE, ReviewScope.ALL, notices, 3, 1, 1, 0, "msg"),
        )
        assertTrue(stale.notices.isEmpty())
        assertNull(stale.counts)
        assertTrue(stale.statusLabel.contains("устарел"))
    }

    // ---------- AssistantScreenGate ----------

    @Test
    fun gateDeliversOnlyCompatibleResults() {
        val gate = AssistantScreenGate()
        val answerTicket = gate.begin(AssistantAction.Ask("q"))!!
        assertEquals(ScreenState.Loading(RequestKind.ANSWER), gate.state())

        // A Review result can never complete an ANSWER ticket.
        val reviewResult = ScreenResult.Review(
            RecommendationCard(SnapshotState.CURRENT, ReviewScope.ALL, "s", "m", emptyList(), null),
        )
        assertFalse(gate.complete(answerTicket, reviewResult))

        val answerResult = ScreenResult.Answer(
            AnswerCard(DialogueState.ANSWER, Intent.KNOWLEDGE, "m", emptyList(), null, null, false),
        )
        assertTrue(gate.complete(answerTicket, answerResult))
        val ready = gate.state() as ScreenState.Ready
        assertTrue(ready.result is ScreenResult.Answer)
        // Ticket identity matters: completing again with a stale ticket fails.
        assertFalse(gate.complete(answerTicket, answerResult))
    }

    @Test
    fun gateFailRequiresCurrentTicketAndClearRestoresIdle() {
        val gate = AssistantScreenGate()
        val ticket = gate.begin(AssistantAction.Ask("q"))!!
        val other = gate.begin(AssistantAction.Ask("q2"))!!
        assertFalse(gate.fail(ticket)) // superseded by `other`
        assertTrue(gate.fail(other))
        assertTrue(gate.state() is ScreenState.Failed)
        gate.clear()
        assertEquals(ScreenState.Idle, gate.state())
    }

    @Test
    fun gateClosedDropsEverything() {
        val gate = AssistantScreenGate()
        gate.begin(AssistantAction.Ask("q"))
        gate.close()
        assertEquals(ScreenState.Closed, gate.state())
        assertNull(gate.begin(AssistantAction.Ask("q2")))
        gate.clear() // clear must not resurrect a closed screen
        assertEquals(ScreenState.Closed, gate.state())
    }

    @Test
    fun gateRejectsScopeMismatchForReviewTickets() {
        val gate = AssistantScreenGate()
        val ticket = gate.begin(AssistantAction.Review(ReviewScope.ROUTE))!!
        val wrongScope = ScreenResult.Review(
            RecommendationCard(SnapshotState.CURRENT, ReviewScope.SOURCES, "s", "m", emptyList(), null),
        )
        assertFalse(gate.complete(ticket, wrongScope))
        val rightScope = ScreenResult.Review(
            RecommendationCard(SnapshotState.CURRENT, ReviewScope.ROUTE, "s", "m", emptyList(), null),
        )
        assertTrue(gate.complete(ticket, rightScope))
    }

    // ---------- DialogueReview snapshot states ----------

    private fun input(observedAt: Long?) = ReviewInput(
        ContextSnapshot(),
        DeviceRoster(emptyList()),
        TelemetryBatch(emptyList(), emptyList()),
        observedAt,
    )

    @Test
    fun reviewSnapshotStatesFollowTheClock() {
        assertEquals(SnapshotState.MISSING, DialogueReview.review(null, now).state)
        assertEquals(SnapshotState.UNKNOWN_TIME, DialogueReview.review(input(null), now).state)
        assertEquals(SnapshotState.FUTURE, DialogueReview.review(input(now + 30), now).state)
        assertEquals(SnapshotState.STALE, DialogueReview.review(input(now - 600), now).state)
        val current = DialogueReview.review(input(now - 5), now)
        assertEquals(SnapshotState.CURRENT, current.state)
        assertTrue(current.message.isNotEmpty())
        assertTrue(current.notices.isNotEmpty()) // NO_ROUTE notice from the empty snapshot
    }

    @Test
    fun reviewScopeFiltersAndOmittedCounts() {
        val page = DialogueReview.review(input(now - 5), now, scope = ReviewScope.ALL, limit = 1)
        assertEquals(1, page.notices.size)
        // omitted is derived: total selected minus the delivered page
        assertEquals(page.total - page.notices.size, page.omitted)
        // notices arrive pre-sorted by priority ordinal
        val ordinals = page.notices.map { it.priority.ordinal }
        assertEquals(ordinals.sorted(), ordinals)
        assertEquals(ReviewPriority.VERIFY, page.notices.first().priority) // NO_ROUTE dominates the empty snapshot

        val sources = DialogueReview.review(input(now - 5), now, scope = ReviewScope.SOURCES)
        assertTrue(sources.notices.all { it.key.startsWith("feed:") })
    }

    @Test(expected = IllegalArgumentException::class)
    fun reviewRejectsOutOfRangeClock() {
        DialogueReview.review(null, -1)
    }

    // ---------- Execution lifecycle ----------

    private fun runtime() = IntelligenceRelease.open(catalog)

    @Test
    fun runtimeAskLifecycleDeliversAnswer() {
        val rt = runtime()
        assertEquals(ScreenState.Idle, rt.state(now))
        val job = rt.begin(AssistantAction.Ask("костра"))!!
        assertEquals(ScreenState.Loading(RequestKind.ANSWER), rt.state(now))
        assertEquals(ExecutionStatus.DELIVERED, rt.execute(job, now))
        val ready = rt.state(now) as ScreenState.Ready
        assertTrue(ready.result is ScreenResult.Answer)
        // The job is consumed; re-execution is superseded.
        assertEquals(ExecutionStatus.SUPERSEDED, rt.execute(job, now))
    }

    @Test
    fun runtimeClearInvalidatesOutstandingJob() {
        val rt = runtime()
        val job = rt.begin(AssistantAction.Ask("костра"))!!
        rt.clear()
        assertEquals(ScreenState.Idle, rt.state(now))
        assertEquals(ExecutionStatus.SUPERSEDED, rt.execute(job, now))
    }

    @Test
    fun runtimeFailedExecutionReportsFailedState() {
        val rt = runtime()
        val job = rt.begin(AssistantAction.Ask("костра"))!!
        // now=-1 trips the dialogue clock require → worker throws → FAILED path.
        assertEquals(ExecutionStatus.FAILED, rt.execute(job, -1))
        val failed = rt.state(now) as ScreenState.Failed
        assertTrue(failed.message.isNotEmpty())
        // A failed job is consumed too.
        assertEquals(ExecutionStatus.SUPERSEDED, rt.execute(job, now))
    }

    @Test
    fun runtimeClosePreventsNewJobs() {
        val rt = runtime()
        rt.begin(AssistantAction.Ask("q"))
        rt.close()
        assertEquals(ScreenState.Closed, rt.state(now))
        assertNull(rt.begin(AssistantAction.Ask("q2")))
    }

    @Test
    fun runtimeStateAtRejectsNegativeClock() {
        val rt = runtime()
        val thrown = runCatching { rt.state(-1) }.exceptionOrNull()
        assertTrue(thrown is IllegalArgumentException)
    }

    @Test
    fun quickActionsMapToAsksOrScopedReviews() {
        assertEquals(ReviewScope.ALL, (AssistantAction.from(QuickAction.OVERVIEW) as AssistantAction.Review).scope)
        assertEquals(ReviewScope.ROUTE, (AssistantAction.from(QuickAction.ROUTE) as AssistantAction.Review).scope)
        val checklist = AssistantAction.from(QuickAction.CHECKLIST) as AssistantAction.Ask
        assertEquals("чек-лист снаряжения", checklist.query)
        val clear = AssistantAction.from(QuickAction.CLEAR_DIALOGUE) as AssistantAction.Ask
        assertEquals("очистить диалог", clear.query)
    }

    @Test
    fun runtimeReviewLifecycleThroughQuickAction() {
        val rt = runtime()
        val job = rt.begin(QuickAction.OVERVIEW)!!
        assertEquals(ExecutionStatus.DELIVERED, rt.execute(job, now, input(now - 5)))
        val ready = rt.state(now) as ScreenState.Ready
        val result = ready.result as ScreenResult.Review
        assertEquals(ReviewScope.ALL, result.card.scope)
        assertEquals(SnapshotState.CURRENT, result.card.state)
        rt.flushPendingReset()
        rt.close()
        rt.cleanup() // legal only after the gate reached Closed
    }

    // ---------- IntegrationSettings bounds ----------

    @Test(expected = IllegalArgumentException::class)
    fun settingsRejectZeroNoticeLimit() {
        IntegrationSettings(noticeLimit = 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun settingsRejectOverlongSnapshotAge() {
        IntegrationSettings(maxSnapshotAge = 3601)
    }

    @Test(expected = IllegalArgumentException::class)
    fun settingsRejectHugeCatalogMaxAge() {
        IntegrationSettings(catalogMaxAge = 253_402_300_800L)
    }
}
