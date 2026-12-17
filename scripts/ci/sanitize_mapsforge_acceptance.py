"""Allowlist fixture/phase/status fields only; never copy APK, XML, raw logs, or screenshots."""
import json
from pathlib import Path
import re
import subprocess
import xml.etree.ElementTree as ET

raw=Path("emulator-evidence")
safe=Path("sanitized-evidence/summary.json")
pin="90edb74c8285899f17e0f80db5a71403634f8c5964e07f70fad1ceaed2467717"
result={"product_source":"576114e1cc29871ba5ebd41b5cb2b9b1f11c7bff"}
head=raw/"commit.txt"
if head.is_file():
    sha=head.read_text().strip()
    if re.fullmatch(r"[0-9a-f]{40}",sha):
        result["harness"]=sha
for filename,value_map in {
    "interactive-preflight.json":{"result": {"READY","BLOCKED_SYSTEM_LAUNCHER_ANR","BLOCKED_FOREGROUND_TIMEOUT"},
                                  "phase": {"guest-choice","guest-home"}},
    "mapsforge-android-offline-result.json":{"outcome":{"PASS"}},
}.items():
    path=raw/filename
    if not path.is_file():
        continue
    data=json.loads(path.read_text())
    row={key:data[key] for key,values in value_map.items()
         if type(data.get(key)) is str and data[key] in values}
    for k in ("public_host_fixture_request_started","source_fixture_unchanged","location_permission_granted",
              "functional_zoom_confirmed_in_local_viewport","same_active_map_and_viewport_after_cold_restart"):
        if type(data.get(k)) is bool:
            row[k]=data[k]
    network=data.get("offline",{})
    if isinstance(network,dict):
        state={"airplane_mode_on":"1","wifi_on":"0","mobile_data":"0","active_default_network":"none"}
        row["verified_offline_checkpoints"]=[k for k in (
            "before_app","confirmed_guest_home","after_host_download","after_local_fixture_copy","before_cold_restart","after_cold_restart"
        ) if network.get(k)==state]
    result[filename]=row
stage=raw/"post-fix-stage-journal.jsonl"
result["completed_or_observed_stages"]=[]
if stage.is_file():
    allowed={"renderer_activation_confirmation","active_card_and_exact_map_file","first_viewport_observed",
             "same_process_repeated_draw_and_zoom","cold_restart_same_map_and_viewport"}
    for line in stage.read_text().splitlines():
        data=json.loads(line)
        if data.get("stage") not in allowed:
            continue
        row={"stage":data["stage"]}
        if data.get("active_map_sha256")==pin:
            row["exact_map_pin"]=True
        for k in ("zoom","zoom_before","zoom_after"):
            if type(data.get(k)) is int and 0<=data[k]<=22:
                row[k]=data[k]
        for k in ("visible_metric_scale","restarted_process"):
            if data.get(k) is True:
                row[k]=True
        result["completed_or_observed_stages"].append(row)
result["verified_visible_labels"]={}
for filename in ("06-official-map-v5","07-visible-osm-attribution","08-verified-map-test-block","10-activated-map-card",
                 "11-first-visible-map-frame","12-second-visible-map-frame-after-zoom","13-settled-visible-map-frame",
                 "14-offline-source-attribution","15-cold-relaunch-local-map","16-cold-relaunch-offline-source-attribution"):
    path=raw/(filename+".xml")
    if not path.is_file():
        continue
    allowed={n.get("text","") for n in ET.fromstring(path.read_bytes()).iter("node")
             if n.get("package")=="ru.dikora.app"}
    proofs={
        "mapsforge_v5": "Формат: Mapsforge binary v5 (поддерживается движком)" in allowed,
        "test_block_read": "Mapsforge v5: прочитан заголовок и доступен тестовый блок карты." in allowed,
        "active_local_card": any("блоки данных проверены · АКТИВНА" in v for v in allowed),
        "osm_credit": any(v.startswith(("Источник/атрибуция: Map data (c) OpenStreetMap",
                                         "Источник: Офлайн · Map data (c) OpenStreetMap")) for v in allowed),
        "metric_scale_labels": sorted(v for v in allowed if re.fullmatch(r"[1-9]\d* (?:м|км)",v)),
    }
    result["verified_visible_labels"][filename]={k:v for k,v in proofs.items() if v}
try:
    crash=subprocess.run(["adb","logcat","-b","crash","-d","-v","raw"],capture_output=True,text=True,timeout=20)
    if crash.returncode==0:
        app_crash=bool(re.search(r"(?m)^\s*Process: ru\.dikora\.app, PID: \d+\s*$",crash.stdout))
        result["app_fatal_seen_in_crash_buffer"]=app_crash
        result["prior_draw_signature_seen"]=app_crash and "AndroidBitmap.getWidth" in crash.stdout and "MapScaleBar.draw" in crash.stdout
except (OSError,subprocess.TimeoutExpired):
    pass
safe.write_text(json.dumps(result,indent=2),encoding="utf-8")
