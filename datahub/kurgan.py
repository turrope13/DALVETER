"""One offline bibliographic record. There is deliberately no legal approval or export API."""
import argparse
import csv
import json
import re
import sqlite3
from contextlib import closing
from datetime import date, datetime
from hashlib import sha256
from html.parser import HTMLParser
from pathlib import Path

from .collector import collect
from .editorial import field_diff
from .model import REGIONS, require
from .packages import encode

URL = "https://animals.kurganobl.ru/about/news/13896/"
REGION = "RU-KGN"
KEY = "kgn-news-13896"
REASONS = {
    "unavailable": "Локальный файл недоступен. Ссылка сохранена, если была проверена ранее.",
    "invalid": "Нужны один заголовок, совпадающий title и дата публикации в формате ДД.ММ.ГГГГ.",
    "scope": "Регион отличается. Требуется отдельная сверка территории.",
    "conflict": "Разные заголовки при одной дате публикации либо неоднозначные поля.",
    "older": "Дата публикации раньше уже принятой. Возможна архивная копия.",
    "future": "Публикация датирована позже проверки.",
    "unchanged": "Метаданные совпадают с принятой ссылкой.",
    "review": "Сверьте ссылку, дату и заголовок с указателем ведомства.",
    "linked": "Сохранена только редакционная ссылка.",
    "rejected": "Редактор отклонил изменение. Прежняя ссылка сохранена.",
}


class Header(HTMLParser):
    """Parse only the three fields observed on the Kurgan agency page."""
    def __init__(self):
        super().__init__()
        self.fields = {}
        self.active = None
        self.conflict = False

    def handle_starttag(self, tag, attrs):
        if self.active:
            raise ValueError("nested metadata")
        classes = (dict(attrs).get("class") or "").split()
        if tag in ("title", "h1") or (tag == "div" and "news-item-date" in classes):
            if tag in self.fields:
                self.conflict = True
            self.active = tag
            self.fields[tag] = ""

    def handle_data(self, data):
        if self.active:
            self.fields[self.active] += data

    def handle_endtag(self, tag):
        if self.active:
            require(self.active == tag, "bad closing tag")
            self.active = None

    def metadata(self, raw, region):
        self.feed(raw.decode("utf-8-sig"))
        self.close()
        require(not self.active and len(self.fields) == 3, "missing field")
        title, header, stamp = (" ".join(self.fields[k].split()) for k in ("title", "h1", "div"))
        require(0 < len(title) <= 180 and re.fullmatch(r"[0-9]{2}\.[0-9]{2}\.[0-9]{4}", stamp),
                "invalid metadata")
        if self.conflict or title != header:
            return None
        published = datetime.strptime(stamp, "%d.%m.%Y").date().isoformat()
        return dict(id=KEY, region=region, source=URL, category="news", title=title, published=published)


def _open(root):
    root.mkdir(exist_ok=True, parents=True)
    db = sqlite3.connect(root / "links.sqlite")
    db.execute("""CREATE TABLE IF NOT EXISTS events(seq INTEGER PRIMARY KEY,
        day TEXT, state TEXT, fingerprint TEXT, fields BLOB, changes BLOB, ticket TEXT)""")
    return db


def _last(db):
    result = db.execute("SELECT fields FROM events WHERE state='linked' ORDER BY seq DESC LIMIT 1").fetchone()
    return json.loads(result[0]) if result else None


def _append(db, day, state, fields, changes, ticket=None):
    seq = db.execute("SELECT coalesce(max(seq),0)+1 FROM events").fetchone()[0]
    fingerprint = sha256(encode([seq, day, state, fields, changes])).hexdigest()
    db.execute("INSERT INTO events VALUES(?,?,?,?,?,?,?)",
               (seq, day, state, fingerprint, encode(fields), encode(changes), ticket))
    return dict(seq=seq, checked=day, state=state, reason=REASONS[state], fingerprint=fingerprint,
                changes=changes, retained=_last(db), deferred=int(state == "review"),
                effective=None, ends=None, redistribution="HOLD")


