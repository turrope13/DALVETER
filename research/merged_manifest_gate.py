"""Check AGP's merged main manifest without building an APK."""
import argparse
from pathlib import Path
import xml.etree.ElementTree as ET

from launcher_policy import A
from packaged_manifest_policy import MAX_XML, inspect


def validate(data):
    if len(data) > MAX_XML:
        return ["Merged manifest exceeds input limit"]
    try:
        text = data.decode("utf-8-sig")
    except UnicodeError:
        return ["Merged manifest must be UTF-8"]
    if "<!DOCTYPE" in text.upper() or "<!ENTITY" in text.upper():
        return ["Unexpected XML declaration in merged manifest"]
    try:
        root = ET.fromstring(text)
    except (ET.ParseError, ValueError):
        return ["Invalid merged manifest XML"]
    findings = inspect(root)["findings"]
    app = root.find("application")
    if app is not None:
        for name, value in (("fullBackupContent", "@xml/backup_rules"),
                            ("dataExtractionRules", "@xml/data_extraction_rules")):
            if app.get(A + name) != value:
                findings.append(f"Unexpected merged {name} reference")
        if A + "networkSecurityConfig" in app.attrib:
            findings.append("Merged network security config requires policy review")
    return findings


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("manifest", type=Path)
    args = parser.parse_args()
    with args.manifest.open("rb") as stream:
        findings = validate(stream.read(MAX_XML + 1))
    print(f"Merged main manifest findings: {len(findings)}")
    for item in findings:
        print(item)
    return int(bool(findings))


if __name__ == "__main__":
    raise SystemExit(main())
