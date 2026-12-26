#!/usr/bin/env python3
"""
DALVETER Pre-CI Guard & Lesson Enforcer v2 (Gemini Session 03 — 2026-12-25).
Encodes verified failure classes from FAILURE_REGISTRY_v2.md (ЭТАП003–ЭТАП018)
and Stage 2 V7 A11y/Visual/Token gates into a fast, zero-external-network pre-push check.

Rules:
  R1: No merge conflict markers (<<<<<<< / ======= / >>>>>>>) in repo files [Failure #22]
  R2: No [skip ci] literal in commit message (when --commit-msg is passed) [Lesson 28]
  R3: No orphaned @Composable annotations (e.g. @Composable on non-Composable helper) [CI #135-#136]
  R4: No duplicate Kotlin imports [CI #120 / #141]
  R5: No Compose a11y anti-patterns in app/src/main UI screens:
      - .clickable + RadioButton(onClick = null) / Checkbox(onCheckedChange = null)
      - plain .clickable without explicit semantic role
  R6: No shell pipe-masking (`if ... | tail`) or secret-leak (`set -x` + `github.token` in URL) in workflows/scripts [Failure #22, Lesson 29]
  R7: Advisory scan for buggy Compose overflow flags (`hasVisualOverflow` / `didOverflowWidth`) in UI tests [Lesson 27]
  R8: Optional Stage 2 V7 PNG manifest verification (when --png-dir is passed)
  R9: No hardcoded Color(0x...) in app/src/main/.../ui/screens/*.kt (use DikoraTokens / DikoraScrimTokens)
  R10: Advisory scan for oversized UI screen files (> 2000 lines, K2 compiler RAM risk)
"""

import argparse
import hashlib
import json
import re
import sys
import tempfile
from pathlib import Path


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def check_conflict_markers(root: Path) -> list:
    findings = []
    exts = {".kt", ".java", ".xml", ".yml", ".yaml", ".sh", ".py", ".kts", ".md", ".json", ".gradle"}
    marker_re = re.compile(r"^(<{7}\s|={7}$|>{7}\s)")
    for p in sorted(root.rglob("*")):
        if not p.is_file() or p.suffix not in exts:
            continue
        try:
            lines = p.read_text(encoding="utf-8", errors="ignore").splitlines()
        except OSError:
            continue
        for idx, line in enumerate(lines, 1):
            if marker_re.match(line):
                findings.append({"rule": "R1_CONFLICT_MARKER", "file": str(p.relative_to(root)), "line": idx})
                break
    return findings


def check_commit_msg(msg: str) -> list:
    if re.search(r"\[skip ci\]|\[ci skip\]", msg, re.IGNORECASE):
        return [{"rule": "R2_SKIP_CI_LITERAL", "detail": "Commit message contains [skip ci]/[ci skip] literal"}]
    return []


