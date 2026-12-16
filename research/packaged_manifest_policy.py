#!/usr/bin/env python3
"""Audit decoded APK manifest. Debug evidence only, not a release or OS security guarantee."""
import argparse
import copy
import re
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


def raw_affinities(dump):
    """Read exact AAPT2 element/attribute ownership, not a global grep."""
    stack, records = [], []
    for line in dump.splitlines():
        element = re.fullmatch(r"(\s*)E: ([\w:-]+)(?: .*)?", line)
        if element:
            depth, tag = len(element[1]), element[2]
            while stack and stack[-1][0] >= depth:
                stack.pop()
            record = None
            if (tag == "application" and stack and stack[-1][1] == "manifest"
                    or tag in ("activity", "activity-alias") and stack
                    and stack[-1][1] == "application"):
                record = (tag, {})
                records.append(record)
            stack.append((depth, tag, record))
            continue
        attr = re.fullmatch(
            r"(\s*)A: http://schemas.android.com/apk/res/android:(name|taskAffinity)"
            r"\(0x[0-9a-fA-F]+\)=(.*)", line)
        if not attr:
            continue
        depth = len(attr[1])
        while stack and stack[-1][0] >= depth:
            stack.pop()
        if not stack or stack[-1][2] is None:
            continue
        fields = stack[-1][2][1]
        if attr[2] in fields:
            raise ValueError("Duplicate raw attribute: " + attr[2])
        value = re.fullmatch(r'"([^"]*)"(?: \(Raw: "([^"]*)"\))?', attr[3])
        if not value or value[2] is not None and value[1] != value[2]:
            raise ValueError("Unresolved or inconsistent raw attribute: " + attr[2])
        fields[attr[2]] = value[1]
    result = {}
    for tag, fields in records:
        if tag != "application" and not fields.get("name"):
            raise ValueError("Raw activity without identity")
        key = (tag, "" if tag == "application" else qualified(fields["name"]))
        if key in result:
            raise ValueError("Duplicate raw component: " + repr(key))
        result[key] = fields.get("taskAffinity")
    return result


def reconcile_affinities(root, dump):
    """Allow an XML resource placeholder only if AAPT2 proves this node is empty."""
    root = copy.deepcopy(root)
    app = root.find("application")
    if app is None:
        raise ValueError("Missing decoded application")
    raw = raw_affinities(dump)
    seen = set()
    for node in [app, *app.findall("activity"), *app.findall("activity-alias")]:
        key = (node.tag, "" if node is app else qualified(node.get(A+"name", "")))
        if key in seen or key not in raw:
            raise ValueError("Missing or duplicate raw component: " + repr(key))
        seen.add(key)
        decoded, actual = node.get(A+"taskAffinity"), raw[key]
        if decoded == actual:
            continue
        if actual == "" and decoded and re.fullmatch(r"@string/0x[0-9a-fA-F]+", decoded):
            node.set(A+"taskAffinity", "")
        else:
            raise ValueError("Inconsistent taskAffinity: " + repr(key))
    if seen != set(raw):
        raise ValueError("Raw and decoded component inventories differ")
    return root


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
    parser.add_argument("--aapt2-dump", required=True, type=Path)
    args = parser.parse_args()
    with args.manifest.open("rb") as stream:
        raw = stream.read(MAX_XML+1)
    if len(raw) > MAX_XML or b"<!DOCTYPE" in raw.upper() or b"<!ENTITY" in raw.upper():
        raise ValueError("Invalid manifest XML size or declaration")
    with args.aapt2_dump.open("rb") as stream:
        dump = stream.read(4 * MAX_XML + 1)
    try:
        if len(dump) > 4 * MAX_XML:
            raise ValueError("Raw manifest dump exceeds limit")
        root = reconcile_affinities(ET.fromstring(raw), dump.decode("utf-8"))
        report = inspect(root)
    except (ValueError, ET.ParseError) as exc:
        report = {"findings": [str(exc)], "components": []}
    report["scope"] = "decoded APK manifest and matching AAPT2 affinity evidence; legacy OS risk not resolved"
    report["status"] = "FAIL" if report["findings"] else "PASS"
    output = json.dumps(report, indent=2, ensure_ascii=True) + "\n"
    args.report.write_text(output)
    print(output, end="")
    return int(bool(report["findings"]))

if __name__ == "__main__":
    raise SystemExit(main())
