#!/usr/bin/env bash
# Offline developer gate; does not compile Android UI or build an APK.
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
cd "$root"
export PYTHONDONTWRITEBYTECODE=1
python3 scripts/knowledge/check_licenses.py
python3 -m unittest discover -s scripts/knowledge -p 'test_*.py'
python3 scripts/knowledge/audit_catalog.py
bash scripts/ci/test-native-verification.sh
bash scripts/ci/test-cache-robolectric-sdks.sh
bash scripts/local/check-jvm.sh
bash scripts/local/check-map-field.sh
bash scripts/local/check-navigation.sh
bash scripts/local/check-trip-map.sh
bash scripts/local/check-gear-review.sh
bash scripts/local/check-gear-group.sh
bash scripts/local/check-gear-packing-progress.sh
bash scripts/local/check-gear-care.sh
bash scripts/local/check-planner-resources.sh
bash scripts/local/check-trip-history.sh
bash scripts/local/check-journal-calendar.sh
bash scripts/local/check-journal-activity-comparison.sh
bash scripts/local/check-knowledge-typo-distance.sh
bash scripts/local/check-knowledge-discovery.sh
bash scripts/local/check-knowledge-overview.sh
python3 scripts/local/test_journal_sqlite_audit.py
python3 scripts/local/test_journal_write_guards.py
bash scripts/local/check-weather-cache.sh
bash scripts/local/check-backup-safety.sh
bash scripts/local/check-verified-backup-export.sh
bash scripts/local/check-restore-admission.sh
bash scripts/local/check-legacy-trip-document.sh
bash scripts/local/check-confirmed-preference-write.sh
bash scripts/local/check-map-viewport-record.sh
bash scripts/local/check-safety-reminder-reconciler.sh
bash scripts/local/check-safety-backup-checklist.sh
PYTHONDONTWRITEBYTECODE=1 python3 scripts/local/test_restore_checkpoint.py
bash scripts/local/check-privacy-search.sh
bash scripts/local/check-performance-report.sh

bash scripts/local/check-ai-evidence.sh
bash scripts/local/check-unified-places.sh

bash scripts/local/check-route-area.sh

bash scripts/local/check-route-tile-estimate.sh

python3 scripts/local/check-integrated-vectors.py

python3 scripts/local/test_inspect_mbtiles.py
bash scripts/local/check-astronomy.sh

bash scripts/local/check-unified-004.sh

bash scripts/local/check-met-forecast.sh

bash scripts/local/check-map-verification-gate.sh

bash scripts/local/check-map-removal.sh

bash scripts/local/check-unified-008.sh

bash scripts/local/check-unified-009.sh

bash scripts/local/check-unified-010.sh

bash scripts/local/check-unified-011.sh

bash scripts/local/check-unified-012.sh

bash scripts/local/check-unified-013.sh

# Integrated local modules, no device or APK claims.
bash scripts/local/check-integrated-engines.sh
bash scripts/local/check-integrated-model-header.sh
bash scripts/local/check-connect.sh
(cd scripts/qa && python3 -m unittest discover -s tests)
bash scripts/local/check-field-budget.sh
bash scripts/local/check-fuel-range.sh

bash scripts/local/check-cycle-023.sh

bash scripts/local/check-cycle-024.sh

bash scripts/local/check-cycle-025.sh

bash scripts/local/check-cycle-026.sh

bash scripts/local/check-cycle-027.sh

bash scripts/local/check-cycle-028.sh

bash scripts/local/check-cycle-029.sh

bash scripts/local/check-cycle-030.sh
bash scripts/local/check-cycle-031.sh

bash scripts/local/check-cycle-032.sh

bash scripts/local/check-cycle-033.sh

bash scripts/local/check-gear-repository-host.sh

bash scripts/local/check-cycle-034.sh

bash scripts/local/check-cycle-035.sh

bash scripts/local/check-weather-repository-host.sh
bash scripts/local/check-community-repository-host.sh

bash scripts/local/check-cycle-036.sh
bash scripts/local/check-workspace-store-host.sh

bash scripts/local/check-cycle-037.sh

bash scripts/local/check-cycle-038.sh


bash scripts/local/check-planner-repository-host.sh

bash scripts/local/check-journal-gear-repository-host.sh

bash scripts/local/check-cycle-041.sh

bash scripts/local/check-cycle-042.sh

bash scripts/local/check-cycle-043.sh

bash scripts/local/check-cycle-044.sh

bash scripts/local/check-cycle-045.sh

bash scripts/local/check-cycle-046.sh

bash scripts/local/check-cycle-047.sh
bash scripts/local/check-cycle-048.sh

bash scripts/local/check-cycle-056.sh

bash scripts/local/check-cycle-064.sh

bash scripts/local/check-cycle-068.sh

bash scripts/local/check-cycle-072.sh

python3 scripts/local/test_raster_sql.py
python3 scripts/local/test_final_offline_build.py
bash scripts/local/check-cycle-085.sh

# Bounded CONNECT profile and settings reads (host JVM).
bash scripts/local/check-cycle-088.sh

# Bounded export input failures (host JVM).
bash scripts/local/check-cycle-091.sh

# Bulk ZIP pushback and field-reader regression (host JVM).
bash scripts/local/check-cycle-092.sh

# Local search allocation and cancellation regression (host JVM).
bash scripts/local/check-cycle-093.sh

# Storage root alias and overlap regression (host JVM).
bash scripts/local/check-cycle-094.sh

# Journal integrity and adaptive navigation host regression.
bash scripts/local/check-cycle-095-096.sh

# Adaptive home and shared header policies.
bash scripts/local/check-cycle-097-098.sh

# Cross-module regression: field, gear, safety, AI gate and weather.
bash scripts/local/check-multimodule.sh

# Explicit approval, revocation and concurrent reads.
bash scripts/local/check-read-gate.sh

# Personal user track engine (host-only; no Android location access).
bash scripts/local/check-personal-track.sh
bash scripts/local/check-personal-track-gpx.sh

bash scripts/local/check-personal-track-store.sh
bash scripts/local/check-personal-track-session.sh

bash scripts/local/check-hunting-field.sh

bash scripts/local/check-hunting-sources.sh

bash scripts/local/check-field-device.sh

bash scripts/local/check-plus-code.sh

bash scripts/local/check-field-barometer.sh

bash scripts/local/check-track-gpx-preview.sh

bash scripts/local/check-armory-documents.sh

bash scripts/local/check-armory-backup.sh

bash scripts/local/check-armory-privacy.sh

bash scripts/local/check-armory-access.sh

bash scripts/local/check-armory-guide.sh
