#!/usr/bin/env python3
"""Static Android backup policy guard; no Android runtime claims."""
import argparse
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

NS = "{http://schemas.android.com/apk/res/android}"
DOMAINS = {"root", "file", "database", "sharedpref", "external",
           "device_root", "device_file", "device_database", "device_sharedpref"}

def read_xml(path):
    data = path.read_bytes()
    if len(data) > 1024 * 1024 or b"<!DOCTYPE" in data.upper().replace(b"\x00", b"") or b"<!ENTITY" in data.upper().replace(b"\x00", b""):
        raise ValueError("unsafe XML: " + path.name)
    return ET.fromstring(data)

def check_section(node, label):
    seen = set()
    for child in node:
        if child.tag != "exclude" or child.attrib.keys() != {"domain", "path"} or child.get("path") != "." or child.get("domain") not in DOMAINS or len(child):
            raise ValueError("unexpected rule: " + label)
        domain = child.get("domain")
        if domain in seen:
            raise ValueError("duplicate exclusion: " + label)
        seen.add(domain)
    if seen != DOMAINS:
        raise ValueError("missing exclusions: " + label + ": " + ", ".join(sorted(DOMAINS-seen)))

def verify(root):
    root = Path(root)
    manifest = read_xml(root / "AndroidManifest.xml")
    apps = manifest.findall("application")
    if manifest.tag != "manifest" or len(apps) != 1:
        raise ValueError("expected exactly one application")
    app = apps[0]
    for key, value in {"allowBackup": "false", "fullBackupContent": "@xml/backup_rules",
                       "dataExtractionRules": "@xml/data_extraction_rules"}.items():
        if app.get(NS+key) != value:
            raise ValueError("unexpected manifest " + key)
    legacy = read_xml(root / "res/xml/backup_rules.xml")
    if legacy.tag != "full-backup-content":
        raise ValueError("invalid legacy root")
    check_section(legacy, "legacy")
    modern = read_xml(root / "res/xml/data_extraction_rules.xml")
    if modern.tag != "data-extraction-rules" or sorted(c.tag for c in modern) != ["cloud-backup", "device-transfer"]:
        raise ValueError("unexpected modern sections")
    for section in modern:
        check_section(section, section.tag)
    return True

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source_main", type=Path)
    args = parser.parse_args()
    try:
        verify(args.source_main)
    except (OSError, ValueError, ET.ParseError) as exc:
        print("BLOCKED:", exc, file=sys.stderr)
        return 2
    print("PASS: manifest and all 27 backup exclusions")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
