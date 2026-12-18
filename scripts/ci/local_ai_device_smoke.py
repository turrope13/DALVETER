#!/usr/bin/env python3
"""Real API 35 UI check. No models, prompts, cloud modes or external calls."""
import json
import re
import subprocess
import time
from pathlib import Path
import xml.etree.ElementTree as ET

import emulator_smoke as smoke
from android_ui_geometry import Rect, plan

ROOT = Path("emulator-evidence")
TITLE = "ИИ-помощник"
ACCESS_OFF = "Личные данные выключены · доступен справочник"
ACCESS_ON = "Личные данные включены:"
PRIVACY = "AI · приватность и доступ"
ALLOW = "Разрешить анализ личных данных"
PROVIDERS = "AI · Провайдеры и модели"
MISSING = "Статус: Не установлена (файлы весов отсутствуют)"
HISTORY = "История (0)"
LOCAL_HISTORY = "История диалогов · только устройство"
RESULT = {name: "NOT_RUN" for name in (
    "offline_before", "guest_welcome", "home_ready", "catalog_open",
    "home_ai_shortcut", "ai_destination", "open_ai", "personal_data_default_off", "empty_local_history",
    "model_absent", "enable_local_consent", "revoke_local_consent", "revocation_persists",
    "offline_after")}
RESULT.update({"native_inference": "NOT_RUN", "cloud_or_external_network": "NOT_RUN",
               "model_download": "NOT_RUN", "physical_device": "NOT_RUN"})
PHASE = "preflight"
KNOWN = {"Продолжить как гость", "Главная", "Профиль", "Все разделы DALVETER",
         "Все возможности DALVETER", "Локальный помощник", TITLE, "Доступ", HISTORY,
         PROVIDERS, MISSING, PRIVACY, ALLOW, ACCESS_OFF, LOCAL_HISTORY}
LAST = {}


class Blocked(RuntimeError):
    """An input was not safely decidable; not an app/test assertion."""



def shell(*args):
    return smoke.adb("shell", *args, timeout=12).decode("utf-8", "replace").strip()


def record():
    (ROOT / "ai-checkpoints.json").write_text(json.dumps(RESULT, indent=2) + "\n", encoding="utf-8")


def passed(name):
    RESULT[name] = "PASS"
    record()
    print(name + ": PASS", flush=True)


def observed_offline(phase):
    consecutive = 0
    report = {}
    deadline = time.monotonic() + 55
    try:
        while time.monotonic() < deadline:
            report = {key: shell("settings", "get", "global", key)
                      for key in ("airplane_mode_on", "wifi_on", "mobile_data")}
            active = re.findall(r"(?m)^[ \t]*Active default network:[ \t]*([^\r\n]*)",
                                shell("dumpsys", "connectivity"))
            report["active_default_report"] = (
                "none" if active == ["none"] else "missing" if not active else "present_or_ambiguous")
            verified = (report["airplane_mode_on"] == "1" and report["wifi_on"] == "0"
                        and report["mobile_data"] in ("0", "1") and active == ["none"])
            consecutive = consecutive + 1 if verified else 0
            if consecutive == 2:
                return
            time.sleep(2)
        raise AssertionError("Offline effective connectivity was not proved")
    finally:
        (ROOT / f"offline-{phase}.json").write_text(json.dumps(
            {**report, "consecutive": consecutive, "confirmed": consecutive == 2},
            indent=2) + "\n", encoding="utf-8")


def foreground():
    activity = shell("dumpsys", "activity", "activities")
    resumed = [line for line in activity.splitlines()
               if "topResumedActivity" in line or "mResumedActivity" in line]
    return any("ru.dikora.app/" in line for line in resumed)


def ui(predicate, *, seconds=40):
    deadline = time.monotonic() + seconds
    LAST.clear()
    while time.monotonic() < deadline:
        try:
            root = smoke.hierarchy()
            labels = smoke.labels(root)
            LAST.update({"app_present": bool(labels), "known_labels": sorted(labels & KNOWN)})
            if labels and foreground() and predicate(root):
                return root
        except (subprocess.SubprocessError, ET.ParseError):
            pass
        time.sleep(1)
    raise AssertionError("UI predicate not confirmed")


def has(root, *labels):
    return set(labels).issubset(smoke.labels(root))


def contains(root, part):
    return any(part in value for value in smoke.labels(root))


def current_focus(dump):
    matches = re.findall(r"(?m)^\s*mCurrentFocus=Window\{([0-9a-f]+)\s+u\d+\s+([A-Za-z0-9_.]+)/", dump)
    if len(matches) != 1 or matches[0][1] != smoke.PACKAGE:
        raise Blocked("foreign_or_unconfirmed_focus")
    return matches[0][0]


