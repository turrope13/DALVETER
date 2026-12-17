#!/usr/bin/env python3
"""Read-only preflight for one Android Studio session in the DALVETER Codespace.

This never opens a socket, starts a GUI, changes billing or launches Gradle.
It checks resource headroom, not GitHub quota or GUI readiness.
"""
import argparse
import json
import os
from pathlib import Path
import shutil
import sys
import unittest

MIB = 1024 ** 2
GIB = 1024 ** 3
MIN_MEMORY = 2560 * MIB    # Conservative operating reserve, not an IDE vendor minimum.
MIN_DISK = 6 * GIB
TOOLS = ("Xtigervnc", "xfce4-session", "websockify", "dbus-run-session")


def parse_meminfo(raw):
    for line in raw.splitlines():
        parts = line.split()
        if len(parts) == 3 and parts[0] == "MemAvailable:" and parts[2] == "kB":
            return int(parts[1]) * 1024 if parts[1].isascii() and parts[1].isdigit() else None
    return None


def assess(memory, disk, launcher, novnc, tools):
    checks = {
        "available_memory_mib": memory // MIB if memory is not None else None,
        "free_disk_mib": disk // MIB if disk is not None else None,
        "studio_launcher": launcher,
        "novnc_assets": novnc,
        "missing_tools": sorted(set(TOOLS) - set(tools)),
    }
    checks["blocking"] = [
        name for name, ok in (
            ("memory", memory is not None and memory >= MIN_MEMORY),
            ("disk", disk is not None and disk >= MIN_DISK),
            ("studio_launcher", launcher is True),
            ("novnc_assets", novnc is True),
            ("gui_tools", not checks["missing_tools"]),
        ) if not ok
    ]
    checks["status"] = "BLOCKED" if checks["blocking"] else "PASS"
    checks["not_run"] = ["Codespaces free quota", "noVNC login", "IDE sync", "ACP/MCP", "Gradle"]
    return checks


def assess_host(workspace):
    try:
        memory = parse_meminfo(Path("/proc/meminfo").read_text(encoding="ascii"))
    except (OSError, UnicodeError):
        memory = None
    try:
        disk = shutil.disk_usage(workspace).free
    except OSError:
        disk = None
    launcher = workspace / ".dalveter-cloud/studio/android-studio/bin/studio.sh"
    return assess(memory, disk, launcher.is_file() and os.access(launcher, os.X_OK),
                  Path("/usr/share/novnc/vnc.html").is_file(),
                  [name for name in TOOLS if shutil.which(name)])


class TestResourceCheck(unittest.TestCase):
    def test_machine_available_excludes_free_and_total(self):
        self.assertEqual(parse_meminfo("MemTotal: 9000 kB\nMemFree: 4 kB\nMemAvailable: 3000 kB"), 3000 * 1024)

    def test_bad_memory_is_unknown(self):
        for raw in ("", "MemAvailable: xx kB", "MemAvailable: 4 MB", "MemAvailable: -13 kB"):
            with self.subTest(raw=raw):
                self.assertIsNone(parse_meminfo(raw))

    def test_current_observation_is_blocked(self):
        info = assess(1030 * MIB, 18 * GIB, True, True, TOOLS)
        self.assertEqual(info["blocking"], ["memory"])
        self.assertEqual(info["status"], "BLOCKED")

    def test_all_limits_at_boundary(self):
        info = assess(MIN_MEMORY, MIN_DISK, True, True, TOOLS)
        self.assertEqual(info["status"], "PASS")
        self.assertIn("Codespaces free quota", info["not_run"])

    def test_multiple_independent_blocks(self):
        info = assess(None, MIN_DISK - 1, False, False, TOOLS[:-1])
        self.assertEqual(info["blocking"], ["memory", "disk", "studio_launcher", "novnc_assets", "gui_tools"])
        self.assertEqual(info["missing_tools"], ["dbus-run-session"])

    def test_no_assumption_when_disk_unreadable(self):
        self.assertEqual(assess(MIN_MEMORY, None, True, True, TOOLS)["blocking"], ["disk"])


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--workspace", type=Path, default=Path("/workspaces"))
    cli.add_argument("--self-test", action="store_true")
    args = cli.parse_args()
    if args.self_test:
        suite = unittest.defaultTestLoader.loadTestsFromTestCase(TestResourceCheck)
        return 0 if unittest.TextTestRunner(stream=sys.stdout, verbosity=2).run(suite).wasSuccessful() else 1
    info = assess_host(args.workspace)
    print(json.dumps(info, ensure_ascii=False, sort_keys=True))
    return 0 if info["status"] == "PASS" else 2


if __name__ == "__main__":
    sys.exit(main())
