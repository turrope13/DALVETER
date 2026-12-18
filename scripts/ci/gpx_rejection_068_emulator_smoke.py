#!/usr/bin/env python3
"""API 35, real DocumentsUI: a one-point GPX must not mutate an existing route."""
from pathlib import Path
import hashlib
import os
import tempfile
import time
import xml.etree.ElementTree as ET

import gpx_import_068_emulator_smoke as tested
import emulator_smoke as smoke
from android_ui_geometry import plan

REJECT = "В GPX нет маршрута с двумя точками"
INVALID_TITLE = "Synthetic Incomplete Route 068"
INVALID = b'''<?xml version="1.0" encoding="UTF-8"?>
<gpx version="1.1" creator="DALVETER synthetic fixture" xmlns="http://www.topografix.com/GPX/1/1">
<rte><name>Synthetic Incomplete Route 068</name>
<rtept lat="0.125" lon="-150.25"><name>Synthetic Single Stop 068</name></rtept>
</rte></gpx>'''
INVALID_NAME = "dalveter-invalid-route-068.gpx"
INVALID_REMOTE = "/sdcard/Download/" + INVALID_NAME


def stage(content, name, remote):
    with tempfile.TemporaryDirectory(prefix="dalveter-gpx-import-", dir=os.environ["RUNNER_TEMP"]) as d:
        path = Path(d) / name
        path.write_bytes(content)
        tested.shell("mkdir", "-p", "/sdcard/Download")
        tested.adb("push", str(path), remote)
        if smoke.adb("exec-out", "cat", remote, timeout=15) != content:
            raise AssertionError("Fixture changed during staging")
    tested.mark("fixture_" + name, {"bytes": len(content), "sha256": hashlib.sha256(content).hexdigest()})


def select_bad():
    tested.app("Импорт GPX", scroll=True)
    smoke.wait_for(lambda _: tested.focus() in tested.DOCS, 25, context="actual DocumentsUI")
    owner = tested.focus()
    if owner not in tested.DOCS:
        raise AssertionError("DocumentsUI focus changed")
    root = smoke.hierarchy()
    labels = tested.picker_labels(root, owner)
    if INVALID_NAME not in labels and not set(("Downloads", "Download", "Загрузки")).intersection(labels):
        tested.command(("Show roots", "Show locations", "Open navigation drawer",
                        "Показать корневые папки", "Показать места", "Показать расположения"),
                       {owner}, toolbar=True)
        tested.command(("Downloads", "Download", "Загрузки"), {owner})
    tested.command((INVALID_NAME,), {owner})
    tested.mark("invalid_selected_in_focused_system_picker", owner)


def rejection_visible():
    # RouteStudioDialog renders error at the top of its single verticalScroll,
    # whereas the importer may have been revealed lower in the list.
    prior = None
    moves = 0
    deadline = time.monotonic() + 40
    while time.monotonic() < deadline:
        current = tested.focus()
        if current != tested.APP:
            time.sleep(1)
            continue
        root = smoke.hierarchy()
        labels = smoke.labels(root)
        if "Редактор маршрута" in labels or INVALID_TITLE in labels:
            raise AssertionError("Bad fixture incorrectly opened a draft")
        if REJECT in labels and "Маршруты" in labels:
            return
        if "Маршруты" in labels and moves < 3:
            d = plan(ET.tostring(root, encoding="unicode"), app=tested.APP,
                     focus=current, window=tested.viewport(), forbidden=(),
                     label="DALVETER internal absent diagnostic target",
                     vertical_classes=("android.widget.ScrollView", "android.view.View",
                                       "androidx.compose.ui.platform.ComposeView"))
            if d.kind == "swipe" and d.before != prior and tested.focus() == current:
                tested.shell("input", "swipe", *map(str, (*d.points[1], *d.points[0])), "350")
                prior = d.before
                moves += 1
        time.sleep(1)
    raise AssertionError("Expected route-specific one-point GPX diagnosis not observed")


def main():
    smoke.OUT.mkdir(exist_ok=True)
    try:
        stage(tested.GPX, tested.NAME, tested.REMOTE)
        tested.shell("cmd", "connectivity", "airplane-mode", "enable")
        tested.shell("svc", "wifi", "disable")
        tested.shell("svc", "data", "disable")
        tested.offline("offline_before")
        smoke.launch()
        tested.label("Продолжить как гость")
        tested.app("Продолжить как гость")
        smoke.wait_for(smoke.home, 50, context="guest home")
        tested.open_routes()
        tested.route_list(0)
        tested.import_preview()
        tested.app("Сохранить")
        tested.route_list(1)
        tested.label(tested.TITLE)
        baseline = tested.route_store()
        if not baseline[0] or not baseline[1]:
            raise AssertionError("Existing route marker missing from storage")
        tested.mark("existing_route_saved_and_fingerprinted")
        tested.shell("rm", "-f", tested.REMOTE)
        stage(INVALID, INVALID_NAME, INVALID_REMOTE)
        select_bad()
        rejection_visible()
        tested.mark("user_visible_one_point_rejection")
        tested.route_list(1)
        tested.label(tested.TITLE)
        if tested.route_store() != baseline:
            raise AssertionError("Rejection changed existing route storage")
        tested.mark("existing_route_bytes_unchanged_after_rejection")
        tested.shell("am", "force-stop", tested.APP)
        if tested.shell("sh", "-c", "'pidof " + tested.APP + " || true'"):
            raise AssertionError("Process remained alive after force-stop")
        smoke.launch()
        smoke.wait_for(smoke.home, 50, context="cold guest home")
        tested.open_routes()
        tested.route_list(1)
        tested.label(tested.TITLE)
        if tested.route_store() != baseline:
            raise AssertionError("Cold reopen changed original route storage")
        tested.mark("same_existing_route_after_cold_reopen")
        tested.offline("offline_after")
    except Exception as e:
        tested.mark("failure", str(e))
        raise
    finally:
        tested.shell("rm", "-f", tested.REMOTE, INVALID_REMOTE)


if __name__ == "__main__":
    main()
