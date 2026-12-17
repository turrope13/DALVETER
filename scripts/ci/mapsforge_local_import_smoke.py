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

def main():
    smoke.OUT.mkdir(exist_ok=True)
    if smoke.adb("shell","run-as",APP,"pwd").decode().strip() not in {"/data/user/0/"+APP,"/data/data/"+APP}:
        raise AssertionError("Not the disposable DALVETER sandbox")
    ui.configure_candidate_offline()
    offline={"before_app":ui.radios()}
    if not location_denied():
        raise AssertionError("Location permission already granted")
    smoke.launch()
    guest=interactive("guest-choice",120)
    guest_point=smoke.point(guest,"Продолжить как гость")
    if guest_point is None:
        raise AssertionError("Verified guest choice was not actionable; no fixture request")
    ui.tap_xy(guest_point)
    interactive("guest-home",60)
    offline["confirmed_guest_home"]=ui.radios()
    if not location_denied():
        raise AssertionError("Guest launch changed location permission; no fixture request")
    pre=smoke.OUT/"interactive-preflight.json"
    pre.write_text(json.dumps({
        "result":"READY","phase":"guest-home","offline":offline,
        "public_host_fixture_request_started":False
    },indent=2),encoding="utf-8")
    with tempfile.TemporaryDirectory(prefix="dalveter-map-proof-") as temporary:
        source=Path(temporary)/NAME
        pre.write_text(json.dumps({
            "result":"READY","phase":"guest-home","offline":offline,
            "public_host_fixture_request_started":True,"download_destination":"disposable-host-only"
        },indent=2),encoding="utf-8")
        download_once(source)
        offline["after_host_download"]=ui.radios()
        smoke.adb("push",str(source),TARGET,timeout=90)
        smoke.adb("shell","am","broadcast","-a","android.intent.action.MEDIA_SCANNER_SCAN_FILE","-d","file://"+TARGET)
        check_hash_command("shell","sha256sum",TARGET)
        offline["after_local_fixture_copy"]=ui.radios()
    smoke.tap("Карта")
    smoke.wait_for(lambda t:{"Маршруты","Сохранённое","Карты и офлайн"} <= smoke.labels(t),context="actual map workspace")
    smoke.tap("Карты и офлайн")
    clean=smoke.wait_for(lambda t:{"Локальный каталог карт","Импорт .map","Каталог пуст. Импортируйте файл через SAF."}<=smoke.labels(t),
                         context="unmodified app map catalog dialog")
    smoke.capture("01-empty-map-catalog",clean)
    smoke.tap("Импорт .map")
    picker.pick_archive()
    smoke.wait_for(lambda t: "Локальный каталог карт" in smoke.labels(t),90,context="catalog after DocsUI selection")
    reveal_capture("06-official-map-v5",lambda x:x=="Формат: Mapsforge binary v5 (поддерживается движком)")
    reveal_capture("07-visible-osm-attribution",lambda x:x.startswith("Источник/атрибуция:") and "OpenStreetMap" in x)
    reveal_capture("08-verified-map-test-block",lambda x:x=="Mapsforge v5: прочитан заголовок и доступен тестовый блок карты.")
    identifier=check_index(active=False)
    ui.tap_xy(ui.reveal(lambda t:smoke.point(t,"Выбрать"),"verified .map select"))
    smoke.capture("09-explicit-offline-map-activation",smoke.wait_for(
        lambda t:{"Переключить офлайн-карту?","Переключить","Отмена"}<=smoke.labels(t) and
        any(NAME in x and x.startswith("Будет активирован файл") for x in smoke.labels(t)),
        context="exact selected map activation confirmation"))
    smoke.tap("Переключить")
    reveal_capture("10-activated-map-card",lambda x:"блоки данных проверены · АКТИВНА" in x,direction="up")
    if check_index(active=True)!=identifier:
        raise AssertionError("Activation did not preserve exact map identity")
    smoke.tap("Готово")
    root=smoke.wait_for(lambda t:smoke.point(t,"Приблизить") is not None,80,context="functional local MapView viewport active")
    smoke.capture("11-live-map-surface-before-scroll",root)
    labels=smoke.labels(root)
    if any("не открыл карту" in x or "не смог открыть выбранную карту" in x or
           "Недостаточно памяти для открытия карты" in x for x in labels):
        raise AssertionError("Mapsforge renderer reported an error")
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
    smoke.capture("12-offline-source-attribution",smoke.wait_for(lambda t:any(
        x.startswith("Источник: Офлайн ·") and "OpenStreetMap" in x for x in smoke.labels(t)),
        35,context="actual Layers dialog with visible offline OSM source"))
    check_hash_command("shell","sha256sum",TARGET)
    offline["after_activation"]=ui.radios()
    if not location_denied():
        raise AssertionError("Location permission unexpectedly granted")
    # Evidence ZIP has synthetic UI and map attribution metadata only; source and imported .map remain scratch.
    (smoke.OUT/"mapsforge-android-offline-result.json").write_text(json.dumps({
        "outcome":"PASS","source_sha":"a1d3f89d94ad189b82f97590dbbef3df9276393f","source_url":URI,"bytes":EXPECTED_BYTES,
        "sha256":PIN,"one_anonymous_download":True,"system_picker":True,"format_version":5,
        "mapsforge_test_block":"RENDER_VERIFIED","exact_owned_map_sha_before_and_after_activation":True,
        "active_local_map_card":True,"attribution_visible_on_card_and_map":True,
        "functional_zoom_control":True,"pixel_or_full_map_correctness_not_claimed":True,
        "source_fixture_unchanged":True,"location_permission_granted":False,"offline":offline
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
