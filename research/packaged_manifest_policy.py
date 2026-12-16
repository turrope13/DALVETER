#!/usr/bin/env python3
"""Audit decoded APK manifest. Debug evidence only, not a release or OS security guarantee."""
import argparse
import json
from pathlib import Path
import xml.etree.ElementTree as ET

from launcher_policy import A, COMPONENTS, check_launcher_intents

PACKAGE = "ru.dikora.app"
LAUNCHER = PACKAGE + ".MainActivity"
MAX_XML = 1024 * 1024

def qualified(name):
    if name.startswith("."):
        return PACKAGE + name
    return name if "." in name else PACKAGE + "." + name

def inspect(root):
    issues, components = [], []
    def require(ok, message):
        if not ok:
            issues.append(message)
    require(root.tag == "manifest" and root.get("package") == PACKAGE, "Unexpected package")
    sdk = root.findall("uses-sdk")
    require(len(sdk) == 1 and sdk[0].get(A+"minSdkVersion") == "26"
            and sdk[0].get(A+"targetSdkVersion") == "35", "Unexpected SDK bounds")
    apps = root.findall("application")
    if len(apps) != 1:
        return {"findings": issues + ["Expected one application"], "components": components}
    app = apps[0]
    for key in ("allowBackup", "usesCleartextTraffic", "allowTaskReparenting"):
        require(app.get(A+key) == "false", key+" must be false")
    require(app.get(A+"taskAffinity") == "", "Application taskAffinity must be empty")
    for key in ("fullBackupContent", "dataExtractionRules"):
        require(bool(app.get(A+key)), key+" missing")
    seen, launchers = set(), 0
    for tag in COMPONENTS:
        for node in app.findall(tag):
            raw = node.get(A+"name", "")
            if not raw:
                issues.append("Missing component name: "+tag)
                continue
            name = qualified(raw)
            require(name not in seen, "Duplicate component: "+name)
            seen.add(name)
            exported = node.get(A+"exported")
            permission = node.get(A+"permission") or app.get(A+"permission")
            components.append({"type": tag, "name": name, "exported": exported,
                               "permission": permission})
            if name == LAUNCHER and tag == "activity":
                launchers += 1
                require(exported == "true", "Launcher must be exported")
                require(node.get(A+"taskAffinity") == "", "Launcher taskAffinity must be empty")
                require(node.get(A+"launchMode") in (None, "standard"), "Unexpected launcher launchMode")
                issues.extend(check_launcher_intents(node))
            elif exported == "true":
                # AndroidX ProfileInstaller's debug receiver is protected by system DUMP.
                # This narrow exception is not a general permission-based export exemption.
                require(tag == "receiver" and name == "androidx.profileinstaller.ProfileInstallReceiver"
                        and permission == "android.permission.DUMP",
                        "Unexpected exported component: "+name)
            else:
                require(exported == "false", "Implicit component export: "+name)
            if tag in ("activity", "activity-alias"):
                require(node.get(A+"taskAffinity") in (None, ""), "Nonempty affinity: "+name)
                require(node.get(A+"allowTaskReparenting") in (None, "false"), "Reparenting: "+name)
            if tag == "provider":
                require(node.get(A+"grantUriPermissions") in (None, "false"),
                        "Provider URI grants require review: "+name)
    require(launchers == 1, "Expected exactly one launcher")
    return {"findings": issues, "components": components}

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("manifest", type=Path)
    parser.add_argument("report", type=Path)
    args = parser.parse_args()
    with args.manifest.open("rb") as stream:
        raw = stream.read(MAX_XML+1)
    if len(raw) > MAX_XML or b"<!DOCTYPE" in raw.upper() or b"<!ENTITY" in raw.upper():
        raise ValueError("Invalid manifest XML size or declaration")
    report = inspect(ET.fromstring(raw))
    report["scope"] = "decoded diagnostic APK manifest; legacy OS risk not resolved"
    report["status"] = "FAIL" if report["findings"] else "PASS"
    output = json.dumps(report, indent=2, ensure_ascii=True) + "\n"
    args.report.write_text(output)
    print(output, end="")
    return int(bool(report["findings"]))

if __name__ == "__main__":
    raise SystemExit(main())
