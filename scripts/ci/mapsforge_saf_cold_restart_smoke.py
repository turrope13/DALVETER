#!/usr/bin/env python3
"""One capped public Mapsforge map file, then true offline Android SAF import."""
import hashlib
import json
from pathlib import Path
import re
import subprocess
import tempfile
import sys
import time
import urllib.request
import xml.etree.ElementTree as ET

import mapsforge_local_smoke_helpers as ui
import mapsforge_picker_helpers as picker
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/"research/tests/android-foreground"))
from foreground_readiness import ForegroundGate, Result
smoke=ui.smoke
APP=ui.APP
NAME=picker.NAME
URI="https://download.mapsforge.org/maps/v5/russia/"+NAME
EXPECTED_BYTES=29318818
PIN="90edb74c8285899f17e0f80db5a71403634f8c5964e07f70fad1ceaed2467717"
TARGET="/sdcard/Download/"+NAME
MAPD="files/offline-map-catalog"

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self,*args,**kwargs):
        return None

def download_once(target):
    opener=urllib.request.build_opener(NoRedirect)
    req=urllib.request.Request(URI,headers={"Accept-Encoding":"identity","User-Agent":"DALVETER one-off release validation"})
    count=0
    digest=hashlib.sha256()
    with opener.open(req,timeout=25) as response,target.open("xb") as output:
        if response.status!=200 or response.geturl()!=URI:
            raise AssertionError("Unexpected map response or redirect")
        if response.headers.get("Content-Encoding","identity").lower()!="identity":
            raise AssertionError("Unexpected content encoding")
        declared=response.headers.get("Content-Length")
        if declared is not None and int(declared)!=EXPECTED_BYTES:
            raise AssertionError("Provider byte-length drift")
        while chunk:=response.read(min(1024*1024,EXPECTED_BYTES+1-count)):
            count+=len(chunk)
            if count>EXPECTED_BYTES:
                raise AssertionError("Map exceeds pinned byte cap")
            output.write(chunk)
            digest.update(chunk)
    if count!=EXPECTED_BYTES or digest.hexdigest()!=PIN:
        raise AssertionError("Map content changed from pinned byte count or SHA-256; no retry")
    with target.open("rb") as stream:
        if stream.read(20)!=b"mapsforge binary OSM":
            raise AssertionError("Unexpected Mapsforge signature")

def location_denied():
    dump=smoke.adb("shell","dumpsys","package",APP).decode(errors="replace")
    return not re.search(r"(?m)android\.permission\.ACCESS_(?:FINE|COARSE|BACKGROUND)_LOCATION: +granted=true\b",dump)

def check_hash_command(*cmd):
    result=smoke.adb(*cmd).decode().split()
    if not result or result[0]!=PIN:
        raise AssertionError("Map byte fingerprint differs from the exact public pin")

def check_index(active):
    raw=smoke.adb("shell","run-as",APP,"cat",MAPD+"/catalog.properties").decode("ascii")
    keys=dict(line.split("=",1) for line in raw.splitlines() if "=" in line and not line.startswith("#"))
    expected={"count":"1","entry.0.name":NAME,"entry.0.bytes":str(EXPECTED_BYTES),
              "entry.0.sha256":PIN,"entry.0.formatVersion":"5","entry.0.state":"RENDER_VERIFIED"}
    if not all(keys.get(k)==v for k,v in expected.items()):
        raise AssertionError("Expected exact one v5 verified catalog row")
    uid=keys.get("entry.0.id","")
    if not re.fullmatch(r"[0-9a-f-]{36}",uid):
        raise AssertionError("Unexpected app-owned map identity")
    if keys.get("activeMapId")!=(uid if active else None):
        raise AssertionError("Unexpected map activation state")
    source=keys.get("entry.0.attribution",keys.get("entry.0.sourceComment",""))
    if "OpenStreetMap" not in source:
        raise AssertionError("Missing source metadata identifying OpenStreetMap")
    check_hash_command("shell","run-as",APP,"sha256sum",MAPD+"/"+uid+".map")
    return uid

