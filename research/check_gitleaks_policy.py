#!/usr/bin/env python3
"""Exercise the exact-path preference exceptions with synthetic controls only."""
import json
import secrets
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

CONFIG = Path(__file__).resolve().with_name("gitleaks-reviewed.toml")
BASE = "app/src/main/java/ru/dikora/app/data"
FIXTURES = (
    ("gear/GearFavoriteStore.kt", "KEY_FAVORITE_IDS",
     "favorite_item_ids_v1"),
    ("journal/JournalFavoriteStore.kt", "KEY_FAVORITE_IDS",
     "favorite_outing_ids_v1"),
    ("planner/PlannerFavoriteStore.kt", "KEY_PLAN_IDS",
     "favorite_plan_ids_v1"),
)


def scan(binary, root, report):
    result = subprocess.run(
        [str(binary), "dir", ".", "--config", str(CONFIG), "--redact=100",
         "--no-banner", "--report-format", "json", "--report-path", str(report)],
        cwd=root, capture_output=True, text=True, timeout=60, check=False,
    )
    if not report.is_file():
        raise RuntimeError(f"Gitleaks did not produce a report (exit {result.returncode})")
    findings = json.loads(report.read_text(encoding="utf-8")) or []
    return result.returncode, {(row["RuleID"], row["File"]) for row in findings}


def main():
    binary = Path(sys.argv[1]).resolve(strict=True)
    with tempfile.TemporaryDirectory(prefix="dalveter-gitleaks-") as temporary:
        root = Path(temporary) / "fixture"
        report = root.parent / "report.json"
        for relative, name, value in FIXTURES:
            path = root / BASE / relative
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(f'const val {name} = "{value}"\n', encoding="utf-8")
        config_copy = root / "research" / CONFIG.name
        config_copy.parent.mkdir(parents=True)
        shutil.copyfile(CONFIG, config_copy)
        status, findings = scan(binary, root, report)
        if status != 0 or findings:
            raise RuntimeError(f"Reviewed non-secret constants or config triggered scan (exit {status}; locations {sorted(findings)})")
        print("PASS exact three reviewed constants and policy text")
        report.unlink()
        expected = set()
        for relative, name, _ in FIXTURES:
            path = root / BASE / relative
            path.write_text(f'const val {name} = "{secrets.token_hex(24)}"\n', encoding="utf-8")
            expected.add(("generic-api-key", f"{BASE}/{relative}"))
        relative, name, value = FIXTURES[0]
        unrelated = root / "other" / Path(relative).name
        unrelated.parent.mkdir()
        # A known literal is exempt only at its original exact path.
        unrelated.write_text(f'const val {name} = "{value}"\n', encoding="utf-8")
        expected.add(("generic-api-key", f"other/{unrelated.name}"))
        status, findings = scan(binary, root, report)
        if status != 1 or not expected.issubset(findings):
            raise RuntimeError(f"Leak positive control failed (exit {status}; missing locations {sorted(expected - findings)})")
        print("PASS changed credentials and unrelated path are not exempt")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
