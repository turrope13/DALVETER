#!/usr/bin/env python3
"""Verify a notes-only Journal event persisted across an offline Android restart."""
import hashlib
import json
from pathlib import Path
import re
import sqlite3
import subprocess
import tempfile
import xml.etree.ElementTree as ET

import diary_smoke_helpers as ui

smoke = ui.smoke
APP = ui.APP
OUTING = "DV-SYNTHETIC-DIARY"
EVENT = "DV-SYNTHETIC-NOTE"
NOTE = "DV-NOTES-ONLY-OFFLINE"
DB = "dikora_journal.db"

def tap_visible(label, description=None):
    ui.tap_xy(ui.reveal(lambda tree:smoke.point(tree,label),description or label))

def open_diary():
    # Source-verified existing drawer route; no GPS, chart, or field mode entry.
    tap_visible("Открыть меню","Home navigation drawer action")
    smoke.wait_for(lambda t:"Дневник" in smoke.labels(t) and "Все разделы" in smoke.labels(t),
                   context="actual navigation drawer")
    tap_visible("Дневник","Diary destination in the open drawer")
    return smoke.wait_for(lambda t: "Дневник" in smoke.labels(t) and any(
        x in smoke.labels(t) for x in ("Начать выезд","Поиск по выездам")
    ),context="actual Diary route")

def reveal_text(label):
    ui.reveal(lambda t: label in smoke.labels(t), "Diary text "+label)
    return smoke.wait_for(lambda t: label in smoke.labels(t),context="Diary note text")

def no_location_grant():
    dump=smoke.adb("shell","dumpsys","package",APP).decode(errors="replace")
    for name in ("ACCESS_FINE_LOCATION","ACCESS_COARSE_LOCATION","ACCESS_BACKGROUND_LOCATION"):
        if re.search(r"(?m)android\.permission\."+name+r": +granted=true\b",dump):
            raise AssertionError("Unexpected location permission grant")

def read_synthetic_room():
    # Called only with the process stopped. Copy DB/WAL into a disposable host
    # temporary directory, query read-only, never publish raw SQLite files.
    sandbox=smoke.adb("shell","run-as",APP,"pwd").decode().strip()
    if sandbox not in ("/data/user/0/"+APP,"/data/data/"+APP):
        raise AssertionError("Unexpected journal sandbox")
    listed=smoke.adb("shell","run-as",APP,"ls","-1","databases").decode().splitlines()
    if DB not in listed:
        raise AssertionError("Journal database absent")
    with tempfile.TemporaryDirectory(prefix="dalveter-synthetic-journal-") as td:
        path=Path(td)/DB
        for name in (DB,DB+"-wal",DB+"-shm"):
            if name in listed:
                raw=smoke.adb("exec-out","run-as",APP,"cat","databases/"+name)
                (Path(td)/name).write_bytes(raw)
        with sqlite3.connect(path.as_uri()+"?mode=ro",uri=True) as con:
            con.execute("PRAGMA query_only=ON")
            con.row_factory=sqlite3.Row
            outing=con.execute("SELECT * FROM journal_outings").fetchall()
            event=con.execute("SELECT * FROM journal_events").fetchall()
            photo=con.execute("SELECT count(*) FROM journal_photos").fetchone()[0]
    if len(outing)!=1 or len(event)!=1 or photo!=0:
        raise AssertionError("Expected exactly one synthetic outing and NOTE and zero photos")
    a,b=dict(outing[0]),dict(event[0])
    if not a["id"] or not b["id"] or b["outingId"]!=a["id"] or a["title"]!=OUTING:
        raise AssertionError("Expected stable synthetic outing/event IDs and parent")
    if a["kind"]!="REST" or a["status"]!="COMPLETED" or a["openSlot"] is not None:
        raise AssertionError("Expected completed local REST outing, no live slot")
    if b["type"]!="NOTE" or b["title"]!=EVENT or b["comment"]!=NOTE:
        raise AssertionError("Expected notes-only journal event")
    if a["place"] is not None or any(b[k] is not None for k in
            ("placeName","fishSpecies","fishCount","fishWeight","fishLength","lure","tackle","animalSpecies","huntOutcome")):
        raise AssertionError("Unexpected non-note event fields")
    return a,b