def reveal_capture(name, predicate, direction="down"):
    def location(tree):
        for n in tree.iter("node"):
            if n.get("package")==APP and any(predicate(v) for v in (n.get("text",""),n.get("content-desc",""))) and (b:=ui.bounds(n)):
                return (b[0]+b[2])//2,(b[1]+b[3])//2
        return None
    ui.reveal(location,name,direction=direction)
    root=smoke.wait_for(lambda t:location(t) is not None,15,context=name)
    smoke.capture(name,root)

def interactive(phase, timeout):
    gate=ForegroundGate(phase,time.monotonic(),timeout)
    while True:
        try:
            tree=smoke.hierarchy()
            raw=ET.tostring(tree,encoding="unicode")
        except (subprocess.SubprocessError,ET.ParseError):
            tree=None
            raw=""
        result=gate.feed(raw,time.monotonic())
        if result is Result.READY:
            if tree is None:
                raise AssertionError("Ready gate without an actual app frame")
            smoke.capture("00-ready-"+phase,tree)
            return tree
        if result is not Result.PENDING:
            (smoke.OUT/"interactive-preflight.json").write_text(json.dumps({
                "result":result.value,"phase":phase,"public_host_fixture_request_started":False,
                "app_saf_and_map_tests":"NOT_RUN"
            },indent=2),encoding="utf-8")
            if tree is not None:
                smoke.capture("00-blocked-"+phase,tree)
            raise AssertionError(f"{result.value}: {phase}, before any public fixture request")
        time.sleep(1)