def check_kotlin_files(root: Path, max_ui_lines: int = 2000) -> tuple[list, list]:
    errors = []
    advisories = []
    for p in sorted(root.rglob("*.kt")):
        rel = str(p.relative_to(root))
        rel_norm = rel.replace("\\", "/")
        lines = p.read_text(encoding="utf-8", errors="ignore").splitlines()
        is_main_ui = "src/main/" in rel_norm and "/ui/" in rel_norm
        is_main_screen = "src/main/" in rel_norm and "/ui/screens/" in rel_norm
        is_test = "src/test/" in rel_norm or "src/androidTest/" in rel_norm

        # R4: Duplicate imports
        seen_imports = set()
        for idx, line in enumerate(lines, 1):
            m = re.match(r"^\s*import\s+([A-Za-z0-9_.*]+)\s*$", line)
            if m:
                imp = m.group(1)
                if imp in seen_imports:
                    errors.append({"rule": "R4_DUPLICATE_IMPORT", "file": rel, "line": idx, "import": imp})
                seen_imports.add(imp)

        # R3: Orphaned @Composable annotation
        for idx, line in enumerate(lines):
            if re.match(r"^\s*@Composable\s*$", line):
                for j in range(idx + 1, min(len(lines), idx + 8)):
                    nxt = lines[j].strip()
                    if not nxt or nxt.startswith("@") or nxt.startswith("//") or nxt.startswith("/*") or nxt.startswith("*"):
                        continue
                    if not re.match(r"^(private|internal|public|protected|override|inline|suspend|actual|expect|\s)*(fun|val|var|typealias)\b", nxt):
                        errors.append({
                            "rule": "R3_ORPHANED_COMPOSABLE",
                            "file": rel,
                            "line": idx + 1,
                            "next_line": nxt[:80],
                        })
                    break

        # R5: Compose A11y checks on main UI screens
        if is_main_ui:
            for idx, line in enumerate(lines):
                if ".clickable" in line and not line.lstrip().startswith("import "):
                    window = "\n".join(lines[idx : idx + 6])
                    if re.search(r"RadioButton\([^)]*onClick\s*=\s*null", window):
                        errors.append({"rule": "R5_CLICKABLE_RADIO_NULL", "file": rel, "line": idx + 1})
                    if re.search(r"Checkbox\([^)]*onCheckedChange\s*=\s*null", window):
                        errors.append({"rule": "R5_CLICKABLE_CHECKBOX_NULL", "file": rel, "line": idx + 1})
                    if "role =" not in window and "role=" not in window:
                        errors.append({"rule": "R5_CLICKABLE_MISSING_ROLE", "file": rel, "line": idx + 1, "snippet": line.strip()[:90]})

        # R9: No hardcoded Color(0x...) in main screen files
        if is_main_screen:
            for idx, line in enumerate(lines, 1):
                if re.search(r"Color\(0x[0-9A-Fa-f]+\)", line) and not line.strip().startswith("//"):
                    errors.append({"rule": "R9_HARDCODED_SCREEN_COLOR", "file": rel, "line": idx, "snippet": line.strip()[:90]})
            if len(lines) > max_ui_lines:
                advisories.append({"rule": "R10_OVERSIZED_UI_FILE", "file": rel, "lines": len(lines), "limit": max_ui_lines})

        # R7: Advisory for Compose overflow false positive in tests
        if is_test:
            for idx, line in enumerate(lines, 1):
                if re.search(r"\bassert\w*\([^\n]*(hasVisualOverflow|didOverflowWidth)", line) and not line.strip().startswith("//"):
                    advisories.append({"rule": "R7_COMPOSE_OVERFLOW_FLAG", "file": rel, "line": idx, "snippet": line.strip()[:90]})

    return errors, advisories


def check_workflows_and_scripts(root: Path) -> list:
    findings = []
    for p in sorted(root.rglob("*")):
        if not p.is_file() or p.suffix not in {".yml", ".yaml", ".sh"}:
            continue
        rel = str(p.relative_to(root))
        text = p.read_text(encoding="utf-8", errors="ignore")
        lines = text.splitlines()
        has_set_x = any(re.search(r"(^|\s)set\s+-[a-zA-Z]*x", l) for l in lines)
        for idx, line in enumerate(lines, 1):
            if re.search(r"\bif\b[^#\n]*\|\s*tail\b", line):
                findings.append({"rule": "R6_PIPE_MASKING_IF_TAIL", "file": rel, "line": idx, "snippet": line.strip()[:90]})
            if has_set_x and "github.token" in line and "https://" in line:
                findings.append({"rule": "R6_SECRET_TOKEN_URL_WITH_SET_X", "file": rel, "line": idx, "snippet": "github.token in URL with set -x"})
    return findings


def check_png_manifest(png_dir: Path, scope_json: Path) -> dict:
    with open(scope_json, "r", encoding="utf-8") as f:
        scope = json.load(f)
    manifest = scope.get("png_manifest", {})
    actual = {p.name: p for p in sorted(png_dir.glob("*.png"))}
    missing = sorted(set(manifest.keys()) - set(actual.keys()))
    extra = sorted(set(actual.keys()) - set(manifest.keys()))
    sha_mismatches = []
    for name, path in actual.items():
        meta = manifest.get(name)
        if isinstance(meta, dict) and meta.get("sha256"):
            got = sha256_file(path)
            if got != meta["sha256"]:
                sha_mismatches.append({"file": name, "expected": meta["sha256"], "actual": got})
    return {
        "expected": len(manifest),
        "actual": len(actual),
        "missing": missing,
        "extra": extra,
        "sha_mismatches": sha_mismatches,
        "passed": not missing and not extra and not sha_mismatches,
    }


