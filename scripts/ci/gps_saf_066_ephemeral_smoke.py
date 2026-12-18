#!/usr/bin/env python3
"""Actual DALVETER recording and system SAF save/cancel on disposable Android 35."""
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
import threading
import time
import xml.etree.ElementTree as ET

import emulator_smoke as smoke

APP = smoke.PACKAGE
STAGES = {}
POINTS = ((-150.25, 0.25), (-150.2505, 0.2505))
DOC = {"com.google.android.documentsui", "com.android.documentsui"}
PERMISSION = {"com.google.android.permissioncontroller", "com.android.permissioncontroller"}
RECEIPT = "Данные GPX переданы в выбранное хранилище. Содержимое файла не проверялось."


def shell(*args):
    return smoke.adb("shell", *args).decode("utf-8", "replace").strip()


def mark(stage, value="PASS"):
    STAGES[stage] = value
    (smoke.OUT / "gps-saf-receipts.json").write_text(json.dumps(STAGES, indent=2), encoding="utf-8")
    print(f"{stage}: {value}", flush=True)


def bounds(node):
    m = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
    if not m:
        return None
    a, b, c, d = map(int, m.groups())
    return (a, b, c, d) if c > a and d > b else None


def middle(r):
    a,b,c,d = r
    return ((a+c)//2,(b+d)//2)


def tap(pt):
    shell("input", "tap", *map(str, pt))


def sys_point(tree, packages, ids=(), named=()):
    parents = {child:parent for parent in tree.iter() for child in parent}
    hits = set()
    for node in tree.iter("node"):
        if node.get("package") not in packages:
            continue
        if not (node.get("resource-id", "").rsplit("/", 1)[-1] in ids or
                {(node.get("text") or "").casefold(), (node.get("content-desc") or "").casefold()}.intersection(named)):
            continue
        while node is not None and node.get("package") in packages:
            if node.get("enabled") == "true" and node.get("clickable") == "true" and (r := bounds(node)):
                hits.add(middle(r))
                break
            node = parents.get(node)
    if len(hits) > 1:
        raise AssertionError("Ambiguous system selector")
    return next(iter(hits), None)


def system_tap(packages, ids=(), named=()):
    def find(root):
        return sys_point(root, packages, ids, named)
    tap(find(smoke.wait_for(find, 30, context=f"system control {ids or named}")))


def scroll(root, forward=True):
    boxes = [r for n in root.iter("node") if n.get("package")==APP and
             n.get("scrollable")=="true" and (r := bounds(n)) and
             r[3]-r[1] > 4*(r[2]-r[0])//10]
    if not boxes:
        raise AssertionError("App scroll region missing")
    a,b,c,d = max(boxes,key=lambda r:(r[2]-r[0])*(r[3]-r[1]))
    x=(a+c)//2
    y0,y1=b+3*(d-b)//4,b+(d-b)//3
    if not forward:
        y0,y1=y1,y0
    shell("input","swipe",str(x),str(y0),str(x),str(y1),"400")


def reveal(label, forward=True):
    for _ in range(10):
        root=smoke.hierarchy()
        point=smoke.point(root,label)
        if point:
            tap(point)
            return
        scroll(root,forward)
    raise AssertionError(f"Unable to reveal {label}")


def setup_offline():
    shell("cmd","connectivity","airplane-mode","enable")
    shell("svc","wifi","disable")
    shell("svc","data","disable")
    shell("settings","put","global","mobile_data","0")
    for _ in range(12):
        if offline(observation_only=True):
            return
        time.sleep(2)
    raise AssertionError("Offline state not confirmed")


def offline(observation_only=False):
    values = {k:shell("settings","get","global",k) for k in ("airplane_mode_on","wifi_on","mobile_data")}
    default = re.findall(r"(?m)^\s*Active default network: *([^\r\n]*)", shell("dumpsys","connectivity"))
    ok = tuple(values.values()) == ("1","0","0") and default == ["none"]
    if not ok and not observation_only:
        raise AssertionError(f"No effective offline state: {values!r}, {default!r}")
    return ok


def wait_label(label, seconds=35):
    return smoke.wait_for(lambda t:label in smoke.labels(t),seconds,context=label)


def field_mode():
    reveal("Открыть меню")
    wait_label("Close navigation menu")
    reveal("Все разделы")
    wait_label("Все возможности DALVETER")
    reveal("Полевой режим")
    wait_label("Полевой режим")
    reveal("Запись GPS-трека")


def location_permission():
    flags = re.findall(r"(?m)^\s*android\.permission\.ACCESS_FINE_LOCATION:\s+granted=(true|false)\b",
                       shell("dumpsys","package",APP))
    if len(flags) != 1:
        raise AssertionError("Fine-location runtime record not unique")
    return flags == ["true"]


def start_gps():
    reveal("Начать запись GPS")
    if not location_permission():
        system_tap(PERMISSION, ids=("permission_allow_foreground_only_button", "permission_allow_button"))
        wait_label("Доступ получен. Нажмите кнопку записи ещё раз.")
        if not location_permission():
            raise AssertionError("Precise foreground location not granted in native UI")
        reveal("Начать запись GPS")
    wait_label("Ожидаем сигнал GPS…")


def inject_while_waiting(point, accept, detail):
    done=threading.Event()
    errors=[]
    def pulse():
        while not done.is_set():
            try:
                reply=smoke.adb("emu","geo","fix",str(point[0]),str(point[1]),"0","8").decode("ascii","replace")
                if not re.search(r"(?m)^OK\s*$",reply):
                    raise AssertionError(f"Emulator geofix rejected: {reply!r}")
            except (subprocess.SubprocessError,AssertionError) as err:
                errors.append(err)
                return
            done.wait(2)
    sender=threading.Thread(target=pulse,daemon=True)
    sender.start()
    try:
        smoke.wait_for(lambda t: bool(errors) or accept(t),45,context=detail)
        if errors:
            raise AssertionError("Synthetic emulator console injection failed") from errors[0]
    finally:
        done.set()
        sender.join(timeout=8)
        if sender.is_alive():
            raise AssertionError("Synthetic injection worker did not stop")


def file_track():
    root = shell("run-as",APP,"pwd")
    if root not in {f"/data/user/0/{APP}",f"/data/data/{APP}"}:
        raise AssertionError("Unexpected sandbox path")
    files = shell("run-as",APP,"find",".","-maxdepth","4","-type","f","-name","*.dvt").splitlines()
    if len(files) != 1 or not re.fullmatch(r"\./no_backup/personal-tracks/[a-zA-Z0-9._-]+\.dvt",files[0]):
        raise AssertionError("Expected exactly one synthetic durable track")
    raw=smoke.adb("exec-out","run-as",APP,"cat",files[0])
    if len(raw)<2 or len(raw)>100_000:
        raise AssertionError("Unexpected synthetic track size")
    return hashlib.sha256(raw).hexdigest()


def picker():
    return smoke.wait_for(lambda t:any(n.get("package") in DOC for n in t.iter("node")),30,
                          context="real system DocumentsUI CreateDocument picker")


def exported_files():
    return set(shell("find","/sdcard/Download","-maxdepth","1","-type","f","-iname","*.gpx").splitlines())


def inspect_gpx(path):
    if not re.fullmatch(r"/sdcard/Download/DALVETER-\d{10,16}\.gpx",path,re.IGNORECASE):
        raise AssertionError("Unrecognized synthetic export filename")
    remote_size = int(shell("stat", "-c", "%s", path))
    if not 1 < remote_size < 100_000:
        raise AssertionError("Unexpected remote GPX byte length")
    remote_hash = shell("sha256sum", path).split()
    if not remote_hash or not re.fullmatch(r"[a-f0-9]{64}", remote_hash[0]):
        raise AssertionError("Remote GPX SHA-256 unavailable")
    with tempfile.TemporaryDirectory(prefix="dalveter-gpx-probe-", dir=os.environ.get("RUNNER_TEMP")) as scratch:
        local = Path(scratch) / "readback.gpx"
        # adb pull's file-sync protocol uses argv directly, with no shell or quote characters.
        smoke.adb("pull", path, str(local))
        raw = local.read_bytes()
        local_sum = hashlib.sha256(raw).hexdigest()
        if len(raw) != remote_size or local_sum != remote_hash[0]:
            raise AssertionError("Transferred GPX length or digest does not match the device")
        doc = ET.fromstring(raw)
    if doc.tag.rsplit("}",1)[-1]!="gpx":
        raise AssertionError("Export is not GPX")
    points=[(float(n.attrib["lon"]),float(n.attrib["lat"])) for n in doc.iter()
            if n.tag.rsplit("}",1)[-1]=="trkpt"]
    def near(a,b):
        return abs(a[0]-b[0])<0.000035 and abs(a[1]-b[1])<0.000035
    if len(points)<2 or not (near(points[0],POINTS[0]) and near(points[-1],POINTS[1])) or \
            any(not any(near(point,expected) for expected in POINTS) for point in points):
        raise AssertionError("GPX does not contain only both expected synthetic fixes in order")
    return {"point_count":len(points),"gpx_sha256":local_sum,"bytes":remote_size,"remote_local_integrity_match":True}


def run():
    smoke.OUT.mkdir(exist_ok=True)
    if not re.fullmatch(r"emulator-\d+",smoke.adb("get-serialno").decode().strip()) or shell("getprop","ro.build.version.sdk")!="35":
        raise AssertionError("Disposable API35 emulator required")
    setup_offline()
    smoke.launch()
    wait_label("Продолжить как гость",90)
    smoke.tap("Продолжить как гость")
    smoke.wait_for(smoke.home,50,context="clean offline guest Home")
    mark("offline_guest")
    field_mode()
    start_gps()
    def saved(root,count):
        return any(s.startswith(f"Сохранено точек: {count}.") for s in smoke.labels(root))
    inject_while_waiting(POINTS[0],lambda root:saved(root,1),"first durable synthetic GPS fix")
    inject_while_waiting(POINTS[1],lambda root:saved(root,2),"second durable synthetic GPS fix")
    reveal("Остановить запись",forward=False)
    wait_label("Запись остановлена.")
    digest=file_track()
    mark("two_fixes_ui_stop_durable_track",{"track_sha256":digest})
    existing=exported_files()
    if existing:
        raise AssertionError("Disposable host Downloads is not GPX-free")
    reveal("Сохранить GPX")
    picker()
    shell("input","keyevent","4")
    wait_label("Сохранить GPX")
    if exported_files()!=existing or file_track()!=digest:
        raise AssertionError("Cancel modified source track or created a GPX")
    mark("saf_cancel_kept_source_no_file")
    reveal("Сохранить GPX")
    tree=picker()

    def picker_values(root):
        return {(n.get("text") or "").strip() for n in root.iter("node") if n.get("package") in DOC}

    roots=("downloads","загрузки")
    if not any(label.casefold() in roots for label in picker_values(tree)):
        system_tap(DOC,ids=("toolbar_nav",),named=("show roots","show locations","показать корневые папки","показать места"))
        system_tap(DOC,named=roots)
        tree=picker()
    folder=next((v for v in picker_values(tree) if v.casefold() in roots),None)
    packages=sorted({n.get("package") for n in tree.iter("node") if n.get("package") in DOC})
    names={v for v in picker_values(tree) if re.fullmatch(r"DALVETER-\d{10,16}(?:\.gpx)?",v,re.IGNORECASE)}
    mark("saf_save_picker",{"packages":packages,"downloads_label_observed":bool(folder),
                           "synthetic_name_count":len(names),"safe_fixture_name":next(iter(names),None) if len(names)==1 else None})
    if not folder or len(names)!=1:
        raise AssertionError("Expected Downloads destination and one synthetic default filename")
    name=next(iter(names))
    expected="/sdcard/Download/"+(name if name.lower().endswith(".gpx") else name+".gpx")
    system_tap(DOC,ids=("action_menu_save",),named=("save","сохранить"))
    mark("saf_save_tap_sent")
    until=time.monotonic()+70
    receipt=False
    returned=False
    readback=None
    last_package=None
    failure_signs=set()
    last_error=None
    while time.monotonic() < until:
        generated=exported_files()-existing
        if generated == {expected} and readback is None:
            try:
                readback=inspect_gpx(expected)
                mark("saf_save_gpx_readback",readback)
            except ET.ParseError as err:
                last_error={"type":"ParseError","code":err.code,"position":list(err.position)}
            except (AssertionError,subprocess.SubprocessError,OSError,ValueError,KeyError) as err:
                last_error={"type":type(err).__name__}  # No raw file contents or coordinates.
        elif generated and generated != {expected}:
            mark("unexpected_downloads_gpx_count",len(generated))
        try:
            state=smoke.hierarchy()
            node_packages={n.get("package") for n in state.iter("node")}
            labels=smoke.labels(state)
            last_package="documentsui" if node_packages & DOC else "app" if APP in node_packages else "other"
            returned=returned or last_package=="app"
            receipt=receipt or RECEIPT in labels
            for key, prefix in {
                "cancelled":"Экспорт отменён.",
                "write_failed":"Не удалось записать GPX.",
                "stale_selection":"Не удалось подтвердить выбранную версию трека.",
                "pending":"Завершение записи GPX…",
                "unconfirmed":"Состояние файла GPX неизвестно."
            }.items():
                if any(label.startswith(prefix) for label in labels):
                    failure_signs.add(key)
        except (subprocess.SubprocessError,ET.ParseError):
            last_package="hierarchy_unavailable"
        if readback is not None and receipt:
            break
        time.sleep(2)
    if file_track()!=digest:
        raise AssertionError("Source track changed during SAF save")
    offline()
    mark("offline_after")
    mark("saf_save_diagnostic",{"returned_to_app":returned,"last_surface":last_package,
                                "observed_ui_markers":sorted(failure_signs),
                                "positive_ui_receipt":receipt,"validated_gpx_bytes":readback is not None,
                                "readonly_gpx_parse_status":last_error})
    mark("not_run",["real GPS", "physical Android", "map tiles", "background recording", "RuStore"])
    if readback is None or not receipt:
        raise AssertionError("SAF save not accepted: requires both verified GPX bytes and positive app receipt")



if __name__=="__main__":
    try:
        run()
    except Exception as error:
        mark("stop_reason",str(error))
        raise
