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
TITLE = "DVSTATE067A"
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

def go_home():
    # DikoraApp hides its bottom navigation while showPlanner is true.
    # Return through Planner's own DikoraModuleHeader toolbar.
    tap("Назад")
    wait(ui.home, "home")

def planner():
    switch_tab("План")
    return wait(lambda t: ui.has_destination(t, "Путешествия и подготовка к выездам",
                  "Мои путешествия") and ui.point(t, "Создать план") is not None, "planner loaded")

def sample_geometry(root, label):
    matches = exact(root, label)
    ensure(len(matches) == 1, "Expected unique visible font comparison label")
    x, y, xx, yy = bounds(matches[0])
    return yy-y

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

    phase = "font200"
    go_home()
    planner()
    before = wait(lambda t: len(exact(t, "Мои путешествия")) == 1, "font baseline header")
    h1 = sample_geometry(before, "Мои путешествия")
    shell("settings", "put", "system", "font_scale", "2.0")
    ensure(float(shell("settings", "get", "system", "font_scale")) == 2.0, "Font setting not applied")
    font_entry = wait(lambda t: len(exact(t, "Мои путешествия")) == 1 or ui.home(t),
                      "app returns after font change")
    if ui.home(font_entry):
        planner()
    # Require changed app-side text bounds, beyond the system settings receipt.
    def changed(root):
        return len(exact(root, "Мои путешествия")) == 1 and sample_geometry(root, "Мои путешествия") >= h1 * 1.2
    after = wait(changed, "larger app text bounds", 45)
    observations["font_scale_confirmed"] = 2.0
    observations["planner_title_height_px"] = [h1, sample_geometry(after, "Мои путешествия")]
    steps[phase] = "PASS"
    clean_png("01-planner-font200.png")

    phase = "rotate"
    rotation(1)
    # Activity may be recreated. The same saved plan must be accessible again either way.
    root = ui.hierarchy()
    if ui.home(root):
        planner()
    shown(TITLE)
    observations["landscape_png_dimensions"] = clean_png("02-planner-landscape.png")
    rotation(0)
    observations["portrait_png_dimensions"] = frame()[1]
    steps[phase] = "PASS"

    phase = "dark_theme"
    # Confirm the setting through app UI, not Android's global night setting alone.
    shell("settings", "put", "system", "font_scale", "1.0")
    go_home()
    switch_tab("Профиль")
    wait(lambda t: ui.theme(t, False), "light theme in profile")
    tap("Тёмная тема")
    wait(lambda t: ui.theme(t, True), "dark theme in profile")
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

    phase = "persisted_dark_theme"
    switch_tab("Профиль")
    wait(lambda t: ui.theme(t, True), "app dark theme after new PID")
    steps[phase] = "PASS"
    clean_png("03-profile-dark-restart.png")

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
