#!/usr/bin/env python3
"""Test helpers from validated #81, source 5272f449c1ce93d12d36c8776fa899a3152305ac."""
import json
import re
import time
import xml.etree.ElementTree as ET

import emulator_smoke as smoke

APP = smoke.PACKAGE
NAME = "DV-SMOKE-DATELINE"
LAT = "64.5"
LON = "179.75"
RADIOS = {"airplane_mode_on": "1", "wifi_on": "0", "mobile_data": "0"}

def bounds(node):
    m = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
    if not m:
        return None
    a, b, c, d = map(int, m.groups())
    return (a,b,c,d) if c > a and d > b else None

def swipe(tree, direction):
    rects = [r for n in tree.iter("node") if n.get("package")==APP and
             n.get("scrollable")=="true" and (r := bounds(n))]
    if not rects:
        raise AssertionError("No visible app scrollable to reveal target")
    a,b,c,d = max(rects, key=lambda r:(r[2]-r[0])*(r[3]-r[1]))
    x = (a+c)//2
    y1, y2 = b+3*(d-b)//4, b+(d-b)//2
    if direction == "up":
        y1, y2 = y2, y1
    smoke.adb("shell","input","swipe",str(x),str(y1),str(x),str(y2),"430")
    time.sleep(.4)

def editor_point(tree, label):
    parents = {c:p for p in tree.iter() for c in p}
    candidates = set()
    for node in tree.iter("node"):
        if node.get("package") != APP or not any(
            v == label or v.startswith((label + ", ",label + "\n")) 
            for v in (node.get("text",""),node.get("content-desc",""))):
            continue
        while node is not None and node.get("package")==APP:
            if node.get("class")=="android.widget.EditText":
                if node.get("enabled")=="true" and (r := bounds(node)):
                    candidates.add(((r[0]+r[2])//2,(r[1]+r[3])//2))
                break
            node = parents.get(node)
    if len(candidates)>1:
        raise AssertionError("Ambiguous editor field " + label)
    return next(iter(candidates),None)

def reveal(point, description, direction="down", attempts=11):
    for i in range(attempts):
        root = smoke.wait_for(lambda t: bool(smoke.labels(t)), 12, context="DALVETER surface")
        found = point(root)
        if found:
            return found
        if i+1 < attempts:
            swipe(root,direction)
    raise AssertionError(f"Cannot locate {description}; visible labels={sorted(smoke.labels(root))[:40]!r}")

def tap_xy(point):
    smoke.adb("shell","input","tap",*map(str,point))

def type_field(label, value):
    if not re.fullmatch(r"[A-Z0-9.\-]+",value):
        raise ValueError("Unexpected fixture text")
    tap_xy(reveal(lambda tree:editor_point(tree,label),label))
    smoke.adb("shell","input","text",value)
    raw = smoke.adb("shell","dumpsys","input_method").decode(errors="replace")
    if re.search(r"\b(?:mInputShown|mIsInputViewShown)=true\b",raw):
        smoke.adb("shell","input","keyevent","4")
    smoke.wait_for(lambda tree: value in smoke.labels(tree), 12, context="typed " + label)

def radios():
    values = {k: smoke.adb("shell","settings","get","global",k).decode().strip() for k in RADIOS}
    if values != RADIOS:
        raise AssertionError(f"Missing offline flags: {values!r}")
    dump = smoke.adb("shell","dumpsys","connectivity").decode(errors="replace")
    active = re.findall(r"(?m)^ *Active default network: *(.*?) *\r?$",dump)
    if active != ["none"]:
        raise AssertionError(f"Active default network not confirmed absent: {active!r}")
    return {**values, "active_default_network":"none"}

def configure_candidate_offline():
    # Standard svc may leave the persistent mobile-data toggle at 1 while the
    # radio is already in airplane mode. Explicitly disable it on the disposable AVD.
    smoke.adb("shell","cmd","connectivity","airplane-mode","enable")
    smoke.adb("shell","svc","wifi","disable")
    smoke.adb("shell","svc","data","disable")
    smoke.adb("shell","settings","put","global","mobile_data","0")
    deadline = time.monotonic()+30
    last = None
    while time.monotonic() < deadline:
        try:
            result = radios()
            (smoke.OUT/"offline-settings.json").write_text(json.dumps({"confirmed":True,**result},indent=2))
            return
        except AssertionError as exc:
            last = str(exc)
            time.sleep(2)
    (smoke.OUT/"offline-settings.json").write_text(json.dumps({"confirmed":False,"error":last},indent=2))
    raise AssertionError(last)

def saved_record():
    sandbox = smoke.adb("shell","run-as",APP,"pwd").decode().strip()
    if sandbox not in {"/data/user/0/"+APP,"/data/data/"+APP}:
        raise AssertionError("Unexpected sandbox")
    raw = smoke.adb("shell","run-as",APP,"cat","shared_prefs/dikora_local.xml")
    node = ET.fromstring(raw).find("string[@name='saved_places']")
    if node is None or not node.text:
        raise AssertionError("No persisted place list")
    payload = json.loads(node.text)
    places = payload if isinstance(payload,list) else payload.get("places",[])
    if len(places) != 1 or places[0].get("name") != NAME:
        raise AssertionError("Expected exactly one synthetic place")
    record = places[0]
    if not record.get("id") or record.get("latitude")!=float(LAT) or record.get("longitude")!=float(LON):
        raise AssertionError("Persisted fixture id/coordinates do not match")
    return record

def open_saved():
    smoke.tap("Карта")
    smoke.tap("Сохранённое")
    return smoke.wait_for(lambda t:any("Поиск по названию и описанию" in x or x == "Карточки" for x in smoke.labels(t)),
                          context="saved places pane")

def point_detail(tree):
    texts = smoke.labels(tree)
    return {NAME,"Редактировать место"} <= texts
