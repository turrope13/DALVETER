#!/usr/bin/env python3
"""Real Android offline KML 2.2 benign line preview and cancel without writing."""
import hashlib
import json
from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET

import route_kml_smoke_helpers as ui

smoke = ui.smoke
APP = ui.APP
SYSTEM = {"com.android.documentsui", "com.google.android.documentsui"}
NAME = "DALVETER-SAF-SYNTHETIC-ROUTE.kml"
TITLE = "DV-KML-СИНТЕТИКА"
STOPS = ("Точка 1","Точка 2","Точка 3")
FIXTURE = Path(__file__).resolve().parents[2] / "research/fixtures" / NAME
ROOT_SHA = "97805fc5051a7dbdd3299697c39252f9405930c236ad6acb872899d66068fb41"
EMPTY = "Сохранённые маршруты · 0"
NOTICE = "Из линии KML перенесены координаты в исходном порядке, без высот и иных метаданных. Данные не сохранены до нажатия «Сохранить»."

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

def pick_archive():
    def picker(root):
        return any(n.get("package") in SYSTEM for n in root.iter("node"))

    root = smoke.wait_for(picker, 25, context="system DocumentsUI window")
    smoke.capture("04-system-picker-open", root)
    for attempt in range(2):
        for _ in range(4):
            root = smoke.wait_for(picker, 12, context="system DocumentsUI active")
            file = button(root, SYSTEM, NAME)
            if file:
                smoke.capture("05-system-picker-with-synthetic-archive", root)
                tap_point(file)
                return
            time.sleep(1)
        if attempt == 0:
            roots = next((button(root, SYSTEM, x) for x in
                          ("Show roots", "Open navigation drawer", "Показать источники")
                          if button(root, SYSTEM, x)), None)
            if not roots:
                break
            tap_point(roots)
            tap(SYSTEM, "Downloads", 18)
    smoke.capture("05-system-picker-file-not-found", root)
    raise AssertionError(f"System picker never exposed {NAME}")


def fixture_sha(raw):
    return hashlib.sha256(raw).hexdigest()

def verify_fixture():
    raw=FIXTURE.read_bytes()
    if len(raw)>4096 or fixture_sha(raw)!=ROOT_SHA:
        raise AssertionError("Synthetic KML checksum mismatch")
    root=ET.fromstring(raw.decode("utf-8"))
    ns="{http://www.opengis.net/kml/2.2}"
    if root.tag!=ns+"kml" or len(root)!=1:
        raise AssertionError("Expected a single standalone KML 2.2 Placemark")
    mark=root[0]
    if mark.tag!=ns+"Placemark" or [child.tag for child in mark]!=[ns+"name",ns+"LineString"]:
        raise AssertionError("Unexpected KML geometry structure")
    if mark[0].text!=TITLE or len(mark[1])!=1 or mark[1][0].tag!=ns+"coordinates":
        raise AssertionError("Expected only named KML LineString")
    actual=tuple(tuple(map(float,p.split(","))) for p in mark[1][0].text.split())
    if actual!=((40.,60.),(40.,60.01),(40.03,60.01)):
        raise AssertionError("Unexpected ordered synthetic longitude/latitude tuples")

def leg_order(tree):
    titles=("1. Точка 1 → Точка 2","2. Точка 2 → Точка 3")
    rows=[n.get("text","") for n in tree.iter("node") if n.get("package")==APP]
    if any(rows.count(title)!=1 for title in titles):
        return False
    a,b=[rows.index(title) for title in titles]
    return a<b and any(re.search(r" · 0°(?: |$)",x) for x in rows[a+1:b]) and any(
        re.search(r" · 90°(?: |$)",x) for x in rows[b+1:])

def assert_no_location_grant():
    dump=smoke.adb("shell","dumpsys","package",APP).decode(errors="replace")
    if re.search(r"(?m)android\.permission\.ACCESS_(?:FINE|COARSE|BACKGROUND)_LOCATION: +granted=true\b",dump):
        raise AssertionError("Unexpected location grant during KML preview")

