#!/usr/bin/env python3
"""Validate in-place debug replacement on a fresh disposable Android 35 AVD."""
import hashlib
import json
import re
import subprocess
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

import map_update_ui_helpers as ui

smoke = ui.smoke
APP = ui.APP

def identity():
    result = smoke.adb("shell","cmd","package","list","packages","-U",APP).decode()
    found = re.findall(r"(?m)^package:ru\.dikora\.app +uid:(\d+)\s*$",result)
    if len(found)!=1:
        raise AssertionError("Cannot identify exact installed package UID")
    dump=smoke.adb("shell","dumpsys","package",APP).decode()
    versions=re.findall(r"(?m)^\s*versionCode=(\d+)\b",dump)
    if versions != ["2"]:
        raise AssertionError(f"Unexpected installed version: {versions!r}")
    apk_path=smoke.adb("shell","pm","path",APP).decode().strip()
    if not re.fullmatch(r"package:/data/app/[^/]+/[^/]+/base\.apk",apk_path):
        raise AssertionError("Unexpected installed APK path")
    return {"uid":found[0],"versionCode":versions[0],"package_path":apk_path}

def confirm_debug_apk(path, expected_apk_sha):
    # Read the installed file without copying/exporting it from the emulator.
    server_path=path.removeprefix("package:")
    result=smoke.adb("shell","sha256sum",server_path,timeout=40).decode().split()
    if not result or result[0]!=expected_apk_sha:
        raise AssertionError("Installed APK does not match the expected exact build")

def run(old, new):
    smoke.OUT.mkdir(exist_ok=True)
    contract = json.loads((smoke.OUT / "build-contract.json").read_text())
    if smoke.adb("shell","pm","list","packages",APP).decode().strip():
        raise AssertionError("DALVETER unexpectedly present before old APK install")
    ui.configure_candidate_offline()
    offline = {"before_old_install":ui.radios()}
    out = smoke.adb("install",str(old),timeout=180)
    if b"Success" not in out:
        raise AssertionError("Initial debug APK install did not report success")
    initial = identity()
    confirm_debug_apk(initial["package_path"],contract["old_apk_sha256"])
    smoke.launch()
    guest = "Продолжить как гость"
    smoke.capture("01-old-clean-guest",smoke.wait_for(lambda t: guest in smoke.labels(t),120))
    smoke.tap(guest)
    smoke.wait_for(smoke.home)
    ui.open_saved()
    ui.tap_xy(ui.reveal(lambda t:smoke.point(t,"Добавить место"),"add place"))
    smoke.wait_for(lambda t:"Новое место" in smoke.labels(t))
    for label, fixture in (("Название *",ui.NAME),("Широта",ui.LAT),("Долгота",ui.LON)):
        ui.type_field(label,fixture)
    smoke.tap("Сохранить")
    smoke.capture("02-old-synthetic-place",smoke.wait_for(ui.point_detail,30,context="old place detail"))
    old_record=ui.saved_record()
    offline["before_inplace_replace"] = ui.radios()
    smoke.adb("shell","am","force-stop",APP)
    # -r only: no downgrade allowance, clear, uninstall, debug bypass, or data copy.
    out = smoke.adb("install","-r",str(new),timeout=180)
    if b"Success" not in out:
        raise AssertionError("In-place debug APK replacement did not report success")
    current = identity()
    confirm_debug_apk(current["package_path"],contract["new_apk_sha256"])
    if current["uid"]!=initial["uid"]:
        raise AssertionError("Application UID changed after install -r")
    if ui.saved_record()!=old_record:
        raise AssertionError("Local record not retained before launching new application")
    offline["after_inplace_replace"] = ui.radios()
    smoke.launch()
    home = smoke.wait_for(smoke.home,context="existing guest returns directly to home on new build")
    if guest in smoke.labels(home):
        raise AssertionError("New application incorrectly returned to onboarding")
    smoke.capture("03-new-existing-guest",home)
    ui.open_saved()
    ui.tap_xy(ui.reveal(lambda t:smoke.point(t,ui.NAME),"retained place card"))
    smoke.capture("04-new-retained-place",smoke.wait_for(ui.point_detail,context="new retained place detail"))
    if ui.saved_record()!=old_record:
        raise AssertionError("Local record changed after starting new candidate")
    offline["after_new_launch"] = ui.radios()
    (smoke.OUT/"inplace-update.json").write_text(json.dumps({
        "outcome":"PASS","old_sha":contract["old_sha"],"new_sha":contract["new_sha"],
        "install_command":"adb install -r","same_version_code":2,"same_app_uid":True,
        "synthetic_record_unchanged_at_both_checkpoints":True,
        "stable_id_sha256":hashlib.sha256(old_record["id"].encode()).hexdigest(),
        "new_ui_reopened_existing_guest":True,"offline":offline
    }, indent=2),encoding="utf-8")

if __name__=="__main__":
    try:
        run(Path(sys.argv[1]),Path(sys.argv[2]))
    except Exception:
        try:
            smoke.capture("99-last-window-on-failure",smoke.hierarchy())
        except (subprocess.SubprocessError,ET.ParseError,AssertionError):
            pass
        raise
