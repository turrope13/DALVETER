#!/usr/bin/env python3
"""Exercise real Android document chooser cancellation without writing an archive."""
import json
import re
import time
from pathlib import Path

import emulator_smoke as ui

RECEIPT = Path("emulator-evidence/backup-saf-cancel.json")
DOCS = {"com.android.documentsui", "com.google.android.documentsui"}
results = {k: "NOT_RUN" for k in ("offline", "preview", "picker", "cancel", "same_preview", "second_cancel", "restore_disabled", "archive_save_readback")}

def record(stage):
    results[stage] = "PASS"
    print("PASS", stage, flush=True)

def contains(root, value):
    return any(value in s for s in ui.labels(root))

def safe_focus(root):
    counts = {}
    for node in root.iter("node"):
        package = node.get("package", "")
        if re.fullmatch(r"[a-zA-Z0-9._]{1,120}", package):
            counts[package] = counts.get(package, 0) + 1
    window = ui.adb("shell", "dumpsys", "window").decode("utf-8", "replace")
    activity = ui.adb("shell", "dumpsys", "activity", "activities").decode("utf-8", "replace")
    def components(lines, markers):
        return sorted(set(match.group(0) for line in lines.splitlines() if any(key in line for key in markers)
                          for match in re.finditer(r"[a-zA-Z0-9._]{1,120}/[a-zA-Z0-9._$]{1,150}", line)))[:5]
    alive = ui.adb("shell", "pidof " + ui.PACKAGE + " || true").decode().split()
    return {"node_counts": dict(sorted(counts.items())[:12]), "app_process_alive": any(s.isdecimal() for s in alive),
            "focused_components": components(window, ("mCurrentFocus",)),
            "resumed_components": components(activity, ("mResumedActivity", "topResumedActivity"))}

def enter_profile():
    root = ui.wait_for(ui.home, seconds=60, context="confirmed offline Home after restart")
    center = ui.point(root, "Профиль")
    if center is None:
        raise AssertionError("Profile not safely tappable")
    parents = {child: parent for parent in root.iter() for child in parent}
    targets = set()
    for node in root.iter("node"):
        if node.get("package") != ui.PACKAGE or "Профиль" not in (node.get("text"), node.get("content-desc")):
            continue
        while node is not None and node.get("package") == ui.PACKAGE:
            if node.get("clickable") == "true" and node.get("enabled") == "true":
                bounds = node.get("bounds", "")
                if re.fullmatch(r"\[\d+,\d+\]\[\d+,\d+\]", bounds):
                    targets.add(bounds)
                break
            node = parents.get(node)
    if len(targets) != 1:
        raise AssertionError("Profile bounds not unique")
    before = safe_focus(root)
    results["profile_before"] = {**before, "target_bounds": next(iter(targets)), "tap_midpoint": center}
    if not before["focused_components"] or not all(c.startswith(ui.PACKAGE + "/") for c in before["focused_components"]):
        raise AssertionError("DALVETER is not the observed foreground activity")
    ui.adb("shell", "input", "tap", *map(str, center))
    samples = results["profile_after"] = []
    def profile_seen(tree):
        if len(samples) < 6:
            samples.append(safe_focus(tree))
        return ui.theme(tree, False)
    final = ui.wait_for(profile_seen, seconds=45, context="Profile theme marker after one tap")
    results["profile_confirmed"] = safe_focus(final)
    record("profile")

def reveal_backup():
    """Use only the currently visible DALVETER profile's own scrollable bounds (#71)."""
    scrolls = results["profile_scroll"] = []
    for _ in range(10):
        root = ui.wait_for(lambda tree: bool(ui.labels(tree)), seconds=15,
                           context="foreground DALVETER profile while locating backup")
        focus = safe_focus(root)
        if not focus["focused_components"] or not all(c.startswith(ui.PACKAGE + "/") for c in focus["focused_components"]):
            raise AssertionError("Profile lost foreground; no further gestures")
        targets = {p for label in ("Резервное копирование", "Создать или проверить архив")
                   if (p := ui.point(root, label)) is not None}
        if len(targets) > 1:
            raise AssertionError("Backup row has ambiguous clickable coordinates")
        if targets:
            x, y = targets.pop()
            results["backup_entry_midpoint"] = [x, y]
            ui.adb("shell", "input", "tap", str(x), str(y))
            return
        rectangles = set()
        for node in root.iter("node"):
            if node.get("package") != ui.PACKAGE or node.get("scrollable") != "true":
                continue
            bounds = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
            if bounds:
                x1, y1, x2, y2 = map(int, bounds.groups())
                if x2 > x1 and y2 - y1 >= 80:
                    rectangles.add((x1, y1, x2, y2))
        if not rectangles:
            raise AssertionError("No visible DALVETER Profile scroll container; no swipe attempted")
        area = lambda r: (r[2] - r[0]) * (r[3] - r[1])
        ordered = sorted(rectangles, key=area, reverse=True)
        if len(ordered) > 1 and area(ordered[0]) == area(ordered[1]):
            raise AssertionError("Ambiguous Profile scroll container")
        x1, y1, x2, y2 = ordered[0]
        x = (x1 + x2) // 2
        y_start, y_stop = y1 + 3 * (y2 - y1) // 4, y1 + (y2 - y1) // 2
        scrolls.append({"bounds": ordered[0], "from": [x, y_start], "to": [x, y_stop]})
        ui.adb("shell", "input", "swipe", str(x), str(y_start), str(x), str(y_stop), "420")
        time.sleep(0.45)
    raise AssertionError("Backup row not found inside live Profile scroll container")

