#!/usr/bin/env python3
"""Save a synthetic guest archive via real SAF and independently verify device and host bytes."""
import hashlib
import io
import json
import os
import zipfile
import re
import time
from pathlib import Path

import emulator_smoke as ui

RECEIPT = Path("emulator-evidence/backup-saf-save.json")
DOCS = {"com.android.documentsui", "com.google.android.documentsui"}
results = {k: "NOT_RUN" for k in ("offline", "preview", "picker", "downloads", "app_receipt", "archive_save_readback", "restore_disabled")}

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

def docs_nodes(root):
    return [n for n in root.iter("node") if n.get("package") in DOCS]

def docs_named(root, choices):
    return [n for n in docs_nodes(root) if choices.intersection(
        (n.get("text", "").strip(), n.get("content-desc", "").strip()))]

def docs_click(root, names):
    parents = {child: parent for parent in root.iter() for child in parent}
    targets = set()
    for node in docs_named(root, names):
        while node is not None and node.get("package") in DOCS:
            if node.get("enabled") == "true" and node.get("clickable") == "true":
                bounds = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
                if bounds:
                    x1, y1, x2, y2 = map(int, bounds.groups())
                    if x2 > x1 and y2 > y1:
                        targets.add(((x1+x2)//2, (y1+y2)//2))
                break
            node = parents.get(node)
    if len(targets) != 1:
        raise AssertionError("System picker label lacks a unique enabled target")
    ui.adb("shell", "input", "tap", *map(str, targets.pop()))

def names(root):
    return {n.get("text", "") for n in docs_nodes(root)
            if re.fullmatch(r"DALVETER-\d{8}-\d{6}\.dikora-backup", n.get("text", ""))}

DOWNLOADS = "/storage/emulated/0/Download"

def archive_candidates(basename):
    stem = re.fullmatch(r"(DALVETER-[0-9]{8}-[0-9]{6})\.dikora-backup", basename)
    if stem is None:
        raise AssertionError("Unexpected synthetic picker basename")
    return [DOWNLOADS + "/" + stem[1] + suffix
            for suffix in (".dikora-backup", ".dikora-backup.zip", ".zip")]

def assert_downloads():
    physical = ui.adb("shell", "readlink", "-f", "/sdcard/Download").decode().strip()
    if physical != DOWNLOADS:
        raise AssertionError("Downloads does not resolve to the expected emulator directory")
    ui.adb("shell", f"test -d {DOWNLOADS} && test ! -L {DOWNLOADS}")

def archive_state(target):
    # target is exclusively from archive_candidates, never arbitrary shell input.
    observed = ui.adb("shell", f"if test -L {target}; then echo invalid; "
        f"elif test -f {target}; then echo regular; "
        f"elif test -e {target}; then echo invalid; else echo absent; fi").decode().strip()
    if observed not in {"absent", "regular"}:
        raise AssertionError("An allowed synthetic archive pathname is not a regular file")
    return observed

def picker_and_save():
    root = ui.wait_for(lambda tree: len(names(tree)) == 1, seconds=45, context="real SAF populated filename")
    basename = names(root).pop()
    record("picker")
    download = {"Downloads", "Загрузки"}
    actions = {"Save", "SAVE", "Сохранить", "СОХРАНИТЬ"}
    if not docs_named(root, download):
        roots = {"Show roots", "Open navigation drawer", "Показать корневые папки", "Показать расположения"}
        docs_click(root, roots)
        root = ui.wait_for(lambda tree: bool(docs_named(tree, download)), seconds=30, context="system Downloads root")
        docs_click(root, download)
    root = ui.wait_for(lambda tree: names(tree) == {basename} and bool(docs_named(tree, download))
                       and bool(docs_named(tree, actions)), seconds=35, context="Downloads selected with exact filename and Save")
    record("downloads")
    assert_downloads()
    candidates = archive_candidates(basename)
    baseline = [archive_state(path) for path in candidates]
    if baseline != ["absent"] * len(candidates):
        raise AssertionError("Synthetic archive candidates were not all absent before Save")
    results["candidate_baseline"] = baseline
    tracked = Path(os.environ["RUNNER_TEMP"]) / "dalveter-backup-save-basename.txt"
    tracked.write_text(basename, encoding="ascii")
    docs_click(root, actions)
    return candidates

def contains_success(root):
    return any(s.startswith("Архив проверен до записи, затем подтверждено совпадение всех байтов (SHA-256).")
               and "восстановление остаётся заблокированным" in s for s in ui.labels(root))

def verify_archive(candidates):
    assert_downloads()
    after = [archive_state(path) for path in candidates]
    results["candidate_after_save"] = after
    if after.count("regular") != 1:
        raise AssertionError("Expected exactly one newly created regular file among the allowed synthetic variants")
    selected = after.index("regular")
    target = candidates[selected]
    host = Path(os.environ["RUNNER_TEMP"]) / "dalveter-backup-save-synthetic.bin"
    size_before = int(ui.adb("shell", "stat", "-c", "%s", target).decode().strip())
    if not 0 < size_before <= 2 * 1024 * 1024:
        raise AssertionError("Synthetic archive size outside safety bound")
    hash_before = ui.adb("shell", "sha256sum", target).decode().split()[0]
    ui.adb("pull", target, str(host))
    if host.is_symlink() or not host.is_file() or host.stat().st_size != size_before:
        raise AssertionError("Host archive copy is not the expected regular file or length")
    data = host.read_bytes()
    assert_downloads()
    if [archive_state(path) for path in candidates] != after:
        raise AssertionError("Synthetic file selection changed during pull")
    size_after = int(ui.adb("shell", "stat", "-c", "%s", target).decode().strip())
    hash_after = ui.adb("shell", "sha256sum", target).decode().split()[0]
    if not size_before == size_after == len(data) or not hash_before == hash_after == hashlib.sha256(data).hexdigest():
        raise AssertionError("Device bytes changed or pull did not match")
    expected = {"data/" + n + ".json" for n in ("journal", "map", "gear", "planner", "knowledge",
                "weather", "safety", "community", "intelligence", "relationships", "settings")}
    expected.add("contract/portable-data.json")
    with zipfile.ZipFile(io.BytesIO(data)) as z:
        infos = z.infolist()
        if len(infos) != len(expected) + 1 or {i.filename for i in infos} != expected | {"manifest.json"}:
            raise AssertionError("Archive entry set differs from documented empty guest archive")
        if sum(i.file_size for i in infos) > 4 * 1024 * 1024 or z.testzip() is not None:
            raise AssertionError("ZIP CRC/bounds validation failed")
        m = json.loads(z.read("manifest.json"))
        if m["format"] != "DIKORA_BACKUP" or m["formatVersion"] != 2 or m["portableContractPath"] != "contract/portable-data.json":
            raise AssertionError("Unrecognized backup manifest")
        entries = m["files"]
        if len(entries) != len(expected) or {e["path"] for e in entries} != expected:
            raise AssertionError("Manifest path set differs")
        for entry in entries:
            payload = z.read(entry["path"])
            if entry["size"] != len(payload) or entry["sha256"] != hashlib.sha256(payload).hexdigest():
                raise AssertionError("Manifest payload integrity mismatch")
        settings = json.loads(z.read("data/settings.json"))["stores"]["dikora_local"]
        if settings["dark_theme"]["value"] is not True:
            raise AssertionError("Synthetic dark-theme marker missing")
        if "userCloudApiKey" in z.read("data/intelligence.json").decode():
            raise AssertionError("Backup includes disallowed credential field")
    results["verified_archive"] = {"variant": ["original", "appended_zip", "normalized_zip"][selected], "bytes": len(data), "sha256": hash_before, "entry_count": len(expected) + 1,
                                   "synthetic_theme_marker": True, "crc_and_manifest_payloads_verified": True}
    record("archive_save_readback")

def preview(root):
    return contains(root, "Состав локального архива") and contains(root, "Снимок:")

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
    ui.tap("Тёмная тема")
    ui.wait_for(lambda root: ui.theme(root, True), seconds=35, context="synthetic theme marker enabled")
    reveal_backup()
    root = ui.wait_for(lambda r: "Создать копию" in ui.labels(r), seconds=50, context="backup screen")
    restore = "Восстановить из архива (временно отключено)"
    if restore not in ui.labels(root) or ui.point(root, restore) is not None:
        raise AssertionError("Restore is not visibly disabled")
    record("restore_disabled")
    ui.tap("Создать копию")
    ui.wait_for(preview, seconds=75, context="new reviewed backup preview")
    record("preview")
    ui.tap("Выбрать место")
    candidates = picker_and_save()
    ui.wait_for(contains_success, seconds=85, context="app confirmed archive readback and blocked restore")
    record("app_receipt")
    try:
        verify_archive(candidates)
    finally:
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
