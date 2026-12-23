#!/usr/bin/env python3
"""DALVETER pre-push checker (ACCELERATION ENGINE, level A).

Usage:
  precheck.py --staged              # files staged for the next commit
  precheck.py --last-commit         # files of HEAD
  precheck.py --range origin/main..HEAD
  precheck.py file1.kt file2.xml    # explicit files

Checks (fast, no network, no full compilation):
  1. git diff --check (whitespace/conflict markers) over the change set
  2. XML well-formedness (ElementTree)
  3. JSON well-formedness (json module)
  4. YAML well-formedness (PyYAML if available)
  5. Kotlin syntax pass via ktlint binary if present (syntax-level
     messages FAIL; style messages are reported as warnings only)
  6. Resource reference check: R.drawable.X / R.raw.X referenced from
     changed Kotlin files must exist under app/src/main/res
  7. Gradle property sanity (dalveterNativeAi must be true/false)

This is NOT a substitute for compilation or tests: it only catches the
class of trivial breakage that previously burned six CI runs.
Exit codes: 0 = pass (warnings allowed), 1 = failure, 2 = usage error.
"""
from __future__ import annotations

import argparse
import json
import os
import re
import shutil
import subprocess
import sys
import xml.etree.ElementTree as ET

REPO_ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
KTLINT_CANDIDATES = [
    os.path.expanduser("~/.cache/dalveter-lab/tools/ktlint"),
    shutil.which("ktlint") or "",
]

CONFLICT_MARKERS = re.compile(r"^(<{7}|={7}|>{7})( |$)")
DRAWABLE_REF = re.compile(r"\bR\.drawable\.([A-Za-z0-9_]+)")
RAW_REF = re.compile(r"\bR\.raw\.([A-Za-z0-9_]+)")
NATIVE_AI_FLAG = re.compile(r"dalveterNativeAi[\"']?\s*[:=]\s*[\"']?([A-Za-z0-9]+)")

# Pitfalls actually hit in this project — cheap pattern guards for classes of
# errors that only a full compile would otherwise catch (level A remains a
# supplement to compilation, never a replacement).
KNOWN_MISTAKES = [
    (
        re.compile(r"androidx\.compose\.ui\.platform\.CompositionLocalProvider"),
        "CompositionLocalProvider lives in androidx.compose.runtime, not .ui.platform",
    ),
]


def check_known_mistakes(files: list[str]) -> None:
    for f in files:
        if not f.endswith((".kt", ".kts")):
            continue
        path = os.path.join(REPO_ROOT, f)
        if not os.path.isfile(path):
            continue
        with open(path, encoding="utf-8", errors="replace") as fh:
            for i, line in enumerate(fh, 1):
                for pattern, hint in KNOWN_MISTAKES:
                    if pattern.search(line):
                        failures.append(f"{f}:{i}: known pitfall — {hint}")

failures: list[str] = []
warnings: list[str] = []


def run_git(*args: str) -> str:
    out = subprocess.run(
        ["git", *args], cwd=REPO_ROOT, capture_output=True, text=True, check=True
    )
    return out.stdout


def collect_files(args: argparse.Namespace) -> list[str]:
    if args.range:
        out = run_git("diff", "--name-only", "--diff-filter=d", args.range)
    elif args.staged:
        out = run_git("diff", "--cached", "--name-only", "--diff-filter=d")
    elif args.last_commit:
        out = run_git("show", "--name-only", "--format=", "HEAD")
    elif args.files:
        return args.files
    else:
        out = run_git("diff", "--name-only", "--diff-filter=d", "HEAD")
        out += run_git("diff", "--cached", "--name-only", "--diff-filter=d")
    return [l.strip() for l in out.splitlines() if l.strip()]


def check_whitespace(files: list[str]) -> None:
    args = ["diff", "--check"]
    if args_staged_flag:
        args.append("--cached")
    res = subprocess.run(["git", *args], cwd=REPO_ROOT, capture_output=True, text=True)
    for line in (res.stdout + res.stderr).splitlines():
        if line.strip():
            failures.append(f"git diff --check: {line.strip()}")
    for f in files:
        path = os.path.join(REPO_ROOT, f)
        if not os.path.isfile(path):
            continue
        try:
            with open(path, encoding="utf-8", errors="replace") as fh:
                for i, line in enumerate(fh, 1):
                    if CONFLICT_MARKERS.match(line):
                        failures.append(f"{f}:{i}: conflict marker")
        except OSError as exc:
            warnings.append(f"{f}: unreadable ({exc})")


def check_xml(files: list[str]) -> None:
    for f in files:
        if not f.endswith(".xml"):
            continue
        path = os.path.join(REPO_ROOT, f)
        if not os.path.isfile(path):
            continue
        try:
            ET.parse(path)
        except ET.ParseError as exc:
            failures.append(f"{f}: XML parse error: {exc}")


def check_json(files: list[str]) -> None:
    for f in files:
        if not f.endswith(".json"):
            continue
        path = os.path.join(REPO_ROOT, f)
        if not os.path.isfile(path):
            continue
        try:
            with open(path, encoding="utf-8") as fh:
                json.load(fh)
        except (json.JSONDecodeError, OSError) as exc:
            failures.append(f"{f}: JSON error: {exc}")


def check_yaml(files: list[str]) -> None:
    try:
        import yaml  # type: ignore
    except ImportError:
        warnings.append("PyYAML not available — YAML checks skipped")
        return
    for f in files:
        if not (f.endswith(".yml") or f.endswith(".yaml")):
            continue
        path = os.path.join(REPO_ROOT, f)
        if not os.path.isfile(path):
            continue
        try:
            with open(path, encoding="utf-8") as fh:
                list(yaml.safe_load_all(fh))
        except Exception as exc:  # noqa: BLE001 — report any YAML failure
            failures.append(f"{f}: YAML error: {exc}")


