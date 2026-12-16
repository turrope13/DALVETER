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
    adb("shell", "uiautomator", "dump", "/sdcard/dalveter-window.xml")
    return ET.fromstring(adb("shell", "cat", "/sdcard/dalveter-window.xml"))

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

def wait_for(predicate, seconds=60):
    deadline = time.monotonic() + seconds
    while time.monotonic() < deadline:
        try:
            root = hierarchy()
        except (subprocess.SubprocessError, ET.ParseError):
            time.sleep(2)
            continue
        if predicate(root):
            return root
        time.sleep(2)
    raise AssertionError("Expected UI state not reached")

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

def launch():
    adb("shell", "am", "start", "-W", "-n", PACKAGE + "/.MainActivity")

def main():
    OUT.mkdir(exist_ok=True)
    results = {}
    def check(name, root):
        capture(name, root)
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
    except Exception as exc:
        results["failure"] = str(exc)
        (OUT / "smoke.json").write_text(json.dumps(results, indent=2))
        try:
            capture("failure", hierarchy())
        except (subprocess.SubprocessError, ET.ParseError, AssertionError):
            pass
        raise

if __name__ == "__main__":
    main()