def scan(root, path, day, region=REGION):
    require(region in REGIONS, "unknown region")
    require(date.fromisoformat(day).isoformat() == day, "ISO day required")
    with closing(_open(root)) as db, db:
        db.execute("BEGIN IMMEDIATE")
        old = _last(db)
        try:
            require(not path.is_symlink(), "no symbolic links")
            if not path.is_file():
                raise FileNotFoundError()
            with path.open("rb") as stream:
                raw = stream.read(65537)
            require(len(raw) <= 65536, "oversize")
            fields = Header().metadata(raw, region)
        except OSError:
            return _append(db, day, "unavailable", None, {})
        except ValueError:
            return _append(db, day, "invalid", None, {})
        if fields is None:
            return _append(db, day, "conflict", None, {})
        changes = field_diff(fields, old)
        if region != REGION:
            state = "scope"
        elif fields["published"] > day:
            state = "future"
        elif not changes:
            state = "unchanged"
        elif old and fields["published"] <= old["published"]:
            state = "older" if fields["published"] < old["published"] else "conflict"
        else:
            state = "review"
        if state in ("review", "unchanged"):
            # Never store the input HTML or page body. D001 snapshots are observations only.
            observed = collect(root, KEY, URL, "json", encode([fields]))
            if observed["status"] not in ("updated", "unchanged"):
                state = "invalid"
        last = db.execute("SELECT seq,day,state,fingerprint,fields FROM events ORDER BY seq DESC LIMIT 1").fetchone()
        if state == "review" and last and last[1:3] == (day, state) and json.loads(last[4]) == fields:
            return dict(seq=last[0], state=state, reason=REASONS[state], fingerprint=last[3], checked=day,
                        changes=changes, retained=old, deferred=1, duplicate=True,
                        effective=None, ends=None, redistribution="HOLD")
        return _append(db, day, state, fields, changes)


def resolve(root, fingerprint, disposition, ticket):
    require(disposition in ("linked", "rejected") and re.fullmatch(r"edit-[0-9]{1,8}", ticket),
            "editorial link decision and ticket required")
    with closing(_open(root)) as db, db:
        db.execute("BEGIN IMMEDIATE")
        row = db.execute("SELECT day,state,fingerprint,fields,changes FROM events ORDER BY seq DESC LIMIT 1").fetchone()
        require(row and row[1] == "review" and row[2] == fingerprint, "not the latest review")
        fields = json.loads(row[3])
        if disposition == "linked":
            with Path(__file__).resolve().parents[1].joinpath("SOURCE_MATRIX.csv").open(encoding="utf-8") as file:
                source, = [r for r in csv.DictReader(file) if r["selected"] == "true"]
            require((source["url"], source["region_id"], source["title"], source["published_on"], source["type"])
                    == (URL, REGION, fields["title"], fields["published"], "regional_news"),
                    "changes require independent verification of the matrix")
        return _append(db, row[0], disposition, fields, json.loads(row[4]), ticket)


def history(root):
    with closing(_open(root)) as db:
        return [dict(seq=n, checked=day, state=status, reason=REASONS[status], changes=json.loads(changes),
                     ticket=ticket, fingerprint=fp)
                for n, day, status, changes, ticket, fp in db.execute(
                    "SELECT seq,day,state,changes,ticket,fingerprint FROM events ORDER BY seq")]


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("root", type=Path)
    sub = cli.add_subparsers(dest="action", required=True)
    read = sub.add_parser("scan")
    read.add_argument("path", type=Path)
    read.add_argument("--day", required=True)
    read.add_argument("--region", default=REGION, choices=REGIONS)
    edit = sub.add_parser("resolve")
    edit.add_argument("fingerprint")
    edit.add_argument("disposition", choices=["linked", "rejected"])
    edit.add_argument("ticket")
    sub.add_parser("history")
    args = vars(cli.parse_args())
    command = {"scan": scan, "resolve": resolve, "history": history}[args.pop("action")]
    print(json.dumps(command(**args), ensure_ascii=False, indent=2))
