#!/usr/bin/env python3
"""Run explicitly selected existing JVM checks without Android packaging."""
import argparse, json, subprocess
from pathlib import Path
GROUPS = {
  "backup": ["cycle-092", "backup-safety", "verified-backup-export"],
  "connect": ["connect"],
  "ai": ["integrated-model-header", "integrated-engines"],
  "repository": ["legacy-trip-document", "confirmed-preference-write", "community-repository-host", "restore-admission", "gear-repository-host", "planner-repository-host", "journal-gear-repository-host", "workspace-store-host", "cycle-034"],
  "weather-storage": ["weather-repository-host", "unified-008", "unified-011", "unified-012"],
  "maps": [
    "map-viewport-record",
    "map-field",
    "route-area",
    "route-tile-estimate",
    "map-verification-gate",
    "map-removal",
    "personal-track"
  ],
  "tracks": [
    "personal-track-gpx",
    "personal-track-store",
    "personal-track-session",
    "track-gpx-preview"
  ],
  "field": [
    "field-device",
    "field-barometer",
    "field-budget",
    "planner-resources",
    "fuel-range",
    "astronomy",
    "met-forecast"
  ],
  "data": [
    "safety-reminder-reconciler",
    "safety-backup-checklist",
    "gear-group",
    "gear-packing-progress",
    "journal-calendar",
    "journal-activity-comparison",
    "home-journal",
    "cycle-093",
    "performance-report",
    "knowledge-typo-distance",
    "knowledge-overview"
  ]
}
ROOT = Path(__file__).resolve().parents[1]
def main():
    p = argparse.ArgumentParser()
    p.add_argument("group", choices=GROUPS)
    args = p.parse_args()
    results = []
    for name in GROUPS[args.group]:
        try:
            proc = subprocess.run(["bash", f"scripts/local/check-{name}.sh"], cwd=ROOT, capture_output=True, text=True, errors="replace", timeout=240 if name in {"connect", "integrated-engines"} else 120)
            ok = proc.returncode == 0
            print(f"{'PASS' if ok else 'FAIL'} {name}", flush=True)
            if not ok:
                print((proc.stdout + proc.stderr)[-4000:], flush=True)
        except (OSError, subprocess.TimeoutExpired) as exc:
            ok = False
            print(f"FAIL {name}: {exc}", flush=True)
        results.append({"name":name,"status":"PASS" if ok else "FAIL"})
    print(json.dumps(results), flush=True)
    return int(any(r["status"] != "PASS" for r in results))
if __name__ == "__main__":
    raise SystemExit(main())
