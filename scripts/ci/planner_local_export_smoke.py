#!/usr/bin/env python3
"""Prove Planner user-selected local ZIP export through real Android CreateDocument."""
import datetime as dt
import hashlib
import io
import time
import zipfile
import json
import locale
import re
import subprocess
import xml.etree.ElementTree as ET

import planner_smoke_helpers as ui

smoke = ui.smoke
APP = ui.APP
TITLE = "DV-SYNTHETIC-FUTURE-PLAN"
NOTE = "DV-PREP-CHECK-WATER"
DATE_BTN = re.compile(r"^[А-Яа-яЁё]{2,3}, \d{1,2} \S+ \d{4} · \d{2}:\d{2}$")
NEXT = re.compile(r"^(?:(?:change to )?next month|(?:перейти (?:к|на) )?(?:следующий|следующему) месяц(?:у)?)$", re.IGNORECASE)

def label_button(tree, pattern):
    matching = set()
    for value in smoke.labels(tree):
        if pattern.fullmatch(value):
            point = smoke.point(tree,value)
            if point:
                matching.add(point)
    if len(matching)>1:
        raise AssertionError(f"Ambiguous control for semantic pattern: {pattern.pattern}")
    return next(iter(matching),None)

def plan_detail(tree):
    return {TITLE,"Изменить","Закрыть"} <= smoke.labels(tree)

def expected_date(today):
    return dt.date(today.year + (today.month == 12), today.month % 12 + 1, 15)

def full_calendar_date(day):
    # Match the en-US Material3 semantics verified in the first run's Android UI XML.
    locale.setlocale(locale.LC_TIME, "C")
    return f"{day:%A}, {day:%B} {day.day}, {day.year}"

def future_plan_record(expected):
    sandbox=smoke.adb("shell","run-as",APP,"pwd").decode().strip()
    if sandbox not in {"/data/user/0/"+APP,"/data/data/"+APP}:
        raise AssertionError("Unexpected Planner sandbox")
    raw=smoke.adb("shell","run-as",APP,"cat","shared_prefs/dikora_planner.xml")
    value=ET.fromstring(raw).find("string[@name='plans_v1']")
    if value is None or not value.text:
        raise AssertionError("No saved Planner version-one document")
    rows=json.loads(value.text)
    if not isinstance(rows,list) or len(rows)!=1:
        raise AssertionError("Expected one and only one synthetic plan")
    plan=rows[0]
    if not plan.get("id") or plan.get("title")!=TITLE or plan.get("notes")!=NOTE:
        raise AssertionError("Planner title, ID or local note missing")
    start=dt.datetime.fromtimestamp(plan["startsAt"]/1000,dt.timezone.utc).date()
    if start!=expected:
        raise AssertionError(f"Expected next-month date {expected}, observed {start}")
    return plan

def open_planner():
    smoke.tap("План")
    return smoke.wait_for(lambda t:any(
        "Путешествия и подготовка к выездам" in value or value=="Мои путешествия"
        for value in smoke.labels(t)),context="actual Planner destination")


SYSTEM={"com.android.documentsui","com.google.android.documentsui"}
DEST_DIR="/sdcard/Download"
FILE="PLANNER-"+TITLE+".dikora.zip"
DEST=DEST_DIR+"/"+FILE
CAP=128*1024

def choose_local_destination():
    picker=smoke.wait_for(lambda t: any(n.get("package") in SYSTEM for n in t.iter("node")),
                         context="real system CreateDocument window")
    smoke.capture("07-document-create-open",picker)
    # Explicit local Downloads provider navigation; no share sheet, Drive or URI injection.
    tap(SYSTEM,"Show roots",25)
    local=tap(SYSTEM,"Downloads",25)
    smoke.capture("08-picker-local-downloads",local)
    def save_point(tree):
        names={v for n in tree.iter("node") if n.get("package") in SYSTEM
               for v in (n.get("text"),n.get("content-desc")) if v}
        if "Downloads" not in names or not ({FILE,FILE.removesuffix(".zip")} & names):
            return None
        points={p for x in ("SAVE","Save") if (p:=button(tree,SYSTEM,x))}
        if len(points)>1:
            raise AssertionError("Ambiguous local DocumentsUI Save")
        return next(iter(points),None)
    ready=smoke.wait_for(lambda t:save_point(t) is not None,25,
                         context="Downloads selected with exact synthetic filename and save")
    smoke.capture("09-local-downloads-filename-and-save",ready)
    tap_point(save_point(ready))

