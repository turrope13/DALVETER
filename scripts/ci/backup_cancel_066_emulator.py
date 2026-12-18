#!/usr/bin/env python3
"""Exercise real Android document chooser cancellation without writing an archive."""
import json
import re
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

def reveal(label):
    for _ in range(10):
        root = ui.wait_for(lambda tree: bool(ui.labels(tree)), seconds=15)
        if ui.point(root, label) is not None:
            return
        ui.adb("shell", "input", "swipe", "540", "1900", "540", "780", "350")
    raise AssertionError("Profile backup entry not found")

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

def run():
    ui.OUT.mkdir(exist_ok=True)
    ui.configure_offline()
    connectivity = ui.adb("shell", "dumpsys", "connectivity").decode("utf-8", "replace")
    if not re.search(r"^\s*Active default network: none\s*$", connectivity, re.MULTILINE):
        raise AssertionError("Offline active default network not confirmed")
    record("offline")
    ui.launch()
    guest = "Продолжить как гость"
    ui.wait_for(lambda root: guest in ui.labels(root), seconds=120, context="fresh guest")
    ui.tap(guest)
    ui.wait_for(ui.home, seconds=80)
    ui.tap("Профиль")
    reveal("Резервное копирование")
    ui.tap("Резервное копирование")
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

if __name__ == "__main__":
    try:
        run()
    finally:
        RECEIPT.parent.mkdir(exist_ok=True)
        RECEIPT.write_text(json.dumps(results, indent=2), encoding="utf-8")
