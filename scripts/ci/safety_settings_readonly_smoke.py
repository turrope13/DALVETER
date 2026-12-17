#!/usr/bin/env python3
"""Read-only Safety status before and after real Android app notification settings."""
import hashlib
import json
import re
import subprocess
import xml.etree.ElementTree as ET

import safety_status_smoke_helpers as ui

smoke = ui.smoke
APP = ui.APP
SETTINGS = "com.android.settings"
EMPTY = "Планов пока нет"
STATUS = "Для этого плана нет активного времени возвращения."
CTA = "Разрешить уведомления"

def ready_safety(tree):
    labels=smoke.labels(tree)
    return {"Безопасность","Контроль возвращения",EMPTY,STATUS} <= labels

def tap_visible(label,context):
    ui.tap_xy(ui.reveal(lambda t:smoke.point(t,label),context))

def open_safety():
    tap_visible("Открыть меню","Home real navigation drawer")
    smoke.wait_for(lambda t:"Close navigation menu" in smoke.labels(t),context="actual open drawer")
    tap_visible("Все разделы","all sections in scrollable drawer")
    smoke.wait_for(lambda t:"Все возможности DALVETER" in smoke.labels(t),context="actual feature catalog")
    ui.type_field("Найти функцию","SAFETY")
    tap_visible("План безопасности","Safety module in local feature catalog")
    return smoke.wait_for(ready_safety,context="empty Safety plan screen with local no-deadline status")

def read_safety():
    path="shared_prefs/dikora_safety.xml"
    sandbox=smoke.adb("shell","run-as",APP,"pwd").decode().strip()
    if sandbox not in {"/data/user/0/"+APP,"/data/data/"+APP}:
        raise AssertionError("Unexpected Safety sandbox")
    files=smoke.adb("shell","run-as",APP,"find",".","-maxdepth","2","-type","f").decode().splitlines()
    if "./"+path not in files:
        return None
    raw=smoke.adb("shell","run-as",APP,"cat",path)
    xml=ET.fromstring(raw)
    key=xml.find("string[@name='safety_v1']")
    if key is not None and key.text:
        doc=json.loads(key.text)
        if doc.get("plans")!=[] or doc.get("contacts")!=[]:
            raise AssertionError("An unexpected safety plan or contact exists")
    return hashlib.sha256(raw).hexdigest()

def check_denial_and_no_dispatch():
    dump=smoke.adb("shell","dumpsys","package",APP).decode(errors="replace")
    flags=re.findall(r"(?m)^\s*android\.permission\.POST_NOTIFICATIONS:\s+granted=(true|false)\b",dump)
    if flags!=["false"]:
        raise AssertionError(f"Expected explicit denied runtime notification permission: {flags!r}")
    if re.search(r"(?m)android\.permission\.ACCESS_(?:FINE|COARSE|BACKGROUND)_LOCATION: +granted=true\b",dump):
        raise AssertionError("Location permission unexpectedly granted")
    alarms=smoke.adb("shell","dumpsys","alarm").decode(errors="replace")
    notifications=smoke.adb("shell","dumpsys","notification").decode(errors="replace")
    seen_alarm=any(APP in line and re.search(r"safety|reminder",line,re.IGNORECASE) for line in alarms.splitlines())
    seen_notice=bool(re.search(r"(?m)NotificationRecord[^\n]*pkg=ru\.dikora\.app(?:[^A-Za-z0-9_.]|$)",notifications))
    if seen_alarm or seen_notice:
        raise AssertionError("Unexpected app safety alarm or notification record")
    return {"post_notifications_granted":False,"location_granted":False,
            "safety_alarm_line_observed":False,"app_notification_record_observed":False}

def local_permission_cta():
    smoke.tap("Настроить напоминания")
    return smoke.wait_for(lambda t:{"Локальные напоминания",CTA,"Позже"} <= smoke.labels(t),
                          context="read-only reminder explanation offers permission only")

def real_settings_window(tree):
    labels={v for n in tree.iter("node") if n.get("package")==SETTINGS
            for v in (n.get("text"),n.get("content-desc")) if v}
    return "DALVETER" in labels and any("notification" in x.lower() for x in labels)

def main():
    smoke.OUT.mkdir(exist_ok=True)
    ui.configure_candidate_offline()
    offline={"before_app_launch":ui.radios()}
    state={"before_app_launch":check_denial_and_no_dispatch()}
    smoke.launch()
    guest="Продолжить как гость"
    smoke.capture("01-offline-guest",smoke.wait_for(lambda t:guest in smoke.labels(t),120))
    smoke.tap(guest)
    smoke.wait_for(smoke.home)
    smoke.capture("02-safety-no-active-plan-before-settings",open_safety())
    before=read_safety()
    pid=smoke.adb("shell","pidof",APP).decode().strip()
    if not re.fullmatch(r"\d+",pid):
        raise AssertionError("Expected single app process")
    smoke.capture("03-denied-cta-before-settings",local_permission_cta())
    smoke.tap("Позже")
    state["before_real_settings"]=check_denial_and_no_dispatch()
    # Same ACTION and Settings.EXTRA_APP_PACKAGE used by product. Enter only;
    # this screen and all system permissions remain untouched.
    smoke.adb("shell","am","start","-W","-a","android.settings.APP_NOTIFICATION_SETTINGS",
              "--es","android.provider.extra.APP_PACKAGE",APP)
    smoke.capture("04-real-system-notification-settings-read-only",
        smoke.wait_for(real_settings_window,context="DALVETER app notification settings"))
    state["inside_real_settings"]=check_denial_and_no_dispatch()
    smoke.adb("shell","input","keyevent","4")
    smoke.capture("05-same-safety-no-active-plan-after-settings",
        smoke.wait_for(ready_safety,seconds=20,context="same Safety screen after actual Settings return"))
    if smoke.adb("shell","pidof",APP).decode().strip()!=pid:
        raise AssertionError("App process changed while visiting settings")
    smoke.capture("06-denied-cta-after-settings",local_permission_cta())
    smoke.tap("Позже")
    state["after_return"]=check_denial_and_no_dispatch()
    offline["after_settings_return"]=ui.radios()
    if read_safety()!=before:
        raise AssertionError("Read-only Safety settings flow changed app storage")
    (smoke.OUT/"safety-status-settings-readonly.json").write_text(json.dumps({
        "outcome":"PASS","same_safety_process_after_settings":True,
        "empty_safety_snapshot_unchanged":True,"grant_or_revoke_attempted":False,
        "no_active_deadline_and_permission_offer_present_before_after":True,
        "runtime_permission_and_observed_delivery":state,"offline":offline,
    },indent=2),encoding="utf-8")

if __name__=="__main__":
    try:
        main()
    except Exception:
        try:
            smoke.capture("99-last-window-on-failure",smoke.hierarchy())
        except (subprocess.SubprocessError,ET.ParseError,AssertionError):
            pass
        raise
