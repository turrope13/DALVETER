#!/usr/bin/env python3
"""Disposable API 35: actual SAF route import, cancel, save and cold reopen."""
import hashlib
import json
import os
from pathlib import Path
import re
import tempfile
import time
import xml.etree.ElementTree as ET

import emulator_smoke as smoke
from android_ui_geometry import Rect, plan

APP = smoke.PACKAGE
DOCS = {"com.google.android.documentsui", "com.android.documentsui"}
TITLE = "Synthetic Navigator Import 068"
NAME = "dalveter-route-068.gpx"
REMOTE = "/sdcard/Download/" + NAME
PREF = "shared_prefs/dikora_routes_v1.xml"
GPX = b'''<?xml version="1.0" encoding="UTF-8"?>
<gpx version="1.1" creator="DALVETER synthetic fixture" xmlns="http://www.topografix.com/GPX/1/1">
<rte><name>Synthetic Navigator Import 068</name>
<rtept lat="0.125" lon="-150.25"><name>Synthetic Alpha 068</name></rtept>
<rtept lat="0.135" lon="-150.24"><name>Synthetic Beta 068</name></rtept>
</rte></gpx>'''
receipts = {}


def adb(*args):
    return smoke.adb(*args, timeout=15).decode("utf-8", "replace").strip()


def shell(*args):
    return adb("shell", *args)


def mark(key, value="PASS"):
    receipts[key] = value
    (smoke.OUT / "gpx-import-receipts.json").write_text(
        json.dumps(receipts, ensure_ascii=False, indent=2), encoding="utf-8")
    print(key, value, flush=True)


def focus():
    value = re.findall(r"(?m)^[ \t]*mCurrentFocus=Window\{[^\n]*?\s([a-zA-Z0-9_.]+)/", shell("dumpsys", "window"))
    return value[0] if len(value) == 1 else None


