#!/usr/bin/env python3
"""Real API 35 UI check. No models, prompts, cloud modes or external calls."""
import json
import re
import subprocess
import time
from pathlib import Path
import xml.etree.ElementTree as ET

import emulator_smoke as smoke

ROOT = Path("emulator-evidence")
TITLE = "ИИ-помощник"
ACCESS_OFF = "Личные данные выключены · доступен справочник"
ACCESS_ON = "Личные данные включены:"
PRIVACY = "AI · приватность и доступ"
ALLOW = "Разрешить анализ личных данных"
PROVIDERS = "AI · Провайдеры и модели"
MISSING = "Статус: Не установлена (файлы весов отсутствуют)"
HISTORY = "История (0)"
LOCAL_HISTORY = "История диалогов · только устройство"
RESULT = {name: "NOT_RUN" for name in (
    "offline_before", "guest_welcome", "home_ready", "catalog_open",
    "ai_destination", "open_ai", "personal_data_default_off", "empty_local_history",
    "model_absent", "enable_local_consent", "revoke_local_consent", "revocation_persists",
    "offline_after")}
RESULT.update({"native_inference": "NOT_RUN", "cloud_or_external_network": "NOT_RUN",
               "model_download": "NOT_RUN", "physical_device": "NOT_RUN"})
PHASE = "preflight"
KNOWN = {"Продолжить как гость", "Главная", "Профиль", "Все разделы DALVETER",
         "Все возможности DALVETER", "Локальный помощник", TITLE, "Доступ", HISTORY,
         PROVIDERS, MISSING, PRIVACY, ALLOW, ACCESS_OFF, LOCAL_HISTORY}
LAST = {}


def shell(*args):
    return smoke.adb("shell", *args, timeout=12).decode("utf-8", "replace").strip()


def record():
    (ROOT / "ai-checkpoints.json").write_text(json.dumps(RESULT, indent=2) + "\n", encoding="utf-8")


def passed(name):
    RESULT[name] = "PASS"
    record()
    print(name + ": PASS", flush=True)


def observed_offline(phase):
    consecutive = 0
    report = {}
    deadline = time.monotonic() + 55
    try:
        while time.monotonic() < deadline:
            report = {key: shell("settings", "get", "global", key)
                      for key in ("airplane_mode_on", "wifi_on", "mobile_data")}
            active = re.findall(r"(?m)^[ \t]*Active default network:[ \t]*([^\r\n]*)",
                                shell("dumpsys", "connectivity"))
            report["active_default_report"] = (
                "none" if active == ["none"] else "missing" if not active else "present_or_ambiguous")
            verified = (report["airplane_mode_on"] == "1" and report["wifi_on"] == "0"
                        and report["mobile_data"] in ("0", "1") and active == ["none"])
            consecutive = consecutive + 1 if verified else 0
            if consecutive == 2:
                return
            time.sleep(2)
        raise AssertionError("Offline effective connectivity was not proved")
    finally:
        (ROOT / f"offline-{phase}.json").write_text(json.dumps(
            {**report, "consecutive": consecutive, "confirmed": consecutive == 2},
            indent=2) + "\n", encoding="utf-8")


def foreground():
    activity = shell("dumpsys", "activity", "activities")
    resumed = [line for line in activity.splitlines()
               if "topResumedActivity" in line or "mResumedActivity" in line]
    return any("ru.dikora.app/" in line for line in resumed)


def ui(predicate, *, seconds=40):
    deadline = time.monotonic() + seconds
    LAST.clear()
    while time.monotonic() < deadline:
        try:
            root = smoke.hierarchy()
            labels = smoke.labels(root)
            LAST.update({"app_present": bool(labels), "known_labels": sorted(labels & KNOWN)})
            if labels and foreground() and predicate(root):
                return root
        except (subprocess.SubprocessError, ET.ParseError):
            pass
        time.sleep(1)
    raise AssertionError("UI predicate not confirmed")


def has(root, *labels):
    return set(labels).issubset(smoke.labels(root))


def contains(root, part):
    return any(part in value for value in smoke.labels(root))


def tap(label, *, scroll=0):
    for attempt in range(scroll+1):
        try:
            node = ui(lambda root: smoke.point(root, label) is not None, seconds=7 if scroll else 30)
            x, y = smoke.point(node, label)
            if not foreground():
                raise AssertionError("App no longer foreground before touch")
            shell("input", "tap", str(x), str(y))
            return
        except AssertionError:
            if attempt == scroll:
                raise
            if not LAST.get("app_present") or not foreground():
                raise AssertionError("App window no longer verified; refusing scroll")
            shell("input", "swipe", "540", "1780", "540", "680", "540")


