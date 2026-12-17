#!/usr/bin/env python3
"""Actual Android 35 offline GPX explicit save and force-stop persistence."""
import hashlib
import json
from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET

import route_gpx_smoke_helpers as ui

smoke = ui.smoke
APP = ui.APP
SYSTEM = {"com.android.documentsui", "com.google.android.documentsui"}
NAME = "DALVETER-SAF-SYNTHETIC-ROUTE.gpx"
TITLE = "DV-SYNTHETIC-GPX-ROUTE"
STOPS = ("DV-SYNTH-A","DV-SYNTH-B","DV-SYNTH-C")
FIXTURE = Path(__file__).resolve().parents[2] / "research/fixtures" / NAME
ROOT_SHA = "09014bf1f766f4fc577f1a87837473221ef6546e058fc68e9c9f2ab4a1146fd1"
EMPTY = "Сохранённые маршруты · 0"
NOTICE = "Импортированы названия и координаты. Прочие метаданные GPX не перенесены. Данные не сохранены до нажатия «Сохранить»."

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
        raise AssertionError("Synthetic GPX checksum mismatch")
    root=ET.fromstring(raw)
    ns="{http://www.topografix.com/GPX/1/1}"
    if root.tag!=ns+"gpx" or root.get("version")!="1.1" or len(root)!=1:
        raise AssertionError("Expected a single GPX 1.1 route")
    route=root[0]
    if route.tag!=ns+"rte" or route.findtext(ns+"name")!=TITLE:
        raise AssertionError("Fixture route title mismatch")
    pts=route.findall(ns+"rtept")
    if tuple(n.findtext(ns+"name") for n in pts)!=STOPS:
        raise AssertionError("Expected exact synthetic stop sequence")
    if any(not (-90<=float(n.attrib["lat"])<=90 and -180<=float(n.attrib["lon"])<=180) for n in pts):
        raise AssertionError("Invalid fixture coordinate")

def assert_no_location_grant():
    dump=smoke.adb("shell","dumpsys","package",APP).decode(errors="replace")
    if re.search(r"(?m)android\.permission\.ACCESS_(?:FINE|COARSE|BACKGROUND)_LOCATION: +granted=true\b",dump):
        raise AssertionError("Unexpected location grant during GPX preview")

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
    return root.findtext("string[@name='routes']")

def validate_saved(snapshot):
    if not snapshot:
        raise AssertionError("No persisted routes document after explicit save")
    document=json.loads(snapshot)
    rows=document.get("routes",[])
    if document.get("version")!=1 or len(rows)!=1:
        raise AssertionError("Expected version-one library with exactly one local route")
    route=rows[0]
    if not route.get("id") or route.get("title")!=TITLE or route.get("returnToStart") is not False:
        raise AssertionError("Unexpected saved synthetic route identity, title or loop setting")
    ids=[stop.get("id") for stop in route["stops"]]
    if len(ids)!=len(STOPS) or not all(ids) or len(set(ids))!=len(STOPS):
        raise AssertionError("Missing or ambiguous saved stop IDs")
    points=tuple((p["title"],p["lat"],p["lon"]) for p in route["stops"])
    if points!=tuple(zip(STOPS,(64.5,64.51,64.5225),(50.0,50.015,50.02))):
        raise AssertionError("Unexpected saved stop names/order/coordinates")
    return route, tuple(ids)

def route_library(tree):
    labels=smoke.labels(tree)
    return {"Маршруты","Сохранённые маршруты · 1",TITLE} <= labels

def reopen_map_routes():
    smoke.tap("Карта")
    smoke.wait_for(lambda t:{"Маршруты","Сохранённое"} <= smoke.labels(t),
                   context="actual map workspace")
    smoke.tap("Маршруты")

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
        raise AssertionError("Synthetic GPX copy differs from source")
    smoke.launch()
    guest="Продолжить как гость"
    smoke.capture("01-offline-guest",smoke.wait_for(lambda t:guest in smoke.labels(t),120))
    smoke.tap(guest)
    smoke.wait_for(smoke.home)
    reopen_map_routes()
    smoke.capture("02-empty-routes-before",smoke.wait_for(lambda t: EMPTY in smoke.labels(t),
                         context="actual empty Route Studio"))
    before=route_snapshot()
    ui.tap_xy(ui.reveal(lambda t:smoke.point(t,"Импорт GPX"),"real route GPX import"))
    pick_archive()
    root=smoke.wait_for(preview,seconds=60,context="exact GPX route title, three stops and read-only notice")
    smoke.capture("06-route-preview",root)
    if route_snapshot()!=before:
        raise AssertionError("Route preview mutated route prefs")
    # Explicitly save this one verified synthetic draft once.
    smoke.tap("Сохранить")
    smoke.capture("07-one-saved-route",smoke.wait_for(route_library,
                          context="one named route in app-owned library after explicit save"))
    saved=route_snapshot()
    route, ids=validate_saved(saved)
    net["before_force_stop"]=ui.radios()
    assert_no_location_grant()
    smoke.capture("08-offline-after-force-stop",smoke.navigate_home())
    net["after_relaunch"]=ui.radios()
    reopen_map_routes()
    smoke.capture("09-one-route-after-restart",smoke.wait_for(route_library,
                          context="same saved route visible after process restart"))
    smoke.tap("Открыть")
    smoke.capture("10-route-reopened",smoke.wait_for(
        lambda tree:{"Редактор маршрута",TITLE,"Геометрия маршрута"} <= smoke.labels(tree)
        and any(x.startswith("3 остановок ·") for x in smoke.labels(tree)),
        context="persisted route has three stops when reopened"))
    reopened=route_snapshot()
    if saved!=reopened or validate_saved(reopened)!=(route,ids):
        raise AssertionError("Persisted route or stop identities changed on reopening")
    if fixture_sha(smoke.adb("exec-out","cat",target))!=ROOT_SHA:
        raise AssertionError("The explicit route save changed the original source file")
    assert_no_location_grant()
    (smoke.OUT/"route-gpx-save-restart.json").write_text(json.dumps({
        "outcome":"PASS","fixture_sha256":ROOT_SHA,"synthetic_route_title":TITLE,
        "stop_points":[{"title":p["title"],"lat":p["lat"],"lon":p["lon"]} for p in route["stops"]],
        "route_id_sha256":fixture_sha(route["id"].encode()),
        "stop_ids_sha256":[fixture_sha(i.encode()) for i in ids],
        "route_record_unchanged_after_restart":True,
        "route_saved_count":1,"route_executed":False,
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
