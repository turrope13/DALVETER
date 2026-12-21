# ТЗ‑25 — exact c71 host resource and manifest policy checks

Source c71a3b3de99e96f2ec9c251ac5a991e7ac23b606, tree 7967917ebdbdbd4e990e1729a296f6c952ddaed4, clean tracked state before and after. Executed locally, each with a 30s timeout and exit 0.

- `python3 -I -B scripts/local/check-starter-basemap.py`: 7 named geography probes PASS; input vector only, not Android rendering.
- `python3 -I -B scripts/local/check-integrated-vectors.py`: 82 committed resources PASS; pinned blob/checksum, XML and source references. Upstream archive NOT RUN.
- `python3 -I -B scripts/qa/backup_policy_audit.py app/src/main`: manifest and all 27 exclusions PASS; static source, not merged package or restore acceptance.

Do not sum counts with JVM, extrapolate to APK, or close the full specification item.