def run_self_test() -> int:
    with tempfile.TemporaryDirectory() as td:
        tmp = Path(td)
        # 1. Conflict marker
        (tmp / "bad_conflict.kt").write_text("<<<<<<< HEAD\nval a = 1\n=======\nval a = 2\n>>>>>>> branch\n", encoding="utf-8")
        assert len(check_conflict_markers(tmp)) == 1, "R1 failed"

        # 2. Skip CI
        assert len(check_commit_msg("port donor [skip ci] tests")) == 1, "R2 failed"
        assert len(check_commit_msg("normal commit message")) == 0, "R2 false positive"

        # 3-5 & 9-10. Kotlin rules
        ui_dir = tmp / "app/src/main/java/ru/dikora/app/ui/screens"
        test_dir = tmp / "app/src/test/java/ru/dikora/app/ui"
        ui_dir.mkdir(parents=True)
        test_dir.mkdir(parents=True)
        (ui_dir / "BadScreen.kt").write_text(
            "import foo.Bar\nimport foo.Bar\n"
            "@Composable\nclass NotAFunction\n"
            "fun demo() {\n"
            "  val c = Color(0xFF112233)\n"
            "  Row(Modifier.clickable { x() }) {\n"
            "    RadioButton(selected = true, onClick = null)\n"
            "  }\n"
            "}\n" + ("// filler\n" * 2005),
            encoding="utf-8",
        )
        (test_dir / "BadTest.kt").write_text("assertFalse(layoutResult.didOverflowWidth)\n", encoding="utf-8")
        kt_errs, kt_adv = check_kotlin_files(tmp)
        rules_hit = {e["rule"] for e in kt_errs}
        adv_hit = {a["rule"] for a in kt_adv}
        assert "R4_DUPLICATE_IMPORT" in rules_hit, f"R4 missed: {rules_hit}"
        assert "R3_ORPHANED_COMPOSABLE" in rules_hit, f"R3 missed: {rules_hit}"
        assert "R5_CLICKABLE_RADIO_NULL" in rules_hit, f"R5 radio missed: {rules_hit}"
        assert "R5_CLICKABLE_MISSING_ROLE" in rules_hit, f"R5 role missed: {rules_hit}"
        assert "R9_HARDCODED_SCREEN_COLOR" in rules_hit, f"R9 color missed: {rules_hit}"
        assert "R7_COMPOSE_OVERFLOW_FLAG" in adv_hit, f"R7 missed: {adv_hit}"
        assert "R10_OVERSIZED_UI_FILE" in adv_hit, f"R10 missed: {adv_hit}"

        # 6. Workflow rules
        wf_dir = tmp / ".github/workflows"
        wf_dir.mkdir(parents=True)
        (wf_dir / "bad.yml").write_text(
            "set -x\ngit push https://${{ github.token }}@github.com/a/b\nif git apply x.patch | tail -n 5; then echo ok; fi\n",
            encoding="utf-8",
        )
        wf_errs = check_workflows_and_scripts(tmp)
        wf_rules = {e["rule"] for e in wf_errs}
        assert "R6_PIPE_MASKING_IF_TAIL" in wf_rules, f"R6 pipe missed: {wf_rules}"
        assert "R6_SECRET_TOKEN_URL_WITH_SET_X" in wf_rules, f"R6 token missed: {wf_rules}"

    print("SELF_TEST_PASSED: 9/9 rule families verified with synthetic regressions.")
    return 0


def main() -> int:
    ap = argparse.ArgumentParser(description="DALVETER Pre-CI Guard & Lesson Enforcer v2")
    ap.add_argument("--root", type=Path, default=Path("."), help="Repository or delta root directory")
    ap.add_argument("--commit-msg", type=str, default="", help="Optional commit message to check for [skip ci]")
    ap.add_argument("--png-dir", type=Path, default=None, help="Optional directory containing 147 verified PNGs")
    ap.add_argument("--scope-json", type=Path, default=None, help="Optional STAGE2_SCOPE_BOUND_V7.json path")
    ap.add_argument("--max-ui-lines", type=int, default=2000, help="Advisory threshold for UI screen file line count")
    ap.add_argument("--self-test", action="store_true", help="Run built-in regression self-tests and exit")
    args = ap.parse_args()

    if args.self_test:
        return run_self_test()

    errors = []
    errors.extend(check_conflict_markers(args.root))
    if args.commit_msg:
        errors.extend(check_commit_msg(args.commit_msg))
    kt_errors, advisories = check_kotlin_files(args.root, max_ui_lines=args.max_ui_lines)
    errors.extend(kt_errors)
    errors.extend(check_workflows_and_scripts(args.root))

    png_report = None
    if args.png_dir and args.scope_json:
        png_report = check_png_manifest(args.png_dir, args.scope_json)
        if not png_report["passed"]:
            errors.append({"rule": "R8_PNG_MANIFEST_MISMATCH", "detail": png_report})

    result = {
        "root": str(args.root),
        "error_count": len(errors),
        "advisory_count": len(advisories),
        "errors": errors,
        "advisories": advisories,
        "png_manifest": png_report,
        "overall_passed": len(errors) == 0,
    }
    print(json.dumps(result, ensure_ascii=False, indent=2))
    return 0 if result["overall_passed"] else 1


if __name__ == "__main__":
    raise SystemExit(main())
