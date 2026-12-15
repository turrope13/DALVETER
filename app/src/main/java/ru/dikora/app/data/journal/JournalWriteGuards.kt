package ru.dikora.app.data.journal

/** Defense in depth for the existing Room v1 schema. AFTER triggers run only for rows
 * actually written, including INSERT OR IGNORE during restore. Existing inconsistent
 * rows remain readable and can be repaired deliberately; no migration deletes data.
 * Keep trigger names versioned if the policy changes. */
internal val journalWriteGuardSql = listOf(
    """CREATE TRIGGER IF NOT EXISTS dv_journal_outing_insert_v1
        AFTER INSERT ON journal_outings
        WHEN NEW.status NOT IN ('ACTIVE','PAUSED','COMPLETED') OR (NEW.status IN ('ACTIVE','PAUSED') AND (NEW.openSlot IS NOT 'OPEN' OR EXISTS (SELECT 1 FROM journal_outings o WHERE o.id <> NEW.id AND o.status IN ('ACTIVE','PAUSED')))) OR (NEW.status = 'COMPLETED' AND NEW.openSlot IS NOT NULL)
        BEGIN SELECT RAISE(ABORT, 'Invalid journal status or open slot'); END""",
    """CREATE TRIGGER IF NOT EXISTS dv_journal_outing_update_v1
        AFTER UPDATE OF status, openSlot, id ON journal_outings
        WHEN (NEW.status IS NOT OLD.status OR NEW.openSlot IS NOT OLD.openSlot OR NEW.id IS NOT OLD.id) AND (NEW.status NOT IN ('ACTIVE','PAUSED','COMPLETED') OR (NEW.status IN ('ACTIVE','PAUSED') AND (NEW.openSlot IS NOT 'OPEN' OR EXISTS (SELECT 1 FROM journal_outings o WHERE o.id <> NEW.id AND o.status IN ('ACTIVE','PAUSED')))) OR (NEW.status = 'COMPLETED' AND NEW.openSlot IS NOT NULL))
        BEGIN SELECT RAISE(ABORT, 'Invalid journal status or open slot'); END""",
    """CREATE TRIGGER IF NOT EXISTS dv_journal_photo_insert_v1
        AFTER INSERT ON journal_photos
        WHEN NEW.eventId IS NOT NULL AND NOT EXISTS (SELECT 1 FROM journal_events e WHERE e.id = NEW.eventId AND e.outingId = NEW.outingId)
        BEGIN SELECT RAISE(ABORT, 'Invalid journal photo owner'); END""",
    """CREATE TRIGGER IF NOT EXISTS dv_journal_photo_update_v1
        AFTER UPDATE OF outingId, eventId ON journal_photos
        WHEN (NEW.outingId IS NOT OLD.outingId OR NEW.eventId IS NOT OLD.eventId) AND (NEW.eventId IS NOT NULL AND NOT EXISTS (SELECT 1 FROM journal_events e WHERE e.id = NEW.eventId AND e.outingId = NEW.outingId))
        BEGIN SELECT RAISE(ABORT, 'Invalid journal photo owner'); END""",
    """CREATE TRIGGER IF NOT EXISTS dv_journal_event_insert_v1
        AFTER INSERT ON journal_events
        WHEN EXISTS (SELECT 1 FROM journal_photos p WHERE p.eventId = NEW.id AND p.outingId <> NEW.outingId)
        BEGIN SELECT RAISE(ABORT, 'Invalid journal event owner'); END""",
    """CREATE TRIGGER IF NOT EXISTS dv_journal_event_update_v1
        AFTER UPDATE OF outingId, id ON journal_events
        WHEN (NEW.outingId IS NOT OLD.outingId OR NEW.id IS NOT OLD.id) AND (EXISTS (SELECT 1 FROM journal_photos p WHERE p.eventId = NEW.id AND p.outingId <> NEW.outingId))
        BEGIN SELECT RAISE(ABORT, 'Invalid journal event owner'); END"""
)
