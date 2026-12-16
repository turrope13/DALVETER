#!/usr/bin/env python3
"""Test-only SAF preview using real DocumentsUI on a fresh Android 35 emulator."""
import hashlib
import io
import json
import re
import subprocess
import time
import xml.etree.ElementTree as ET
import zipfile
from pathlib import Path

import emulator_smoke as smoke

APP = smoke.PACKAGE
SYSTEM = {"com.android.documentsui", "com.google.android.documentsui"}
NAME = "DALVETER-SAF-SYNTHETIC.dikora"
ARCHIVE_SHA = "0b4e58eb1ec46b6d8b46be62c7193f08393b9e8bf7fc8ee8212399b85958022d"
FIXTURE = Path(__file__).resolve().parents[2] / "research/fixtures/DALVETER_SAF_SYNTHETIC.dikora"
RESTORE = "Восстановить из архива (временно отключено)"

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

def reveal(label, steps=12):
    point = None
    for attempt in range(steps + 1):
        root = smoke.wait_for(lambda tree: bool(smoke.labels(tree)), 15)
        point = button(root, {APP}, label) or button(root, {APP}, "Создать или проверить архив")
        if point:
            return point
        if attempt < steps:
            x, start, end = scroll_points(root)
            smoke.adb("shell", "input", "swipe", str(x), str(start), str(x), str(end), "420")
            time.sleep(.45)
    smoke.capture("03-profile-backup-search-failed", root)
    raise AssertionError(f"Label not visible after bounded scroll: {label}; app labels={sorted(smoke.labels(root))[:35]!r}")

def saved_places():
    relative = "shared_prefs/dikora_local.xml"
    sandbox = smoke.adb("shell", "run-as", APP, "pwd").decode().strip()
    if sandbox not in ("/data/user/0/" + APP, "/data/data/" + APP):
        raise AssertionError("Unexpected DALVETER run-as working directory")
    # Use direct argv and a checked shell exit. Nested exec-out sh -c quoting is
    # not portable across adb versions; it can return shell text instead of XML.
    files = smoke.adb("shell", "run-as", APP, "find", ".", "-maxdepth", "2", "-type", "f")
    if "./" + relative not in files.decode().splitlines():
        return None
    xml = smoke.adb("shell", "run-as", APP, "cat", relative)
    root = ET.fromstring(xml)
    if root.tag != "map":
        raise AssertionError("Unexpected SharedPreferences XML root")
    return root.findtext("string[@name='saved_places']")

def staging_names():
    paths = smoke.adb("shell", "run-as", APP, "find", ".", "-maxdepth", "2", "-type", "d")
    prefix = "./cache/restore-staging-"
    return sorted(x for x in paths.decode().splitlines() if x.startswith(prefix))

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

def main():
    smoke.OUT.mkdir(exist_ok=True)
    raw = FIXTURE.read_bytes()
    if hashlib.sha256(raw).hexdigest() != ARCHIVE_SHA:
        raise AssertionError("Unexpected fixture digest")
    with zipfile.ZipFile(io.BytesIO(raw)) as archive:
        if archive.testzip() is not None:
            raise AssertionError("Fixture ZIP CRC mismatch")
        manifest = json.loads(archive.read("manifest.json"))
    if manifest["formatVersion"] != 2:
        raise AssertionError("Wrong fixture format")
    # The target path is public storage only in the isolated runner.
    target = "/sdcard/Download/" + NAME
    smoke.adb("push", str(FIXTURE), target)
    smoke.adb("shell", "am", "broadcast", "-a", "android.intent.action.MEDIA_SCANNER_SCAN_FILE",
              "-d", "file://" + target)
    smoke.launch()
    guest = "Продолжить как гость"
    root = smoke.wait_for(lambda tree: guest in smoke.labels(tree), 120, context="fresh guest setup")
    smoke.capture("01-fresh-guest", root)
    smoke.tap(guest)
    smoke.wait_for(smoke.home, context="guest home")
    smoke.tap("Профиль")
    profile = smoke.wait_for(lambda tree: any("Тёмная тема" in value for value in smoke.labels(tree)),
                             seconds=35, context="actual profile destination")
    smoke.capture("02-profile-loaded", profile)
    tap_point(reveal("Резервное копирование"))
    root = smoke.wait_for(lambda tree: "Проверить архив" in smoke.labels(tree), context="backup screen")
    if button(root, {APP}, RESTORE, enabled=False) is None or button(root, {APP}, RESTORE) is not None:
        raise AssertionError("Restore must be explicitly disabled before preview")
    smoke.capture("02-backup-restore-disabled-before", root)
    before = (saved_places(), staging_names())
    smoke.tap("Проверить архив")
    pick_archive()
    date = "Создан: " + manifest["createdAt"]
    result = smoke.wait_for(
        lambda tree: {"Результат проверки архива", date} <= smoke.labels(tree) and
        any(re.fullmatch(r"Архив: .+ · VALID(?:_WITH_WARNINGS)?", v) for v in smoke.labels(tree)),
        seconds=60, context="validated preview for exact archive timestamp")
    if button(result, {APP}, RESTORE, enabled=False) is None or button(result, {APP}, RESTORE) is not None:
        raise AssertionError("Restore must remain explicitly disabled after preview")
    smoke.capture("06-preview-and-restore-disabled-after", result)
    if before != (saved_places(), staging_names()):
        raise AssertionError("Preview changed saved places or restore staging")
    after = smoke.adb("exec-out", "cat", target)
    if hashlib.sha256(after).hexdigest() != ARCHIVE_SHA:
        raise AssertionError("Preview changed source archive")
    (smoke.OUT / "backup-saf.json").write_text(json.dumps({
        "outcome": "PASS", "preview": "VALID or VALID_WITH_WARNINGS",
        "fixture_created_at": manifest["createdAt"], "fixture_sha256": ARCHIVE_SHA,
        "restore_disabled_before_after": True, "saved_places_unchanged": True, "staging_unchanged": True,
    }, indent=2), encoding="utf-8")

if __name__ == "__main__":
    try:
        main()
    except Exception:
        try:
            smoke.capture("99-last-window-on-failure", smoke.hierarchy())
        except (subprocess.SubprocessError, ET.ParseError, AssertionError):
            pass
        raise
