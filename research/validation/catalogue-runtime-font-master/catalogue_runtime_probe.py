#!/usr/bin/env python3
"""Read-only API35 guest navigation with independent direct no-swipe entry points."""
import json
import re
import struct
import subprocess
import time
import xml.etree.ElementTree as ET

import emulator_smoke as ui
from android_ui_geometry import Rect, plan

PKG = ui.PACKAGE
STEPS = ("catalog-menu", "gear-menu", "search-home", "search-menu-season")
FIELDS = ("entry", "anchor", "destination", "back")
receipt = {name: dict.fromkeys(FIELDS, "NOT_RUN") for name in STEPS}
out = ui.OUT
offline = {}
startup = dict.fromkeys(('own_focus','foreign_focus','missing_focus','adb_focus_error',
                         'own_hierarchy','guest_label','guest_clickable','home','adb_xml_error'), 0)
LIMIT = time.monotonic() + 360
guest_open = "NOT_RUN"

class EntryBlocked(Exception):
    pass

def shell(*args):
    return ui.adb("shell", *args, timeout=15).decode("utf-8", "replace").strip()

FOCUS_RE = re.compile(r"(?m)^[ \t]*mCurrentFocus=([^\r\n]+)")
WINDOW_RE = re.compile(r"Window\{[0-9a-fA-F]+ u\d+ ([A-Za-z0-9._]+)/[A-Za-z0-9._$]+(?: EXITING)?\}")

def classify_focus(display_dump):
    # AOSP android-15.0.0_r1 DisplayContent.dump emits mCurrentFocus.
    # Do not accept per-window listings, focused app (task), multiple displays
    # or unverified fallback as proof of the current app window.
    matches = FOCUS_RE.findall(display_dump)
    m = WINDOW_RE.fullmatch(matches[0].strip()) if len(matches) == 1 else None
    if not m or " EXITING}" in m[0]:
        return "missing_focus"
    return "own_focus" if m[1] == PKG else "foreign_focus"

def focus_status():
    return classify_focus(shell("dumpsys", "window", "displays"))

def focus():
    return PKG if focus_status() == "own_focus" else None

def need(ok, code):
    if not ok:
        raise AssertionError(code)

def png():
    data = ui.adb("exec-out", "screencap", "-p", timeout=15)
    need(data.startswith(ui.PNG) and data[12:16] == b"IHDR", "invalid_png")
    return data, struct.unpack(">II", data[16:24])