def measured_system(dump):
    token = current_focus(dump)
    pattern = r"(?m)^[ \t]*Window #\d+ Window\{" + re.escape(token) + r"\b[^\r\n]*\n"
    section = re.split(pattern, dump)
    if len(section) != 2:
        raise Blocked("focused_window_frame_unavailable")
    block = re.split(r"(?m)^[ \t]*Window #\d+ Window\{", section[1], maxsplit=1)[0]
    bounds = r"\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]"
    frames = re.findall(r"\b(?:Frames|mWindowFrames):[^\n]*?\bframe=" + bounds, block)
    if len(frames) != 1:
        raise Blocked("focused_window_frame_unavailable")
    window = Rect(*map(int, frames[0]))
    if not window.valid:
        raise Blocked("focused_window_frame_invalid")
    strips = []
    for kind in ("statusBars", "navigationBars"):
        found = set()
        for line in dump.splitlines():
            if (not re.search(r"\b(?:mType|type)=" + kind + r"\b", line)
                    or not re.search(r"\b(?:mVisible|visible)=true\b", line)):
                continue
            match = re.search(r"\b(?:mFrame|frame)=" + bounds, line)
            if match:
                rect = Rect(*map(int, match.groups()))
                if rect.valid:
                    found.add(rect)
        if len(found) != 1:
            raise Blocked("system_bar_geometry_unavailable")
        strips.extend(found)
    if strips[0].bottom >= strips[1].top or strips[0].top > window.top or strips[1].bottom < window.bottom:
        raise Blocked("system_bar_geometry_inconsistent")
    return token, window, tuple(strips)


