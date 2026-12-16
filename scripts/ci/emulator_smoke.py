#!/usr/bin/env python3
"""Android emulator smoke: real UI evidence, never a substitute for device acceptance."""
import json
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path

PACKAGE = "ru.dikora.app"
OUT = Path("emulator-evidence")
PNG = b"\x89PNG\r\n\x1a\n"

def adb(*args, timeout=30):
    return subprocess.check_output(["adb", *args], timeout=timeout)

def hierarchy():
    path = "/sdcard/dalveter-window.xml"
    adb("shell", "rm", "-f", path)
    adb("shell", "uiautomator", "dump", path)
    root = ET.fromstring(adb("shell", "cat", path))
    if root.tag != "hierarchy" or not list(root.iter("node")):
        raise ET.ParseError("Empty UI hierarchy")
    return root

def labels(root):
    return {v for node in root.iter("node") if node.get("package") == PACKAGE
            for v in (node.get("text"), node.get("content-desc")) if v}

def point(root, label):
    parents = {child: parent for parent in root.iter() for child in parent}
    matches = set()
    for node in root.iter("node"):
        if node.get("package") != PACKAGE or label not in (node.get("text"), node.get("content-desc")):
            continue
        while node is not None and node.get("package") == PACKAGE:
            if node.get("clickable") == "true" and node.get("enabled") == "true":
                bounds = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
                if bounds:
                    x1, y1, x2, y2 = map(int, bounds.groups())
                    if x2 > x1 and y2 > y1:
                        matches.add(((x1+x2)//2, (y1+y2)//2))
                break
            node = parents.get(node)
    if len(matches) > 1:
        raise AssertionError("Ambiguous clickable label: " + label)
    return next(iter(matches), None)

def wait_for(predicate, seconds=60, context="UI state"):
    last_labels = set()
    hierarchy_errors = 0
    deadline = time.monotonic() + seconds
    while time.monotonic() < deadline:
        try:
            root = hierarchy()
        except (subprocess.SubprocessError, ET.ParseError):
            hierarchy_errors += 1
            time.sleep(2)
            continue
        current_labels = labels(root)
        if current_labels:
            last_labels = current_labels
        if predicate(root):
            return root
        time.sleep(2)
    raise AssertionError(f"{context} not reached; last app labels: {sorted(last_labels)[:40]!r}; hierarchy errors: {hierarchy_errors}")

def tap(label):
    root = wait_for(lambda tree: point(tree, label) is not None)
    x, y = point(root, label)
    adb("shell", "input", "tap", str(x), str(y))

def capture(name, root):
    (OUT / (name + ".xml")).write_bytes(ET.tostring(root, encoding="utf-8"))
    data = adb("exec-out", "screencap", "-p")
    if not data.startswith(PNG):
        raise AssertionError("Invalid screenshot")
    (OUT / (name + ".png")).write_bytes(data)

def home(root):
    return any("Куда сегодня" in s for s in labels(root)) and {"Главная", "Профиль"} <= labels(root)

def theme(root, enabled):
    expected = "Включена" if enabled else "Выключена"
    for node in root.iter("node"):
        if node.get("package") != PACKAGE:
            continue
        if node.get("checkable") == "true" and node.get("checked") == str(enabled).lower():
            values = labels(node)
            if "Тёмная тема" in values or any("Тёмная тема" in s for s in values):
                return True
    # Some Compose versions expose switch state as merged text instead.
    return any("Тёмная тема" in s and expected in s for s in labels(root))

def has_destination(root, *markers):
    return not home(root) and any(marker in text for marker in markers for text in labels(root))

def knowledge_destination(root):
    # The search field is collapsed by default; require actual catalogue content.
    texts = labels(root)
    return not home(root) and all(any(marker in text for text in texts)
        for marker in ("База знаний", "Определитель по признакам"))


def knowledge_search_panel(root):
    texts = labels(root)
    return not home(root) and all(any(marker in text for text in texts)
        for marker in ("Поиск и фильтры", "Поиск по энциклопедии"))


def knowledge_identifier(root):
    texts = labels(root)
    return not home(root) and all(any(marker in text for text in texts)
        for marker in ("Определитель", "а не подтверждённое определение вида",
                       "Фильтры поиска"))


def app_failure_events(log):
    """Match Android ActivityManager events by process field, not by message text."""
    pattern = re.compile(
        r"\bam_(?:crash|anr)\s*(?:\([^)]*\))?\s*:\s*"
        r"\[\s*-?\d+\s*,\s*\d+\s*,\s*([^,\]]+)"
    )
    failures = []
    for line in log.splitlines():
        event = pattern.search(line)
        if event:
            process = event.group(1).strip()
            if process == PACKAGE or process.startswith(PACKAGE + ":"):
                failures.append(line)
    return failures


def verify_app_health():
    raw = adb("logcat", "-b", "events", "-d", "-v", "brief",
              "-s", "am_crash:I", "am_anr:I", timeout=30)
    (OUT / "activity-manager-events.txt").write_bytes(raw)
    failures = app_failure_events(raw.decode("utf-8", errors="replace"))
    if failures:
        raise AssertionError("Android crash/ANR events: " + repr(failures[:5]))


def navigate_home():
    adb("shell", "am", "force-stop", PACKAGE)
    launch()
    return wait_for(home)

def offline_settings_confirmed(settings):
    return settings == {"airplane_mode_on": "1", "wifi_on": "0", "mobile_data": "0"}


def configure_offline():
    # Keep strict confirmation. Retry only on this disposable CI emulator.
    history = []
    deadline = time.monotonic() + 60
    next_request = 0
    while time.monotonic() < deadline:
        now = time.monotonic()
        if now >= next_request:
            adb("shell", "cmd", "connectivity", "airplane-mode", "enable")
            adb("shell", "svc", "wifi", "disable")
            adb("shell", "svc", "data", "disable")
            next_request = time.monotonic() + 15
        settings = {key: adb("shell", "settings", "get", "global", key).decode(
            "utf-8", errors="replace").strip()
            for key in ("airplane_mode_on", "wifi_on", "mobile_data")}
        history.append(settings)
        (OUT / "offline-settings-history.json").write_text(json.dumps(history, indent=2))
        if offline_settings_confirmed(settings):
            (OUT / "offline-settings.json").write_text(json.dumps(
                {key: int(value) for key, value in settings.items()}, indent=2))
            return
        time.sleep(2)
    for name, args in (
        ("offline-connectivity.txt", ("shell", "dumpsys", "connectivity")),
        ("offline-wifi.txt", ("shell", "cmd", "wifi", "status")),
    ):
        try:
            (OUT / name).write_bytes(adb(*args, timeout=15))
        except (subprocess.SubprocessError, OSError):
            pass
    raise AssertionError("Offline settings not confirmed: " + repr(history[-1:]))


def launch():
    adb("shell", "am", "start", "-W", "-n", PACKAGE + "/.MainActivity")

def main():
    OUT.mkdir(exist_ok=True)
    results = {}
    def check(name, root):
        capture(name, root)
        print("PASS", name, flush=True)
        results[name] = "PASS"
        (OUT / "smoke.json").write_text(json.dumps(results, indent=2))
    try:
        launch()
        guest = "Продолжить как гость"
        root = wait_for(lambda tree: guest in labels(tree), 120)
        check("01-welcome", root)
        tap(guest)
        check("02-home", wait_for(home))
        adb("shell", "am", "force-stop", PACKAGE)
        launch()
        check("03-home-restart", wait_for(home))
        tap("Профиль")
        check("04-profile-light", wait_for(lambda tree: theme(tree, False)))
        tap("Тёмная тема")
        check("05-profile-dark", wait_for(lambda tree: theme(tree, True)))
        adb("shell", "am", "force-stop", PACKAGE)
        launch()
        wait_for(home)
        tap("Профиль")
        check("06-theme-persisted", wait_for(lambda tree: theme(tree, True)))
        tap("Главная")
        check("07-return-home", wait_for(home))
        # Verify destination content, not merely that the navigation tab was tapped.
        for name, tab, markers in (
            ("08-map", "Карта", ("Маршруты", "Сохранённое")),
            ("09-knowledge", "Знания", ()),
            ("10-planner", "План", ("Путешествия и подготовка к выездам", "Мои путешествия")),
        ):
            print("BEGIN", name, flush=True)
            navigate_home()
            tap(tab)
            predicate = knowledge_destination if name == "09-knowledge" else lambda tree: has_destination(tree, *markers)
            check(name, wait_for(predicate, context=name))
        # Fresh disposable emulator only. Explicitly record disabled radio settings.
        configure_offline()
        check("11-offline-restart", navigate_home())
        tap("Знания")
        check("12-offline-knowledge", wait_for(knowledge_destination, context="12-offline-knowledge"))
        check("13-offline-return-home", navigate_home())
        # Exercise the actual catalogue controls after network radios are disabled.
        tap("Знания")
        wait_for(knowledge_destination)
        tap("Поиск и фильтры")
        check("14-offline-search-panel", wait_for(knowledge_search_panel, context="14-offline-search-panel"))
        tap("Поиск и фильтры")
        check("15-offline-search-closed", wait_for(
            lambda root: knowledge_destination(root) and not knowledge_search_panel(root),
            context="15-offline-search-closed"))
        tap("Определитель по признакам")
        check("16-offline-identifier-warning", wait_for(knowledge_identifier, context="16-offline-identifier-warning"))
        adb("shell", "input", "keyevent", "4")
        check("17-offline-identifier-dismissed", wait_for(knowledge_destination, context="17-offline-identifier-dismissed"))
        verify_app_health()
        results["18-no-app-crash-or-anr-events"] = "PASS"
        (OUT / "smoke.json").write_text(json.dumps(results, indent=2))
        print("PASS 18-no-app-crash-or-anr-events", flush=True)
    except Exception as exc:
        results["failure"] = str(exc)
        (OUT / "smoke.json").write_text(json.dumps(results, indent=2))
        # Capture screenshot independently even if UiAutomator cannot return a root.
        for name, args in (
            ("failure.png", ("exec-out", "screencap", "-p")),
            ("failure-activity.txt", ("shell", "dumpsys", "activity", "activities")),
            ("failure-process.txt", ("shell", "pidof", PACKAGE)),
            ("failure-crash.txt", ("logcat", "-d", "-b", "crash", "-t", "200")),
        ):
            try:
                data = adb(*args, timeout=15)
                if name != "failure.png" or data.startswith(PNG):
                    (OUT / name).write_bytes(data)
            except (subprocess.SubprocessError, OSError):
                pass
        try:
            (OUT / "failure.xml").write_bytes(ET.tostring(hierarchy(), encoding="utf-8"))
        except (subprocess.SubprocessError, ET.ParseError, OSError):
            pass
        raise

if __name__ == "__main__":
    main()
