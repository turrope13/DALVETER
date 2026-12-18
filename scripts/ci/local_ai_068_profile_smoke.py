#!/usr/bin/env python3
"""Real API 35 UI check. No models, prompts, cloud modes or external calls."""
import copy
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
PRIVACY_OFF = "Личные данные выключены · доступен справочник"
HISTORY = "История (0)"
HIST_TITLE = "История диалогов · только устройство"
PROFILE = "Профиль"
PROFILE_DETAIL = "Личные данные, настройки и резервные копии"
CONTROL = "Центр управления"
CONTROL_DETAIL = "Настройки, данные и состояние функций"
DATA = "Мои данные"
INTEL = "DALVETER INTELLIGENCE"
CARDS = {"JOURNAL", "MAP", "GEAR", "PLANNER", "KNOWLEDGE", "WEATHER", "SAFETY", "COMMUNITY", INTEL}
KNOWN = {"Продолжить как гость", "Главная", "Тёмная тема", PROFILE, PROFILE_DETAIL, CONTROL,
         CONTROL_DETAIL, DATA, INTEL, TITLE, "Доступ", PRIVACY_OFF, HISTORY,
         HIST_TITLE, "Готово", "Удалить всю историю"}
RESULT = {name: "NOT_RUN" for name in (
    "offline_before", "guest_welcome", "home_ready", "offline_restart_home", "profile",
    "control_center", "data_section", "ai_destination", "personal_data_default_off",
    "empty_local_history", "offline_after", "native_inference", "model_download",
    "cloud_or_external_network", "consent_changes", "physical_device")}
PHASE = "preflight"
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
    raise Blocked("phase_anchor_not_observed")


def has(root, *labels):
    return set(labels).issubset(smoke.labels(root))


def contains(root, part):
    return any(part in value for value in smoke.labels(root))


def current_focus(dump):
    matches = re.findall(r"(?m)^\s*mCurrentFocus=Window\{([0-9a-f]+)\s+u\d+\s+([A-Za-z0-9_.]+)/", dump)
    if len(matches) != 1 or matches[0][1] != smoke.PACKAGE:
        raise Blocked("foreign_or_unconfirmed_focus")
    return matches[0][0]


def measured_system(dump, token):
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



def exact_target(root, label):
    parents = {c: p for p in root.iter() for c in p}
    labels = [n for n in root.iter("node") if n.get("package") == smoke.PACKAGE
              and label in (n.get("text"), n.get("content-desc"))
              and n.get("visible-to-user") != "false" and n.get("displayed") != "false"]
    targets = {}
    for n in labels:
        a = n
        while a is not None and a.get("package") == smoke.PACKAGE and a.get("enabled") == "true":
            if a.get("clickable") == "true":
                targets.setdefault(a, n)
                break
            a = parents.get(a)
    LAST["exact_label_count"] = len(labels)
    LAST["clickable_ancestor_count"] = len(targets)
    if len(targets) > 1:
        raise Blocked("ambiguous_semantic_anchor")
    if targets:
        chosen = next(iter(targets.values()))
        # Drop only competing exact text selectors; keep all nodes, ownership,
        # visibility and geometry. Same clickable ancestor aliases are one control.
        for n in labels:
            if n is not chosen:
                for key in ("text", "content-desc"):
                    if n.get(key) == label:
                        n.attrib.pop(key, None)
    return bool(targets)


def window_receipt():
    token = current_focus(shell("dumpsys", "window", "displays"))
    _, window, bars = measured_system(shell("dumpsys", "window", "-a"), token)
    return token, window, bars


