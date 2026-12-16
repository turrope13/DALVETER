#!/usr/bin/env python3
"""Android emulator smoke: real UI evidence, never a substitute for device acceptance."""
import json
import os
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


def returned_to_map(root):
    return not knowledge_destination(root) and has_destination(root, "Маршруты", "Сохранённое")


def check_catalogue_back_to_map(check):
    navigate_home()
    tap("Карта")
    wait_for(returned_to_map, context="map before catalogue")
    tap("Знания")
    check("11-knowledge-from-map", wait_for(knowledge_destination, context="catalogue from map"))
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    check("12-android-back-to-map", wait_for(returned_to_map, context="map after Android Back"))


GESTURE_OVERLAY = "com.android.internal.systemui.navbar.gestural"


def configure_gesture_navigation():
    # This changes Android SystemUI, not the app. Only run on the clean emulator.
    adb("shell", "cmd", "overlay", "enable-exclusive", "--user", "0", "--category", GESTURE_OVERLAY)
    deadline = time.monotonic() + 30
    while time.monotonic() < deadline:
        overlays = adb("shell", "cmd", "overlay", "list", "--user", "0", "android").decode().splitlines()
        mode = adb("shell", "settings", "--user", "0", "get", "secure", "navigation_mode").decode().strip()
        if "[x] " + GESTURE_OVERLAY in [line.strip() for line in overlays] and mode == "2":
            (OUT / "navigation-mode.json").write_text(json.dumps({"overlay": GESTURE_OVERLAY, "mode": mode}))
            return
        time.sleep(1)
    raise AssertionError("Could not confirm SystemUI gesture mode")


def edge_swipe_arguments(wm_size, edge):
    # When wm reports physical and overridden sizes, input uses the latter.
    sizes = re.findall(r"(?:Physical|Override) size: (\d+)x(\d+)", wm_size)
    if not sizes or edge not in ("left", "right"):
        raise ValueError("Invalid display geometry or edge")
    width, height = map(int, sizes[-1])
    if min(width, height) < 100:
        raise ValueError("Invalid display geometry")
    inset = min(4, width // 100)
    start, end = (inset, width // 3) if edge == "left" else (width - 1 - inset, 2 * width // 3)
    return tuple(map(str, (start, height // 2, end, height // 2, 340)))


def gesture_diagnostics(tag):
    for name, args in (
        ("display", ("shell", "dumpsys", "display")),
        ("input", ("shell", "dumpsys", "input")),
        ("systemui", ("shell", "dumpsys", "activity", "service", "com.android.systemui/.SystemUIService")),
        ("back", ("shell", "dumpsys", "window", "back-navigation")),
        ("windows", ("shell", "dumpsys", "window", "windows")),
    ):
        try:
            (OUT / f"gesture-{tag}-{name}.txt").write_bytes(adb(*args, timeout=15))
        except subprocess.SubprocessError as exc:
            print(f"DIAGNOSTIC {tag} {name} unavailable: {exc}", flush=True)


def inject_edge_swipe(size, edge, target):
    args = edge_swipe_arguments(size, edge)
    print(f"GESTURE target={target} display=0 edge={edge} coordinates={args} wm_size={size.strip()!r}", flush=True)
    adb("shell", "input", "touchscreen", "-d", "0", "swipe", *args)


def settings_foreground():
    activities = adb("shell", "dumpsys", "activity", "activities").decode(errors="replace")
    return any("topResumedActivity=" in line and " com.android.settings/" in line
               for line in activities.splitlines())


def check_settings_control(size, edge):
    # An independent OS UI control distinguishes a failed app route from bad injection.
    adb("shell", "am", "force-stop", "com.android.settings")
    adb("shell", "am", "start", "-W", "-a", "android.settings.SETTINGS")
    if not settings_foreground():
        raise AssertionError("Settings is not the foreground activity")
    inject_edge_swipe(size, edge, "android-settings")
    deadline = time.monotonic() + 12
    while time.monotonic() < deadline:
        if not settings_foreground():
            wait_for(returned_to_map, seconds=12, context="previous Map screen after Settings Back")
            return
        time.sleep(1)
    raise AssertionError("Settings did not leave the foreground after system edge swipe")


def check_catalogue_gesture_back_to_map(check):
    configure_gesture_navigation()
    tap("Карта")
    wait_for(returned_to_map, context="map after SystemUI mode change")
    size = adb("shell", "wm", "size").decode()
    failures = []
    for start_step, end_step, edge in ((13, 14, "left"), (15, 16, "right")):
        try:
            check_settings_control(size, edge)
            print(f"PASS settings-{edge}-edge-control", flush=True)
        except (AssertionError, subprocess.SubprocessError) as exc:
            failures.append(f"settings-{edge}: {exc}")
            print("FAIL", failures[-1], flush=True)
            gesture_diagnostics(f"settings-{edge}")
            adb("shell", "am", "force-stop", "com.android.settings")
            launch()
        # Establish same known navigation stack independently of control/recovery.
        navigate_home()
        tap("Карта")
        wait_for(returned_to_map, context=f"map before {edge} edge probe")
        tap("Знания")
        check(f"{start_step}-knowledge-before-{edge}-gesture", wait_for(knowledge_destination))
        inject_edge_swipe(size, edge, "dalveter-knowledge")
        try:
            check(f"{end_step}-{edge}-gesture-back-to-map",
                  wait_for(returned_to_map, seconds=25, context=f"map after {edge} edge swipe"))
        except AssertionError as exc:
            failures.append(f"dalveter-{edge}: {exc}")
            print("FAIL", failures[-1], flush=True)
            gesture_diagnostics(f"dalveter-{edge}")
    if failures:
        raise AssertionError("; ".join(failures))


def navigate_home():
    adb("shell", "am", "force-stop", PACKAGE)
    launch()
    return wait_for(home)

def configure_offline():
    adb("shell", "cmd", "connectivity", "airplane-mode", "enable")
    adb("shell", "svc", "wifi", "disable")
    adb("shell", "svc", "data", "disable")
    deadline = time.monotonic() + 30
    expected = {"airplane_mode_on": "1", "wifi_on": "0", "mobile_data": "0"}
    observed = dict.fromkeys(expected)
    confirmed = False
    try:
        while time.monotonic() < deadline:
            for key in expected:
                observed[key] = adb("shell", "settings", "get", "global", key).decode("ascii", "replace").strip()
            confirmed = observed == expected
            if confirmed:
                return
            time.sleep(2)
        raise AssertionError(f"Offline settings not confirmed: {observed!r}")
    finally:
        (OUT / "offline-settings.json").write_text(
            json.dumps({"confirmed": confirmed, **observed}, indent=2), encoding="utf-8"
        )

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
        if os.environ.get("DALVETER_NAVIGATION_GESTURE_SMOKE") == "1":
            # Android Back is independent of privacy-sensitive radio state.
            check_catalogue_back_to_map(check)
            check_catalogue_gesture_back_to_map(check)
        else:
            # Fresh disposable emulator only. Explicitly record disabled radio settings.
            configure_offline()
            check("11-offline-restart", navigate_home())
            tap("Знания")
            check("12-offline-knowledge", wait_for(knowledge_destination, context="12-offline-knowledge"))
            check("13-offline-return-home", navigate_home())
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
