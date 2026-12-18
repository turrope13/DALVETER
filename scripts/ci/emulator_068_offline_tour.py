#!/usr/bin/env python3
"""Read-only, offline Android 35 screen and Back tour of synthetic guest data."""
import json
import re
import struct
import subprocess
import time
import xml.etree.ElementTree as ET

import emulator_smoke as ui
from android_ui_geometry import Rect, plan

PKG = ui.PACKAGE
STEPS = ("home", "catalog", "diary", "global-search", "gear", "safety",
         "weather", "profile", "data-notice", "control-center", "control-data",
         "control-help", "offline-center")
receipt = {name: {"open": "NOT_RUN", "back": "NOT_RUN"} for name in STEPS}
out = ui.OUT
offline = {}
LIMIT = time.monotonic() + 455

def shell(*args):
    return ui.adb("shell", *args, timeout=15).decode("utf-8", "replace").strip()

def focus():
    m = re.search(r"(?m)^\s*mCurrentFocus=Window\{[^\n]*\bu\d+\s+([A-Za-z0-9._]+)/", shell("dumpsys", "window", "windows"))
    return m.group(1) if m else None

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
         all(len(x) == 1 for x in bars.values()), "viewport_insets_unverified")
    return viewport, tuple(r for rs in bars.values() for r in rs)

def sample():
    need(time.monotonic() < LIMIT, "tour_budget")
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

def actuate(labels, origin, scroll=False):
    # Source-verified vertical column; donor validates one measured scroll lane per gesture.
    for i in range(5 if scroll else 1):
        root = wait(origin, "origin_lost")
        viewport, bars = geometry()
        xml = ET.tostring(root, encoding="unicode")
        choices = [plan(xml, app=PKG, focus=focus(), window=viewport, forbidden=bars, label=label)
                   for label in labels]
        for choice in choices:
            if choice.kind == "tap":
                need(focus() == PKG, "focus_changed_before_tap")
                shell("input", "tap", *map(str, choice.points[0]))
                return
        if not scroll or i == 4 or choices[0].kind != "swipe":
            raise AssertionError("selector_" + choices[0].reason)
        need(focus() == PKG, "focus_changed_before_swipe")
        shell("input", "swipe", *(str(x) for pair in choices[0].points for x in pair), "370")
        updated = sample()
        decision = plan(ET.tostring(updated, encoding="unicode"), app=PKG, focus=focus(),
                        window=viewport, forbidden=bars, label=labels[0], previous=choices[0])
        need(decision.kind == "tap" or decision.reason == "target_absent_after_swipe",
             "gesture_" + decision.reason)
    raise AssertionError("selector_budget")

def pick(label, origin, scroll=False):
    actuate((label,), origin, scroll)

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

CAT = anchor("Все возможности DALVETER", "Глобальный поиск по всем записям")
# Search button/heading can leave the viewport after scroll. Several labels uniquely
# identify this catalog and not another screen in exact #068 source.
CAT_SCROLL = lambda r: any(label in ui.labels(r) for label in (
    "Все возможности DALVETER", "Глобальный поиск по всем записям",
    "Дневник выездов", "История и статистика", "Карта и личные места",
    "Каталог снаряжения", "Погода и наблюдения", "План безопасности",
    "Сообщество и публикации", "Локальный помощник"))
PROFILE = lambda r: not ui.home(r) and bool(ui.labels(r) & {
    "Личный кабинет", "Тёмная тема", "Данные и доступ", "Данные и офлайн"
}) and "Настройки, данные и состояние функций" not in ui.labels(r)
CONTROL = anchor("Центр управления", "Настройки, данные и состояние функций")

def enter_catalog():
    actuate(("Все разделы", "Все разделы DALVETER"), ui.home)
    wait(CAT, "catalog_heading")

def enter_profile():
    pick("Профиль", ui.home)
    wait(PROFILE, "profile_heading")

def enter_control():
    enter_profile()
    pick("Центр управления", PROFILE, scroll=True)
    wait(CONTROL, "control_center_heading")

def no_network():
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
        offline.update(observed, default_network_absent=bool(m and m[1].lower() in ("none", "null")))
        if observed == expected and offline["default_network_absent"]:
            return
        time.sleep(1)
    raise AssertionError("effective_offline_not_proven")

