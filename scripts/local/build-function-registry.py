#!/usr/bin/env python3
"""Build an honest function registry from FEATURE_MATRIX plus source presence."""
from __future__ import annotations

import csv
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


def status_from_row(row: dict) -> str:
    android = row.get("android_status") or ""
    status = row.get("status") or ""
    if android == "NOT_CONFIRMED":
        if "Частично" in status:
            return "partially_works"
        if "Заблокировано" in status:
            return "not_working"
        return "requires_improvement"
    if android == "NOT_APPLICABLE":
        return "works"
    return "requires_improvement"


def main() -> None:
    matrix = json.loads((ROOT / "FEATURE_MATRIX.json").read_text(encoding="utf-8"))
    rows = []
    for feat in matrix["features"]:
        screen = feat.get("screen") or feat.get("implementation_or_screen") or ""
        impl = feat.get("implementation") or ""
        rows.append(
            {
                "id": feat.get("id"),
                "section": feat.get("section"),
                "function": feat.get("function"),
                "screen": screen,
                "implementation": impl,
                "android_status": feat.get("android_status"),
                "matrix_status": feat.get("status"),
                "registry_status": status_from_row(feat),
                "offline": feat.get("offline"),
            }
        )
    extra = [
        {
            "id": "SL-GPX-CANCEL",
            "section": "Маршруты",
            "function": "Отмена экспорта GPX без порчи трека",
            "screen": "TrackRecordingPanel",
            "implementation": "encodePersonalTrackGpx/exportReviewedPersonalTrackGpx",
            "android_status": "NOT_CONFIRMED",
            "matrix_status": "Host regressions present; device NOT_RUN",
            "registry_status": "partially_works",
            "offline": "локально",
        },
        {
            "id": "SL-WEATHER-NAME",
            "section": "Погода",
            "function": "Name-only diary attribution fail-closed vs GPS-only places",
            "screen": "WeatherScreen",
            "implementation": "WeatherDiaryQuery",
            "android_status": "NOT_CONFIRMED",
            "matrix_status": "Host scenarios present; device NOT_RUN",
            "registry_status": "partially_works",
            "offline": "локально",
        },
        {
            "id": "SL-SCOPED-CODEC",
            "section": "Резервирование",
            "function": "Isolated scoped restore metadata codec",
            "screen": "none (not public restore)",
            "implementation": "RestoreScopedOperationMetadataCodec",
            "android_status": "NOT_CONFIRMED",
            "matrix_status": "Isolated tests; not wired to admission",
            "registry_status": "partially_works",
            "offline": "локально",
        },
        {
            "id": "SL-LLAMA-BACKEND",
            "section": "Помощник",
            "function": "LlamaCppRuntime fail-closed backend init before generate",
            "screen": "AiAssistantScreen",
            "implementation": "LlamaCppRuntime.initializeBackend/LocalLlmProvider.checkReadiness",
            "android_status": "NOT_CONFIRMED",
            "matrix_status": "Host source contract; JNI device NOT_RUN",
            "registry_status": "requires_improvement",
            "offline": "локально",
        },
        {
            "id": "SL-CI-SUPERLAB-DEDUPE",
            "section": "Сборка",
            "function": "Super Lab Android CI: PR-only for arena/f693796a-dalveter",
            "screen": "none",
            "implementation": ".github/workflows/dalveter-super-lab-android.yml",
            "android_status": "NOT_APPLICABLE",
            "matrix_status": "Push trigger limited to arena/dalveter-super-lab-20261218",
            "registry_status": "works",
            "offline": "CI",
        },
    ]
    for key, section, label, screen, impl, result in [
        ("ROUTE-SEARCH", "Маршруты", "Поиск маршрута по названию без индексации координат",
         "RouteStudioDialog", "filterSavedRoutes", "JUnit 2/2; device NOT_RUN"),
        ("GPS-CONTINUATION", "Маршруты", "Отказ при повреждённом снимке возобновления трека",
         "TrackRecordingPanel", "PersonalTrackRecorder.seedPaused", "Host 19/19; device NOT_RUN"),
        ("RESTORE-IO-CANCEL", "Резервирование", "Отмена внутренней подготовки снимка восстановления",
         "none (not public restore)", "RestoreSnapshotStore", "Host backup-safety 87/87; public restore disabled"),
        ("JOURNAL-FISH-INPUT", "Дневник", "Проверка длинного ввода и малых ненулевых измерений",
         "JournalScreen", "parseJournalFishMeasurements", "JUnit 6/6 with host models; device NOT_RUN"),
    ]:
        extra.append({
            "id": f"DOT-{key}", "section": section, "function": label,
            "screen": screen, "implementation": impl, "android_status": "NOT_CONFIRMED",
            "matrix_status": result, "registry_status": "partially_works", "offline": "локально",
        })
    mentioned_stems = set()
    for r in rows + extra:
        screen = (r.get("screen") or "").split("/")[-1]
        if screen.endswith(".kt"):
            screen = screen[:-3]
        if screen:
            mentioned_stems.add(screen)
    screens_dir = ROOT / "app/src/main/java/ru/dikora/app/ui/screens"
    for path in sorted(screens_dir.glob("*.kt")):
        stem = path.stem
        if stem in mentioned_stems:
            continue
        extra.append(
            {
                "id": f"UI-{stem}",
                "section": "Интерфейс",
                "function": f"Экран/панель {stem} (инвентарь, без Android-подтверждения)",
                "screen": stem,
                "implementation": str(path.relative_to(ROOT)),
                "android_status": "NOT_CONFIRMED",
                "matrix_status": "Source present; device/UI NOT_RUN",
                "registry_status": "requires_improvement",
                "offline": "неизвестно",
            }
        )
    rows.extend(extra)
    out_json = ROOT / "research" / "FUNCTION_REGISTRY.json"
    out_tsv = ROOT / "research" / "FUNCTION_REGISTRY.tsv"
    payload = {
        "date": "2026-12-19",
        "head_note": "Android device/UI not confirmed. Host-only where listed.",
        "counts": {},
        "features": rows,
    }
    from collections import Counter

    payload["counts"] = dict(Counter(r["registry_status"] for r in rows))
    out_json.write_text(json.dumps(payload, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    with out_tsv.open("w", encoding="utf-8", newline="") as fh:
        w = csv.DictWriter(
            fh,
            fieldnames=[
                "id",
                "section",
                "function",
                "registry_status",
                "android_status",
                "screen",
                "implementation",
            ],
            delimiter="\t",
        )
        w.writeheader()
        for r in rows:
            w.writerow({k: r[k] for k in w.fieldnames})
    print(f"wrote {len(rows)} rows; counts={payload['counts']}")


if __name__ == "__main__":
    main()
