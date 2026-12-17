"""Synthetic XML; no system, emulator, network or package dependencies."""
import unittest
import xml.etree.ElementTree as ET

from foreground_readiness import APP, ForegroundGate, Result

def fixture(package, labels=(), layered=()):
    h=ET.Element("hierarchy",rotation="0")
    window=ET.SubElement(h,"node",package=package)
    for label in labels:
        ET.SubElement(window,"node",package=package,text=label)
    for pkg,titles in layered:
        other=ET.SubElement(h,"node",package=pkg)
        for label in titles:
            ET.SubElement(other,"node",package=pkg,text=label)
    return ET.tostring(h,encoding="unicode")

ANR=fixture("android",("Pixel Launcher isn't responding","Close app","Wait"))
GUEST=fixture(APP,("Продолжить как гость",))
HOME=fixture(APP,("Куда сегодня?","Главная","Профиль"))
IME=fixture("com.google.android.inputmethod.latin",("Продолжить как гость",))

class ForegroundReadinessTest(unittest.TestCase):
    def test_guest_requires_two_actual_app_frames(self):
        gate=ForegroundGate("guest-choice",0)
        self.assertEqual(gate.feed(GUEST,1),Result.PENDING)
        self.assertEqual(gate.feed(GUEST,2),Result.READY)

    def test_guest_home_is_separate_from_guest_prompt(self):
        gate=ForegroundGate("guest-home",0)
        self.assertEqual(gate.feed(GUEST,1),Result.PENDING)
        self.assertEqual(gate.feed(HOME,2),Result.PENDING)
        self.assertEqual(gate.feed(HOME,3),Result.READY)

    def test_exact_system_launcher_modal_is_terminal_on_first_frame(self):
        gate=ForegroundGate("guest-home",0)
        self.assertEqual(gate.feed(ANR,1),Result.BLOCKED_SYSTEM_LAUNCHER_ANR)
        self.assertEqual(gate.feed(HOME,2),Result.BLOCKED_SYSTEM_LAUNCHER_ANR)
        self.assertEqual(gate.feed(HOME,3),Result.BLOCKED_SYSTEM_LAUNCHER_ANR)

    def test_same_words_from_unrelated_app_do_not_claim_system_anr(self):
        gate=ForegroundGate("guest-choice",0)
        self.assertEqual(gate.feed(fixture(APP,("Pixel Launcher isn't responding","Close app","Wait")),1),Result.PENDING)

    def test_ambiguous_stacked_windows_cannot_prove_app_readiness(self):
        gate=ForegroundGate("guest-choice",0)
        frame=fixture(APP,("Продолжить как гость",),[("android",("Wait",))])
        self.assertEqual(gate.feed(frame,1),Result.PENDING)
        self.assertEqual(gate.feed(frame,2),Result.PENDING)

    def test_untrusted_input_method_frame_interrupts_consecutiveness(self):
        gate=ForegroundGate("guest-choice",0)
        self.assertEqual(gate.feed(GUEST,1),Result.PENDING)
        self.assertEqual(gate.feed(IME,2),Result.PENDING)
        self.assertEqual(gate.feed(GUEST,3),Result.PENDING)
        self.assertEqual(gate.feed(GUEST,4),Result.READY)

    def test_partial_system_text_is_not_exact_english_anr(self):
        gate=ForegroundGate("guest-choice",0)
        self.assertEqual(gate.feed(fixture("android",("Pixel Launcher isn't responding","Wait")),1),Result.PENDING)

    def test_malformed_frames_report_bounded_timeout_not_application_failure(self):
        gate=ForegroundGate("guest-choice",0,timeout=2)
        self.assertEqual(gate.feed("<bad",1),Result.PENDING)
        self.assertEqual(gate.feed(GUEST,2),Result.BLOCKED_FOREGROUND_TIMEOUT)
        self.assertEqual(gate.feed(GUEST,3),Result.BLOCKED_FOREGROUND_TIMEOUT)

    def test_late_app_frame_is_not_readiness(self):
        gate=ForegroundGate("guest-choice",100,timeout=10)
        self.assertEqual(gate.feed(GUEST,109),Result.PENDING)
        self.assertEqual(gate.feed(GUEST,110),Result.BLOCKED_FOREGROUND_TIMEOUT)

    def test_timeout_and_phase_are_explicitly_bounded(self):
        with self.assertRaises(ValueError):
            ForegroundGate("guest-home",0,timeout=121)
        with self.assertRaises(ValueError):
            ForegroundGate("launcher",0)

    def test_recognized_system_modal_is_terminal_even_if_app_is_behind_it(self):
        gate=ForegroundGate("guest-choice",0)
        frame=fixture(APP,("Продолжить как гость",),[
            ("android",("Pixel Launcher isn't responding","Close app","Wait"))])
        self.assertEqual(gate.feed(frame,1),Result.BLOCKED_SYSTEM_LAUNCHER_ANR)

    def test_duplicate_time_is_not_a_second_fresh_frame(self):
        gate=ForegroundGate("guest-choice",0)
        self.assertEqual(gate.feed(GUEST,1),Result.PENDING)
        self.assertEqual(gate.feed(GUEST,1),Result.PENDING)
        self.assertEqual(gate.feed(GUEST,2),Result.READY)

    def test_non_monotonic_probe_is_rejected(self):
        gate=ForegroundGate("guest-choice",10)
        with self.assertRaises(ValueError):
            gate.feed(GUEST,9)

if __name__=="__main__":
    unittest.main()
