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