def home_tab_strip(root, window, system):
    parents = {child: parent for parent in root.iter() for child in parent}
    tabs = []
    for label in ("Главная", "Профиль"):
        matches = [n for n in root.iter("node") if n.get("package") == smoke.PACKAGE
                   and label in (n.get("text"), n.get("content-desc"))]
        if len(matches) != 1:
            raise Blocked("app_tab_geometry_unavailable")
        n = matches[0]
        while n is not None and n.get("package") == smoke.PACKAGE:
            if n.get("clickable") == "true" and n.get("enabled") == "true":
                break
            n = parents.get(n)
        if n is None or n.get("package") != smoke.PACKAGE:
            raise Blocked("app_tab_geometry_unavailable")
        coords = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds", ""))
        if not coords:
            raise Blocked("app_tab_geometry_unavailable")
        tabs.append(Rect(*map(int, coords.groups())))
    top = min(tab.top for tab in tabs)
    bottom = max(tab.bottom for tab in tabs)
    if (not all(tab.valid and window.clip(tab) == tab for tab in tabs)
            or tabs[0].clip(tabs[1]).valid or min(r.bottom for r in tabs) <= max(r.top for r in tabs)
            or bottom > system[-1].top or system[-1].top - top > (window.bottom - window.top) // 4):
        raise Blocked("app_tab_geometry_inconsistent")
    return Rect(window.left, top, window.right, system[-1].top)


def click_or_scroll(root, label, *, known_home=False, previous=None):
    token, window, system = measured_system(shell("dumpsys", "window", "-a"))
    # HomeScreen on this exact revision has one vertical Compose LazyColumn.
    # Generic XML class is accepted for this verified surface only, with a
    # unique scrollable node, proved app tab bounds and no overlapping windows.
    exclusions = (*system, home_tab_strip(root, window, system)) if known_home else system
    classes = ("android.widget.ScrollView", "android.view.View") if known_home else ()
    action = plan(ET.tostring(root, encoding="unicode"), app=smoke.PACKAGE, focus=smoke.PACKAGE,
                  window=window, forbidden=exclusions, label=label, previous=previous,
                  vertical_classes=classes)
    if action.kind == "stop":
        raise Blocked(action.reason)
    if token != current_focus(shell("dumpsys", "window", "-a")) or not foreground():
        raise Blocked("focus_changed_before_input")
    if action.kind == "tap":
        shell("input", "tap", *map(str, action.points[0]))
    elif action.kind == "swipe" and known_home:
        shell("input", "swipe", *(str(x) for pt in action.points for x in pt), "450")
    else:
        raise Blocked("unapproved_input")
    return action


def tap(label):
    root = ui(lambda tree: has(tree, label))
    click_or_scroll(root, label)


def capture(name, predicate):
    ui(predicate)
    if not foreground():
        raise AssertionError("Cannot capture: app not foreground")
    data = smoke.adb("exec-out", "screencap", "-p", timeout=12)
    if not data.startswith(smoke.PNG):
        raise AssertionError("Invalid screenshot")
    (ROOT / (name + ".png")).write_bytes(data)


def open_assistant(*, mark_changes=False):
    global PHASE
    if mark_changes:
        PHASE = "home_ai_shortcut"
    root = ui(smoke.home)
    action = click_or_scroll(root, TITLE, known_home=True)
    if action.kind == "swipe":
        # Fresh hierarchy is mandatory. Home heading can leave the viewport.
        root = ui(lambda tree: has(tree, "Главная", "Профиль")
                  and not has(tree, "Доступ", HISTORY))
        click_or_scroll(root, TITLE, known_home=True, previous=action)
    if mark_changes:
        passed(PHASE)
        PHASE = "ai_destination"
    ui(lambda root: has(root, TITLE, "Доступ", HISTORY) and not smoke.home(root))
    if mark_changes:
        passed(PHASE)
        PHASE = "open_ai"
        passed(PHASE)


def main():
    global PHASE
    ROOT.mkdir(exist_ok=True)
    record()
    try:
        if not re.fullmatch(r"emulator-\d+", smoke.adb("get-serialno").decode().strip()):
            raise AssertionError("Expected disposable emulator")
        if shell("getprop", "ro.build.version.sdk") != "35":
            raise AssertionError("Expected Android API 35")
        PHASE = "offline_before"
        shell("cmd", "connectivity", "airplane-mode", "enable")
        shell("svc", "wifi", "disable")
        shell("svc", "data", "disable")
        observed_offline("before")
        passed(PHASE)
        PHASE = "guest_welcome"
        smoke.launch()
        ui(lambda root: has(root, "Продолжить как гость"))
        passed(PHASE)
        PHASE = "home_ready"
        tap("Продолжить как гость")
        ui(smoke.home)
        passed(PHASE)
        open_assistant(mark_changes=True)
        PHASE = "personal_data_default_off"
        capture("ai-default-private", lambda root: has(root, TITLE, ACCESS_OFF, HISTORY))
        passed(PHASE)
        PHASE = "empty_local_history"
        tap(HISTORY)
        root = ui(lambda root: has(root, LOCAL_HISTORY, "Готово", "Удалить всю историю"))
        if smoke.point(root, "Удалить всю историю") is not None:
            raise AssertionError("Unexpected active clear control on empty history")
        tap("Готово")
        passed(PHASE)
        PHASE = "model_absent"
        root = ui(lambda root: has(root, TITLE, "Доступ") and contains(root, "Авто (Core 3.0)"))
        buttons = [label for label in smoke.labels(root)
                   if "Авто (Core 3.0)" in label and smoke.point(root, label) is not None]
        if len(buttons) != 1:
            raise AssertionError("Expected one current provider control")
        tap(buttons[0])
        ui(lambda root: has(root, PROVIDERS))
        capture("ai-model-not-installed", lambda root: has(root, PROVIDERS, MISSING))
        tap("Отмена")
        passed(PHASE)
        PHASE = "enable_local_consent"
        tap("Доступ")
        ui(lambda root: has(root, PRIVACY, ALLOW))
        tap(ALLOW)
        tap("Сохранить локально")
        ui(lambda root: contains(root, ACCESS_ON) and not has(root, PRIVACY))
        passed(PHASE)
        PHASE = "revoke_local_consent"
        tap("Доступ")
        ui(lambda root: has(root, PRIVACY, ALLOW))
        tap(ALLOW)
        tap("Сохранить локально")
        ui(lambda root: has(root, TITLE, ACCESS_OFF, HISTORY) and not has(root, PRIVACY))
        passed(PHASE)
        PHASE = "revocation_persists"
        smoke.adb("shell", "am", "force-stop", smoke.PACKAGE)
        smoke.launch()
        ui(smoke.home)
        open_assistant()
        ui(lambda root: has(root, TITLE, ACCESS_OFF, HISTORY))
        passed(PHASE)
        PHASE = "offline_after"
        observed_offline("after")
        passed(PHASE)
    except Exception as exc:
        # Keep public CI logs free of hierarchy dumps, tokens, network addresses and user data.
        status = "BLOCKED" if isinstance(exc, Blocked) else "FAIL"
        if PHASE in RESULT:
            RESULT[PHASE] = status
        if isinstance(exc, Blocked):
            RESULT["block_reason"] = str(exc)
        RESULT["first_failed_phase"] = PHASE
        RESULT["error_type"] = type(exc).__name__
        RESULT["last_known_ui"] = LAST
        try:
            RESULT["app_foreground"] = foreground()
            RESULT["app_pid_present"] = bool(re.fullmatch(r"[0-9 ]+", shell("pidof", smoke.PACKAGE)))
        except (subprocess.SubprocessError, OSError):
            pass
        record()
        print(f"{PHASE}: {status} ({type(exc).__name__})", flush=True)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
