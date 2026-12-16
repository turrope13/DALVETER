"""Host tests for the upgrade harness safeguards."""
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path
from unittest.mock import patch

import emulator_upgrade_smoke as upgrade


class UpgradeHarnessTest(unittest.TestCase):

    def test_recognizes_only_the_exact_android_launcher_anr_dialog(self):
        root = ET.fromstring("""
          <hierarchy>
            <node package="android" resource-id="android:id/alertTitle" text="Pixel Launcher isn't responding"/>
            <node package="android" resource-id="android:id/aerr_close" clickable="true" enabled="true" bounds="[20,20][50,60]"/>
          </hierarchy>
        """)
        self.assertEqual(upgrade.launcher_anr_close_point(root), (35, 40))
        root[0].set("text", "DALVETER isn't responding")
        self.assertIsNone(upgrade.launcher_anr_close_point(root))
        root[0].set("text", "Pixel Launcher isn't responding")
        root[1].set("package", "another.app")
        self.assertIsNone(upgrade.launcher_anr_close_point(root))

    def test_only_one_launcher_recovery_precedes_guest_selection(self):
        root = ET.fromstring("""
          <hierarchy>
            <node package="android" resource-id="android:id/alertTitle" text="Pixel Launcher isn't responding"/>
            <node package="android" resource-id="android:id/aerr_close" clickable="true" enabled="true" bounds="[20,20][50,60]"/>
          </hierarchy>
        """)
        guest = ET.fromstring('<hierarchy><node package="ru.dikora.app" text="Продолжить как гость"/></hierarchy>')

        def returning_guest(predicate, **_):
            self.assertFalse(predicate(root))
            self.assertFalse(predicate(root))
            self.assertTrue(predicate(guest))
            return guest

        with patch.object(upgrade.ui, "wait_for", side_effect=returning_guest), \
             patch.object(upgrade.ui, "launch") as launch, \
             patch.object(upgrade.ui, "adb") as adb, \
             patch.object(upgrade.ui, "capture"):
            self.assertIs(upgrade.wait_for_baseline_guest("emulator-5554"), guest)
            launch.assert_called_once()
            adb.assert_called_once_with("-s", "emulator-5554", "shell", "input", "tap", "35", "40")


    def test_scroll_uses_app_vertical_viewport_not_other_windows_or_filter_rows(self):
        root = ET.fromstring("""
          <hierarchy>
            <node package="another.app" scrollable="true" bounds="[0,0][1080,2400]"/>
            <node package="ru.dikora.app" scrollable="true" bounds="[0,240][1050,380]"/>
            <node package="ru.dikora.app" scrollable="true" bounds="[20,500][1040,2240]"/>
          </hierarchy>
        """)
        self.assertEqual(upgrade.vertical_scroll_box(root), (20, 500, 1040, 2240))
        root.remove(root[-1])
        self.assertIsNone(upgrade.vertical_scroll_box(root))

    def test_reads_both_signer_formats_and_ignores_stamp(self):
        digest = "ab" * 32
        old = f"Signer #1 certificate SHA-256 digest: {digest}\n"
        new = f"Signer (minSdkVersion=35, maxSdkVersion=2147483647) certificate SHA-256 digest: {digest.upper()}\r\n"
        stamp = f"Source Stamp Signer certificate SHA-256 digest: {'11' * 32}\n"
        for text in (old + stamp, new + stamp, old + new + stamp):
            self.assertEqual(upgrade.signer_fingerprint(text), digest)
        with self.assertRaises(ValueError):
            upgrade.signer_fingerprint(stamp)
        with self.assertRaises(ValueError):
            upgrade.signer_fingerprint(old + old.replace(digest, "ff" * 32))

    def test_refuses_physical_device_and_multiple_targets(self):
        for devices in (b"List of devices attached\nUSB123\tdevice\n",
                        b"List of devices attached\nemulator-5554\tdevice\nemulator-5556\tdevice\n"):
            with self.subTest(devices=devices), patch.object(upgrade.ui, "adb", return_value=devices):
                with self.assertRaises(AssertionError):
                    upgrade.only_emulator()

    def test_requires_android_35(self):
        devices = b"List of devices attached\nemulator-5554\tdevice\n"
        for api, accepted in ((b"35\n", True), (b"34\n", False)):
            with self.subTest(api=api), patch.object(upgrade.ui, "adb", side_effect=[devices, api]):
                if accepted:
                    self.assertEqual(upgrade.only_emulator(), "emulator-5554")
                else:
                    with self.assertRaises(AssertionError):
                        upgrade.only_emulator()

    def test_replacement_uses_data_preserving_install_without_downgrade(self):
        with patch.object(upgrade.ui, "adb", side_effect=[b"", b"Success\n"]) as adb:
            upgrade.replace_package("emulator-5554", Path("candidate.apk"))
        self.assertEqual(adb.call_args.args, ("-s", "emulator-5554", "install", "-r", "candidate.apk"))

    def test_install_requires_success(self):
        with patch.object(upgrade.ui, "adb", side_effect=[b"", b"Failed\n"]):
            with self.assertRaises(AssertionError):
                upgrade.replace_package("emulator-5554", Path("candidate.apk"))

    def test_requires_unambiguous_original_install_timestamp(self):
        sample = b"  firstInstallTime=2026-12-16 15:00:00\n  lastUpdateTime=2026-12-16 15:04:00\n"
        with patch.object(upgrade.ui, "adb", return_value=sample):
            self.assertEqual(upgrade.first_install("emulator-5554"), "2026-12-16 15:00:00")
        with patch.object(upgrade.ui, "adb", return_value=sample+b"  firstInstallTime=other\n"):
            with self.assertRaises(AssertionError):
                upgrade.first_install("emulator-5554")