def check_zip(raw, expected):
    if not 0<len(raw)<CAP:
        raise AssertionError("Export ZIP is empty or exceeds notes-only bound")
    with zipfile.ZipFile(io.BytesIO(raw)) as z:
        if z.namelist()!=["manifest.json","record.json"] or z.testzip() is not None:
            raise AssertionError("ZIP CRC failed or unexpected entry list")
        if sum(e.file_size for e in z.infolist())>CAP:
            raise AssertionError("Unexpectedly large inflated notes-only archive")
        manifest=json.loads(z.read("manifest.json").decode("utf-8"))
        record=json.loads(z.read("record.json").decode("utf-8"))
    if set(manifest)!={"format","formatVersion","module","recordType","recordId","exportedAt","entries"}:
        raise AssertionError("Unexpected manifest schema")
    if (manifest["format"],manifest["formatVersion"],manifest["module"],manifest["recordType"],
        manifest["recordId"],manifest["entries"])!=("DIKORA Export",1,"PLANNER","PLAN",expected["id"],
             [{"path":"record.json","mimeType":"application/json"}]):
        raise AssertionError("Manifest does not describe the same Planner record")
    ts=manifest["exportedAt"]
    if not isinstance(ts,str) or not ts.endswith("Z"):
        raise AssertionError("Export date must be ISO-8601 UTC")
    dt.datetime.fromisoformat(ts.removesuffix("Z")+"+00:00")
    if record!=expected or any(type(record[key]) is not int for key in
                               ("startsAt","durationMinutes","createdAt","updatedAt")):
        raise AssertionError("Exact export record differs from persisted Planner record")
    return manifest

def wait_for_local_zip(expected):
    last=None
    deadline=time.monotonic()+35
    while time.monotonic()<deadline:
        if FILE in smoke.adb("shell","ls","-1",DEST_DIR).decode().splitlines():
            raw=smoke.adb("exec-out","head","-c",str(CAP),DEST)
            try:
                return raw,check_zip(raw,expected)
            except (zipfile.BadZipFile,UnicodeError,ValueError,AssertionError) as e:
                last=str(e)
        time.sleep(1)
    raise AssertionError(f"No verified local Planner ZIP in Downloads: {last}")


def matches(node, value):
    return any(field == value or field.startswith((value + "\n", value + ", ", value + " "))
               for field in (node.get("text", ""), node.get("content-desc", "")))

