#!/usr/bin/env python3
"""Prepare a private, opt-in Studio/Gradle profile without touching the project or global settings."""
import argparse
import os
from pathlib import Path
import stat
import sys
import tempfile
import unittest

STUDIO_OPTIONS = b"-Xms128m\n-Xmx1280m\n"
GRADLE_PROPERTIES = b"""org.gradle.jvmargs=-Xms128m -Xmx1408m -Dfile.encoding=UTF-8
org.gradle.parallel=false
org.gradle.workers.max=1
org.gradle.daemon=true
org.gradle.daemon.idletimeout=120000
kotlin.compiler.execution.strategy=in-process
"""


def private_directory(path):
    path.mkdir(mode=0o700, exist_ok=True)
    info = path.lstat()
    if not stat.S_ISDIR(info.st_mode) or info.st_uid != os.getuid() or info.st_mode & 0o077:
        raise ValueError("expected an owned, private directory")


def verify_file(path, content):
    result = path.lstat()
    if (not stat.S_ISREG(result.st_mode) or result.st_uid != os.getuid()
            or result.st_mode & 0o077 or result.st_size != len(content)
            or path.read_bytes() != content):
        raise ValueError("a different or nonprivate profile already exists")


def prepare(root, no_native_preview=False):
    private_directory(root)
    gradle = root / "gradle"
    private_directory(gradle)
    gradle_properties = GRADLE_PROPERTIES + (b"\ndalveterNativeAi=false\n" if no_native_preview else b"")
    paths = [(root / "studio.vmoptions", STUDIO_OPTIONS), (gradle / "gradle.properties", gradle_properties)]
    # Preflight both paths before installing either. Hard-link a same-directory private tempfile
    # to create the target atomically without overwriting an existing operator profile.
    for path, content in paths:
        if path.exists() or path.is_symlink():
            verify_file(path, content)
    for path, content in paths:
        with tempfile.NamedTemporaryFile(dir=path.parent) as source:
            source.write(content)
            source.flush()
            try:
                os.link(source.name, path)
            except FileExistsError:
                verify_file(path, content)
    return paths


class ProfileTests(unittest.TestCase):
    def test_exact_safe_flags(self):
        with tempfile.TemporaryDirectory() as d:
            p = Path(d) / "profile"
            out = prepare(p)
            self.assertEqual(out[0][0].read_bytes(), STUDIO_OPTIONS)
            self.assertIn(b"org.gradle.parallel=false", out[1][0].read_bytes())
            self.assertIn(b"org.gradle.workers.max=1", out[1][0].read_bytes())
            self.assertIn(b"kotlin.compiler.execution.strategy=in-process", out[1][0].read_bytes())
            self.assertTrue(all((f.stat().st_mode & 0o077) == 0 for f, _ in out))

    def test_no_native_preview_is_opt_in(self):
        with tempfile.TemporaryDirectory() as d:
            parent = Path(d)
            default = prepare(parent / "default")[1][0].read_bytes()
            path = parent / "preview"
            preview = prepare(path, no_native_preview=True)[1][0]
            self.assertNotIn(b"dalveterNativeAi", default)
            self.assertEqual(preview.read_bytes(), default + b"\ndalveterNativeAi=false\n")
            prepare(path, no_native_preview=True)
            with self.assertRaises(ValueError):
                prepare(path)
            self.assertIn(b"dalveterNativeAi=false", preview.read_bytes())

    def test_idempotence(self):
        with tempfile.TemporaryDirectory() as d:
            p = Path(d) / "profile"
            f = prepare(p)[0][0]
            before = f.stat().st_ino
            prepare(p)
            self.assertEqual(f.stat().st_ino, before)

    def test_conflict_writes_no_profile(self):
        with tempfile.TemporaryDirectory() as d:
            p = Path(d)
            (p / "gradle").mkdir(mode=0o700)
            operator = p / "gradle" / "gradle.properties"
            operator.write_bytes(b"existing")
            operator.chmod(0o600)
            with self.assertRaises(ValueError):
                prepare(p)
            self.assertFalse((p / "studio.vmoptions").exists())
            self.assertEqual(operator.read_bytes(), b"existing")

    def test_symlink_rejected(self):
        with tempfile.TemporaryDirectory() as d:
            p = Path(d)
            (p / "gradle").symlink_to(p / "unrelated")
            with self.assertRaises((OSError, ValueError)):
                prepare(p)

    def test_shared_directory_rejected(self):
        with tempfile.TemporaryDirectory() as d:
            p = Path(d)
            p.chmod(0o755)
            with self.assertRaises(ValueError):
                prepare(p)


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--profile-dir", type=Path)
    ap.add_argument("--self-test", action="store_true")
    ap.add_argument("--no-native-preview", action="store_true",
                    help="DALVETER debug/Kotlin only: disable native AI in this Gradle home")
    args = ap.parse_args()
    if args.self_test:
        results = unittest.TextTestRunner(verbosity=2).run(unittest.defaultTestLoader.loadTestsFromTestCase(ProfileTests))
        return 0 if results.wasSuccessful() else 1
    if args.profile_dir is None or not args.profile_dir.is_absolute() or ".." in args.profile_dir.parts:
        ap.error("choose an explicit absolute dedicated --profile-dir")
    try:
        prepare(args.profile_dir, no_native_preview=args.no_native_preview)
    except (OSError, ValueError):
        print("BLOCKED: profile directory or existing options could not be verified", file=sys.stderr)
        return 2
    print("PASS: private profile prepared; Studio, Gradle and all models NOT_RUN")
    return 0


if __name__ == "__main__":
    sys.exit(main())
