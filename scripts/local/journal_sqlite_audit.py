#!/usr/bin/env python3
"""Read-only aggregate audit of a consistent, offline copy of a DALVETER journal.
No row values or IDs in output. Never repairs a database or certifies Android Room.
"""
import argparse
import json
from pathlib import Path
import sqlite3


def audit(db):
    # The caller provides a read transaction (or an isolated synthetic database).
    # Integrity/FK messages may contain identifiers: report counts only.
    integrity = db.execute('PRAGMA integrity_check').fetchall()
    result = {
        'integrity_ok': integrity == [('ok',)],
        'foreign_key_violations': sum(1 for _ in db.execute('PRAGMA foreign_key_check')),
        'photo_event_outing_mismatches': db.execute('''SELECT count(*) FROM journal_photos p
            JOIN journal_events e ON e.id = p.eventId WHERE p.outingId <> e.outingId''').fetchone()[0],
        'invalid_open_slots': db.execute('''SELECT count(*) FROM journal_outings
            WHERE status NOT IN ('ACTIVE','PAUSED','COMPLETED')
            OR (status IN ('ACTIVE','PAUSED') AND (openSlot IS NULL OR openSlot <> 'OPEN'))
            OR (status='COMPLETED' AND openSlot IS NOT NULL)''').fetchone()[0],
        'multiple_open_outings': max(0, db.execute('''SELECT count(*) FROM journal_outings
            WHERE status IN ('ACTIVE','PAUSED')''').fetchone()[0] - 1),
    }
    result['passed'] = result['integrity_ok'] and all(result[k] == 0 for k in result if k != 'integrity_ok')
    return result


def audit_copy(path):
    path = Path(path).resolve(strict=True)
    if not path.is_file():
        raise ValueError('Expected an offline database file')
    # mode=ro protects the supplied file; do not use immutable=1 (would ignore WAL).
    db = sqlite3.connect(path.as_uri() + '?mode=ro', uri=True)
    try:
        db.execute('PRAGMA query_only=ON')
        db.execute('BEGIN')
        return audit(db)
    finally:
        db.close()


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('database', help='Consistent offline database copy; do not use live app data')
    args = p.parse_args()
    try:
        result = audit_copy(args.database)
    except (OSError, ValueError, sqlite3.Error):
        print(json.dumps({'passed': False, 'error': 'database unavailable or incompatible'}))
        return 2
    print(json.dumps(result, indent=2))
    return 0 if result['passed'] else 1


if __name__ == '__main__':
    raise SystemExit(main())