def button(tree, packages, value, enabled=True):
    parents = {child: parent for parent in tree.iter() for child in parent}
    nodes = set()
    for node in tree.iter("node"):
        if node.get("package") not in packages or not matches(node, value):
            continue
        while node is not None and node.get("package") in packages:
            if node.get("clickable") == "true" or node.get("enabled") == "false":
                if node.get("enabled") == str(enabled).lower():
                    bounds = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
                    if bounds:
                        x1, y1, x2, y2 = map(int, bounds.groups())
                        if x2 > x1 and y2 > y1:
                            nodes.add(((x1 + x2)//2, (y1 + y2)//2))
                break
            node = parents.get(node)
    if len(nodes) > 1:
        raise AssertionError(f"Ambiguous clickable {value!r}")
    return next(iter(nodes), None)

def tap_point(point):
    smoke.adb("shell", "input", "tap", *map(str, point))

def tap(packages, label, timeout=35):
    root = smoke.wait_for(lambda tree: button(tree, packages, label) is not None,
                          timeout, context=f"clickable {label}")
    tap_point(button(root, packages, label))
    return root

def scroll_points(tree):
    rects = []
    for node in tree.iter("node"):
        if node.get("package") != APP or node.get("scrollable") != "true":
            continue
        bounds = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
        if bounds:
            x1, y1, x2, y2 = map(int, bounds.groups())
            if x2 > x1 and y2 > y1:
                rects.append((x1, y1, x2, y2))
    if not rects:
        raise AssertionError("No visible DALVETER scrollable bounds")
    x1, y1, x2, y2 = max(rects, key=lambda r: (r[2]-r[0])*(r[3]-r[1]))
    return ((x1+x2)//2, y1 + 3*(y2-y1)//4, y1 + (y2-y1)//2)


def main():
    smoke.OUT.mkdir(exist_ok=True)
    ui.configure_candidate_offline()
    offline={"before_first_launch":ui.radios()}
    # This runner boots in UTC. Assert before interpreting app storage's epoch.
    if smoke.adb("shell","date","+%z").decode().strip()!="+0000":
        raise AssertionError("Expected UTC disposable emulator")
    lang=smoke.adb("shell","getprop","persist.sys.locale").decode().strip()
    if not lang:
        lang=smoke.adb("shell","getprop","ro.product.locale").decode().strip()
    if lang.replace("_","-").lower()!="en-us":
        raise AssertionError(f"Expected en-US disposable emulator, observed {lang!r}")
    today=dt.date.fromisoformat(smoke.adb("shell","date","+%Y-%m-%d").decode().strip())
    tomorrow_month=expected_date(today)
    smoke.launch()
    guest="Продолжить как гость"
    smoke.capture("01-offline-guest",smoke.wait_for(lambda t:guest in smoke.labels(t),120))
    smoke.tap(guest)
    smoke.wait_for(smoke.home)
    smoke.capture("02-planner",open_planner())
    ui.tap_xy(ui.reveal(lambda t:smoke.point(t,"Создать план"),"Planner create action"))
    smoke.capture("03-plan-editor",smoke.wait_for(lambda t:"Новый план" in smoke.labels(t)))
    ui.type_field("Название *",TITLE)
    ui.tap_xy(ui.reveal(lambda t:label_button(t,DATE_BTN),"current-date button in plan editor"))
    picker=smoke.wait_for(lambda t:label_button(t,NEXT) is not None and "Готово" in smoke.labels(t),
                         context="Material date picker with next-month button")
    smoke.capture("04-date-picker",picker)
    ui.tap_xy(label_button(picker,NEXT))
    smoke.tap(full_calendar_date(tomorrow_month))
    smoke.tap("Готово")
    smoke.wait_for(lambda t:"Новый план" in smoke.labels(t) and "Готово" not in smoke.labels(t),
                   context="return from calendar to plan editor")
    ui.type_field("Заметки",NOTE)
    smoke.tap("Сохранить")
    smoke.capture("05-plan-saved",smoke.wait_for(plan_detail,context="saved future plan detail"))
    initial=future_plan_record(tomorrow_month)
    offline["before_export"]=ui.radios()
    # A clean emulator with no same-named file: never overwrite or remove user data.
    if FILE in smoke.adb("shell","ls","-1",DEST_DIR).decode().splitlines():
        raise AssertionError("Unexpected pre-existing export name")
    smoke.tap("Закрыть")
    ui.reveal(lambda t:smoke.point(t,"Экспортировать") if TITLE in smoke.labels(t) else None,
              "one Planner card with its own export control")
    smoke.tap("Экспортировать")
    warning=smoke.wait_for(lambda t:{"Перед экспортом","Продолжить экспорт"} <= smoke.labels(t)
        and any("ZIP не зашифрован" in x for x in smoke.labels(t))
        and any("План: "+TITLE in x for x in smoke.labels(t)),
        context="privacy confirmation for the exact synthetic Planner record")
    smoke.capture("06-privacy-confirmation",warning)
    smoke.tap("Продолжить экспорт")
    choose_local_destination()
    raw,manifest=wait_for_local_zip(initial)
    smoke.capture("10-returned-to-planner",smoke.wait_for(lambda t:TITLE in smoke.labels(t)
        and "Экспортировать" in smoke.labels(t),context="returned to Planner after local SAF export"))
    if future_plan_record(tomorrow_month)!=initial:
        raise AssertionError("SAF export changed the persisted plan")
    offline["after_export"]=ui.radios()
    # Scoped ephemeral cleanup of this run's verified new scratch file only.
    smoke.adb("shell","rm","--",DEST)
    if FILE in smoke.adb("shell","ls","-1",DEST_DIR).decode().splitlines():
        raise AssertionError("Synthetic scratch output was not removed")
    (smoke.OUT/"offline-planner-local-export.json").write_text(json.dumps({
        "outcome":"PASS","synthetic_title":TITLE,"synthetic_note":NOTE,
        "module":manifest["module"],"record_type":manifest["recordType"],
        "formatVersion":manifest["formatVersion"],"entries":["manifest.json","record.json"],
        "zip_sha256":hashlib.sha256(raw).hexdigest(),"zip_bytes":len(raw),"exported_at_utc":manifest["exportedAt"],
        "same_persisted_record_before_after":True,"local_documentsui_downloads":True,
        "synthetic_scratch_removed":True,"offline":offline,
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
