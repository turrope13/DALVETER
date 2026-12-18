"""Read-only evidence around the actual app; writes occur only through guest/SAF UI."""
import hashlib
from concurrent.futures import ThreadPoolExecutor
import json
import re
import struct
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
import zlib
from pathlib import Path
import emulator_smoke as ui

APK_PACKAGE = ui.PACKAGE
FIXTURE = "DALVETER_SYNTHETIC_068.map"
OUT = Path("product-map-evidence")
OUT.mkdir(exist_ok=True)
results = {}
stage = "start"

def record(k, v):
    results[k] = v
    (OUT / "checks.json").write_text(json.dumps(results, indent=2, ensure_ascii=False))
    print(k, v, flush=True)

def offline_sample():
    settings = {key: ui.adb("shell", "settings", "get", "global", key).decode().strip()
                for key in ("airplane_mode_on", "wifi_on", "mobile_data")}
    state = ui.adb("shell", "dumpsys", "connectivity").decode("utf-8", "replace")
    defaults = re.findall(r"^[ \t]*Active default network:[ \t]*([^\r\n]*?)[ \t]*\r?$", state, re.MULTILINE)
    settings["unique_no_active_default_network"] = [s.strip() for s in defaults] == ["none"]
    return settings

def offline():
    deadline = time.monotonic() + 40
    consecutive = []
    observed = None
    while time.monotonic() < deadline:
        observed = offline_sample()
        okay = (observed["airplane_mode_on"] == "1" and observed["wifi_on"] == "0"
                and observed["unique_no_active_default_network"])
        consecutive = consecutive + [observed] if okay else []
        if len(consecutive) == 2:
            return consecutive
        time.sleep(2)
    record("last_offline_sample", observed)
    raise AssertionError("Effective offline state could not be verified twice")

def enforce_offline():
    ui.adb("shell", "cmd", "connectivity", "airplane-mode", "enable")
    ui.adb("shell", "svc", "wifi", "disable")
    ui.adb("shell", "svc", "data", "disable")
    record("offline_before_install", offline())

DOCS_PACKAGES = {"com.android.documentsui", "com.google.android.documentsui"}

def focused(expected):
    window = ui.adb("shell", "dumpsys", "window").decode("utf-8", "replace")
    packages = {m.group(1) for line in window.splitlines() if "mCurrentFocus" in line
                for m in re.finditer(r"([a-zA-Z0-9._]{1,120})/[a-zA-Z0-9._$]{1,150}", line)}
    if len(packages) != 1 or not packages <= expected:
        raise AssertionError("Wrong or ambiguous foreground window")
    return next(iter(packages))

def app_tap(label, required=None):
    root = ui.wait_for(lambda tree: (required is None or required(tree)) and ui.point(tree, label) is not None,
                       25, "product clickable node in expected window")
    coords = ui.point(root, label)
    assert coords is not None
    focused({APK_PACKAGE})
    ui.adb("shell", "input", "tap", *map(str, coords))