STYLE_TAG = re.compile(r"\((standard|android|experimental|ktlint)[:\w-]*\)")
KTLINT_NOISE = ("Summary error count", "can be autocorrected", "WARN com.pinterest", "rule:")


def check_kotlin_syntax(files: list[str]) -> None:
    kt_files = [
        f for f in files if f.endswith((".kt", ".kts")) and os.path.isfile(os.path.join(REPO_ROOT, f))
    ]
    if not kt_files:
        return
    ktlint = next((c for c in KTLINT_CANDIDATES if c and os.path.isfile(c)), None)
    if not ktlint:
        warnings.append("ktlint not found — Kotlin syntax check skipped")
        return
    res = subprocess.run(
        [ktlint, "--relative", "--reporter=plain", *kt_files],
        cwd=REPO_ROOT, capture_output=True, text=True,
    )
    output = (res.stdout + res.stderr).strip()
    if not output:
        return
    style_count = 0
    syntax_hits: list[str] = []
    located = re.compile(r"^.+:\d+:\d+: .+")
    summary_line = re.compile(r"^[\w-]+:[\w-]+: \d+$")
    # Group output into blocks: each finding starts at a "file:line:col:" line and
    # may span continuation lines (the rule tag often lands at the very end of a
    # multi-line message quoting source code).
    blocks: list[list[str]] = []
    for line in output.splitlines():
        stripped = line.strip()
        if not stripped or any(n in stripped for n in KTLINT_NOISE) or summary_line.match(stripped):
            continue
        if located.match(stripped):
            blocks.append([stripped])
        elif blocks:
            blocks[-1].append(stripped)
    for block in blocks:
        if any(STYLE_TAG.search(l) for l in block):
            style_count += 1
        else:
            syntax_hits.append(block[0])
    for hit in syntax_hits[:20]:
        failures.append(f"kotlin syntax: {hit}")
    if len(syntax_hits) > 20:
        failures.append(f"kotlin syntax: … {len(syntax_hits) - 20} more parser errors")
    if style_count:
        warnings.append(
            f"ktlint style findings: {style_count} (project is not ktlint-formatted — not blocking; "
            f"first: {next((l for l in output.splitlines() if STYLE_TAG.search(l)), '')[:120]})"
        )


def check_resource_refs(files: list[str]) -> None:
    res_root = os.path.join(REPO_ROOT, "app", "src", "main", "res")
    if not os.path.isdir(res_root):
        warnings.append("app/src/main/res not found — resource check skipped")
        return
    existing_drawables = set()
    existing_raw = set()
    for entry in os.listdir(res_root):
        sub = os.path.join(res_root, entry)
        if not os.path.isdir(sub):
            continue
        if entry.startswith("drawable") or entry.startswith("mipmap"):
            for name in os.listdir(sub):
                existing_drawables.add(os.path.splitext(name)[0])
        elif entry == "raw":
            for name in os.listdir(sub):
                existing_raw.add(os.path.splitext(name)[0])
    for f in files:
        if not f.endswith((".kt", ".kts")):
            continue
        path = os.path.join(REPO_ROOT, f)
        if not os.path.isfile(path):
            continue
        with open(path, encoding="utf-8", errors="replace") as fh:
            text = fh.read()
        for name in DRAWABLE_REF.findall(text):
            if name not in existing_drawables:
                failures.append(f"{f}: R.drawable.{name} not found in res/")
        for name in RAW_REF.findall(text):
            if name not in existing_raw:
                failures.append(f"{f}: R.raw.{name} not found in res/raw/")


def check_gradle_flags(files: list[str]) -> None:
    for f in files:
        if not f.endswith((".kts", ".gradle", ".yml", ".yaml", ".properties")):
            continue
        path = os.path.join(REPO_ROOT, f)
        if not os.path.isfile(path):
            continue
        with open(path, encoding="utf-8", errors="replace") as fh:
            for i, line in enumerate(fh, 1):
                for match in NATIVE_AI_FLAG.finditer(line):
                    if match.group(1) not in ("true", "false"):
                        failures.append(
                            f"{f}:{i}: dalveterNativeAi must be true/false, got {match.group(1)!r}"
                        )


args_staged_flag = False


def main() -> int:
    global args_staged_flag
    parser = argparse.ArgumentParser(description="DALVETER pre-push checker")
    parser.add_argument("--staged", action="store_true")
    parser.add_argument("--last-commit", action="store_true")
    parser.add_argument("--range", default=None)
    parser.add_argument("files", nargs="*")
    ns = parser.parse_args()
    args_staged_flag = bool(ns.staged)

    files = collect_files(ns)
    if not files:
        print("precheck: no changed files — nothing to do")
        return 0
    print(f"precheck: {len(files)} changed file(s)")
    for f in files:
        print(f"  - {f}")

    check_whitespace(files)
    check_xml(files)
    check_json(files)
    check_yaml(files)
    check_kotlin_syntax(files)
    check_resource_refs(files)
    check_gradle_flags(files)
    check_known_mistakes(files)

    for w in warnings:
        print(f"WARN  {w}")
    if failures:
        print(f"\nprecheck: FAIL ({len(failures)} problem(s))")
        for f in failures:
            print(f"  x {f}")
        return 1
    print("\nprecheck: PASS (syntax-level checks only — compilation/tests still required)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
