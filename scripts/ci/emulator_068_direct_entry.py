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
        shell("settings", "put", "global", "mobile_data", "0")
    until = time.monotonic()+24
    expected = {"airplane_mode_on":"1", "wifi_on":"0", "mobile_data":"0"}
    while time.monotonic() < until:
        observed = {key: shell("settings", "get", "global", key) for key in expected}
        text = shell("dumpsys", "connectivity")
        m = re.search(r"(?mi)^\s*Active default network:\s*(\S+)", text)
        state = dict(observed, default_network_absent=bool(m and m[1].lower() in ("none", "null")))
        offline[phase] = state
        if observed == expected and state["default_network_absent"]:
            return
        time.sleep(1)
    raise AssertionError("effective_offline_not_proven_" + phase)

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

def route(name, label, via_menu, ready):
    rr = receipt[name]
    phase = "entry"
    if time.monotonic() >= LIMIT-24:
        rr["reason"] = "route_budget"
        return
    try:
        try:
            wait(lambda r: ui.home(r) and not DRAWER(r), "known_home", 5)
        except AssertionError:
            recover()
        if via_menu:
            tap("Открыть меню", ui.home)
            wait(DRAWER, "menu_not_observed", 15)
        rr[phase] = "PASS"
        phase = "anchor"
        tap(label, DRAWER if via_menu else ui.home)
        rr[phase] = "PASS"
        phase = "destination"
        evidence(name, ready)
        rr[phase] = "PASS"
        phase = "back"
        back(lambda r: ui.home(r) and not DRAWER(r))
        rr[phase] = "PASS"
    except (EntryBlocked, AssertionError, subprocess.SubprocessError, ET.ParseError) as exc:
        code = str(exc) if isinstance(exc, (EntryBlocked, AssertionError)) else type(exc).__name__
        blocked = (phase in {"entry", "anchor"} or code.startswith("BLOCKED_OBSERVABILITY"))
        rr[phase] = "BLOCKED" if blocked else "FAIL"
        rr["reason"] = code

def main():
    global guest_open
    need(re.fullmatch(r"emulator-\d+", ui.adb("get-serialno").decode().strip()), "non_emulator")
    need(shell("getprop", "ro.build.version.sdk") == "35", "not_api35")
    no_network()
    try:
        ui.launch()
        guest = "Продолжить как гость"
        if not startup_observe(guest):
            tap(guest, anchor(guest))
        wait(ui.home, "home_after_guest")
        guest_open = "PASS"
        routes = (
            ("catalog-menu", "Все разделы", True, CATALOG),
            ("gear-menu", "Снаряжение", True, GEAR),
            ("search-home", "Поиск по приложению", False, SEARCH),
            ("search-menu-season", "Сезоны", True, lambda r: SEARCH(r) and any(
                n.get("package") == PKG and n.get("class") == "android.widget.EditText"
                and n.get("text", "").lower() == "сезон" for n in r.iter("node"))),
        )
        for name, label, via_menu, ready in routes:
            # Menu-seeded search is an alternate entry only; never run a repeat of search
            # after the direct route reached its destination.
            if name == "search-menu-season" and receipt["search-home"]["destination"] == "PASS":
                receipt[name]["reason"] = "direct_search_already_verified"
                continue
            route(name, label, via_menu, ready)
    finally:
        no_network(prepare=False)

if __name__ == "__main__":
    out.mkdir(exist_ok=True)
    run_error = None
    try:
        main()
    except Exception as exc:
        run_error = str(exc) if isinstance(exc, (EntryBlocked, AssertionError)) else type(exc).__name__
        if guest_open != "PASS":
            guest_open = "BLOCKED"
    finally:
        (out/"direct-entry.json").write_text(json.dumps({
            "api": 35, "native_ai": "NOT_RUN", "guest_home": guest_open, "offline": offline,
            "run_error": run_error, "startup_counters": startup, "routes": receipt,
            "swipe_allowed": False, "excluded": "No diary, no data writes except guest onboarding; no AI/SAF/GPS"
        }, ensure_ascii=False, indent=2))
    passed = {k for k, result in receipt.items() if all(result[f] == "PASS" for f in FIELDS)}
    if run_error or not {"catalog-menu", "gear-menu"} <= passed or not passed & {"search-home", "search-menu-season"}:
        raise SystemExit("Incomplete direct-entry coverage; see exact stage receipt")
