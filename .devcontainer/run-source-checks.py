#!/usr/bin/env python3
"""Run DALVETER source-only checks. Logs stay local; no model calls or publishing."""
import argparse
from dataclasses import asdict, dataclass
import fcntl
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import signal
import subprocess
import sys
import tempfile
import time
import xml.etree.ElementTree as ET

PACKAGING = re.compile(
    r"^(?:.*:)(?:assemble\w*|install\w*|sign\w*Bundle|bundle(?:Debug|Release)(?:AndroidTest)?|"
    r"package(?:Debug|Release)(?:AndroidTest)?|package\w*(?:Apk|Bundle)\w*)(?:\s|$)",
    re.IGNORECASE | re.MULTILINE,
)
MISSING_INPUT = re.compile(
    r"No cached version .*offline mode|available for offline mode|SDK location not found|"
    r"SDK licenses have not been accepted|no offline database|local vuln(?:erabilit\w+)? database",
    re.IGNORECASE,
)


@dataclass
class Row:
    name: str
    status: str
    detail: str
    seconds: float = 0


def classify(code, output):
    if code == 0:
        return "PASS"
    return "BLOCKED" if MISSING_INPUT.search(output) else "FAIL"


def packaged(root):
    out = root / "app/build/outputs"
    return any(x.is_file() and x.suffix.lower() in (".apk", ".aab") for x in out.rglob("*"))