def picker():
    def observed(root):
        return any(node.get("package") in DOCS and
                   re.match(r"^DALVETER-\d{8}-\d{6}\.dikora-backup", node.get("text", "")) for node in root.iter("node"))
    ui.wait_for(observed, seconds=45, context="system CreateDocument with DALVETER name")

def cancel():
    ui.adb("shell", "input", "keyevent", "4")
    ui.wait_for(lambda root: contains(root, "Создание отменено.") and not
                contains(root, "Архив проверен до записи") and ui.point(root, "Создать копию") is not None,
                seconds=40, context="cancellation with new copy still available and no success")

def preview(root):
    return contains(root, "Состав локального архива") and contains(root, "Снимок:")

def snapshot(root):
    return next(s for s in ui.labels(root) if s.startswith("Снимок:"))

def offline_sample():
    settings = {key: ui.adb("shell", "settings", "get", "global", key).decode().strip()
                for key in ("airplane_mode_on", "wifi_on", "mobile_data")}
    state = ui.adb("shell", "dumpsys", "connectivity").decode("utf-8", "replace")
    defaults = re.findall(r"^\s*Active default network:\s*(.*?)\s*$", state, re.MULTILINE)
    settings["unique_no_active_default_network"] = [s.strip() for s in defaults] == ["none"]
    return settings

def is_offline(sample):
    return (sample["airplane_mode_on"] == "1" and sample["wifi_on"] == "0"
            and sample["unique_no_active_default_network"])

def enforce_offline():
    ui.adb("shell", "cmd", "connectivity", "airplane-mode", "enable")
    ui.adb("shell", "svc", "wifi", "disable")
    ui.adb("shell", "svc", "data", "disable")
    deadline = time.monotonic() + 40
    consecutive = []
    observed = None
    while time.monotonic() < deadline:
        observed = offline_sample()
        consecutive = consecutive + [observed] if is_offline(observed) else []
        if len(consecutive) == 2:
            results["offline_samples_before_ui"] = consecutive
            return
        time.sleep(2)
    results["last_offline_sample"] = observed
    raise AssertionError("Effective offline state could not be verified twice")

def run():
    ui.OUT.mkdir(exist_ok=True)
    enforce_offline()
    record("offline")
    ui.launch()
    guest = "Продолжить как гость"
    ui.wait_for(lambda root: guest in ui.labels(root), seconds=120, context="fresh guest")
    ui.tap(guest)
    ui.wait_for(ui.home, seconds=80)
    restarted = ui.navigate_home()
    if not ui.home(restarted):
        raise AssertionError("Offline restart did not reach Home")
    record("offline_restart_home")
    enter_profile()
    reveal_backup()
    root = ui.wait_for(lambda r: "Создать копию" in ui.labels(r), seconds=50, context="backup screen")
    restore = "Восстановить из архива (временно отключено)"
    if restore not in ui.labels(root) or ui.point(root, restore) is not None:
        raise AssertionError("Restore is not visibly disabled")
    record("restore_disabled")
    ui.tap("Создать копию")
    first = snapshot(ui.wait_for(preview, seconds=75, context="new reviewed backup preview"))
    record("preview")
    ui.tap("Выбрать место")
    picker()
    record("picker")
    cancel()
    record("cancel")
    ui.tap("Вернуться к составу копии")
    if snapshot(ui.wait_for(preview, seconds=40, context="resumed preview")) != first:
        raise AssertionError("Reviewed snapshot changed after cancel")
    record("same_preview")
    ui.tap("Выбрать место")
    picker()
    cancel()
    record("second_cancel")
    results["offline_sample_after_ui"] = offline_sample()
    if not is_offline(results["offline_sample_after_ui"]):
        raise AssertionError("Effective offline state changed during scenario")
    record("offline_after_ui")

if __name__ == "__main__":
    try:
        run()
    finally:
        RECEIPT.parent.mkdir(exist_ok=True)
        RECEIPT.write_text(json.dumps(results, indent=2), encoding="utf-8")
