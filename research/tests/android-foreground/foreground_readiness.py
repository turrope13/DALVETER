"""Passive proposal, not wired into any emulator workflow.

Consumes captured Android UI XML only. There is no ADB, network, filesystem
write or modal-dismissal code. One gate instance per foreground phase.
"""
from enum import Enum
import xml.etree.ElementTree as ET

APP="ru.dikora.app"
ANR_TITLE="Pixel Launcher isn't responding"
ANR_ACTIONS=frozenset({"Close app","Wait"})
GUEST_LABEL="Продолжить как гость"

class Result(str, Enum):
    PENDING="PENDING"
    READY="READY"
    BLOCKED_SYSTEM_LAUNCHER_ANR="BLOCKED_SYSTEM_LAUNCHER_ANR"
    BLOCKED_FOREGROUND_TIMEOUT="BLOCKED_FOREGROUND_TIMEOUT"

def parse_frame(raw):
    try:
        root=ET.fromstring(raw)
    except ET.ParseError:
        return None
    if root.tag!="hierarchy":
        return None
    return root.findall("node")

def text_in(window, package):
    return {v for n in window.iter("node") if n.get("package")==package
            for v in (n.get("text"),n.get("content-desc")) if v}

def verdict(raw, phase):
    windows=parse_frame(raw)
    if not windows:
        return "unknown"
    if any(w.get("package")=="android" and
           ({ANR_TITLE} | ANR_ACTIONS) <= text_in(w,"android") for w in windows):
        return "launcher-anr"
    # Never infer which app window is foreground in a multi-window dump.
    if len(windows)!=1:
        return "unknown"
    front=windows[0]
    if front.get("package")!=APP:
        return "unknown"
    labels=text_in(front,APP)
    if phase=="guest-choice" and GUEST_LABEL in labels:
        return "match"
    if phase=="guest-home" and {"Главная","Профиль"}<=labels and any("Куда сегодня" in l for l in labels):
        return "match"
    return "unknown"

class ForegroundGate:
    """Two consecutive matching app frames; exact system modal stops immediately."""
    def __init__(self, phase, started_at, timeout=120):
        if phase not in {"guest-choice","guest-home"} or not 0<timeout<=120:
            raise ValueError("Explicit supported phase and bounded timeout required")
        self.phase=phase
        self.last_sample=None
        self.started_at=started_at
        self.deadline=started_at+timeout
        self.consecutive=0
        self.result=Result.PENDING

    def feed(self, raw, now):
        if self.result is not Result.PENDING:
            return self.result
        if now<self.started_at or (self.last_sample is not None and now<self.last_sample):
            raise ValueError("Non-monotonic sample time")
        if self.last_sample==now:
            return self.result
        self.last_sample=now
        if now>=self.deadline:
            self.result=Result.BLOCKED_FOREGROUND_TIMEOUT
            return self.result
        frame=verdict(raw,self.phase)
        if frame=="launcher-anr":
            self.result=Result.BLOCKED_SYSTEM_LAUNCHER_ANR
            return self.result
        self.consecutive=self.consecutive+1 if frame=="match" else 0
        if self.consecutive==2:
            self.result=Result.READY
        return self.result
