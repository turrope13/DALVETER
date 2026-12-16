#!/usr/bin/env python3
"""Source manifest and backup configuration checks, not a merged manifest or runtime audit."""
import xml.etree.ElementTree as ET
from pathlib import Path
from launcher_policy import check_launcher_intents, check_component_names

A = "{http://schemas.android.com/apk/res/android}"
DOMAINS = frozenset({"root", "file", "database", "sharedpref", "external",
                     "device_root", "device_file", "device_database", "device_sharedpref"})


def check(root):
    errors = []
    applications = root.findall("application")
    if root.tag != "manifest" or len(applications) != 1:
        return ["Expected one manifest application"]
    app = applications[0]
    errors.extend(check_component_names(app))
    if app.get(A + "taskAffinity") != "":
        errors.append("Application taskAffinity must explicitly be empty")
    for name in ("allowBackup", "usesCleartextTraffic", "allowTaskReparenting"):
        if app.get(A + name) != "false":
            errors.append(name + " must explicitly remain false")
    for key, expected in (("fullBackupContent", "@xml/backup_rules"),
                          ("dataExtractionRules", "@xml/data_extraction_rules")):
        if app.get(A + key) != expected:
            errors.append(key + " must reference the audited resource")
    launchers = 0
    for tag in ("activity", "activity-alias", "service", "receiver", "provider"):
        for node in app.findall(tag):
            name = node.get(A + "name", "?")
            is_launcher = tag == "activity" and name == ".MainActivity" and any(
                any(x.get(A + "name") == "android.intent.action.MAIN" for x in f.findall("action"))
                and any(x.get(A + "name") == "android.intent.category.LAUNCHER" for x in f.findall("category"))
                for f in node.findall("intent-filter"))
            launchers += int(is_launcher)
            if is_launcher:
                errors.extend(check_launcher_intents(node))
                if node.get(A + "taskAffinity") != "":
                    errors.append("Launcher taskAffinity must explicitly be empty")
                if node.get(A + "launchMode") not in (None, "standard"):
                    errors.append("Launcher launchMode change requires separate review")
            if tag in ("activity", "activity-alias") and node.get(A + "taskAffinity") not in (None, ""):
                errors.append("Nonempty activity taskAffinity: " + name)
            if node.get(A + "exported") != ("true" if is_launcher else "false"):
                errors.append(f"Unexpected exported policy: {tag} {name}")
            if node.get(A + "allowTaskReparenting") not in (None, "false"):
                errors.append("Unexpected activity task reparenting: " + name)
    if launchers != 1:
        errors.append("Expected exactly one exported MainActivity launcher")
    return errors


def check_exclusions(node, label):
    # The explicit deny-all policy is deliberately stricter than the XML schema.
    if node is None:
        return [label + ": missing section"]
    seen = []
    errors = []
    for child in node:
        if (child.tag != "exclude" or set(child.attrib) != {"domain", "path"}
                or child.get("path") != "." or len(child)):
            errors.append(label + ": expected whole-domain exclusion only")
        else:
            seen.append(child.get("domain"))
    if set(seen) != DOMAINS or len(seen) != len(DOMAINS):
        errors.append(label + ": expected all nine distinct excluded domains")
    return errors


def check_backup(legacy, modern):
    errors = []
    if legacy.tag != "full-backup-content":
        errors.append("Unexpected legacy backup root")
    else:
        errors.extend(check_exclusions(legacy, "legacy"))
    if modern.tag != "data-extraction-rules":
        return errors + ["Unexpected modern backup root"]
    if sorted(child.tag for child in modern) != ["cloud-backup", "device-transfer"]:
        errors.append("Expected exactly cloud-backup and device-transfer sections")
    for label in ("cloud-backup", "device-transfer"):
        errors.extend(check_exclusions(modern.find(label), label))
    return errors


def reviewed_debug_overlay(path):
    """Only the exact debug-only export restrictions may bypass overlay review."""
    tools = "{http://schemas.android.com/tools}"
    expected = {"androidx.compose.ui.tooling.PreviewActivity", "androidx.activity.ComponentActivity"}
    try:
        root = ET.parse(path).getroot()
    except (OSError, ET.ParseError):
        return False
    if root.tag != "manifest" or root.attrib or len(root) != 1:
        return False
    app = root[0]
    if app.tag != "application" or app.attrib or len(app) != len(expected):
        return False
    seen = set()
    for node in app:
        name = node.get(A + "name")
        if node.tag != "activity" or len(node) or name in seen or name not in expected:
            return False
        if node.attrib != {A + "name": name, A + "exported": "false", tools + "replace": "android:exported"}:
            return False
        seen.add(name)
    return seen == expected


def check_source_overlays(source_root):
    """Require manual review of any alternative manifest or backup policy resource."""
    main = source_root / "main"
    expected = {
        main / "AndroidManifest.xml",
        main / "res/xml/backup_rules.xml",
        main / "res/xml/data_extraction_rules.xml",
    }
    debug = source_root / "debug/AndroidManifest.xml"
    if debug.is_file() and reviewed_debug_overlay(debug):
        expected.add(debug)
    candidates = set(source_root.rglob("AndroidManifest.xml"))
    for name in ("backup_rules.xml", "data_extraction_rules.xml"):
        candidates.update(path for path in source_root.rglob(name)
                          if path.parent.name == "xml" or path.parent.name.startswith("xml-"))
    return ["Review source overlay: " + str(path.relative_to(source_root))
            for path in sorted(candidates - expected)]


def main():
    source = Path("app/src/main")
    try:
        errors = check(ET.parse(source / "AndroidManifest.xml").getroot())
        errors.extend(check_backup(
            ET.parse(source / "res/xml/backup_rules.xml").getroot(),
            ET.parse(source / "res/xml/data_extraction_rules.xml").getroot()))
        errors.extend(check_source_overlays(source.parent))
    except (OSError, ET.ParseError) as error:
        errors = ["Cannot read required security XML: " + str(error)]
    print("Source security policy findings:", len(errors))
    for error in errors:
        print(error)
    print("Scope: source XML only; merged manifests, device behavior and legacy OS task-affinity risk require separate review.")
    return int(bool(errors))


if __name__ == "__main__":
    raise SystemExit(main())
