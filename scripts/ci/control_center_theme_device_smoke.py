#!/usr/bin/env python3
"""Exact #91 Android 35 UI evidence for the Control Center theme switch."""
import json
import re
import subprocess
import time
import xml.etree.ElementTree as ET

import emulator_smoke as smoke

SWITCH = "Тема оформления"
GUEST = "Продолжить как гость"

def rect(node):
    raw = node.get("bounds", "")
    match = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", raw)
    if not match:
        return None
    a, b, c, d = map(int, match.groups())
    return (a, b, c, d) if a < c and b < d else None

def named(node, label):
    return node.get("package") == smoke.PACKAGE and any(
        label in re.split(r"\s*,\s*|\n+", node.get(prop, "").strip())
        for prop in ("text", "content-desc")
    )

def named_point(root, label):
    parents = {child: parent for parent in root.iter() for child in parent}
    matches = set()
    for node in root.iter("node"):
        if not named(node, label):
            continue
        while node is not None and node.get("package") == smoke.PACKAGE:
            if node.get("clickable") == "true" and node.get("enabled") == "true":
                if (area := rect(node)) is not None:
                    x1, y1, x2, y2 = area
                    matches.add(((x1+x2)//2, (y1+y2)//2))
                break
            node = parents.get(node)
    if len(matches) > 1:
        raise AssertionError("Ambiguous visible action: " + label)
    return next(iter(matches), None)

def theme_switch(root):
    # Require a single exported Switch and the label on that very node, not a sibling.
    switches = [n for n in root.iter("node") if n.get("package") == smoke.PACKAGE
                and n.get("class") == "android.widget.Switch" and rect(n) is not None]
    if len(switches) > 1:
        raise AssertionError("More than one visible Switch in Control Center Settings")
    if not switches:
        return None
    node = switches[0]
    if not named(node, SWITCH):
        raise AssertionError("Exported Android Switch does not carry the theme label")
    if any(node.get(k) != "true" for k in ("clickable", "checkable", "enabled")):
        raise AssertionError("Exported Android Switch cannot toggle")
    if node.get("checked") not in {"false", "true"}:
        raise AssertionError("Exported Android Switch lacks checked state")
    return node

def swipe_coordinates(tree, axis):
    type_name = "android.widget.ScrollView" if axis == "y" else "android.widget.HorizontalScrollView"
    areas = [box for n in tree.iter("node") if n.get("package") == smoke.PACKAGE
             and n.get("scrollable") == "true" and n.get("class") == type_name
             and (box := rect(n))]
    if not areas:
        raise AssertionError(f"No visible {type_name}; refusing a blind swipe")
    a, b, c, d = max(areas, key=lambda item: (item[2]-item[0])*(item[3]-item[1]))
    if axis == "y":
        return ((a+c)//2, b+3*(d-b)//4, (a+c)//2, b+(d-b)//3)
    return (a+3*(c-a)//4, (b+d)//2, a+(c-a)//3, (b+d)//2)

def reveal(selector, label, axis="y", attempts=9):
    for i in range(attempts):
        tree = smoke.wait_for(lambda t: bool(smoke.labels(t)), 15, context="DALVETER frame")
        result = selector(tree)
        if result is not None:
            return tree, result
        if i + 1 < attempts:
            smoke.adb("shell", "input", "swipe", *map(str, swipe_coordinates(tree, axis)), "380")
            time.sleep(.4)
    raise AssertionError(f"Could not reveal {label!r}; labels={sorted(smoke.labels(tree))[:45]!r}")

def tap_named(label, axis="y"):
    _, target = reveal(lambda t: named_point(t, label), label, axis)
    smoke.adb("shell", "input", "tap", *map(str, target))

def open_settings_tab():
    tap_named("Профиль")
    tap_named("Центр управления")
    smoke.wait_for(lambda t: "Центр управления" in smoke.labels(t)
                   and any(named(n, "Всё") for n in t.iter("node")), context="Control Center")
    tap_named("Настройки", axis="x")
    smoke.wait_for(lambda t: "Настройки приложения" in smoke.labels(t),
                   context="Control Center Settings content")

def left_label_area_tap(node):
    a,b,c,d = rect(node)
    if c-a < 250:
        raise AssertionError("Theme row bounds too small to distinguish label tap from trailing Switch")
    return a+(c-a)//4, (b+d)//2

def snapshot(node):
    return {k: node.get(k, "") for k in
            ("class", "text", "content-desc", "clickable", "checkable", "checked", "enabled", "bounds")}

def main():
    smoke.OUT.mkdir(exist_ok=True)
    smoke.adb("shell", "settings", "put", "system", "font_scale", "2.0")
    scale = float(smoke.adb("shell", "settings", "get", "system", "font_scale").decode().strip())
    if scale != 2.0:
        raise AssertionError("Android system font scale is not 2.0")
    smoke.launch()
    # At font scale 2.0, the first screenshot proves welcome, but the CTA is below the fold.
    smoke.capture("01-guest", smoke.wait_for(
        lambda t: "Подготовьтесь к пути" in smoke.labels(t), 120, context="welcome scroll surface"))
    tap_named(GUEST)
    smoke.capture("02-home", smoke.wait_for(smoke.home, context="synthetic guest Home"))
    open_settings_tab()
    before_tree, before = reveal(theme_switch, SWITCH)
    if before.get("checked") != "false":
        raise AssertionError("Expected fresh install light theme")
    smoke.capture("03-single-identified-switch-off", before_tree)
    tap = left_label_area_tap(before)
    smoke.adb("shell", "input", "tap", *map(str,tap))
    def enabled(tree):
        node = theme_switch(tree)
        return node is not None and node.get("checked") == "true"
    after_tree = smoke.wait_for(enabled, context="single label-area tap switches to dark")
    after = theme_switch(after_tree)
    smoke.capture("04-single-identified-switch-on", after_tree)
    old_pid = smoke.adb("shell", "pidof", smoke.PACKAGE).decode().strip()
    smoke.adb("shell", "am", "force-stop", smoke.PACKAGE)
    state = subprocess.run(["adb", "shell", "pidof", smoke.PACKAGE],
                           capture_output=True, timeout=12, check=False)
    if state.returncode != 1 or state.stdout.strip():
        raise AssertionError("Process stop was not independently confirmed")
    smoke.launch()
    restarted = smoke.wait_for(smoke.home, context="cold relaunch Home without repeating guest")
    if GUEST in smoke.labels(restarted):
        raise AssertionError("Guest setup unexpectedly returned")
    smoke.capture("05-cold-relaunch-home", restarted)
    new_pid = smoke.adb("shell", "pidof", smoke.PACKAGE).decode().strip()
    if not new_pid or old_pid == new_pid:
        raise AssertionError("Cold start did not obtain a different app process")
    open_settings_tab()
    persisted_tree, persisted = reveal(theme_switch, SWITCH)
    if persisted.get("checked") != "true":
        raise AssertionError("Dark checked state did not persist across cold launch")
    smoke.capture("06-persisted-identified-switch", persisted_tree)
    (smoke.OUT/"control-center-theme.json").write_text(json.dumps({
        "outcome": "PASS",
        "system_font_scale": scale,
        "candidate": "synthetic guest Android API 35 x86_64",
        "before": snapshot(before),
        "after_one_label_area_tap": snapshot(after),
        "after_force_stop_and_launch": snapshot(persisted),
        "verified_new_process": True,
        "input_point_from_identified_row_bounds": tap,
        "physical_talkback_or_actual_audio_tested": False
    }, ensure_ascii=False, indent=2), encoding="utf-8")

if __name__ == "__main__":
    try:
        main()
    except Exception:
        try:
            smoke.capture("99-last-visible-window", smoke.hierarchy())
        except (subprocess.SubprocessError, ET.ParseError, AssertionError, OSError):
            pass
        raise
