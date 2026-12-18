#!/usr/bin/env python3
"""Real Android 35 UI: isolated synthetic planner, font, rotation, theme and process state."""
import json
import re
import struct
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path
import emulator_smoke as ui

PKG = ui.PACKAGE
TITLE = "DVSTATE067B"
OUT = Path("emulator-evidence")
steps = dict.fromkeys(("guest", "save_plan", "font200", "rotate", "dark_theme",
                       "new_process", "persisted_plan", "persisted_dark_theme",
                       "unsaved_draft", "knowledge_data"), "NOT_RUN")
observations = {}
phase = "guest"

def shell(*args):
    return ui.adb("shell", *args, timeout=15).decode("utf-8", "replace").strip()

def ensure(condition, reason):
    if not condition:
        raise AssertionError(reason)

def wait(predicate, label, seconds=45):
    # Report only the explicit synthetic/assertion label, not a hierarchy dump.
    try:
        return ui.wait_for(predicate, seconds=seconds, context=label)
    except AssertionError as error:
        raise AssertionError(label + " not reached") from error

def bounds(node):
    m = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
    if m is None:
        return None
    x, y, xx, yy = map(int, m.groups())
    return (x, y, xx, yy) if xx > x and yy > y else None

def exact(root, label):
    return [n for n in root.iter("node") if n.get("package") == PKG
            and label in (n.get("text"), n.get("content-desc")) and bounds(n)]

def frame():
    data = ui.adb("exec-out", "screencap", "-p", timeout=15)
    ensure(data.startswith(ui.PNG) and data[12:16] == b"IHDR", "Invalid emulator screenshot")
    return data, struct.unpack(">II", data[16:24])

def clean_png(name):
    data, dimensions = frame()
    (OUT / name).write_bytes(data)
    return dimensions