def app_stop():
    smoke.adb("shell","am","force-stop",APP)
    p=subprocess.run(["adb","shell","pidof",APP],stdout=subprocess.PIPE,stderr=subprocess.PIPE,timeout=10)
    if p.returncode!=1 or p.stdout.strip():
        raise AssertionError("Cannot confirm stopped DALVETER process")

def main():
    smoke.OUT.mkdir(exist_ok=True)
    ui.configure_candidate_offline()
    net={"before_first_launch":ui.radios()}
    no_location_grant()
    smoke.launch()
    guest="Продолжить как гость"
    smoke.capture("01-offline-guest",smoke.wait_for(lambda t:guest in smoke.labels(t),120))
    smoke.tap(guest)
    smoke.wait_for(smoke.home)
    smoke.capture("02-diary",open_diary())
    tap_visible("Начать выезд","local journal outing form")
    smoke.wait_for(lambda t:"Название выезда *" in smoke.labels(t),context="journal editor")
    tap_visible("Отдых","local REST outing type")
    ui.type_field("Название выезда *",OUTING)
    smoke.tap("Сохранить")
    smoke.wait_for(lambda t:OUTING in smoke.labels(t),context="synthetic local diary outing")
    tap_visible("Добавить событие","journal event action")
    smoke.wait_for(lambda t:"Название (необязательно)" in smoke.labels(t),context="journal event editor")
    tap_visible("Заметка","notes-only event type")
    ui.type_field("Название (необязательно)",EVENT)
    ui.type_field("Наблюдение природы / погода / заметка",NOTE)
    smoke.tap("Сохранить")
    smoke.capture("03-note-visible-before-restart",reveal_text(NOTE))
    # Only finalizes local bookkeeping; no safety, track, or messaging UI.
    ui.tap_xy(ui.reveal(lambda t:smoke.point(t,"Завершить выезд"),"local outing completion",direction="up"))
    smoke.wait_for(lambda t:"Завершить выезд?" in smoke.labels(t),context="local completion dialog")
    smoke.tap("Завершить")
    smoke.wait_for(lambda t:"Завершить выезд?" not in smoke.labels(t),context="local outing completion committed")
    net["before_force_stop"]=ui.radios()
    no_location_grant()
    app_stop()
    before=read_synthetic_room()
    smoke.launch()
    smoke.capture("04-main-after-offline-restart",smoke.wait_for(smoke.home))
    net["after_relaunch"]=ui.radios()
    open_diary()
    tap_visible(OUTING,"retained completed diary outing")
    smoke.capture("05-note-visible-after-restart",reveal_text(NOTE))
    no_location_grant()
    app_stop()
    after=read_synthetic_room()
    if before!=after:
        raise AssertionError("Persisted synthetic Journal rows changed across reopening")
    fingerprint=hashlib.sha256(json.dumps(after,sort_keys=True,separators=(",",":")).encode()).hexdigest()
    (smoke.OUT/"offline-diary-smoke.json").write_text(json.dumps({
        "outcome":"PASS","synthetic_outing":OUTING,"synthetic_event":EVENT,"note":NOTE,
        "complete_synthetic_rows_unchanged":True,"rows_sha256":fingerprint,"journal_photos":0,
        "location_permission_granted":False,"offline":net
    },indent=2),encoding="utf-8")

if __name__=="__main__":
    try:
        main()
    except Exception:
        try:
            smoke.capture("99-last-window-on-failure",smoke.hierarchy())
        except (subprocess.SubprocessError,ET.ParseError,AssertionError):
            pass
        raise
