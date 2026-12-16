#!/usr/bin/env python3
"""In-place DALVETER upgrade on a disposable emulator, with synthetic UI data only."""
import json
import re
import sys
from pathlib import Path

import emulator_smoke as ui

TITLE = "CI-DALVETER-Upgrade"
GUEST = "Продолжить как гость"
FAVORITE = "В избранное"
REMOVE_FAVORITE = "Убрать из избранного"



def signer_fingerprint(text):
    pattern = r"(?m)^[ \t]*Signer (?:#[0-9]+|\(minSdkVersion=[^\r\n]+\))[ \t]+certificate SHA-256 digest:[ \t]*([0-9a-fA-F]{64})[ \t\r]*$"
    values = {value.lower() for value in re.findall(pattern, text)}
    if len(values) != 1:
        raise ValueError("Expected one verified APK signer fingerprint")
    return values.pop()

def only_emulator():
    rows = ui.adb("devices").decode("ascii").strip().splitlines()[1:]
    if len(rows) != 1:
        raise AssertionError("Expected exactly one device on the isolated runner")
    serial, status = rows[0].split()
    if status != "device" or not re.fullmatch(r"emulator-[0-9]+", serial):
        raise AssertionError("Refusing to run on a non-emulator device")
    if ui.adb("-s", serial, "shell", "getprop", "ro.build.version.sdk").strip() != b"35":
        raise AssertionError("Expected Android 35 emulator")
    return serial


def first_install(serial):
    data = ui.adb("-s", serial, "shell", "dumpsys", "package", ui.PACKAGE).decode("utf-8")
    times = set(re.findall(r"(?m)^\s*firstInstallTime=([^\r\n]+)$", data))
    if len(times) != 1:
        raise AssertionError("Package installation timestamp not available or ambiguous")
    return times.pop().strip()


def replace_package(serial, apk):
    ui.adb("-s", serial, "shell", "am", "force-stop", ui.PACKAGE)
    answer = ui.adb("-s", serial, "install", "-r", str(apk), timeout=90)
    if b"Success" not in answer.splitlines():
        raise AssertionError("Package replacement not confirmed")


def wait_labels(*wanted):
    return ui.wait_for(lambda root: set(wanted) <= ui.labels(root), context=", ".join(wanted))


def vertical_scroll_box(root):
    candidates = []
    for node in root.iter("node"):
        if node.get("package") != ui.PACKAGE or node.get("scrollable") != "true":
            continue
        bounds = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
        if not bounds:
            continue
        x1, y1, x2, y2 = map(int, bounds.groups())
        width, height = x2 - x1, y2 - y1
        if width > 0 and height >= max(120, width // 2):
            candidates.append((width * height, (x1, y1, x2, y2)))
    return max(candidates)[1] if candidates else None


def plan_details():
    ui.tap("План")
    root = wait_labels("Создать план", "Найдено: 1")
    for attempt in range(6):
        target = ui.point(root, TITLE)
        if target is not None:
            ui.adb("shell", "input", "tap", *map(str, target))
            return wait_labels(TITLE, REMOVE_FAVORITE)
        box = vertical_scroll_box(root)
        if box is None or attempt == 5:
            break
        x1, y1, x2, y2 = box
        x = (x1 + x2) // 2
        height = y2 - y1
        ui.adb("shell", "input", "swipe", str(x), str(y1 + height * 3 // 4), str(x), str(y1 + height // 4), "400")
        root = ui.wait_for(lambda tree: not ui.home(tree) and "Создать план" in ui.labels(tree))
    raise AssertionError(f"Synthetic plan card not visible after bounded scrolling: {sorted(ui.labels(root))[:40]!r}")


def launcher_anr_close_point(root):
    android_nodes = [node for node in root.iter("node") if node.get("package") == "android"]
    if not any(node.get("resource-id") == "android:id/alertTitle"
               and node.get("text") == "Pixel Launcher isn't responding" for node in android_nodes):
        return None
    buttons = [node for node in android_nodes if node.get("resource-id") == "android:id/aerr_close"
               and node.get("clickable") == "true" and node.get("enabled") == "true"]
    if len(buttons) != 1:
        return None
    bounds = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", buttons[0].get("bounds", ""))
    if not bounds:
        return None
    x1, y1, x2, y2 = map(int, bounds.groups())
    if x2 <= x1 or y2 <= y1:
        return None
    return (x1 + x2) // 2, (y1 + y2) // 2


def wait_for_baseline_guest(serial):
    # Only the clean emulator's launcher dialog can be closed, once before seeding data.
    recovered = False

    def guest_ready(root):
        nonlocal recovered
        if GUEST in ui.labels(root):
            return True
        point = launcher_anr_close_point(root)
        if point is not None and not recovered:
            ui.capture("upgrade-baseline-launcher-anr", root)
            recovered = True
            print("RECOVERY: Android Pixel Launcher ANR before baseline seeding; relaunching once", flush=True)
            ui.adb("-s", serial, "shell", "input", "tap", *map(str, point))
            ui.launch()
        return False

    return ui.wait_for(guest_ready, seconds=120, context=GUEST)


def seed(serial):
    ui.launch()
    wait_for_baseline_guest(serial)
    ui.tap(GUEST)
    ui.wait_for(ui.home)
    ui.tap("Профиль")
    ui.wait_for(lambda root: ui.theme(root, False))
    ui.tap("Тёмная тема")
    ui.wait_for(lambda root: ui.theme(root, True))
    ui.tap("Главная")
    ui.wait_for(ui.home)
    ui.tap("План")
    ui.tap("Создать план")
    ui.tap("Название *")
    ui.adb("shell", "input", "text", TITLE)
    ui.adb("shell", "input", "keyevent", "KEYCODE_BACK")
    wait_labels("Сохранить")
    ui.tap("Сохранить")
    wait_labels(TITLE, FAVORITE)
    ui.tap(FAVORITE)
    return wait_labels(TITLE, REMOVE_FAVORITE)


def main(apk):
    ui.OUT.mkdir(exist_ok=True)
    summary = {}
    path = ui.OUT / "upgrade.json"

    def save(name, root):
        ui.capture("upgrade-" + name, root)
        summary[name] = "PASS"
        path.write_text(json.dumps(summary, indent=2), encoding="utf-8")
        print("PASS", name, flush=True)

    try:
        serial = only_emulator()
        stamp = first_install(serial)
        save("01-seed-plan-and-favorite", seed(serial))
        save("02-baseline-restart", ui.navigate_home())
        save("03-baseline-persistence", plan_details())
        replace_package(serial, apk)
        if first_install(serial) != stamp:
            raise AssertionError("Original installation timestamp changed")
        ui.launch()
        save("04-guest-home-after-upgrade", ui.wait_for(ui.home))
        ui.tap("Профиль")
        save("05-theme-after-upgrade", ui.wait_for(lambda root: ui.theme(root, True)))
        ui.tap("Главная")
        ui.wait_for(ui.home)
        save("06-plan-and-favorite-after-upgrade", plan_details())
        ui.configure_offline()
        save("07-offline-restart-after-upgrade", ui.navigate_home())
        save("08-plan-and-favorite-offline", plan_details())
    except Exception as exc:
        summary["failure"] = str(exc)
        path.write_text(json.dumps(summary, indent=2, ensure_ascii=False), encoding="utf-8")
        try:
            ui.capture("upgrade-failure", ui.hierarchy())
        except Exception:
            pass
        raise


if __name__ == "__main__":
    if len(sys.argv) != 2 or not Path(sys.argv[1]).is_file():
        sys.exit("Expected a candidate debug APK path")
    main(Path(sys.argv[1]))
