#!/usr/bin/env python3
"""Real offline Planner UI smoke on a fresh Android 35 debug emulator."""
import datetime as dt
import hashlib
import json
import locale
import re
import subprocess
import xml.etree.ElementTree as ET

import planner_smoke_helpers as ui

smoke = ui.smoke
APP = ui.APP
TITLE = "DV-SYNTHETIC-FUTURE-PLAN"
NOTE = "DV-PREP-CHECK-WATER"
DATE_BTN = re.compile(r"^[А-Яа-яЁё]{2,3}, \d{1,2} \S+ \d{4} · \d{2}:\d{2}$")
NEXT = re.compile(r"^(?:(?:change to )?next month|(?:перейти (?:к|на) )?(?:следующий|следующему) месяц(?:у)?)$", re.IGNORECASE)

def label_button(tree, pattern):
    matching = set()
    for value in smoke.labels(tree):
        if pattern.fullmatch(value):
            point = smoke.point(tree,value)
            if point:
                matching.add(point)
    if len(matching)>1:
        raise AssertionError(f"Ambiguous control for semantic pattern: {pattern.pattern}")
    return next(iter(matching),None)

def plan_detail(tree):
    return {TITLE,"Изменить","Закрыть"} <= smoke.labels(tree)

def expected_date(today):
    return dt.date(today.year + (today.month == 12), today.month % 12 + 1, 15)

def full_calendar_date(day):
    # Match the en-US Material3 semantics verified in the first run's Android UI XML.
    locale.setlocale(locale.LC_TIME, "C")
    return f"{day:%A}, {day:%B} {day.day}, {day.year}"

def future_plan_record(expected):
    sandbox=smoke.adb("shell","run-as",APP,"pwd").decode().strip()
    if sandbox not in {"/data/user/0/"+APP,"/data/data/"+APP}:
        raise AssertionError("Unexpected Planner sandbox")
    raw=smoke.adb("shell","run-as",APP,"cat","shared_prefs/dikora_planner.xml")
    value=ET.fromstring(raw).find("string[@name='plans_v1']")
    if value is None or not value.text:
        raise AssertionError("No saved Planner version-one document")
    rows=json.loads(value.text)
    if not isinstance(rows,list) or len(rows)!=1:
        raise AssertionError("Expected one and only one synthetic plan")
    plan=rows[0]
    if not plan.get("id") or plan.get("title")!=TITLE or plan.get("notes")!=NOTE:
        raise AssertionError("Planner title, ID or local note missing")
    start=dt.datetime.fromtimestamp(plan["startsAt"]/1000,dt.timezone.utc).date()
    if start!=expected:
        raise AssertionError(f"Expected next-month date {expected}, observed {start}")
    return plan

def open_planner():
    smoke.tap("План")
    return smoke.wait_for(lambda t:any(
        "Путешествия и подготовка к выездам" in value or value=="Мои путешествия"
        for value in smoke.labels(t)),context="actual Planner destination")

def main():
    smoke.OUT.mkdir(exist_ok=True)
    ui.configure_candidate_offline()
    offline={"before_first_launch":ui.radios()}
    # This runner boots in UTC. Assert before interpreting app storage's epoch.
    if smoke.adb("shell","date","+%z").decode().strip()!="+0000":
        raise AssertionError("Expected UTC disposable emulator")
    lang=smoke.adb("shell","getprop","persist.sys.locale").decode().strip()
    if not lang:
        lang=smoke.adb("shell","getprop","ro.product.locale").decode().strip()
    if lang.replace("_","-").lower()!="en-us":
        raise AssertionError(f"Expected en-US disposable emulator, observed {lang!r}")
    today=dt.date.fromisoformat(smoke.adb("shell","date","+%Y-%m-%d").decode().strip())
    tomorrow_month=expected_date(today)
    smoke.launch()
    guest="Продолжить как гость"
    smoke.capture("01-offline-guest",smoke.wait_for(lambda t:guest in smoke.labels(t),120))
    smoke.tap(guest)
    smoke.wait_for(smoke.home)
    smoke.capture("02-planner",open_planner())
    ui.tap_xy(ui.reveal(lambda t:smoke.point(t,"Создать план"),"Planner create action"))
    smoke.capture("03-plan-editor",smoke.wait_for(lambda t:"Новый план" in smoke.labels(t)))
    ui.type_field("Название *",TITLE)
    ui.tap_xy(ui.reveal(lambda t:label_button(t,DATE_BTN),"current-date button in plan editor"))
    picker=smoke.wait_for(lambda t:label_button(t,NEXT) is not None and "Готово" in smoke.labels(t),
                         context="Material date picker with next-month button")
    smoke.capture("04-date-picker",picker)
    ui.tap_xy(label_button(picker,NEXT))
    smoke.tap(full_calendar_date(tomorrow_month))
    smoke.tap("Готово")
    smoke.wait_for(lambda t:"Новый план" in smoke.labels(t) and "Готово" not in smoke.labels(t),
                   context="return from calendar to plan editor")
    ui.type_field("Заметки",NOTE)
    smoke.tap("Сохранить")
    smoke.capture("05-plan-saved",smoke.wait_for(plan_detail,context="saved future plan detail"))
    initial=future_plan_record(tomorrow_month)
    offline["before_force_stop"]=ui.radios()
    smoke.capture("06-offline-restart",smoke.navigate_home())
    offline["after_relaunch"]=ui.radios()
    open_planner()
    ui.tap_xy(ui.reveal(lambda t:smoke.point(t,TITLE),"reopened persisted Planner card"))
    smoke.capture("07-reopened-plan",smoke.wait_for(plan_detail,context="retained plan detail"))
    if future_plan_record(tomorrow_month)!=initial:
        raise AssertionError("Planner record changed across process restart")
    (smoke.OUT/"offline-planner-smoke.json").write_text(json.dumps({
        "outcome":"PASS","synthetic_title":TITLE,"local_preparation_note":NOTE,
        "future_date_utc":tomorrow_month.isoformat(),
        "stable_id_sha256":hashlib.sha256(initial["id"].encode()).hexdigest(),
        "same_complete_persisted_record":True,"offline":offline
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