def scroll_catalog():
    root = ui.wait_for(lambda tree: "Локальный каталог карт" in ui.labels(tree),
                       15, "own catalog window before scroll")
    candidates = set()
    for node in root.iter("node"):
        if node.get("package") != APK_PACKAGE or node.get("scrollable") != "true":
            continue
        m = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
        if m:
            x,y,X,Y = map(int,m.groups())
            if 0 <= x < X <= 720 and 0 <= y < Y <= 1280 and Y-y >= 100:
                candidates.add((x,y,X,Y))
    assert len(candidates) == 1, "Catalog scrollable viewport missing or ambiguous; no gesture"
    x,y,X,Y = candidates.pop()
    mid=(x+X)//2
    focused({APK_PACKAGE})
    ui.adb("shell", "input", "swipe", str(mid), str(y+3*(Y-y)//4), str(mid), str(y+(Y-y)//3), "420")

def tap_picker(label):
    def locate(root):
        candidates = set()
        parents = {child:parent for parent in root.iter() for child in parent}
        for node in root.iter("node"):
            if not node.get("package", "") in DOCS_PACKAGES:
                continue
            if label not in (node.get("text"),node.get("content-desc")):
                continue
            while node is not None and node.get("package","") in DOCS_PACKAGES:
                if node.get("clickable") == node.get("enabled") == "true":
                    m = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds",""))
                    if m:
                        x,y,X,Y = map(int,m.groups())
                        if X>x and Y>y: candidates.add(((x+X)//2,(y+Y)//2))
                    break
                node = parents.get(node)
        assert len(candidates) <= 1, "Ambiguous DocumentsUI target"
        return next(iter(candidates),None)
    t = ui.wait_for(lambda root: locate(root) is not None, 25, "DocumentsUI target")
    focused(DOCS_PACKAGES)
    ui.adb("shell","input","tap",*map(str,locate(t)))

def dismiss_intro():
    ui.launch()
    guest = "Продолжить как гость"
    ui.wait_for(lambda root: guest in ui.labels(root), 70, "clean guest welcome")
    app_tap(guest)
    ui.wait_for(ui.home, 45, "guest home")
    app_tap("Карта")
    ui.wait_for(lambda root: "Карты и офлайн" in ui.labels(root), 45, "product map")

def assert_catalog_active(expected):
    raw = ui.adb("exec-out", "run-as", APK_PACKAGE, "cat", "files/offline-map-catalog/catalog.properties")
    catalog = dict(line.split("=",1) for line in raw.decode("iso-8859-1").splitlines()
                   if "=" in line and not line.startswith(("#","!")))
    mid = catalog["activeMapId"]
    assert re.fullmatch(r"[a-f0-9-]{36}",mid)
    assert catalog["count"] == "1" and catalog["entry.0.id"] == mid
    assert catalog["entry.0.sha256"] == expected
    assert catalog["entry.0.state"] in ("RENDERER_OPENED","RENDER_VERIFIED")
    stored = ui.adb("exec-out","run-as",APK_PACKAGE,"cat",f"files/offline-map-catalog/{mid}.map")
    assert hashlib.sha256(stored).hexdigest() == expected
    return mid

EXPECTED_CATALOG = "Локальный каталог карт"
ACTIVATE_TITLE = "Переключить офлайн-карту?"
REMOVE_SELECTION = "Снять выбор офлайн-карты (без удаления)"

def catalog_summary(root):
    labels = ui.labels(root)
    return {
        "catalog": EXPECTED_CATALOG in labels,
        "fixture": FIXTURE in labels,
        "header_v5": any("Формат: Mapsforge binary v5" in v for v in labels),
        "choose_enabled": ui.point(root, "Выбрать") is not None,
        "activation_dialog": ACTIVATE_TITLE in labels,
        "confirm_enabled": ui.point(root, "Переключить") is not None,
        "deselect_visible": REMOVE_SELECTION in labels,
        "active_card_visible": "Используется" in labels or any(" · АКТИВНА" in v for v in labels),
    }

def pending_activation(root):
    labels = ui.labels(root)
    return ACTIVATE_TITLE in labels and any(FIXTURE in v and "Будет активирован файл" in v for v in labels)

def observe_active_catalog():
    samples = []
    deadline = time.monotonic() + 38
    attempts = 0
    while time.monotonic() < deadline:
        focused({APK_PACKAGE})
        root = ui.hierarchy()
        sample = catalog_summary(root)
        if not samples or sample != samples[-1]:
            samples.append(sample)
        if sample["catalog"] and not sample["activation_dialog"]:
            if sample["active_card_visible"]:
                record("active_catalog_samples", samples)
                return True
            if sample["deselect_visible"] and attempts < 3:
                # The catalog has already responded; reveal its card only inside its own live viewport.
                try:
                    scroll_catalog()
                except AssertionError:
                    record("active_catalog_samples", samples)
                    return False
                attempts += 1
        time.sleep(2)
    record("active_catalog_samples", samples)
    return False

def observe_active_identity(expected):
    deadline = time.monotonic() + 38
    while time.monotonic() < deadline:
        try:
            return assert_catalog_active(expected)
        except (AssertionError, KeyError, subprocess.SubprocessError, ValueError):
            time.sleep(2)
    return None

def await_camera(mid,zoom):
    deadline = time.monotonic()+35
    while time.monotonic() < deadline:
        try:
            root = ET.fromstring(ui.adb("exec-out","run-as",APK_PACKAGE,"cat",
                           "shared_prefs/dikora_map_viewport_v1.xml"))
            # Never read or write a camera outside this one verified synthetic UUID.
            entries = {node.get("name"): node.get("value", node.text) for node in root}
            for k,val in entries.items():
                if not k.startswith("viewport.") or not k.endswith(".zoom") or mid not in k or int(val) != zoom: continue
                pre=k[:-4]
                lat,lon=float(entries[pre+"lat"]),float(entries[pre+"lon"])
                assert abs(lat) < .012 and abs(lon+145)<.012, "Camera is outside synthetic fixture"
                return (lat,lon,zoom)
        except (ET.ParseError, subprocess.SubprocessError, TypeError, KeyError, ValueError):
            pass
        time.sleep(2)
    raise AssertionError("Expected persisted synthetic camera zoom missing")

def png_pixels(data):
    assert data.startswith(ui.PNG) and len(data) < 14_000_000
    width=height=channels=0
    payload=[]
    i=8
    while i+12<=len(data):
        n,typ=struct.unpack_from(">I4s",data,i)
        chunk=data[i+8:i+8+n]
        if typ==b"IHDR":
            width,height,depth,color,_,_,interlace=struct.unpack(">IIBBBBB",chunk)
            assert (width,height)==(720,1280) and depth==8 and color in (2,6) and interlace==0
            channels=3 if color==2 else 4
        if typ==b"IDAT": payload.append(chunk)
        if typ==b"IEND": break
        i+=12+n
    assert channels
    row_size=width*channels
    inflated=zlib.decompress(b"".join(payload))
    assert len(inflated)==height*(row_size+1)
    prior=bytearray(row_size)
    crop=(int(width*.13),int(width*.87),int(height*.26),int(height*.71))
    masks={"road":[],"water":[]}
    def paeth(a,b,c):
        p=a+b-c
        vals=(abs(p-a),abs(p-b),abs(p-c))
        return (a,b,c)[vals.index(min(vals))]
    for y in range(height):
        offset=y*(row_size+1)
        mode=inflated[offset]
        row=bytearray(inflated[offset+1:offset+1+row_size])
        assert mode<=4
        if mode:
            for j in range(row_size):
                a=row[j-channels] if j>=channels else 0
                b=prior[j]
                c=prior[j-channels] if j>=channels else 0
                pred=(a,b,(a+b)//2,paeth(a,b,c) if mode==4 else 0)[mode-1]
                row[j]=(row[j]+pred)&255
        prior=row
        if not crop[2] <= y < crop[3]: continue
        for x in range(crop[0],crop[1]):
            r,g,b=row[x*channels:x*channels+3]
            if abs(r-179)<=9 and abs(g-221)<=9 and b>=247: masks["water"].append((x,y))
            if r>=245 and ((g>=245 and b<=20) or (g<=20 and b<=20)): masks["road"].append((x,y))
    def summarize(points):
        if not points: return {"n":0,"x":0,"width":0}
        xs=[u for u,_ in points]
        return {"n":len(xs),"x":round(sum(xs)/len(xs),2),"width":max(xs)-min(xs)+1}
    return {k:summarize(points) for k,points in masks.items()}

def has_geometry(stats):
    r,w=stats["road"],stats["water"]
    return r["n"]>=25 and w["n"]>=250 and r["width"]>=10 and w["width"]>=20 and w["x"]-r["x"]>=40

def get_frame(name, expect):
    deadline=time.monotonic()+40
    while time.monotonic()<deadline:
        focused({APK_PACKAGE})
        data=ui.adb("exec-out","screencap","-p")
        stats=png_pixels(data)
        if has_geometry(stats)==expect:
            (OUT/(name+".png")).write_bytes(data)
            record(name,stats)
            return stats
        time.sleep(2)
    raise AssertionError("Expected raster color/geometry controls not met")

def main(expected):
    global stage
    assert re.fullmatch(r"[a-f0-9]{64}",expected)
    record("offline_before_app",offline())
    stage="clean-app"
    dismiss_intro()
    ui.wait_for(lambda root:any("Сначала импортируйте, проверьте и активируйте" in v for v in ui.labels(root)),35,"unselected basemap viewport")
    get_frame("00-without-map",False)
    stage="saf"
    app_tap("Карты и офлайн")
    ui.wait_for(lambda root:"Локальный каталог карт" in ui.labels(root),30)
    app_tap("Импорт .map")
    # Use the system DocumentsUI only. Fail closed if its expected roots are absent.
    tap_picker("Show roots")
    tap_picker("Downloads")
    tap_picker(FIXTURE)
    stage="catalog-header"
    def preview(root):
        labels=ui.labels(root)
        return ("Локальный каталог карт" in labels and FIXTURE in labels
                and any("Формат: Mapsforge binary v5" in v for v in labels)
                and ui.point(root,"Выбрать") is not None)
    # Catalog text/card is vertically scrollable; allow two bounded scrolls before confirmation.
    for _ in range(3):
        try:
            ui.wait_for(preview,18,"parsed Mapsforge header and selectable card")
            break
        except AssertionError:
            scroll_catalog()
    else:
        raise AssertionError("Import/header confirmation not obtained; no activation")
    record("saf_header_v5",True)
    stage="select-verified-card"
    app_tap("Выбрать", required=preview)
    record("select_verified_card_tapped",True)
    stage="activation-dialog-visible"
    dialog=ui.wait_for(pending_activation,25,"own activation dialog naming exact synthetic fixture")
    focused({APK_PACKAGE})
    record("activation_dialog",catalog_summary(dialog))
    stage="confirm-activation"
    app_tap("Переключить", required=pending_activation)
    record("confirm_activation_tapped",True)
    stage="observe-active-ui-and-index"
    with ThreadPoolExecutor(max_workers=1) as pool:
        identity = pool.submit(observe_active_identity, expected)
        active_ui = observe_active_catalog()
        mid = identity.result()
    record("active_ui_confirmed",active_ui)
    record("active_identity_confirmed",bool(mid))
    if mid is not None:
        record("active_fixture",{"id":mid,"sha256":expected})
    assert active_ui and mid is not None, "Both active product card and identity are required"
    app_tap("Готово")

    stage="starting-offline-render"
    get_frame("01-before-restart",True)
    stage="visible-attribution-before"
    verify_attribution("02-source-before")
    stage="offline-before-restart"
    record("offline_before_restart",offline())
    previous_pid = app_pid()
    assert previous_pid is not None, "No unique old package PID"
    ui.adb("shell","am","force-stop",APK_PACKAGE)
    cutoff = time.monotonic() + 15
    while app_pid() is not None:
        assert time.monotonic() < cutoff, "Old package PID did not stop"
        time.sleep(1)
    record("old_process_stopped", {"pid":previous_pid})
    stage="cold-guest-home"
    ui.launch()
    ui.wait_for(ui.home,45)
    focused({APK_PACKAGE})
    new_pid=app_pid()
    assert new_pid is not None and new_pid != previous_pid, "No new package PID"
    record("cold_restart_pid", {"before":previous_pid,"after":new_pid})
    record("offline_after_cold_start",offline())
    app_tap("Карта")
    ui.wait_for(lambda root:"Карты и офлайн" in ui.labels(root),30)
    stage="same-map-after-restart"
    assert assert_catalog_active(expected)==mid, "Map ID changed on reload"
    record("same_map_after_restart",{"id":mid,"sha256":expected})
    get_frame("03-after-restart",True)
    stage="visible-attribution-after"
    verify_attribution("04-source-after")
    record("offline_after_app",offline())

def app_pid():
    observed=ui.adb("shell","pidof " + APK_PACKAGE + " || true").decode().split()
    if not observed:
        return None
    assert len(observed)==1 and observed[0].isdecimal(), "No unique app PID"
    return int(observed[0])

EXPECTED_SOURCE = "Источник: Офлайн · DALVETER synthetic fixture (no OSM or real-world data)"

def verify_attribution(name):
    app_tap("Слои карты")
    def visible(root):
        if "Доступные слои" not in ui.labels(root):
            return False
        candidates = set()
        for node in root.iter("node"):
            if node.get("package") != APK_PACKAGE or node.get("text") != EXPECTED_SOURCE:
                continue
            m=re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds",""))
            if m:
                x,y,X,Y=map(int,m.groups())
                if 0 <= x < X <= 720 and 0 <= y < Y <= 1280:
                    candidates.add((x,y,X,Y))
        return len(candidates)==1
    ui.wait_for(visible,25,"visible exact attribution text in product layer dialog")
    focused({APK_PACKAGE})
    data=ui.adb("exec-out","screencap","-p")
    assert data.startswith(ui.PNG)
    (OUT/(name+".png")).write_bytes(data)
    record(name,EXPECTED_SOURCE)
    app_tap("Готово", required=lambda root: "Доступные слои" in ui.labels(root))

if __name__=="__main__":
    try:
        if sys.argv[1] == "--enforce-offline":
            stage = "offline-gate"
            enforce_offline()
        else:
            main(sys.argv[1])
    except (AssertionError, KeyError, ValueError, OSError, subprocess.SubprocessError, ET.ParseError) as error:
        # Only the stage and exception class leave the runner, not dumps/labels/URI.
        record("failure",{"stage":stage,"type":type(error).__name__})
        sys.exit(1)