def route(name, prepare, ready, previous):
    if time.monotonic() >= LIMIT-24:
        receipt[name]["reason"] = "tour_budget"
        return
    try:
        # Home is independently confirmed for each route; this is not counted as Back.
        try:
            wait(ui.home, "at_home", 5)
        except AssertionError:
            recover()
        prepare()
        wait(ready, "exact_destination_missing")
        evidence(name, ready)
        receipt[name]["open"] = "PASS"
        back(previous)
        receipt[name]["back"] = "PASS"
    except (AssertionError, subprocess.SubprocessError, ET.ParseError) as exc:
        slot = "open" if receipt[name]["open"] != "PASS" else "back"
        receipt[name][slot] = "FAIL"
        receipt[name]["reason"] = str(exc) if isinstance(exc, AssertionError) else type(exc).__name__

def catalog_child(label, scroll=True):
    def launch():
        enter_catalog()
        pick(label, CAT_SCROLL, scroll=scroll)
    return launch

def profile_child(label):
    def launch():
        enter_profile()
        pick(label, PROFILE, scroll=True)
    return launch

def control_child(label):
    def launch():
        enter_control()
        pick(label, CONTROL)
    return launch

def main():
    need(re.fullmatch(r"emulator-\d+", ui.adb("get-serialno").decode().strip()), "non_emulator")
    need(shell("getprop", "ro.build.version.sdk") == "35", "not_api35")
    no_network()
    ui.launch()
    guest = "Продолжить как гость"
    wait(anchor(guest), "guest_missing", 35)
    pick(guest, anchor(guest))
    evidence("home", ui.home)
    receipt["home"]["open"] = "PASS"
    tests = (
        ("catalog", enter_catalog, CAT, ui.home),
        ("diary", catalog_child("Дневник выездов"),
         anchor("Дневник", "Выезды, наблюдения и воспоминания"), ui.home),
        ("global-search", catalog_child("Глобальный поиск по всем записям", False),
         anchor("Глобальный поиск", "Локальный поиск по данным DALVETER"), CAT),
        ("gear", catalog_child("Каталог снаряжения"),
         anchor("Снаряжение", "Личный каталог снаряжения"), ui.home),
        ("safety", catalog_child("План безопасности"),
         anchor("Безопасность", "Личная безопасность · хранится на устройстве"), ui.home),
        ("weather", catalog_child("Погода и наблюдения"),
         anchor("Погода", "Погода и личные наблюдения · локально"), ui.home),
        ("profile", enter_profile, PROFILE, ui.home),
        ("data-notice", profile_child("Данные и доступ"),
         anchor("Данные и доступ", "На устройстве"), PROFILE),
        ("control-center", enter_control, CONTROL, PROFILE),
        ("control-data", control_child("Мои данные"),
         lambda r: CONTROL(r) and "Мои данные" in ui.labels(r) 
         and any(x.startswith("Количество указано только") for x in ui.labels(r)), PROFILE),
        ("control-help", control_child("Помощь"),
         lambda r: CONTROL(r) and "Помощь и информация" in ui.labels(r), PROFILE),
        ("offline-center", profile_child("Офлайн-центр"),
         anchor("Офлайн-центр", "Данные на устройстве и доступность модулей"), PROFILE),
    )
    for args in tests:
        route(*args)

if __name__ == "__main__":
    out.mkdir(exist_ok=True)
    boot = None
    try:
        main()
    except Exception as exc:
        boot = str(exc) if isinstance(exc, AssertionError) else type(exc).__name__
        receipt["home"]["open"] = "FAIL"
    finally:
        (out/"screen-tour.json").write_text(json.dumps({
            "api":35, "native_ai":"NOT_RUN", "offline":offline,
            "precondition_error":boot, "routes":receipt,
            "excluded":"Map/GPS, knowledge, planner edits, backup, model, field mode, community; no CRUD"
        }, ensure_ascii=False, indent=2))
    if boot or any("FAIL" in (x["open"], x["back"]) for x in receipt.values()):
        raise SystemExit("One or more offline navigation checks failed; see bounded JSON receipt")