def dispatch(label, predicate, *, scroll_limit=0):
    seen = set()
    while True:
        root = copy.deepcopy(ui(predicate))
        token, window, bars = window_receipt()
        actionable = exact_target(root, label)
        if not actionable and (not scroll_limit or has(root, label)):
            raise Blocked("no_actionable_exact_anchor")
        action = plan(ET.tostring(root, encoding="unicode"), app=smoke.PACKAGE, focus=smoke.PACKAGE,
                      window=window, forbidden=bars, label=label,
                      vertical_classes=("android.widget.ScrollView", "android.view.View") if scroll_limit else ())
        if action.kind == "stop" or (action.kind != "tap" and not scroll_limit):
            raise Blocked(action.reason)
        if action.kind == "swipe":
            if action.before in seen:
                raise Blocked("no_progress")
            if len(seen) >= scroll_limit:
                raise Blocked("target_not_seen_within_scroll_budget")
            seen.add(action.before)
        if window_receipt() != (token, window, bars) or not foreground():
            raise Blocked("focused_window_or_viewport_changed")
        if action.kind == "tap":
            shell("input", "tap", *map(str, action.points[0]))
            return
        shell("input", "swipe", *(str(x) for pt in action.points for x in pt), "450")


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
        dispatch("Продолжить как гость", lambda root: has(root, "Продолжить как гость"))
        passed(PHASE)
        PHASE = "home_ready"
        ui(smoke.home)
        passed(PHASE)
        PHASE = "offline_restart_home"
        shell("am", "force-stop", smoke.PACKAGE)
        smoke.launch()
        ui(smoke.home)
        passed(PHASE)
        PHASE = "profile"
        profile = lambda r: has(r, PROFILE, PROFILE_DETAIL, "Тёмная тема")
        dispatch(PROFILE, smoke.home)
        ui(profile)
        passed(PHASE)
        PHASE = "control_center"
        control = lambda r: has(r, CONTROL, CONTROL_DETAIL) and not smoke.home(r)
        dispatch(CONTROL, profile)
        ui(control)
        passed(PHASE)
        PHASE = "data_section"
        data = lambda r: contains(r, "Количество указано только там") and not smoke.home(r)
        dispatch(DATA, control)
        ui(data)
        passed(PHASE)
        PHASE = "ai_destination"
        def data_surface(r):
            labels = smoke.labels(r)
            return not smoke.home(r) and PROFILE_DETAIL not in labels and (
                data(r) or ("Открыть модуль →" in labels and bool(labels & CARDS)))
        dispatch(INTEL, data_surface, scroll_limit=4)
        assistant = lambda r: has(r, TITLE, "Доступ", HISTORY) and not smoke.home(r)
        ui(assistant)
        passed(PHASE)
        PHASE = "personal_data_default_off"
        ui(lambda r: assistant(r) and has(r, PRIVACY_OFF))
        passed(PHASE)
        PHASE = "empty_local_history"
        dispatch(HISTORY, assistant)
        hist = lambda r: has(r, HIST_TITLE, "Готово", "Удалить всю историю")
        if exact_target(ui(hist), "Удалить всю историю"):
            raise AssertionError("Unexpected active clear control on empty history")
        dispatch("Готово", hist)
        ui(assistant)
        passed(PHASE)
        PHASE = "offline_after"
        observed_offline("after")
        passed(PHASE)
    except Exception as exc:
        phase = PHASE
        status = "BLOCKED" if isinstance(exc, Blocked) else "FAIL"
        if phase in RESULT:
            RESULT[phase] = status
        if isinstance(exc, Blocked):
            RESULT["block_reason"] = str(exc)
        RESULT["first_failed_phase"] = phase
        RESULT["error_type"] = type(exc).__name__
        RESULT["last_known_ui"] = LAST
        if RESULT["offline_before"] == "PASS" and phase != "offline_after":
            try:
                observed_offline("after")
                passed("offline_after")
            except Exception:
                RESULT["offline_after"] = "FAIL"
        try:
            RESULT["app_foreground"] = foreground()
            RESULT["app_pid_present"] = bool(re.fullmatch(r"[0-9 ]+", shell("pidof", smoke.PACKAGE)))
        except (subprocess.SubprocessError, OSError):
            pass
        record()
        print(f"{phase}: {status} ({type(exc).__name__})", flush=True)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