def viewport():
    dims = re.findall(r"(?m)^(?:Physical|Override) size: (\d+)x(\d+)$", shell("wm", "size"))
    if not dims:
        raise AssertionError("Viewport not measured")
    w, h = map(int, dims[-1])
    # Inner safety margin; planner also clips node to actual UI ancestors.
    return Rect(w // 30, h // 23, w - w // 30, h - h // 20)


def picker_labels(root, owner):
    return {value for n in root.iter("node") if n.get("package") == owner and owner in DOCS
            for value in (n.get("text"), n.get("content-desc")) if value}


def command(labels, packages, scroll=False, seconds=30, *, toolbar=False):
    end = time.monotonic() + seconds
    reasons = set()
    previous = None
    while time.monotonic() < end:
        current = focus()
        if current not in packages:
            time.sleep(1)
            continue
        xml = ET.tostring(smoke.hierarchy(), encoding="unicode")
        # Translate only alternate exact known control labels within this local UI dump.
        root = ET.fromstring(xml)
        for n in root.iter("node"):
            if n.get("package") != current:
                continue
            if (toolbar and current in DOCS
                    and n.get("resource-id") in {f"{pkg}:id/toolbar_nav" for pkg in DOCS}):
                n.set("content-desc", labels[0])
            for k in ("text", "content-desc"):
                if n.get(k) in labels:
                    n.set(k, labels[0])
        # RouteStudioDialog source explicitly uses verticalScroll; generic Compose
        # View is allowed only in that identified importer dialog.
        axes = ("android.widget.ScrollView",)
        if scroll and current == APP and "Маршруты" in smoke.labels(root):
            axes += ("android.view.View", "androidx.compose.ui.platform.ComposeView")
        d = plan(ET.tostring(root, encoding="unicode"), app=current, focus=current,
                 window=viewport(), forbidden=(), label=labels[0], previous=previous,
                 vertical_classes=axes)
        reasons.add(d.reason)
        if (d.kind == "tap" or (d.kind == "swipe" and scroll)) and focus() == current:
            if d.kind == "tap":
                shell("input", "tap", *map(str, d.points[0]))
                return
            shell("input", "swipe", *map(str, (*d.points[0], *d.points[1])), "350")
            previous = d
        time.sleep(1)
    raise AssertionError("No safely bounded control for " + labels[0] + ": " + ",".join(sorted(reasons)))


def label(value):
    smoke.wait_for(lambda t: value in smoke.labels(t) and focus() == APP, 40, context=value)


def app(*labels, scroll=False):
    command(labels, {APP}, scroll=scroll)


def route_list(count):
    label(f"Сохранённые маршруты · {count}")


def route_store():
    # Read only this app's route store on a freshly provisioned debug AVD; never print contents.
    if shell("run-as", APP, "sh", "-c", "'test -f " + PREF + " && echo yes || echo no'") != "yes":
        return None, False
    data = smoke.adb("exec-out", "run-as", APP, "cat", PREF, timeout=15)
    tree = ET.fromstring(data)
    if tree.tag != "map":
        raise AssertionError("Unexpected route preference format")
    return hashlib.sha256(data).hexdigest(), TITLE.encode() in data


def offline(step):
    e = time.monotonic() + 55
    consecutive = 0
    while time.monotonic() < e:
        radio = [shell("settings", "get", "global", k) for k in ("airplane_mode_on", "wifi_on", "mobile_data")]
        default = re.findall(r"(?m)^[ \t]*Active default network:[ \t]*([^\r\n]*)", shell("dumpsys", "connectivity"))
        ok = radio[:2] == ["1", "0"] and radio[2] in ("0", "1") and default == ["none"]
        consecutive = consecutive + 1 if ok else 0
        if consecutive == 2:
            mark(step, {"airplane": radio[0], "wifi": radio[1], "mobile_data_setting": radio[2],
                        "default_network": "none", "samples": consecutive})
            return
        time.sleep(2)
    raise AssertionError("Effective offline gate did not confirm " + step)


def import_preview():
    app("Импорт GPX", scroll=True)
    smoke.wait_for(lambda _: focus() in DOCS, 25, context="Android DocumentsUI focus")
    owner = focus()
    if owner not in DOCS:
        raise AssertionError("DocumentsUI focus changed before file selection")
    folders = ("Downloads", "Download", "Загрузки")
    folded_folders = {value.casefold() for value in folders}
    visible = picker_labels(smoke.hierarchy(), owner)
    mark("picker_window_" + str(1 if "picker_window_1" not in receipts else 2),
         {"package": owner, "fixture_visible": NAME in visible,
          "downloads_visible": any(v.casefold() in folded_folders for v in visible)})
    if NAME not in visible and not any(v.casefold() in folded_folders for v in visible):
        command(("Show roots", "Show locations", "Open navigation drawer",
                 "Показать корневые папки", "Показать места", "Показать расположения"),
                {owner}, toolbar=True)
        command(folders, {owner})
    command((NAME,), {owner})
    label("Редактор маршрута")
    label(TITLE)
    label("2 остановок · приближённая длина по сфере, без оценки времени или проходимости")
    mark("actual_saf_preview_" + str(1 if "actual_saf_preview_1" not in receipts else 2))


def open_routes():
    app("Карта")
    app("Маршруты")


def main():
    smoke.OUT.mkdir(exist_ok=True)
    try:
        with tempfile.TemporaryDirectory(prefix="dalveter-gpx-import-", dir=os.environ["RUNNER_TEMP"]) as d:
            path = Path(d) / NAME
            path.write_bytes(GPX)
            shell("mkdir", "-p", "/sdcard/Download")
            adb("push", str(path), REMOTE)
            raw = smoke.adb("exec-out", "cat", REMOTE, timeout=15)
            if raw != GPX:
                raise AssertionError("Synthetic fixture copy differs")
        mark("fixture_staged", {"bytes": len(GPX), "sha256": hashlib.sha256(GPX).hexdigest()})
        shell("cmd", "connectivity", "airplane-mode", "enable")
        shell("svc", "wifi", "disable")
        shell("svc", "data", "disable")
        offline("offline_before")
        smoke.launch()
        label("Продолжить как гость")
        app("Продолжить как гость")
        smoke.wait_for(smoke.home, 50, context="guest home")
        open_routes()
        route_list(0)
        initial = route_store()
        if initial[1]:
            raise AssertionError("Fresh route store already contains synthetic marker")
        import_preview()
        if route_store() != initial:
            raise AssertionError("Route storage changed before confirmation")
        app("Отмена")
        route_list(0)
        if route_store() != initial:
            raise AssertionError("Cancelled preview changed route storage")
        mark("cancel_kept_route_store_unchanged")
        import_preview()
        app("Сохранить")
        route_list(1)
        label(TITLE)
        if not route_store()[1]:
            raise AssertionError("Saved marker not found in route preferences")
        mark("explicit_save_persisted_route")
        shell("am", "force-stop", APP)
        if shell("sh", "-c", "'pidof " + APP + " || true'"):
            raise AssertionError("Process remained alive after force-stop")
        smoke.launch()
        smoke.wait_for(smoke.home, 50, context="cold guest home")
        open_routes()
        route_list(1)
        label(TITLE)
        if not route_store()[1]:
            raise AssertionError("Saved marker missing at cold reopen")
        mark("cold_reopen_kept_route")
        offline("offline_after")
    except Exception as e:
        mark("failure", str(e))
        raise
    finally:
        shell("rm", "-f", REMOTE)


if __name__ == "__main__":
    main()
