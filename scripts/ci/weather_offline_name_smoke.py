#!/usr/bin/env python3
"""Offline manual WEATHER location persists on a disposable clean Android 35 device."""
import hashlib
import json
import re
import subprocess
import xml.etree.ElementTree as ET

import weather_smoke_helpers as ui

smoke = ui.smoke
APP = ui.APP
NAME = "DV-LOCAL-WEATHER-PLACE"

def tap_visible(label, context):
    ui.tap_xy(ui.reveal(lambda t:smoke.point(t,label),context))

def open_weather():
    tap_visible("Открыть меню","Home navigation drawer")
    drawer=smoke.wait_for(lambda t:"Close navigation menu" in smoke.labels(t),
                          context="actual open drawer")
    smoke.capture("route-open-drawer",drawer)
    # Unlike Diary's above-fold target, this item is deliberately found after
    # bounded scroll inside the real drawer; it is not used as a readiness gate.
    tap_visible("Все разделы","all sections in the open drawer")
    smoke.wait_for(lambda t:"Все возможности DALVETER" in smoke.labels(t),
                   context="actual app feature catalog")
    ui.type_field("Найти функцию","WEATHER")
    tap_visible("Погода и наблюдения","weather entry in filtered catalog")
    return smoke.wait_for(lambda t:{"Погода","Сейчас"} <= smoke.labels(t),
                          context="actual Weather screen")

def assert_no_location_grant():
    dump=smoke.adb("shell","dumpsys","package",APP).decode(errors="replace")
    for name in ("ACCESS_FINE_LOCATION","ACCESS_COARSE_LOCATION","ACCESS_BACKGROUND_LOCATION"):
        if re.search(r"(?m)android\.permission\."+name+r": +granted=true\b",dump):
            raise AssertionError("Unexpected location permission grant")

def snapshot():
    sandbox=smoke.adb("shell","run-as",APP,"pwd").decode().strip()
    if sandbox not in {"/data/user/0/"+APP,"/data/data/"+APP}:
        raise AssertionError("Unexpected Weather sandbox")
    raw=smoke.adb("shell","run-as",APP,"cat","shared_prefs/dikora_weather.xml")
    key=ET.fromstring(raw).find("string[@name='weather_v1']")
    if key is None or not key.text:
        raise AssertionError("Expected persisted weather_v1")
    doc=json.loads(key.text)
    rows=doc["locations"]
    if len(rows)!=1 or rows[0].get("name")!=NAME or not rows[0].get("id"):
        raise AssertionError("Expected just the named synthetic location")
    if any(rows[0].get(a) is not None for a in ("mapPlaceId","latitude","longitude")):
        raise AssertionError("Manual name unexpectedly carries MAP/GPS identity")
    if doc["forecasts"] or doc["observations"]:
        raise AssertionError("Manual named location unexpectedly wrote a forecast or observation")
    return doc

def name_in_weather(t):
    return NAME in smoke.labels(t) and "Погода" in smoke.labels(t)

def main():
    smoke.OUT.mkdir(exist_ok=True)
    ui.configure_candidate_offline()
    net={"before_first_launch":ui.radios()}
    assert_no_location_grant()
    smoke.launch()
    guest="Продолжить как гость"
    smoke.capture("01-offline-guest",smoke.wait_for(lambda t:guest in smoke.labels(t),120))
    smoke.tap(guest)
    smoke.wait_for(smoke.home)
    smoke.capture("02-weather",open_weather())
    tap_visible("Добавить населённый пункт вручную","explicit manual-name-only Weather action")
    form=smoke.wait_for(lambda t:{"Населённый пункт","Название"} <= smoke.labels(t),
                        context="manual name without geocoding")
    if not any("не геокодируется" in s for s in smoke.labels(form)):
        raise AssertionError("The manual locality is not disclosed as non-geocoded")
    smoke.capture("03-manual-no-geocoding",form)
    ui.type_field("Название",NAME)
    smoke.tap("Сохранить")
    smoke.wait_for(lambda t:"Населённый пункт" not in smoke.labels(t),context="manual form saved")
    ui.reveal(name_in_weather,"manual place visibly selected",direction="up")
    smoke.capture("04-manual-location-saved",smoke.wait_for(name_in_weather))
    before=snapshot()
    net["before_force_stop"]=ui.radios()
    assert_no_location_grant()
    smoke.capture("05-offline-home-after-restart",smoke.navigate_home())
    net["after_relaunch"]=ui.radios()
    open_weather()
    smoke.capture("06-weather-location-after-restart",smoke.wait_for(name_in_weather,
                  context="manual place read back in Weather after restart"))
    after=snapshot()
    assert_no_location_grant()
    if before!=after:
        raise AssertionError("Weather snapshot changed after read-only reopen")
    rec=after["locations"][0]
    (smoke.OUT/"offline-weather-location.json").write_text(json.dumps({
        "outcome":"PASS","synthetic_name":NAME,"persisted_weather_snapshot_unchanged":True,
        "stable_id_sha256":hashlib.sha256(rec["id"].encode()).hexdigest(),
        "manual_name_no_coordinates_or_map_id":True,"forecasts":0,"observations":0,
        "location_permission_granted":False,"offline":net,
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