def route_snapshot():
    sandbox=smoke.adb("shell","run-as",APP,"pwd").decode().strip()
    if sandbox not in {"/data/user/0/"+APP,"/data/data/"+APP}:
        raise AssertionError("Unexpected route sandbox")
    relative="shared_prefs/dikora_routes_v1.xml"
    files=smoke.adb("shell","run-as",APP,"find",".","-maxdepth","2","-type","f").decode().splitlines()
    if "./"+relative not in files:
        return None
    raw=smoke.adb("shell","run-as",APP,"cat",relative)
    root=ET.fromstring(raw)
    rows=root.findtext("string[@name='routes']")
    if rows and json.loads(rows).get("routes"):
        raise AssertionError("Read-only preview wrote a saved route")
    return fixture_sha(raw)

def preview(tree):
    labels=smoke.labels(tree)
    return {"Редактор маршрута",TITLE,"Геометрия маршрута",NOTICE} <= labels and any(
               text.startswith("3 остановок ·") for text in labels)

def main():
    smoke.OUT.mkdir(exist_ok=True)
    verify_fixture()
    ui.configure_candidate_offline()
    net={"before_app":ui.radios()}
    assert_no_location_grant()
    target="/sdcard/Download/"+NAME
    smoke.adb("push",str(FIXTURE),target)
    smoke.adb("shell","am","broadcast","-a","android.intent.action.MEDIA_SCANNER_SCAN_FILE",
              "-d","file://"+target)
    if fixture_sha(smoke.adb("exec-out","cat",target))!=ROOT_SHA:
        raise AssertionError("Synthetic KML copy differs from source")
    smoke.launch()
    guest="Продолжить как гость"
    smoke.capture("01-offline-guest",smoke.wait_for(lambda t:guest in smoke.labels(t),120))
    smoke.tap(guest)
    smoke.wait_for(smoke.home)
    smoke.tap("Карта")
    smoke.wait_for(lambda t:{"Маршруты","Сохранённое"} <= smoke.labels(t),
                   context="actual map workspace")
    smoke.tap("Маршруты")
    smoke.capture("02-empty-routes-before",smoke.wait_for(lambda t: EMPTY in smoke.labels(t),
                         context="actual empty Route Studio"))
    before=route_snapshot()
    ui.tap_xy(ui.reveal(lambda t:smoke.point(t,"Импорт KML"),"real route KML import"))
    pick_archive()
    root=smoke.wait_for(preview,seconds=60,context="exact KML route title, three stops and read-only notice")
    smoke.capture("06-route-preview",root)
    if route_snapshot()!=before:
        raise AssertionError("Route preview mutated route prefs")
    # Reversing, swapping, or collapsing either coordinate pair would change
    # the observed leg direction sequence. Show the read-only leg panel only.
    ui.tap_xy(ui.reveal(lambda t:smoke.point(t,"Расстояния и азимуты"),"read-only route leg details"))
    ui.reveal(leg_order,"ordered synthetic KML legs north then east")
    smoke.capture("07-kml-ordered-north-then-east",smoke.wait_for(leg_order))
    if route_snapshot()!=before:
        raise AssertionError("Opening read-only leg detail mutated route prefs")
    smoke.tap("Отмена")
    smoke.capture("08-empty-routes-after-cancel",smoke.wait_for(lambda t:EMPTY in smoke.labels(t),
                          context="cancel returns to unchanged empty Route Studio"))
    if route_snapshot()!=before or fixture_sha(smoke.adb("exec-out","cat",target))!=ROOT_SHA:
        raise AssertionError("Preview or cancel mutated the route library or fixture")
    net["after_preview_and_cancel"]=ui.radios()
    assert_no_location_grant()
    (smoke.OUT/"route-kml-preview.json").write_text(json.dumps({
        "outcome":"PASS","fixture_sha256":ROOT_SHA,"synthetic_route_title":TITLE,
        "stops_seen_in_order":list(STOPS),"ordered_leg_bearings_degrees":[0,90],"route_snapshot_unchanged":True,
        "system_picker":True,"route_saved_or_executed":False,
        "location_permission_granted":False,"offline":net,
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