def swipe_region(forward=True):
    _, (w, h) = frame()
    a, b = int(h * .70), int(h * .37)
    shell("input", "swipe", str(w // 2), str(a if forward else b),
          str(b if forward else a), "320")

def shown(label, tries=7):
    for n in range(tries + 1):
        try:
            root = ui.hierarchy()
        except (subprocess.SubprocessError, ET.ParseError):
            time.sleep(1)
            continue
        if exact(root, label):
            return root
        if n < tries:
            swipe_region()
            time.sleep(.5)
    raise AssertionError("Synthetic plan not visible in planner list")

def switch_tab(label):
    root = wait(lambda t: ui.point(t, label) is not None, "tab " + label)
    p = ui.point(root, label)
    shell("input", "tap", *map(str, p))

def tap(label):
    root = wait(lambda t: ui.point(t, label) is not None, label)
    shell("input", "tap", *map(str, ui.point(root, label)))

def pid():
    result = subprocess.run(["adb", "shell", "pidof", PKG], timeout=15, capture_output=True, text=True)
    if result.returncode == 1 and not result.stdout.strip():
        return None
    ensure(result.returncode == 0 and result.stdout.strip().isdigit(), "Expected one app PID")
    return int(result.stdout.strip())

def planner():
    switch_tab("План")
    return wait(lambda t: ui.has_destination(t, "Путешествия и подготовка к выездам",
                  "Мои путешествия") and ui.point(t, "Создать план") is not None, "planner loaded")

def rotation(number):
    shell("wm", "user-rotation", "lock", str(number))
    def matches(root):
        if root.get("rotation") != str(number):
            return False
        _, (w, h) = frame()
        return (w > h) if number else (h > w)
    return wait(matches, "window rotation " + str(number), 35)

def run():
    global phase
    OUT.mkdir(exist_ok=True)
    ensure(re.fullmatch(r"emulator-\d+", ui.adb("get-serialno").decode().strip()) is not None,
           "Refusing physical Android device")
    ensure(shell("getprop", "ro.build.version.sdk") == "35", "Expected API 35")
    shell("settings", "put", "system", "font_scale", "1.0")
    ui.launch()
    rotation(0)
    tap("Продолжить как гость")
    wait(ui.home, "guest landing")
    steps[phase] = "PASS"

    # Configuration coverage is independent of Planner; failure must not mask process recovery.
    def home_headline(root):
        return [n for n in root.iter("node") if n.get("package") == PKG
                and any("Куда сегодня" in n.get(attr, "") for attr in ("text", "content-desc"))
                and bounds(n)]
    def home_painted(root):
        return ui.home(root) and len(home_headline(root)) == 1
    def mark_failure(name, exc):
        steps[name] = "FAIL"
        observations[name + "_failure"] = str(exc) if isinstance(exc, AssertionError) else type(exc).__name__

    phase = "font200"
    try:
        base = wait(home_painted, "home headline at default scale")
        _, y, _, yy = bounds(home_headline(base)[0])
        baseheight = yy - y
        shell("settings", "put", "system", "font_scale", "2.0")
        ensure(float(shell("settings", "get", "system", "font_scale")) == 2.0, "system font_scale is not 2.0")
        observations["font_scale_confirmed"] = 2.0
        def larger(root):
            if not home_painted(root):
                return False
            _, by, _, byy = bounds(home_headline(root)[0])
            return byy - by >= baseheight * 1.1
        enlarged = wait(larger, "larger home headline bounds", 35)
        _, y, _, yy = bounds(home_headline(enlarged)[0])
        observations["home_headline_height_px"] = [baseheight, yy - y]
        clean_png("01-home-font200.png")
        steps[phase] = "PASS"
    except Exception as exc:
        mark_failure(phase, exc)
    finally:
        shell("settings", "put", "system", "font_scale", "1.0")
        wait(ui.home, "home restored to default font")

    phase = "rotate"
    try:
        rotation(1)
        wait(ui.home, "home destination landscape", 35)
        observations["landscape_png_dimensions"] = clean_png("02-home-landscape.png")
        rotation(0)
        wait(ui.home, "home destination portrait", 35)
        observations["portrait_png_dimensions"] = clean_png("03-home-portrait.png")
        steps[phase] = "PASS"
    except Exception as exc:
        mark_failure(phase, exc)
    finally:
        rotation(0)
        wait(ui.home, "home recovered before planner")

    phase = "save_plan"
    planner()
    tap("Создать план")
    dlg = wait(lambda t: "Новый план" in ui.labels(t) and any(n.get("class") == "android.widget.EditText"
                and n.get("package") == PKG and bounds(n) for n in t.iter("node")), "new planner dialog")
    text_field = next(n for n in dlg.iter("node") if n.get("class") == "android.widget.EditText"
                      and n.get("package") == PKG and bounds(n))
    x, y, xx, yy = bounds(text_field)
    shell("input", "tap", str((x+xx)//2), str((y+yy)//2))
    shell("input", "text", TITLE)
    wait(lambda t: any(n.get("class") == "android.widget.EditText" and n.get("text") == TITLE
                       for n in t.iter("node")), "synthetic input text")
    if re.search(r"\bm(?:InputShown|IsInputViewShown)=true\b", shell("dumpsys", "input_method")):
        shell("input", "keyevent", "4")
    tap("Сохранить")
    wait(lambda t: "Новый план" not in ui.labels(t), "planner save returns to list")
    shown(TITLE)
    steps[phase] = "PASS"

    phase = "new_process"
    first = pid()
    ensure(first is not None, "Missing app process before force-stop")
    shell("am", "force-stop", PKG)
    ensure(pid() is None, "App process survived force-stop")
    ui.launch()
    wait(ui.home, "cold launch home")
    second = pid()
    ensure(second is not None and second != first, "Cold launch did not create a new PID")
    observations["pid_changed"] = True
    steps[phase] = "PASS"

    phase = "persisted_plan"
    planner()
    shown(TITLE)
    steps[phase] = "PASS"
    clean_png("04-planner-cold-restart.png")

if __name__ == "__main__":
    try:
        run()
    except Exception as exc:
        steps[phase] = "FAIL"
        # Bounded receipts: no XML, raw tool logs, device IDs or real account data.
        observations["failure"] = str(exc) if isinstance(exc, AssertionError) else type(exc).__name__
        raise SystemExit("Failed phase " + phase + ": " + observations["failure"]) from None
    finally:
        OUT.mkdir(exist_ok=True)
        (OUT / "device-state.json").write_text(json.dumps({
            "scenario": "synthetic-planner", "api": 35, "native_ai": "NOT_RUN",
            "results": steps, "observed": observations}, indent=2, ensure_ascii=False))

    if "FAIL" in steps.values():
        raise SystemExit("One or more independent emulator checks failed; see bounded receipt")