def contains_suite(root, regex, started):
    directory = root / "app/build/test-results/testDebugUnitTest"
    tests = 0
    for report in directory.glob("TEST-*.xml"):
        if not regex.search(report.name) or report.stat().st_mtime < started:
            continue
        try:
            tests += int(ET.parse(report).getroot().get("tests", "0"))
        except (ET.ParseError, ValueError):
            return 0
    return tests


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--root", type=Path, default=Path.cwd())
    p.add_argument("--profile", choices=["host", "android", "all"], default="host")
    p.add_argument("--scan-tree", action="store_true", help="scan the local checkout with offline rules")
    p.add_argument("--output", type=Path, help="new output directory, outside the checkout")
    a = p.parse_args()
    root = a.root.resolve()
    git = lambda *cmd: subprocess.check_output(["git", "-C", str(root), *cmd], text=True).strip()
    sha = git("rev-parse", "HEAD")
    if not (root / "app/build.gradle.kts").is_file() or not (root / "settings.gradle.kts").is_file():
        p.error("--root must be a DALVETER Gradle checkout")
    if a.output:
        out = a.output.resolve()
        if out.is_relative_to(root):
            p.error("keep reports outside the checkout")
        out.mkdir(mode=0o700)
    else:
        out = Path(tempfile.mkdtemp(prefix="dalveter-source-lab-"))
    lock = Path(tempfile.gettempdir()) / ("dalveter-source-" + hashlib.sha256(os.fsencode(root)).hexdigest() + ".lock")
    with lock.open("a") as held:
        try:
            fcntl.flock(held, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except BlockingIOError:
            finish(out, sha, [Row("workspace", "BLOCKED", "Another source lab run holds the lock")])
            return 2
        env = dict(os.environ, PYTHONDONTWRITEBYTECODE="1", TZ="UTC", SEMGREP_SEND_METRICS="off",
                   SEMGREP_ENABLE_VERSION_CHECK="0")
        rows = []

        def run(name, command, timeout=180):
            t = time.monotonic()
            log = out / (name + ".log")
            status, detail = "BLOCKED", "dependency missing"
            try:
                with log.open("w", encoding="utf-8") as f:
                    process = subprocess.Popen(command, cwd=root, env=env, stdout=f, stderr=subprocess.STDOUT,
                                               start_new_session=True)
                    try:
                        code = process.wait(timeout=timeout)
                    except subprocess.TimeoutExpired:
                        try:
                            os.killpg(process.pid, signal.SIGKILL)
                        except ProcessLookupError:
                            pass
                        process.wait()
                        raise
                status = classify(code, log.read_text(errors="replace"))
                detail = f"exit {code}; see {log.name}"
            except (FileNotFoundError, PermissionError) as e:
                detail = type(e).__name__
            except subprocess.TimeoutExpired:
                detail = f"timed out after {timeout}s"
            row = Row(name, status, detail, round(time.monotonic() - t, 2))
            rows.append(row)
            return row

        def notrun(name, why):
            rows.append(Row(name, "NOT_RUN", why))

        def enabled(profile):
            return a.profile in (profile, "all")

        py = sys.executable
        if enabled("host"):
            run("knowledge", [py, "-m", "unittest", "discover", "-s", "scripts/knowledge", "-p", "test_*.py"])
            for n, file in [("sqlite_integrity", "test_journal_sqlite_audit.py"),
                            ("sqlite_raster", "test_raster_sql.py"),
                            ("rollback_fixture", "test_restore_checkpoint.py")]:
                run(n, [py, "scripts/local/" + file])
            for n, script in [("source_license_registry", "audit_source_registry.py"),
                              ("upstream_provenance", "audit_upstream.py"),
                              ("dependency_and_license_inventory", "test_release_inventory.py")]:
                run(n, [py, "research/" + script])
            run("workflow_policy", [py, "-m", "unittest", "discover", "-s", "scripts/ci", "-p", "test_emulator_smoke.py"])
            if shutil.which("kotlinc"):
                run("navigation_regression", ["bash", "scripts/local/check-navigation.sh"])
                run("performance_diagnostics_fixture", ["bash", "scripts/local/check-performance-report.sh"])
            else:
                for n in ("navigation_regression", "performance_diagnostics_fixture"):
                    rows.append(Row(n, "BLOCKED", "Standalone kotlinc not installed; Android plugin Kotlin is separate"))
        else:
            notrun("host_checks", "Host profile not selected")

        android = ["android_graph", "android_junit_robolectric", "android_lint", "room_migration_jvm", "visual_jvm"]
        guard = root / "gradle/verify-no-packaging.init.gradle"
        if not enabled("android"):
            for n in android:
                notrun(n, "Android profile not selected")
        elif not guard.is_file() or packaged(root):
            for n in android:
                rows.append(Row(n, "BLOCKED", "Guard missing or existing APK/AAB outputs; nothing launched"))
        else:
            cmd = ["bash", "gradlew", "--offline", "--no-daemon", "--max-workers=1", "--console=plain",
                   "-PdalveterNativeAi=false", "-I", str(guard)]
            pair = [":app:testDebugUnitTest", ":app:lintDebug"]
            graph = run("android_graph", cmd + pair + ["--dry-run"], 160)
            graph_text = (out / "android_graph.log").read_text(errors="replace")
            if graph.status == "PASS" and (PACKAGING.search(graph_text) or
                                           not all(re.search(r"^" + n + r" SKIPPED$", graph_text, re.M) for n in pair)):
                graph.status, graph.detail = "FAIL", "Unsafe or incomplete task graph; execution refused"
            if graph.status != "PASS":
                for n in android[1:]:
                    rows.append(Row(n, "BLOCKED", "Task graph was not verified"))
            else:
                started = time.time()
                t = run("android_junit_robolectric", cmd + [pair[0], "--rerun"], 900)
                if packaged(root):
                    t.status, t.detail = "FAIL", "Unexpected package file; Lint was not launched"
                    notrun("android_lint", "Package absence gate failed")
                else:
                    lint = run("android_lint", cmd + [pair[1]], 600)
                    if packaged(root):
                        lint.status, lint.detail = "FAIL", "Unexpected package file"
                for n, pattern in [
                    ("room_migration_jvm", r"RoomSchemaAndMigration"),
                    ("visual_jvm", r"(Headless|VisualMatrix|LayoutMatrix|MeasuredGeometry)"),
                ]:
                    count = contains_suite(root, re.compile(pattern), started)
                    good = t.status == "PASS" and count > 0
                    rows.append(Row(n, "PASS" if good else "BLOCKED",
                                    f"{count} fresh cases within the passing JVM suite" if good else
                                    "No independently attributable fresh passing suite"))

        if enabled("host"):
            base = Path("/workspaces/.dalveter-cloud")
            verified = base / "verified-tools"
            for n, candidate, args in [
                ("semgrep_cli", base / "semgrep/bin/semgrep", ["--version"]),
                ("gitleaks_cli", verified / "gitleaks-v8.30.0", ["version"]),
                ("osv_cli", verified / "osv-scanner-v2.7.0", ["--version"]),
            ]:
                system = {"semgrep_cli":"semgrep","gitleaks_cli":"gitleaks","osv_cli":"osv-scanner"}[n]
                path = shutil.which(system) or str(candidate)
                run(n, [path] + args, 25)
            for n, path in [("detekt_cli", verified / "detekt-cli-1.23.8-all.jar"),
                            ("ktlint_cli", verified / "ktlint-cli-1.5.0-all.jar")]:
                if path.is_file():
                    run(n, ["java", "-jar", str(path), "--version"], 25)
                else:
                    rows.append(Row(n, "BLOCKED", "Verified standalone JAR is absent"))
            if a.scan_tree:
                semgrep = shutil.which("semgrep") or str(base / "semgrep/bin/semgrep")
                run("semgrep_local_rules", [semgrep, "--metrics", "off", "--disable-version-check", "--error",
                    "--config", "research/semgrep/kotlin.yml", "--config", "research/semgrep/python.yml",
                    "app/src", "scripts"], 240)
                gitleaks = shutil.which("gitleaks") or str(verified / "gitleaks-v8.30.0")
                run("gitleaks_local_tree", [gitleaks, "dir", "--redact=100", "--no-banner", "app/src"], 150)
            else:
                notrun("semgrep_local_rules", "--scan-tree not requested")
                notrun("gitleaks_local_tree", "--scan-tree not requested")
        else:
            for n in ("semgrep_cli", "gitleaks_cli", "osv_cli", "detekt_cli", "ktlint_cli",
                      "semgrep_local_rules", "gitleaks_local_tree"):
                notrun(n, "Host profile not selected")
        notrun("osv_advisory_scan", "No verified offline advisory database configured; no network source upload")
        notrun("runtime_memory_leaks", "A physical/device-runtime leak test was not performed")
        notrun("device_performance", "Host fixtures are not Android performance measurements")
        if git("rev-parse", "HEAD") != sha:
            rows.append(Row("source_identity", "FAIL", "HEAD changed during the run"))
        finish(out, sha, rows)
        return 1 if any(r.status == "FAIL" for r in rows) else 2 if any(r.status == "BLOCKED" for r in rows) else 0


def finish(out, sha, rows):
    data = {"source": sha, "results": [asdict(x) for x in rows]}
    (out / "report.json").write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    lines = ["# DALVETER: source-only lab", "", f"Source: `{sha}`", "", "| Check | Status | Detail |",
             "| --- | --- | --- |"]
    for row in rows:
        detail = row.detail.replace("|", "/").replace("\n", " ")
        lines.append(f"| {row.name} | {row.status} | {detail} ({row.seconds}s) |")
    (out / "report.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(out / "report.md")


if __name__ == "__main__":
    sys.exit(main())
