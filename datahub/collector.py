"""Offline observations and optional, explicitly authorised HTTPS collection."""
import csv
import hashlib
import http.client
import io
import json
import re
import sqlite3
import subprocess
import time
import urllib.error
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET
from contextlib import closing
from datetime import datetime, timezone
from html.parser import HTMLParser
from pathlib import Path

LIMIT = 4 * 1024 * 1024


class Incomplete(ValueError):
    pass


class Table(HTMLParser):
    def __init__(self):
        super().__init__()
        self.rows = []
        self.row = self.cell = None
        self.tables = 0
        self.closed = False

    def handle_starttag(self, tag, attrs):
        if tag == 'table':
            self.tables += 1
        if tag == 'tr':
            if not self.tables or self.closed:
                raise ValueError
            if self.row is not None:
                raise Incomplete
            self.row = []
        if tag in ('td', 'th'):
            if self.row is None or self.cell is not None:
                raise Incomplete
            self.cell = []

    def handle_data(self, data):
        if self.cell is not None:
            self.cell.append(data)

    def handle_endtag(self, tag):
        if tag == 'table':
            self.closed = True
        if tag in ('td', 'th') and self.cell is not None:
            self.row.append(''.join(self.cell).strip())
            self.cell = None
        if tag == 'tr' and self.row is not None:
            self.rows.append(self.row)
            self.row = None


def _pairs(items):
    result = {}
    for key, value in items:
        if key in result:
            raise ValueError
        result[key] = value
    return result


def parse(fmt, payload):
    if fmt == 'pdf':
        if not payload.startswith(b'%PDF-'):
            raise ValueError
        proc = subprocess.run(['pdftotext', '-enc', 'UTF-8', '-', '-'], input=payload,
                              stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, timeout=10)
        if proc.returncode or not proc.stdout.strip() or len(proc.stdout) > LIMIT:
            raise Incomplete
        return [{'id': 'document', 'text': proc.stdout.decode().strip()}]
    text = payload.decode('utf-8-sig')
    if fmt == 'json':
        records = json.loads(text, object_pairs_hook=_pairs)
        if not isinstance(records, list):
            raise ValueError
        return records
    if fmt == 'xml':
        if '<!DOCTYPE' in text or '<!ENTITY' in text or '\x00' in text:
            raise ValueError
        root = ET.fromstring(text)
        if root.tag != 'records' or any(r.tag != 'record' or r.attrib or
                                        any(len(c) or c.attrib for c in r) for r in root):
            raise ValueError
        return [_pairs((c.tag, c.text or '') for c in r) for r in root]
    if fmt == 'html':
        parser = Table()
        parser.feed(text)
        parser.close()
        if not parser.closed or parser.tables != 1 or parser.row is not None or parser.cell is not None:
            raise ValueError
        rows = parser.rows
    elif fmt == 'csv':
        rows = list(csv.reader(io.StringIO(text, newline=''), strict=True))
    else:
        raise ValueError
    if not rows or 'id' not in rows[0] or len(set(rows[0])) != len(rows[0]):
        raise ValueError
    if any(len(row) != len(rows[0]) for row in rows):
        raise Incomplete
    return [dict(zip(rows[0], row)) for row in rows[1:]]


def _canonical(row):
    return json.dumps(row, sort_keys=True, allow_nan=False)


def _db(root):
    root = Path(root)
    root.mkdir(exist_ok=True, parents=True)
    db = sqlite3.connect(root / 'collector.sqlite3')
    db.executescript("""
        CREATE TABLE IF NOT EXISTS snapshots(sha TEXT PRIMARY KEY, payload BLOB);
        CREATE TABLE IF NOT EXISTS baseline(source TEXT PRIMARY KEY, url TEXT, fmt TEXT,
          sha TEXT, records TEXT, etag TEXT, modified TEXT);
        CREATE TABLE IF NOT EXISTS journal(seq INTEGER PRIMARY KEY, event TEXT);
        CREATE TABLE IF NOT EXISTS rate(host TEXT PRIMARY KEY, next REAL);
    """)
    return db


def _baseline(db, source):
    return db.execute('SELECT url,fmt,sha,records,etag,modified FROM baseline WHERE source=?',
                      (source,)).fetchone()


