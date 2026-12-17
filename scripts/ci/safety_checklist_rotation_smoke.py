#!/usr/bin/env python3
"""Offline checklist draft across normal Android rotation; no Safety plans or alerts."""
import hashlib
import json
import re
import struct
import subprocess
import time
import xml.etree.ElementTree as ET
import safety_status_smoke_helpers as ui
from safety_checklist_rotation_support import open_safety, check_denial_and_no_dispatch

smoke=ui.smoke
APP=ui.APP
ORIGINAL="DV-CHECKLIST-ORIGINAL"
DRAFT=ORIGINAL+"-DRAFT"
GROUP="Перед выходом"
FIELD="Название пункта"
EDIT="Изменить пункт"
ADD="Добавить пункт"
PREF="shared_prefs/dikora_safety.xml"

def matching(tree,val):
    return [n for n in tree.iter("node") if n.get("package")==APP and
            val in (n.get("text"),n.get("content-desc")) and ui.bounds(n)]

def center(node):
    a,b,c,d=ui.bounds(node)
    return (a+c)//2,(b+d)//2

def same_row(tree,label,action):
    nodes=matching(tree,label)
    if not nodes:
        return None
    if len(nodes)!=1:
        raise AssertionError("Ambiguous row: "+label)
    _,y=center(nodes[0])
    parents={c:p for p in tree.iter() for c in p}
    found=set()
    for n in matching(tree,action):
        if not ui.bounds(n)[1]<=y<=ui.bounds(n)[3]:
            continue
        while n is not None and n.get("package")==APP:
            if n.get("clickable")=="true" and n.get("enabled")=="true" and ui.bounds(n):
                found.add(center(n))
                break
            n=parents.get(n)
    if len(found)>1:
        raise AssertionError("Ambiguous action in row "+label)
    return next(iter(found),None)

def read_original():
    sandbox=smoke.adb("shell","run-as",APP,"pwd").decode().strip()
    assert sandbox in {"/data/user/0/"+APP,"/data/data/"+APP}
    raw=smoke.adb("shell","run-as",APP,"cat",PREF)
    key=ET.fromstring(raw).find("string[@name='safety_v1']")
    assert key is not None and key.text
    doc=json.loads(key.text)
    assert doc["plans"]==[] and doc["contacts"]==[]
    assert not any(it["title"]==DRAFT for g in doc["checklists"] for it in g["items"])
    group=next(g for g in doc["checklists"] if g["kind"]=="BEFORE_DEPARTURE")
    matches=[it for it in group["items"] if it["title"]==ORIGINAL]
    assert len(matches)==1 and matches[0]["checked"] is False
    assert re.fullmatch(r"[0-9a-f-]{36}",matches[0]["id"])
    return matches[0],hashlib.sha256(raw).hexdigest()

def dimensions():
    png=smoke.adb("exec-out","screencap","-p")
    assert png[:8]==smoke.PNG
    return struct.unpack(">II",png[16:24])

def edit_text_visible(tree,value):
    return any(n.get("class")=="android.widget.EditText" and value==n.get("text")
               for n in tree.iter("node") if n.get("package")==APP)

