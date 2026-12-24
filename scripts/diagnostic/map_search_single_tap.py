#!/usr/bin/env python3
"""API-35 acceptancepilot only. Caller opens Maps on a clean, offline disposable AVD.
No navigation fallback, clicks on labels, retries of the tap, or retained UI dumps.
"""
import argparse
import re
import subprocess
import sys
import time
import uuid
import xml.etree.ElementTree as ET

PKG = "ru.dikora.app.acceptancepilot"
TARGET = "Поиск населённого пункта"
BASE = "Обзор · не для навигации · Natural Earth"
IMAGE = "Береговая линия и крупные озёра Северной Евразии"
LABEL = "Название населённого пункта"
READY = "Введите не менее двух букв."
HIDE = "Скрыть поиск"
ALT = ("Локальный каталог карт", "Доступные слои")
EDIT_CLASS = "android.widget.EditText"


class ProbeError(Exception):
    pass


def rect(n):
    m = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds", ""))
    if m and n.get("visible-to-user") != "false":
        l, t, r, b = map(int, m.groups())
        if l < r and t < b:
            return l, t, r, b
    return None


def nodes(root):
    return [n for n in root.iter("node") if n.get("package") == PKG and rect(n)]


def marked(ns, s):
    return any(s in (n.get("text"), n.get("content-desc")) for n in ns)


def has_query_label(field):
    # Compose may expose the label on the same accessibility node or a child.
    # A sibling caption, another editor's label, or a foreign subtree is never an association.
    pending = [field]
    while pending:
        n = pending.pop()
        if n.tag != "node" or n.get("package") != PKG or not rect(n):
            continue
        if n is not field and n.get("class") == EDIT_CLASS:
            continue
        if marked((n,), LABEL):
            return True
        pending.extend(n)
    return False


def state(root):
    ns = nodes(root)
    editors = [n for n in root.iter("node") if n.get("package") == PKG and n.get("class") == EDIT_CLASS]
    active_editors = [n for n in editors if n.get("enabled") == "true" and rect(n)]
    editor_tree = {n for editor in editors for n in editor.iter("node")}
    return {
        "field": bool(active_editors),
        "editor_seen": bool(editors),
        "query_fields": sum(has_query_label(n) for n in active_editors),
        "panel_marker": any(marked(ns, s) for s in (LABEL, READY, HIDE)),
        "ready": marked((n for n in ns if n not in editor_tree), READY),
        "other_dialog": any(marked(ns, s) for s in ALT),
        "starter": marked(ns, BASE) and marked(ns, IMAGE),
    }

def tap_point(root):
    st = state(root)
    if not st["starter"] or st["field"] or st["panel_marker"] or st["other_dialog"]:
        raise ProbeError("wrong-before-state")
    ns = nodes(root)
    hits = [n for n in ns if n.get("content-desc") == TARGET]
    if len(hits) != 1:
        raise ProbeError("target-missing-or-ambiguous")
    by_child = {child: parent for parent in root.iter() for child in parent}
    hit = hits[0]
    button = hit
    while button is not None and button.get("package") == PKG and button.get("clickable") != "true":
        button = by_child.get(button)
    if button is None or button.get("package") != PKG or button.get("enabled") != "true" or not rect(button):
        raise ProbeError("no-enabled-clickable-target")
    if any(n is not button and n.get("clickable") == "true" for n in button.iter("node")):
        raise ProbeError("ambiguous-clickable-container")
    l, t, r, b = rect(button)
    hl, ht, hr, hb = rect(hit)
    if not (l <= hl < hr <= r and t <= ht < hb <= b):
        raise ProbeError("inconsistent-target-bounds")
    return (l + r) // 2, (t + b) // 2


def probe(dump, tap, remaining=5):
    if remaining < 1:
        raise ProbeError("invalid-observation-count")
    x, y = tap_point(dump())
    print("MAP-DEVICE before=starter query=closed target=unique", flush=True)
    tap(x, y)  # Only injection in the probe. Never retry even after timeout.
    print("MAP-DEVICE physicalTaps=1", flush=True)
    uncertain = False
    for i in range(remaining):
        root = dump()
        s = state(root)
        identity_signal = s["editor_seen"] or s["panel_marker"]
        if s["query_fields"] > 1 or (s["other_dialog"] and identity_signal):
            raise ProbeError("query-identity-ambiguous")
        if s["other_dialog"]:
            print("MAP-DEVICE FAIL unexpected_dialog=true")
            return 1
        if s["query_fields"] == 1:
            print("MAP-DEVICE PASS field=true panel_marker=true catalog_ready=" + str(s["ready"]).lower())
            return 0
        uncertain = uncertain or identity_signal or not s["starter"]
        if i + 1 < remaining:
            time.sleep(0.3)
    if uncertain:
        raise ProbeError("query-identity-missing")
    if tap_point(root) != (x, y):
        raise ProbeError("target-moved-after-tap")
    print("MAP-DEVICE FAIL query_not_observed field=false panel_marker=false starter=true")
    return 1

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("serial", help="explicit disposable emulator-NNNN")
    serial = parser.parse_args().serial
    if not re.fullmatch(r"emulator-\d+", serial):
        raise ProbeError("not-an-emulator-serial")

    def adb(*args, deadline=25):
        result = subprocess.run(["adb", "-s", serial, *args], stdout=subprocess.PIPE,
                                stderr=subprocess.DEVNULL, timeout=deadline, check=False)
        if result.returncode:
            raise ProbeError("adb-operation-failed")
        return result.stdout.strip()

    if adb("shell", "getprop", "ro.build.version.sdk") != b"35":
        raise ProbeError("wrong-api")
    if not any(adb("shell", "getprop", k) == b"1" for k in ("ro.boot.qemu", "ro.kernel.qemu")):
        raise ProbeError("not-a-disposable-avd")
    if not adb("shell", "pm", "path", PKG).startswith(b"package:"):
        raise ProbeError("wrong-package")

    def dump():
        # A fresh unique file for *each* observation: a failed UI dump can never replay a stale tree.
        dest = "/data/local/tmp/dv-map-probe-" + uuid.uuid4().hex + ".xml"
        try:
            adb("shell", "uiautomator", "dump", dest)
            data = adb("exec-out", "cat", dest)
            if not (0 < len(data) <= 4_000_000):
                raise ProbeError("invalid-dump-size")
            tree = ET.fromstring(data)
            if tree.tag != "hierarchy" or not list(tree.iter("node")):
                raise ProbeError("invalid-ui-hierarchy")
            if not nodes(tree):
                raise ProbeError("acceptancepilot-not-visible")
            return tree
        finally:
            adb("shell", "rm", "-f", dest)

    return probe(dump, lambda x, y: adb("shell", "input", "touchscreen", "tap", str(x), str(y)))


if __name__ == "__main__":
    try:
        sys.exit(main())
    except ProbeError as e:
        print("MAP-DEVICE BLOCKED " + str(e), file=sys.stderr)
        sys.exit(2)
    except (OSError, ET.ParseError, subprocess.TimeoutExpired) as e:
        print("MAP-DEVICE BLOCKED " + type(e).__name__, file=sys.stderr)
        sys.exit(2)