def geometry():
    _, (w, h) = png()
    viewport = Rect(0, 0, w, h)
    display = shell("dumpsys", "window", "displays")
    bars = {}
    pattern = (r"(?:mType|type)=(statusBars|navigationBars)\s+(?:mFrame|frame)="
               r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\s+(?:mVisible|visible)=true")
    for kind, a, b, c, d in re.findall(pattern, display):
        rect = Rect(*map(int, (a, b, c, d)))
        if rect.valid and rect.clip(viewport) == rect and (rect.right - rect.left == w or rect.bottom - rect.top == h):
            bars.setdefault(kind, set()).add(rect)
    need(set(bars) == {"statusBars", "navigationBars"} and
         all(len(x) == 1 for x in bars.values()), "BLOCKED_OBSERVABILITY_viewport_insets_unverified")
    return viewport, tuple(r for rs in bars.values() for r in rs)

def sample(*, verify_focus=True):
    need(time.monotonic() < LIMIT, "tour_budget")
    if verify_focus:
        need(focus() == PKG, "app_not_focused")
    root = ui.hierarchy()
    for node in root.iter("node"):
        for attr in ("text", "content-desc"):
            if node.get(attr):
                node.set(attr, node.get(attr).strip())
    return root

def wait(pred, code, seconds=17):
    until = min(LIMIT, time.monotonic()+seconds)
    while time.monotonic() < until:
        try:
            root = sample()
            if pred(root):
                return root
        except (AssertionError, subprocess.SubprocessError, ET.ParseError):
            pass
        time.sleep(.5)
    raise AssertionError(code)

def anchor(*labels):
    return lambda r: set(labels) <= ui.labels(r)

def back(destination):
    need(focus() == PKG, "focus_changed_before_back")
    shell("input", "keyevent", "KEYCODE_BACK")
    return wait(destination, "physical_back_destination")

def home():
    ui.launch()
    wait(ui.home, "home_not_confirmed", 26)

def recover():
    # No app data is cleared. Restart only this test package, outside the route result.
    shell("am", "force-stop", PKG)
    home()

def evidence(name, predicate):
    wait(predicate, "screenshot_destination")
    data, _ = png()
    need(focus() == PKG, "focus_changed_during_screenshot")
    (out / ("tour-" + name + ".png")).write_bytes(data)

def no_network(prepare=True):
    phase = "before" if prepare else "after"
    if prepare:
        shell("cmd", "connectivity", "airplane-mode", "enable")
        shell("svc", "wifi", "disable")
        shell("svc", "data", "disable")
    consecutive=[]
    deadline=time.monotonic()+35
    while time.monotonic()<deadline:
        state={key:shell("settings","get","global",key) for key in ("airplane_mode_on","wifi_on","mobile_data")}
        defaults=re.findall(r"^[ \t]*Active default network:[ \t]*([^\r\n]*?)[ \t]*\r?$", shell("dumpsys","connectivity"),re.M)
        state["unique_default_absent"]=[s.strip() for s in defaults]==["none"]
        okay=state["airplane_mode_on"]=="1" and state["wifi_on"]=="0" and state["unique_default_absent"]
        consecutive=consecutive+[state] if okay else []
        if len(consecutive)==2:
            offline[phase]=consecutive
            return
        time.sleep(2)
    raise AssertionError("effective_offline_not_proven_"+phase)

def startup_observe(guest):
    deadline = min(LIMIT, time.monotonic() + 100)
    while time.monotonic() < deadline:
        try:
            status = focus_status()
        except (OSError, subprocess.SubprocessError):
            status = "adb_focus_error"
        startup[status] += 1
        try:
            root = sample(verify_focus=False)
            labels = ui.labels(root)
            if labels:
                startup["own_hierarchy"] += 1
            if guest in labels:
                startup["guest_label"] += 1
            guest_point = ui.point(root, guest)
            if guest_point is not None:
                startup["guest_clickable"] += 1
            is_home = ui.home(root)
            if is_home:
                startup["home"] += 1
            if status == "own_focus" and (is_home or guest_point is not None):
                return is_home
        except (AssertionError, OSError, subprocess.SubprocessError, ET.ParseError):
            startup["adb_xml_error"] += 1
        time.sleep(1)
    if not startup["own_focus"]:
        raise AssertionError("BLOCKED_OBSERVABILITY_current_app_window")
    if startup["guest_label"] or startup["home"] or not startup["own_hierarchy"]:
        raise AssertionError("BLOCKED_OBSERVABILITY_interactive_guest_or_concurrent_focus")
    raise AssertionError("guest_and_home_absent_in_own_hierarchy")

def tap(label, origin):
    root = wait(origin, "origin_not_observed")
    viewport, forbidden = geometry()
    decision = plan(ET.tostring(root, encoding="unicode"), app=PKG, focus=focus(),
                    window=viewport, forbidden=forbidden, label=label)
    if decision.kind != "tap":
        raise EntryBlocked("selector_" + decision.reason)
    need(focus() == PKG, "focus_changed_before_tap")
    shell("input", "tap", *map(str, decision.points[0]))

DRAWER = lambda r: "Карта и места" in ui.labels(r) and bool(
    ui.labels(r) & {"Дневник", "Снаряжение", "Сезоны", "Все разделы", "Настройки"})
SEARCH = anchor("Глобальный поиск", "Локальный поиск по данным DALVETER")
CATALOG = anchor("Все возможности DALVETER", "Глобальный поиск по всем записям")
GEAR = anchor("Снаряжение", "Личный каталог снаряжения")


def font_receipt():
    need(shell("settings","get","system","font_scale")=="2.0","font_setting_not_200")
    need(focus()==PKG,"foreign_focus_for_font_receipt")
    text=shell("dumpsys","activity","top")
    owners=list(re.finditer(r"(?m)^[ \t]*ACTIVITY[ \t]+([a-zA-Z0-9._]+)/(?:[a-zA-Z0-9._$]+)[^\r\n]*",text))
    blocks=[text[m.end():(owners[i+1].start() if i+1<len(owners) else len(text))]
            for i,m in enumerate(owners) if m[1]==PKG]
    scales=set()
    for block in blocks:
        scales.update(re.findall(r"(?m)^[ \t]*(?:mCurrentConfig|mConfiguration|mConfig|mLastReportedConfiguration)=\{\s*(\d+\.\d+)\b",block))
        scales.update(re.findall(r"(?m)^[ \t]*(?:mCurrentConfig|mConfiguration|mConfig|mLastReportedConfiguration)=[^\r\n]*\bfontScale=(\d+\.\d+)",block))
    need(scales=={"2.0"},"BLOCKED_OBSERVABILITY_no_exact_app_font_config")
    return {"system_scale":2.0,"own_reported_activity_scale":2.0}

CATALOG_PINNED = anchor("Все возможности DALVETER", "Назад")

def scroll_catalogue_to_section():
    target="Справочник и определители"
    visited=set()
    for _ in range(8):
        root=wait(CATALOG_PINNED,"catalogue_lost_own_viewport")
        viewport,bars=geometry()
        decision=plan(ET.tostring(root, encoding="unicode"), app=PKG, focus=focus(), window=viewport,
                      forbidden=bars,label=target,vertical_classes=("android.widget.ScrollView","android.view.View"))
        if decision.kind=="tap":
            need(bool(visited),"target_already_visible_no_scroll_proven")
            return len(visited)
        if decision.kind!="swipe" or decision.before in visited:
            raise EntryBlocked("catalogue_scroll_"+decision.reason)
        visited.add(decision.before)
        need(focus()==PKG and geometry()==(viewport,bars),"viewport_changed_before_scroll")
        shell("input","swipe",*map(str,decision.points[0]),*map(str,decision.points[1]),"430")
    raise EntryBlocked("catalogue_bounded_scroll_exhausted")

def main():
    out.mkdir(exist_ok=True)
    rr={}
    phase="offline_before"
    try:
        no_network()
        phase="font_setup"
        shell("settings","put","system","font_scale","2.0")
        phase="guest_home"
        ui.launch()
        guest="Продолжить как гость"
        if not startup_observe(guest):
            tap(guest,anchor(guest))
        wait(ui.home,"home_not_confirmed",26)
        rr["guest_home"]="PASS"
        phase="own_font_200"
        rr["font"]=font_receipt()
        phase="open_drawer"
        tap("Открыть меню",ui.home)
        wait(DRAWER,"drawer_not_observed",20)
        rr["drawer"]="PASS"
        phase="open_catalogue_no_scroll"
        tap("Все разделы",DRAWER)
        evidence("catalogue-entry",CATALOG)
        rr["entry_without_scroll"]="PASS"
        phase="catalogue_body_scroll"
        rr["observed_scrolls"]=scroll_catalogue_to_section()
        evidence("catalogue-after-scroll",lambda r: CATALOG_PINNED(r) and "Справочник и определители" in ui.labels(r))
        phase="fixed_back_to_home"
        tap("Назад",CATALOG_PINNED)
        evidence("home-after-visible-back",lambda r:ui.home(r) and not DRAWER(r))
        rr["visible_back"]="PASS"
        phase="offline_after"
        no_network(False)
    except (EntryBlocked, AssertionError, subprocess.SubprocessError, ET.ParseError) as error:
        rr["stop"]={"phase":phase,"code":str(error) if isinstance(error,(EntryBlocked,AssertionError)) else type(error).__name__}
        raise SystemExit(1)
    finally:
        rr["startup_counts"]=startup
        rr["effective_offline"]=offline
        (out/"catalogue-runtime-receipt.json").write_text(json.dumps(rr,indent=2,ensure_ascii=False))

if __name__=="__main__":
    main()