def main():
    smoke.OUT.mkdir(exist_ok=True)
    ui.configure_candidate_offline()
    offline={"initial":ui.radios()}
    checks={"initial":check_denial_and_no_dispatch()}
    smoke.launch()
    guest="Продолжить как гость"
    smoke.wait_for(lambda t:guest in smoke.labels(t),120,context="offline guest")
    smoke.tap(guest)
    smoke.wait_for(smoke.home)
    open_safety()
    smoke.tap("Чек-листы")
    smoke.capture("01-checklist",smoke.wait_for(lambda t:GROUP in smoke.labels(t),context="standalone Safety checklist"))
    ui.tap_xy(ui.reveal(lambda t:same_row(t,GROUP,"Добавить"),"Add in Before Departure group"))
    smoke.wait_for(lambda t:{ADD,FIELD,"Сохранить","Отмена"} <= smoke.labels(t),context="real Add dialog")
    ui.type_field(FIELD,ORIGINAL)
    smoke.tap("Сохранить")
    edit=ui.reveal(lambda t:same_row(t,ORIGINAL,EDIT),"Edit beside exact saved synthetic item")
    original=read_original()
    smoke.capture("02-saved-original",smoke.hierarchy())
    ui.tap_xy(edit)
    root=smoke.wait_for(lambda t:{"Сохранить","Отмена"} <= smoke.labels(t) and edit_text_visible(t,ORIGINAL),
                        context="edit dialog prefilled with original")
    field=next(n for n in matching(root,ORIGINAL) if n.get("class")=="android.widget.EditText")
    ui.tap_xy(center(field))
    smoke.adb("shell","input","keyevent","123")
    smoke.adb("shell","input","text","-DRAFT")
    kb=smoke.adb("shell","dumpsys","input_method").decode(errors="replace")
    if re.search(r"\b(?:mInputShown|mIsInputViewShown)=true\b",kb):
        smoke.adb("shell","input","keyevent","4")
    smoke.capture("03-portrait-unsaved-draft",smoke.wait_for(lambda t:edit_text_visible(t,DRAFT),
                  context="exact unsaved draft before rotation"))
    before=dimensions()
    assert before[0]<before[1] and read_original()==original
    offline["before_rotation"]=ui.radios()
    # Normal Android WindowManager rotation lock on a disposable AVD; no app or system permission changes.
    smoke.adb("shell","wm","user-rotation","lock","1")
    for _ in range(12):
        after=dimensions()
        if after[0]>after[1]:
            break
        time.sleep(1)
    else:
        raise AssertionError("Android display never reached real landscape")
    smoke.capture("04-landscape-retained-draft",smoke.wait_for(
        lambda t:edit_text_visible(t,DRAFT) and {"Сохранить","Отмена"} <= smoke.labels(t),
        context="same unsaved draft and edit actions after Android landscape rotation"))
    assert read_original()==original
    # Rotation can refocus the dialog editor and open Gboard in full-screen
    # landscape mode after the first app hierarchy. Dismiss only an actual
    # Gboard-owned window; BACK must never substitute for the app's Cancel.
    time.sleep(3)
    ime_dismissed=False
    consecutive_app_frames=0
    cancel_point=None
    deadline=time.monotonic()+50
    while time.monotonic()<deadline:
        try:
            t=smoke.hierarchy()
        except (subprocess.SubprocessError,ET.ParseError):
            consecutive_app_frames=0
            continue
        window=t.find("node")
        pkg=window.get("package") if window is not None else None
        if pkg=="com.google.android.inputmethod.latin":
            if ime_dismissed:
                consecutive_app_frames=0
                time.sleep(1)
                continue
            smoke.capture("04b-visible-fullscreen-gboard",t)
            smoke.adb("shell","input","keyevent","4")
            ime_dismissed=True
            consecutive_app_frames=0
            continue
        target=smoke.point(t,"Отмена") if pkg==APP and edit_text_visible(t,DRAFT) else None
        if target:
            consecutive_app_frames+=1
            if consecutive_app_frames==2:
                smoke.capture("04c-landscape-app-draft-before-explicit-cancel",t)
                cancel_point=target
                break
        else:
            consecutive_app_frames=0
        time.sleep(1)
    if not cancel_point:
        raise AssertionError("Cannot confirm stable DALVETER landscape dialog with exact draft after observed IME")
    assert read_original()==original
    ui.tap_xy(cancel_point)
    smoke.wait_for(lambda t:not edit_text_visible(t,DRAFT) and "Чек-листы" in smoke.labels(t),context="Cancel closes edit")
    ui.reveal(lambda t:same_row(t,ORIGINAL,EDIT),"unchanged saved checklist item after Cancel")
    smoke.capture("05-cancel-keeps-original",smoke.hierarchy())
    assert read_original()==original
    offline["after_cancel"]=ui.radios()
    checks["after_cancel"]=check_denial_and_no_dispatch()
    (smoke.OUT/"safety-checklist-rotation.json").write_text(json.dumps({
        "outcome":"PASS","app_source":"59b487806d0c32ae33621f2a1f465e4b74a43875","portrait_px":before,"landscape_px":after,
        "unsaved_draft_visible_before_after_rotation":True,"saved_original_visible_after_cancel":True,
        "exact_original_row_and_safety_preferences_unchanged_before_after_rotation_and_cancel":True,
        "snapshot_sha256":original[1],"synthetic_item_id_sha256":hashlib.sha256(original[0]["id"].encode()).hexdigest(),
        "no_safety_plans_or_contacts":True,"observed_gboard_dismissed_before_cancel":ime_dismissed,
        "offline":offline,"safety_checks":checks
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