def _observe(root, source, url, fmt, payload=None, status=None, headers=None, attempts=0):
    headers = headers or {}
    changes = {key: [] for key in ('added', 'replaced', 'missing', 'duplicates')}
    with closing(_db(root)) as db, db:
        db.execute('BEGIN IMMEDIATE')
        base = _baseline(db, source)
        old = json.loads(base[3]) if base else {}
        sha = None
        if payload is not None and len(payload) > LIMIT:
            status = 'too_large'
        elif payload is not None:
            sha = hashlib.sha256(payload).hexdigest()
            db.execute('INSERT OR IGNORE INTO snapshots VALUES (?,?)', (sha, payload))
            try:
                if base and base[:2] != (url, fmt):
                    raise ValueError
                records = {}
                for row in parse(fmt, payload):
                    if not isinstance(row, dict) or type(row.get('id')) not in (str, int):
                        raise ValueError
                    key = str(row['id']).strip()
                    if not key or len(row) < 2 or any(v is None or v == '' for v in row.values()):
                        raise Incomplete
                    if key in records:
                        changes['duplicates'].append(key)
                        if _canonical(records[key]) != _canonical(row):
                            raise Incomplete
                    records[key] = row
                data = json.dumps(records, ensure_ascii=False, sort_keys=True, allow_nan=False)
                data.encode()
                shared = records.keys() & old.keys()
                changes.update(added=sorted(records.keys() - old.keys()),
                               missing=sorted(old.keys() - records.keys()),
                               replaced=sorted(k for k in shared if _canonical(records[k]) != _canonical(old[k])))
                if any(records[k].keys() != old[k].keys() for k in shared):
                    raise ValueError
                if not records or changes['missing']:
                    raise Incomplete
                status = 'unchanged' if not changes['added'] and not changes['replaced'] else 'updated'
                db.execute('INSERT OR REPLACE INTO baseline VALUES (?,?,?,?,?,?,?)',
                           (source, url, fmt, sha, data, headers.get('ETag'), headers.get('Last-Modified')))
            except Incomplete:
                status = 'incomplete'
            except (ValueError, ET.ParseError, csv.Error, RecursionError):
                status = 'format_changed'
            except (OSError, subprocess.SubprocessError):
                status = 'unavailable'
        event = dict(source_id=source, url=url, fmt=fmt, observed_at=datetime.now(timezone.utc).isoformat(),
                     sha256=sha, previous=base[2] if base else None, status=status,
                     changes=changes, attempts=attempts)
        db.execute('INSERT INTO journal(event) VALUES (?)', (json.dumps(event),))
        return event


def collect(root: Path, source_id: str, url: str, fmt: str, payload: bytes) -> dict:
    return _observe(root, source_id, url, fmt, payload)


class _NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


def _reserve(root, host, interval, sleep):
    with closing(_db(root)) as db, db:
        db.execute('BEGIN IMMEDIATE')
        row = db.execute('SELECT next FROM rate WHERE host=?', (host,)).fetchone()
        now = time.time()
        slot = max(now, row[0]) if row else now
        db.execute('INSERT OR REPLACE INTO rate VALUES (?,?)', (host, slot + interval))
    if slot > now:
        sleep(slot - now)


def fetch(root, source_id, allowed, *, interval=10, sleep=time.sleep, opener=None):
    """Only operator-approved, exact public HTTPS addresses; no discovery."""
    if source_id not in allowed:
        raise PermissionError(source_id)
    url, fmt = allowed[source_id]
    parts = urllib.parse.urlsplit(url)
    if (parts.scheme != 'https' or not parts.hostname or parts.username is not None
            or parts.fragment or interval < 1):
        raise ValueError('invalid source policy')
    opener = opener or urllib.request.build_opener(urllib.request.ProxyHandler({}), _NoRedirect())
    headers = {'User-Agent': 'DALVETER-DataHub/1'}
    with closing(_db(root)) as db:
        base = _baseline(db, source_id)
    if base and base[:2] == (url, fmt):
        for name, value in zip(('If-None-Match', 'If-Modified-Since'), base[4:]):
            if value:
                headers[name] = value
    request = urllib.request.Request(url, headers=headers)
    for attempt in range(1, 4):
        _reserve(root, parts.hostname, interval, sleep)
        try:
            with opener.open(request, timeout=15) as response:
                if response.status != 200:
                    return _observe(root, source_id, url, fmt, status='incomplete', attempts=attempt)
                data = response.read(LIMIT + 1)
                length = response.headers.get('Content-Length')
                if length and length != str(len(data)) and len(data) <= LIMIT:
                    return _observe(root, source_id, url, fmt, status='incomplete', attempts=attempt)
                return _observe(root, source_id, url, fmt, data, headers=response.headers, attempts=attempt)
        except urllib.error.HTTPError as error:
            error.close()
            if error.code == 304 and len(headers) > 1:
                return _observe(root, source_id, url, fmt, status='unchanged', attempts=attempt)
            if error.code not in (408, 429, 500, 502, 503, 504) or error.headers.get('Retry-After'):
                break
        except (OSError, http.client.HTTPException):
            pass
        if attempt < 3:
            sleep(2 ** attempt)
    return _observe(root, source_id, url, fmt, status='unavailable', attempts=attempt)
