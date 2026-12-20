"""Synthetic-only tests; no downloads and no execution of extracted files.

From the repo root:
  python3 -m unittest discover -s scripts/local -p test_dalveter_verify_toolchain.py
"""
import hashlib
import io
import os
import stat
import tarfile
import tempfile
import unittest
import zipfile
from pathlib import Path
from unittest.mock import patch

from dalveter_verify_toolchain import Archive, checked_snapshot, fresh_install, unpack


def make_tar(file, *, link="../bin/java", extra=None):
    with tarfile.open(fileobj=file, mode="w:gz") as archive:
        entry = tarfile.TarInfo("zulu-synthetic/bin/java")
        data = b"not an executable program\n"
        entry.size = len(data)
        entry.mode = stat.S_ISUID | 0o777
        archive.addfile(entry, io.BytesIO(data))
        entry = tarfile.TarInfo("zulu-synthetic/alias/java")
        entry.type = tarfile.SYMTYPE
        entry.linkname = link
        archive.addfile(entry)
        if extra is not None:
            entry = tarfile.TarInfo(extra)
            archive.addfile(entry)


def make_zip(file, *, extra=None, symlink=None):
    with zipfile.ZipFile(file, "w") as archive:
        archive.writestr("android-14/aapt2", "inert synthetic bytes")
        if symlink is not None:
            link = zipfile.ZipInfo("android-14/alias")
            link.create_system = 3
            link.external_attr = (stat.S_IFLNK | 0o777) << 16
            archive.writestr(link, symlink)
        if extra is not None:
            archive.writestr(extra, "bad")


def pin(raw, kind):
    spec = {
        "tar": ("zulu*", "jdk-17", ("bin/java",)),
        "zip": ("android-14", "android-sdk/build-tools/34.0.0", ("aapt2",)),
    }[kind]
    return Archive(f"synthetic.{kind}", len(raw), hashlib.sha256(raw).hexdigest(),
                   kind, *spec)


@unittest.skipUnless(os.name == "posix" and os.uname().sysname == "Linux", "Linux-only helper")
class ToolchainTests(unittest.TestCase):
    def check(self, builder, kind, expect_error=False, **kwargs):
        buffer = io.BytesIO()
        builder(buffer, **kwargs)
        raw = buffer.getvalue()
        spec = pin(raw, kind)
        with tempfile.TemporaryDirectory() as work:
            root = Path(work)
            asset = root / spec.name
            asset.write_bytes(raw)
            dest = root / "dest"
            if expect_error:
                with self.assertRaises(ValueError):
                    with checked_snapshot(asset, spec) as verified:
                        unpack(verified, spec, dest)
                self.assertFalse(dest.exists())
                return
            with checked_snapshot(asset, spec) as verified:
                unpack(verified, spec, None)
            self.assertFalse(dest.exists())
            with checked_snapshot(asset, spec) as verified:
                unpack(verified, spec, dest)
            target = dest.joinpath(*spec.entrypoints[0].split("/"))
            self.assertTrue(target.is_file())
            self.assertTrue(target.stat().st_mode & 0o111)
            self.assertFalse(target.stat().st_mode & stat.S_ISUID)
            if kind == "tar":
                alias = dest / "alias/java"
                self.assertTrue(alias.is_symlink())
                self.assertEqual(alias.read_bytes(), target.read_bytes())

    def test_internal_tar_symlink_and_normalized_modes(self):
        self.check(make_tar, "tar")

    def test_absolute_or_escaping_tar_links_and_entries(self):
        for link in ("../../outside", "/absolute"):
            with self.subTest(link=link):
                self.check(make_tar, "tar", True, link=link)
        self.check(make_tar, "tar", True, extra="zulu-synthetic/../outside")

    def test_zip_entry_mapping_and_traversal(self):
        self.check(make_zip, "zip")
        self.check(make_zip, "zip", True, extra="android-14/../../outside")
        self.check(make_zip, "zip", True, extra="C:/outside")
        self.check(make_zip, "zip", True, symlink="aapt2", extra="android-14/alias/payload")

    def test_same_size_corruption_and_input_symlink_fail(self):
        spec = pin(b"correct", "zip")
        with tempfile.TemporaryDirectory() as work:
            root = Path(work)
            asset = root / spec.name
            asset.write_bytes(b"corrupt")
            with self.assertRaises(ValueError):
                with checked_snapshot(asset, spec):
                    self.fail("unexpected verified archive")
            asset.write_bytes(b"correct")
            alias = root / "alias"
            alias.symlink_to(asset)
            with self.assertRaises(OSError):
                with checked_snapshot(alias, spec):
                    self.fail("unexpected symlink input")

    def test_atomic_install_never_replaces_existing_directory(self):
        with tempfile.TemporaryDirectory() as work:
            root = Path(work)
            dest = root / "new"
            with self.assertRaises(FileExistsError):
                with fresh_install(dest) as stage:
                    (stage / "unpublished").write_bytes(b"transient")
                    dest.mkdir()
                    (dest / "sentinel").write_bytes(b"original")
            self.assertEqual(sorted(p.name for p in root.iterdir()), ["new"])
            self.assertEqual((dest / "sentinel").read_bytes(), b"original")
            with fresh_install(root / "installed") as stage:
                (stage / "verified").write_bytes(b"test")
                self.assertFalse((root / "installed").exists())
            self.assertEqual((root / "installed/verified").read_bytes(), b"test")

    def test_refuses_to_mutate_configured_android_sdk(self):
        with tempfile.TemporaryDirectory() as work:
            sdk = Path(work)
            with patch.dict(os.environ, {"ANDROID_HOME": str(sdk)}):
                with self.assertRaises(ValueError):
                    with fresh_install(sdk / "nested"):
                        self.fail("unexpected installation inside existing SDK")
            self.assertEqual(list(sdk.iterdir()), [])


if __name__ == "__main__":
    unittest.main()