def capture(name, predicate):
    ui(predicate)
    if not foreground():
        raise AssertionError("Cannot capture: app not foreground")
    data = smoke.adb("exec-out", "screencap", "-p", timeout=12)
    if not data.startswith(smoke.PNG):
        raise AssertionError("Invalid screenshot")
    (ROOT / (name + ".png")).write_bytes(data)


def open_assistant(*, mark_changes=False):
    global PHASE
    if mark_changes:
        PHASE = "catalog_open"
    tap("Все разделы DALVETER", scroll=9)
    ui(lambda root: has(root, "Все возможности DALVETER"))
    if mark_changes:
        passed(PHASE)
        PHASE = "ai_destination"
    tap("Локальный помощник", scroll=9)
    ui(lambda root: has(root, TITLE) and not has(root, "Все возможности DALVETER"))
    if mark_changes:
        passed(PHASE)
        PHASE = "open_ai"
    ui(lambda root: has(root, TITLE, "Доступ", HISTORY))
    if mark_changes:
        passed(PHASE)


def main():
    global PHASE
    ROOT.mkdir(exist_ok=True)
    record()
    try:
        if not re.fullmatch(r"emulator-\d+", smoke.adb("get-serialno").decode().strip()):
            raise AssertionError("Expected disposable emulator")
        if shell("getprop", "ro.build.version.sdk") != "35":
            raise AssertionError("Expected Android API 35")
        PHASE = "offline_before"
        shell("cmd", "connectivity", "airplane-mode", "enable")
        shell("svc", "wifi", "disable")
        shell("svc", "data", "disable")
        observed_offline("before")
        passed(PHASE)
        PHASE = "guest_welcome"
        smoke.launch()
        ui(lambda root: has(root, "Продолжить как гость"))
        passed(PHASE)
        PHASE = "home_ready"
        tap("Продолжить как гость")
        ui(smoke.home)
        passed(PHASE)
        open_assistant(mark_changes=True)
        PHASE = "personal_data_default_off"
        capture("ai-default-private", lambda root: has(root, TITLE, ACCESS_OFF, HISTORY))
        passed(PHASE)
        PHASE = "empty_local_history"
        tap(HISTORY)
        root = ui(lambda root: has(root, LOCAL_HISTORY, "Готово", "Удалить всю историю"))
        if smoke.point(root, "Удалить всю историю") is not None:
            raise AssertionError("Unexpected active clear control on empty history")
        tap("Готово")
        passed(PHASE)
        PHASE = "model_absent"
        root = ui(lambda root: has(root, TITLE, "Доступ") and contains(root, "Авто (Core 3.0)"))
        buttons = [label for label in smoke.labels(root)
                   if "Авто (Core 3.0)" in label and smoke.point(root, label) is not None]
        if len(buttons) != 1:
            raise AssertionError("Expected one current provider control")
        tap(buttons[0])
        ui(lambda root: has(root, PROVIDERS))
        capture("ai-model-not-installed", lambda root: has(root, PROVIDERS, MISSING))
        tap("Отмена")
        passed(PHASE)
        PHASE = "enable_local_consent"
        tap("Доступ")
        ui(lambda root: has(root, PRIVACY, ALLOW))
        tap(ALLOW)
        tap("Сохранить локально")
        ui(lambda root: contains(root, ACCESS_ON) and not has(root, PRIVACY))
        passed(PHASE)
        PHASE = "revoke_local_consent"
        tap("Доступ")
        ui(lambda root: has(root, PRIVACY, ALLOW))
        tap(ALLOW)
        tap("Сохранить локально")
        ui(lambda root: has(root, TITLE, ACCESS_OFF, HISTORY) and not has(root, PRIVACY))
        passed(PHASE)
        PHASE = "revocation_persists"
        smoke.adb("shell", "am", "force-stop", smoke.PACKAGE)
        smoke.launch()
        ui(smoke.home)
        open_assistant()
        ui(lambda root: has(root, TITLE, ACCESS_OFF, HISTORY))
        passed(PHASE)
        PHASE = "offline_after"
        observed_offline("after")
        passed(PHASE)
    except Exception as exc:
        # Keep public CI logs free of hierarchy dumps, tokens, network addresses and user data.
        if PHASE in RESULT:
            RESULT[PHASE] = "FAIL"
        RESULT["first_failed_phase"] = PHASE
        RESULT["error_type"] = type(exc).__name__
        RESULT["last_known_ui"] = LAST
        try:
            RESULT["app_foreground"] = foreground()
            RESULT["app_pid_present"] = bool(re.fullmatch(r"[0-9 ]+", shell("pidof", smoke.PACKAGE)))
        except (subprocess.SubprocessError, OSError):
            pass
        record()
        print(f"{PHASE}: FAIL ({type(exc).__name__})", flush=True)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
