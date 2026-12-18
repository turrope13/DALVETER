#!/usr/bin/env python3
"""Actual guest journal UI persistence after an offline Android process restart."""
import json
import re
import time
from pathlib import Path

import emulator_smoke as ui

RECEIPT = Path("emulator-evidence/journal-restart.json")
TITLE = "DALVETERSYNTHJOURNAL068"
FIELD = "Название выезда *"
results = {k: "NOT_RUN" for k in ("offline_pre", "fresh_create_entry", "title_typed",
           "created", "process_absent", "new_process", "same_active_outing", "offline_post",
           "inner_event", "photo")}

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


def app_focus():
    raw = ui.adb("shell", "dumpsys", "window").decode("utf-8", "replace")
    matches = re.findall(r"^\s*mCurrentFocus=.*?\s([A-Za-z0-9._]+)/(?:[A-Za-z0-9._$]+)", raw, re.MULTILINE)
    return matches == [ui.PACKAGE]

def action(label):
    root = ui.wait_for(lambda t: ui.point(t, label) is not None, seconds=45, context=label)
    if not app_focus():
        raise AssertionError("Action refused because the app is not the focused window")
    ui.adb("shell", "input", "tap", *map(str, ui.point(root, label)))

def field_nodes(root, text):
    return [n for n in root.iter("node") if n.get("package") == ui.PACKAGE and
            n.get("class") == "android.widget.EditText" and n.get("enabled") == "true" and
            (text in ui.labels(n) or n.get("text") == text)]

def edit_point(root):
    fields = field_nodes(root, FIELD)
    if len(fields) != 1:
        return None
    n = fields[0]
    m = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds", ""))
    if not m:
        return None
    x1, y1, x2, y2 = map(int, m.groups())
    return ((x1+x2)//2, (y1+y2)//2) if 0 <= x1 < x2 <= 1080 and 0 <= y1 < y2 <= 2400 else None

def type_title():
    root = ui.wait_for(lambda t: FIELD in ui.labels(t) and edit_point(t) is not None,
                       seconds=45, context="unique visible required outing title editor")
    if not app_focus():
        raise AssertionError("Title editor does not have app window focus")
    ui.adb("shell", "input", "tap", *map(str, edit_point(root)))
    def focused_title(tree):
        fields = field_nodes(tree, FIELD)
        return len(fields) == 1 and fields[0].get("focused") == "true"
    ui.wait_for(focused_title, seconds=25, context="exact title editor receives input focus")
    if not app_focus():
        raise AssertionError("App window focus lost before typing fixture")
    ui.adb("shell", "input", "text", TITLE)
    ui.wait_for(lambda t: any(n.get("focused") == "true" for n in field_nodes(t, TITLE)),
                       seconds=25, context="exact synthetic title in the focused editor")
    results["title_typed"] = "PASS"
    ime = ui.adb("shell", "dumpsys", "input_method").decode("utf-8", "replace")
    if re.search(r"\bmInputShown=true\b", ime):
        if not app_focus():
            raise AssertionError("Cannot dismiss keyboard when DALVETER is not focused")
        ui.adb("shell", "input", "keyevent", "KEYCODE_BACK")
    action("Сохранить")

def active_signature(root):
    parents = {child: parent for parent in root.iter() for child in parent}
    hits = [n for n in root.iter("node") if n.get("package") == ui.PACKAGE and n.get("text") == TITLE]
    if len(hits) != 1:
        return None
    node = hits[0]
    while node is not None and node.get("package") == ui.PACKAGE:
        labels = {s.strip() for s in ui.labels(node)}
        stamps = [s for s in labels if s.startswith("Рыбалка · ")]
        if "АКТИВНЫЙ ВЫЕЗД" in labels and len(stamps) == 1:
            return stamps[0]
        node = parents.get(node)
    return None

def pid():
    vals = ui.adb("shell", "pidof " + ui.PACKAGE + " || true").decode().split()
    if not vals:
        return None
    if len(vals) != 1 or not vals[0].isdecimal():
        raise AssertionError("App does not have precisely one observed PID")
    return vals[0]

def require_offline():
    sample = offline_sample()
    if not is_offline(sample):
        raise AssertionError("Effective offline gate did not pass")
    return sample

def run():
    enforce_offline()
    results["offline_pre"] = "PASS"
    ui.launch()
    action("Продолжить как гость")
    ui.wait_for(ui.home, seconds=90)
    ui.wait_for(lambda t: ui.home(t) and ui.point(t, "Создать выезд") is not None
                and TITLE not in ui.labels(t), seconds=50,
                context="fresh guest Home with exact create-outing action and no fixture marker")
    results["fresh_create_entry"] = "PASS"
    action("Создать выезд")
    type_title()
    # Creation navigates to details after repository startOuting returns. Go via the
    # dialog-free app detail back event, then read the normal active outing card.
    ui.wait_for(lambda t: TITLE in ui.labels(t) and FIELD not in ui.labels(t) and
                "Сохранить" not in ui.labels(t) and (active_signature(t) is not None or
                "Открыть поездку в FIELD MODE" in ui.labels(t)),
                seconds=55, context="created outing rendered outside editor")
    root = ui.hierarchy()
    if active_signature(root) is None:
        action("  Дневник")
    before = ui.wait_for(lambda t: active_signature(t) is not None, seconds=55, context="first active outing card")
    signature = active_signature(before)
    results["created"] = "PASS"
    old = pid()
    if old is None:
        raise AssertionError("Initial DALVETER process missing")
    results["offline_before_force_stop"] = require_offline()
    ui.adb("shell", "am", "force-stop", ui.PACKAGE)
    if pid() is not None:
        raise AssertionError("DALVETER PID still present after force-stop")
    results["process_absent"] = "PASS"
    results["offline_before_cold_launch"] = require_offline()
    ui.launch()
    ui.wait_for(ui.home, seconds=90, context="fresh Home after cold process start")
    new = pid()
    if new is None or old == new:
        raise AssertionError("Cold start did not have a new PID")
    results["new_process"] = "PASS"
    action("Открыть дневник")
    after = ui.wait_for(lambda t: active_signature(t) == signature, seconds=60,
                        context="same synthetic active outing title and kind/start display after restart")
    assert active_signature(after) == signature
    results["same_active_outing"] = "PASS"
    results["offline_after_ui"] = require_offline()
    results["offline_post"] = "PASS"

if __name__ == "__main__":
    try:
        run()
    finally:
        RECEIPT.parent.mkdir(exist_ok=True)
        RECEIPT.write_text(json.dumps(results, indent=2), encoding="utf-8")