def capture_offline_credit(root, name):
    # Two Layers controls share a label; select only the real top toolbar one
    # by its confirmed same-row relationship to the catalog control.
    top=smoke.point(root,"Карты и офлайн")
    if top is None:
        raise AssertionError("Map toolbar is not visible")
    parents={c:p for p in root.iter() for c in p}
    layers=set()
    for n in root.iter("node"):
        if n.get("package")!=APP or n.get("content-desc")!="Слои карты":
            continue
        while n is not None and n.get("package")==APP:
            if n.get("clickable")=="true" and n.get("enabled")=="true" and (b:=ui.bounds(n)):
                if b[1]<=top[1]<=b[3]:
                    layers.add(((b[0]+b[2])//2,(b[1]+b[3])//2))
                break
            n=parents.get(n)
    if len(layers)!=1:
        raise AssertionError("Cannot unambiguously locate toolbar Layers control")
    ui.tap_xy(next(iter(layers)))
    smoke.capture(name,smoke.wait_for(lambda t:any(
        x=="Источник: Офлайн · Map data (c) OpenStreetMap contributors" for x in smoke.labels(t)),
        35,context="actual Layers dialog with visible offline OSM source"))

# Older validated helper calls capture(). This run retains no raw device image/XML artifacts.
smoke.capture=lambda _name,_tree:None
CURRENT="UNSTARTED"
offline_stages=[]
expected_ref="69da5c64f14eb164ce4768ef2a3f885fe5a5d0aa"

def stage(name):
    global CURRENT
    CURRENT=name
    print("BEGIN_STAGE="+name,flush=True)

def confirmed(name):
    print("PASS_STAGE="+name,flush=True)

def app_crash_signature():
    data=smoke.adb("logcat","-b","crash","-d","-v","raw").decode(errors="replace")
    fatal=bool(re.search(r"(?m)^\s*Process:\s*ru\.dikora\.app,\s*PID:\s*[1-9]\d*\s*$",data))
    marker=fatal and "AndroidBitmap.getWidth" in data and "MapScaleBar.draw" in data
    return fatal,marker

def checked_pid(expected=None):
    try:
        raw=smoke.adb("shell","pidof",APP).decode().strip()
    except subprocess.CalledProcessError:
        raw=""
    if not re.fullmatch(r"[1-9]\d*",raw):
        raise AssertionError("NO_APP_PID")
    if expected is not None and raw!=expected:
        raise AssertionError("UNEXPECTED_APP_PID_CHANGE")
    fatal,_=app_crash_signature()
    if fatal:
        raise AssertionError("APP_FATAL_OBSERVED")
    return raw

def offline_with_denial(name):
    offline_stages.append(name)
    ui.radios()
    if not location_denied():
        raise AssertionError("LOCATION_PERMISSION_UNEXPECTEDLY_GRANTED")

def catalog_root():
    smoke.wait_for(lambda t:{"Маршруты","Сохранённое","Карты и офлайн"} <= smoke.labels(t),context="actual map workspace")
    smoke.tap("Карты и офлайн")
    return smoke.wait_for(lambda t:{"Локальный каталог карт","Импорт .map"} <= smoke.labels(t),context="actual map catalog")

def match_active_card(tree):
    labels=smoke.labels(tree)
    return NAME in labels and any("блоки данных проверены · АКТИВНА" in value for value in labels)

def check_layers(expected_pid):
    smoke.tap("Готово")  # close actual map catalog only
    root=smoke.wait_for(lambda t:{"Карты и офлайн","Маршруты","Сохранённое"}<=smoke.labels(t),
                        context="regular map workspace, no pixel assertion")
    checked_pid(expected_pid)
    capture_offline_credit(root,"read_only_layers_credit")
    smoke.tap("Готово")  # close actual Layers only
    checked_pid(expected_pid)

def main():
    smoke.OUT.mkdir(exist_ok=True)
    subprocess.run(["git","diff","--exit-code",expected_ref,"HEAD","--","app/","gradle/",
                    "gradle.properties","settings.gradle.kts","build.gradle.kts"],check=True)
    stage("OFFLINE_GUEST_BEFORE_FIXTURE")
    assert smoke.adb("shell","run-as",APP,"pwd").decode().strip() in {"/data/user/0/"+APP,"/data/data/"+APP}
    ui.configure_candidate_offline()
    offline_with_denial("before_app")
    smoke.launch()
    initial=interactive("guest-choice",120)
    pos=smoke.point(initial,"Продолжить как гость")
    if not pos:
        raise AssertionError("GUEST_CHOICE_NOT_ACTIONABLE")
    ui.tap_xy(pos)
    interactive("guest-home",60)
    original_pid=checked_pid()
    offline_with_denial("guest_home")
    confirmed("OFFLINE_GUEST_BEFORE_FIXTURE")

    stage("ONE_PINNED_HOST_FIXTURE_AND_LOCAL_COPY")
    with tempfile.TemporaryDirectory(prefix="dalveter-cold-map-") as folder:
        source=Path(folder)/NAME
        download_once(source)
        offline_with_denial("after_host_fixture")
        smoke.adb("push",str(source),TARGET,timeout=90)
        smoke.adb("shell","am","broadcast","-a","android.intent.action.MEDIA_SCANNER_SCAN_FILE","-d","file://"+TARGET)
        check_hash_command("shell","sha256sum",TARGET)
        offline_with_denial("local_fixture_copy")
    confirmed("ONE_PINNED_HOST_FIXTURE_AND_LOCAL_COPY")

    stage("REAL_SAF_READER_CATALOG")
    smoke.tap("Карта")
    before=catalog_root()
    if "Каталог пуст. Импортируйте файл через SAF." not in smoke.labels(before):
        raise AssertionError("GUEST_MAP_CATALOG_NOT_PRISTINE")
    smoke.tap("Импорт .map")
    picker.pick_archive()
    smoke.wait_for(lambda t:"Локальный каталог карт" in smoke.labels(t),90,context="catalog after DocsUI")
    reveal_capture("exact_v5", lambda x:x=="Формат: Mapsforge binary v5 (поддерживается движком)")
    reveal_capture("exact_osm", lambda x:x=="Источник/атрибуция: Map data (c) OpenStreetMap contributors")
    reveal_capture("test_block",lambda x:x=="Mapsforge v5: прочитан заголовок и доступен тестовый блок карты.")
    identifier=check_index(active=False)
    checked_pid(original_pid)
    confirmed("REAL_SAF_READER_CATALOG")

    stage("EXPLICIT_ACTIVATION_SAME_ID_HASH")
    ui.tap_xy(ui.reveal(lambda t:smoke.point(t,"Выбрать"),"verified map select"))
    smoke.wait_for(lambda t:{"Переключить офлайн-карту?","Переключить","Отмена"}<=smoke.labels(t)
                   and any(NAME in x and x.startswith("Будет активирован файл") for x in smoke.labels(t)),
                   context="exact active map confirmation")
    smoke.tap("Переключить")
    reveal_capture("activated_map",lambda x:"блоки данных проверены · АКТИВНА" in x,direction="up")
    if check_index(active=True)!=identifier:
        raise AssertionError("MAP_ID_CHANGED_DURING_ACTIVATION")
    checked_pid(original_pid)
    offline_with_denial("active")
    confirmed("EXPLICIT_ACTIVATION_SAME_ID_HASH")

    stage("PRE_RESTART_OFFLINE_LAYERS_CREDIT")
    check_layers(original_pid)
    confirmed("PRE_RESTART_OFFLINE_LAYERS_CREDIT")

    stage("TRUE_COLD_APP_RESTART_SAME_ID_HASH")
    smoke.adb("shell","am","force-stop",APP)
    try:
        stopped=smoke.adb("shell","pidof",APP).decode().strip()
    except subprocess.CalledProcessError:
        stopped=""
    if stopped:
        raise AssertionError("FORCE_STOP_PROCESS_STILL_PRESENT")
    smoke.launch()
    interactive("guest-home",60)
    restarted=checked_pid()
    if restarted==original_pid:
        raise AssertionError("COLD_RESTART_SAME_PID")
    offline_with_denial("cold_guest_home")
    smoke.tap("Карта")
    catalog_root()
    reveal_capture("cold_activated_map",lambda x:"блоки данных проверены · АКТИВНА" in x)
    if check_index(active=True)!=identifier:
        raise AssertionError("COLD_RESTART_MAP_ID_CHANGED")
    checked_pid(restarted)
    confirmed("TRUE_COLD_APP_RESTART_SAME_ID_HASH")

    stage("POST_RESTART_OFFLINE_LAYERS_CREDIT")
    check_layers(restarted)
    offline_with_denial("cold_active_credit")
    confirmed("POST_RESTART_OFFLINE_LAYERS_CREDIT")

    stage("EXACT_SCRATCH_SOURCE_CLEANUP")
    check_hash_command("shell","sha256sum",TARGET)
    smoke.adb("shell","rm","--",TARGET) # only the verified scratch Downloads source; never app-owned copy or user data
    if check_index(active=True)!=identifier:
        raise AssertionError("SCRATCH_CLEANUP_CHANGED_ACTIVE_MAP")
    offline_with_denial("final")
    checked_pid(restarted)
    confirmed("EXACT_SCRATCH_SOURCE_CLEANUP")
    print("RESULT=PASS_SAF_ACTIVE_HASH_AND_COLD_APP_RESTART_WITH_OFFLINE_CREDIT",flush=True)

if __name__=="__main__":
    try:
        main()
    except Exception as error:
        simple=str(error)
        known=bool(re.fullmatch(r"[A-Z0-9_]{1,90}",simple))
        code=simple if known else (type(error).__name__ if type(error).__name__ in {
            "AssertionError","CalledProcessError","TimeoutExpired","HTTPError","URLError","OSError","ParseError"
        } else "VALIDATION_FAILED")
        try:
            fatal,prior=app_crash_signature()
            print("APP_FATAL_OBSERVED="+str(fatal).lower()+" PRIOR_SCALE_CRASH_SIGNATURE="+str(prior).lower(),flush=True)
        except Exception:
            print("APP_CRASH_BUFFER=UNAVAILABLE",flush=True)
        print("RESULT=STOP_AT_"+CURRENT+" DETAIL="+code,flush=True)
        raise SystemExit(1)
