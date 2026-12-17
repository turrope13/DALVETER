package ru.dikora.app.data.map

import java.io.Closeable
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import ru.dikora.app.data.backup.withRestoreDocumentWrite

/** Single-owner lifecycle; invoke on an IO owner. No Android callbacks or automatic restart. */
enum class PersonalTrackSessionState { ACTIVE, PAUSED, FINISHED, STORAGE_FAILED }

data class PersonalTrackSessionStatus(val state: PersonalTrackSessionState, val snapshot: PersonalTrackSnapshot,
    val savedPointCount: Int)

class PersonalTrackSession private constructor(private val store: PersonalTrackStore, private val id: String,
    private val recorder: PersonalTrackRecorder, initial: StoredPersonalTrack) {
    private var persisted = initial
    private var state = if (initial.snapshot.paused) PersonalTrackSessionState.PAUSED else PersonalTrackSessionState.ACTIVE
    private var flushNextPoint = true

    fun status() = PersonalTrackSessionStatus(state, recorder.snapshot(), persisted.snapshot.pointCount)

    fun observe(fix: PersonalTrackFix, nowNanos: Long): PersonalTrackDecision {
        check(state == PersonalTrackSessionState.ACTIVE) { "Запись не активна" }
        val decision = recorder.observe(fix, nowNanos)
        if (decision == PersonalTrackDecision.RECORDED) {
            if (recorder.isFull) finish()
            else if (flushNextPoint || recorder.recordedCount - persisted.snapshot.pointCount >= CHECKPOINT_POINTS) {
                persist(recorder.snapshot())
                flushNextPoint = false
            }
        }
        return decision
    }

    /** Foreground UI contract: return only after any newly accepted point is persisted. */
    fun observeAndCheckpoint(fix: PersonalTrackFix, nowNanos: Long): PersonalTrackSessionStatus {
        val decision = observe(fix, nowNanos)
        if (decision == PersonalTrackDecision.RECORDED && recorder.recordedCount > persisted.snapshot.pointCount) {
            checkpoint()
        }
        return status()
    }

    fun markGap() { if (state == PersonalTrackSessionState.ACTIVE) recorder.markGap() }

    /** The caller can flush on a timer or on leaving the screen. */
    fun checkpoint() {
        check(state == PersonalTrackSessionState.ACTIVE || state == PersonalTrackSessionState.PAUSED)
        persist(recorder.snapshot())
    }

    fun pause() {
        check(state == PersonalTrackSessionState.ACTIVE)
        recorder.pause()
        persist(recorder.snapshot())
        state = PersonalTrackSessionState.PAUSED
    }

    fun resume() {
        check(state == PersonalTrackSessionState.PAUSED)
        recorder.resume()
        flushNextPoint = true
        persist(recorder.snapshot())
        state = PersonalTrackSessionState.ACTIVE
    }

    /** Stop recording even on storage failure. A failed session cannot silently resume. */
    fun finish() {
        check(state == PersonalTrackSessionState.ACTIVE || state == PersonalTrackSessionState.PAUSED) {
            "Сеанс завершён или остановлен из-за ошибки хранения"
        }
        recorder.pause()
        persist(recorder.snapshot())
        state = PersonalTrackSessionState.FINISHED
    }

    private fun persist(snapshot: PersonalTrackSnapshot) {
        try {
            // The on-disk pause is also a pending segment boundary. Resume is
            // active in memory, but do not clear that boundary before a new fix.
            val durable = if (persisted.snapshot.paused && persisted.snapshot.pointCount > 0 &&
                snapshot.pointCount == persisted.snapshot.pointCount) snapshot.copy(paused = true) else snapshot
            persisted = store.save(id, durable, persisted.revision)
        } catch (e: Exception) {
            recorder.pause()
            state = PersonalTrackSessionState.STORAGE_FAILED
            throw e
        }
    }

    companion object {
        private const val CHECKPOINT_POINTS = 10

        /** Foreground owner holds this lease from before requesting GPS until final cleanup. */
        internal fun tryAcquireRecordingLease(): Closeable? = LocalRestoreWriteBarrier.instance.tryWriter()
        /**
         * Explicitly continue a reviewed revision in a fresh file. The source is read-only.
         * Return paused. Caller requests location only after a separate resume action.
         * requestedAtNanos uses elapsedRealtimeNanos, never wall time.
         */
        fun continueCopy(
            store: PersonalTrackStore, sourceId: String, reviewedRevision: String,
            newId: String, requestedAtNanos: Long, maxPoints: Int = 10_000
        ): PersonalTrackSession = withRestoreDocumentWrite({ error("Запись временно заблокирована.") }) {
            // Keep admission from reviewed source read through creation of the copy.
            require(newId != sourceId)
            val saved = requireNotNull(store.load(sourceId)) { "Исходный трек не найден" }
            check(saved.revision == reviewedRevision) { "Трек изменился. Проверьте новую версию." }
            val recorder = PersonalTrackRecorder(maxPoints)
            recorder.seedPaused(saved.snapshot, requestedAtNanos)
            val copy = store.save(newId, recorder.snapshot(), null)
            PersonalTrackSession(store, newId, recorder, copy)
        }

        /** Foreground entry: admit the first valid fix before publishing any file. */
        internal fun startWithFirstFix(
            store: PersonalTrackStore, id: String, fix: PersonalTrackFix, nowNanos: Long
        ): PersonalTrackSession? {
            val recorder = PersonalTrackRecorder()
            if (recorder.observe(fix, nowNanos) != PersonalTrackDecision.RECORDED) return null
            val saved = store.save(id, recorder.snapshot(), null)
            return PersonalTrackSession(store, id, recorder, saved).apply { flushNextPoint = false }
        }

        /** Creates a new ID only; old snapshots can be viewed but never resumed implicitly. */
        fun start(store: PersonalTrackStore, id: String, maxPoints: Int = 10_000): PersonalTrackSession {
            val recorder = PersonalTrackRecorder(maxPoints)
            return PersonalTrackSession(store, id, recorder, store.save(id, recorder.snapshot(), null))
        }
    }
}
