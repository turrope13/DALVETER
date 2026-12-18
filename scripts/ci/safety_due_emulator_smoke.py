#!/usr/bin/env python3
"""Real API 35 emulator DUE smoke for one deliberately overdue synthetic plan.

Requires a disposable API 35 AVD and DALVETER debug already installed at guest home.
Does not build, start broadcasts, change clock/battery policy, or export APKs.
"""
import hashlib
import json
import re
import time
import xml.etree.ElementTree as ET

import emulator_smoke as smoke  # Existing repo Android helper.

APP = smoke.PACKAGE
FIXTURE = "SAFETYDUE065"
VARS = {"airplane_mode_on": "1", "wifi_on": "0", "mobile_data": "0"}
INTERVAL = 180


def shell(*args):
    return smoke.adb("shell", *args).decode(errors="replace").strip()


def rect(node):
    match = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
    if not match:
        return None
    a, b, c, d = map(int, match.groups())
    return (a, b, c, d) if c > a and d > b else None


def middle(bounds):
    a, b, c, d = bounds
    return ((a+c)//2, (b+d)//2)


def tap(point):
    shell("input", "tap", *map(str, point))


def sys_point(tree, suffix, packages):
    found = {middle(bounds) for n in tree.iter("node") if
             n.get("package") in packages and n.get("resource-id", "").endswith(":id/" + suffix)
             and n.get("enabled") == "true" and (bounds := rect(n))}
    if len(found) > 1:
        raise AssertionError(f"Ambiguous system control: {suffix}")
    return next(iter(found), None)


def system_tap(suffix, packages=("android", APP)):
    callback = lambda tree: sys_point(tree, suffix, packages)
    tree = smoke.wait_for(callback, 20, context=suffix)
    tap(callback(tree))


def reveal(label):
    for i in range(9):
        tree = smoke.wait_for(lambda t: bool(smoke.labels(t)), 12, context=label)
        point = smoke.point(tree, label)
        if point:
            tap(point)
            return
        boxes = [r for n in tree.iter("node") if n.get("package")==APP and
                 n.get("scrollable")=="true" and (r := rect(n))]
        if not boxes or i == 8:
            break
        a, b, c, d = max(boxes, key=lambda x: (x[2]-x[0])*(x[3]-x[1]))
        x = (a+c)//2
        shell("input", "swipe", str(x), str(b+3*(d-b)//4), str(b+(d-b)//3), "420")
    raise AssertionError(f"Could not reveal {label}")


def fill_exactly_one_fixture_editor(text):
    tree = smoke.wait_for(lambda t: any(n.get("class")=="android.widget.EditText" for n in t.iter("node")), 20)
    boxes = [r for n in tree.iter("node") if n.get("package")==APP and
             n.get("class")=="android.widget.EditText" and n.get("enabled")=="true" and (r := rect(n))]
    if not boxes:
        raise AssertionError("Fixture editor missing")
    tap(middle(min(boxes, key=lambda r: (r[1], r[0]))))
    shell("input", "text", text)
    if re.search(r"\b(?:mInputShown|mIsInputViewShown)=true\b", shell("dumpsys", "input_method")):
        shell("input", "keyevent", "4")
    smoke.wait_for(lambda t: text in smoke.labels(t), 15, context="synthetic text entry")


def offline():
    values = {k: shell("settings", "get", "global", k) for k in VARS}
    default = re.findall(r"(?m)^\s*Active default network: *([^\r\n]*)", shell("dumpsys", "connectivity"))
    if values != VARS or default != ["none"]:
        raise AssertionError(f"Offline state not confirmed: {values!r}, default={default!r}")
    return {**values, "default_network":"none"}


def permission():
    flags = re.findall(r"(?m)^\s*android\.permission\.POST_NOTIFICATIONS:\s+granted=(true|false)\b",
                       shell("dumpsys", "package", APP))
    if len(flags) != 1:
        raise AssertionError("Expected one primary-user notification permission record")
    return flags == ["true"]


def saved_plans():
    xml_path = "shared_prefs/dikora_safety.xml"
    sandbox = shell("run-as", APP, "pwd")
    if sandbox not in {"/data/user/0/"+APP, "/data/data/"+APP}:
        raise AssertionError("Unexpected app sandbox")
    if "./"+xml_path not in shell("run-as", APP, "find", ".", "-maxdepth", "2", "-type", "f").splitlines():
        return []
    value = ET.fromstring(shell("run-as", APP, "cat", xml_path)).find("string[@name='safety_v1']")
    if value is None or not value.text:
        raise AssertionError("Malformed Safety fixture store")
    document = json.loads(value.text)
    if document.get("contacts") != []:
        raise AssertionError("AVD is not a contact-free fixture")
    return document["plans"]


def active_app_records():
    lines = shell("dumpsys", "notification").splitlines()
    heading = [(i, len(line) - len(line.lstrip())) for i, line in enumerate(lines)
               if line.strip() == "Notification List:"]
    if not heading and any("Current Notification Manager state" in line for line in lines):
        return []  # AOSP omits the section when the active list is empty.
    if len(heading) != 1:
        raise AssertionError("Android active Notification List section is unavailable")
    start, indent = heading[0]
    active = []
    for line in lines[start+1:]:
        if line.strip() and len(line)-len(line.lstrip()) <= indent:
            break
        if "NotificationRecord(" in line and re.search(r"\bpkg=" + re.escape(APP) + r"(?=\s|[,)])", line):
            active.append(line)
    return active


def create_overdue_plan():
    reveal("Создать план безопасности")
    smoke.wait_for(lambda t: "Новый план безопасности" in smoke.labels(t), 20)
    fill_exactly_one_fixture_editor(FIXTURE)
    reveal("Выбрать дату и время")
    system_tap("date_picker_header_year")
    previous_year = str(int(shell("date", "+%Y")) - 1)

    def prior_year(tree):
        boxes = {middle(r) for n in tree.iter("node") if n.get("package") in {"android", APP}
                 and n.get("text")==previous_year and n.get("enabled")=="true" and (r := rect(n))}
        if len(boxes) > 1:
            raise AssertionError("Ambiguous native year selector")
        return next(iter(boxes), None)

    tap(prior_year(smoke.wait_for(prior_year, 20, context="previous year in real DatePicker")))
    system_tap("button1")  # DatePicker positive button
    smoke.wait_for(lambda t: any(n.get("class")=="android.widget.TimePicker" or
        n.get("resource-id","").rsplit("/", 1)[-1] in {"radial_picker", "hours", "minutes"} for n in t.iter("node")), 20, context="native TimePicker")
    system_tap("button1")  # TimePicker positive button
    reveal("Сохранить")


def one_overdue_fixture():
    limit = time.monotonic() + 20
    while time.monotonic() < limit:
        plans = saved_plans()
        if plans:
            break
        time.sleep(1)
    else:
        raise AssertionError("Synthetic plan was not durably saved")
    if len(plans) != 1:
        raise AssertionError("Expected exactly one synthetic Safety plan")
    plan = plans[0]
    if (plan.get("title"), plan.get("status")) != (FIXTURE, "ACTIVE"):
        raise AssertionError("Plan is not the active synthetic fixture")
    device_now = 1000 * int(shell("date", "+%s"))
    deadline = plan.get("returnAt")
    if type(deadline) is not int or not (device_now - 410*86_400_000 < deadline < device_now - 300*86_400_000):
        raise AssertionError("UI did not save the intended deliberately overdue synthetic deadline")
    if not re.fullmatch(r"[a-z0-9-]{1,60}", plan["id"]):
        raise AssertionError("Unexpected synthetic plan ID")
    return plan, device_now


def run():
    if not re.fullmatch(r"emulator-\d+", smoke.adb("get-serialno").decode().strip()) or shell("getprop", "ro.build.version.sdk") != "35":
        raise AssertionError("This scenario is restricted to the disposable API 35 emulator")
    smoke.OUT.mkdir(exist_ok=True)
    before = offline()
    if saved_plans() or active_app_records():
        raise AssertionError("Safety DUE must start without saved plans or active notifications")
    smoke.wait_for(smoke.home, 20, context="guest home on the disposable AVD")
    reveal("Открыть меню")
    smoke.wait_for(lambda t: "Close navigation menu" in smoke.labels(t), 20)
    reveal("Все разделы")
    smoke.wait_for(lambda t: "Все возможности DALVETER" in smoke.labels(t), 20)
    fill_exactly_one_fixture_editor("SAFETY")
    reveal("План безопасности")
    smoke.wait_for(lambda t: "Планов пока нет" in smoke.labels(t), 25)
    if not permission():
        reveal("Настроить напоминания")
        reveal("Разрешить уведомления")
        system_tap("permission_allow_button", ("com.android.permissioncontroller", "com.google.android.permissioncontroller"))
    if not permission():
        raise AssertionError("App runtime notification grant was not confirmed")
    create_overdue_plan()
    plan, saved_checked_at = one_overdue_fixture()
    tag = "safety:" + plan["id"] + ":return_due"
    warn = "safety:" + plan["id"] + ":approaching"
    tag_match = re.compile(r"\btag=" + re.escape(tag) + r"(?=\s|[,)])")
    warn_match = re.compile(r"\btag=" + re.escape(warn) + r"(?=\s|[,)])")
    start = time.monotonic()
    while time.monotonic()-start < INTERVAL:
        active = active_app_records()
        if any(warn_match.search(line) for line in active):
            raise AssertionError("Unexpected WARNING on a deliberately overdue fixture")
        if sum(bool(tag_match.search(line)) for line in active) == 1:
            break
        time.sleep(2)
    else:
        raise AssertionError("DUE delivery NOT OBSERVED before the bounded inexact-alarm timeout")
    after = offline()
    if not permission() or saved_plans() != [plan]:
        raise AssertionError("Delivered fixture plan or notification permission changed")
    (smoke.OUT/"safety-overdue-due-delivery.json").write_text(json.dumps({
        "result": "PASS",
        "scope": "API 35 emulator; deliberately overdue synthetic plan; active system DUE record",
        "matching_due_tag": True, "warning_observed_during_poll": False,
        "synthetic_plan_id_sha256": hashlib.sha256(plan["id"].encode()).hexdigest(),
        "saved_deadline_epoch_ms": plan["returnAt"],
        "device_time_at_readback_ms": saved_checked_at,
        "observed_poll_seconds": round(time.monotonic()-start, 1),
        "offline_before": before, "offline_after": after,
        "not_run": ["future deadline precision", "WARNING delivery", "reboot", "locked or physical device", "OEM"]
    }, indent=2), encoding="utf-8")


if __name__ == "__main__":
    run()
