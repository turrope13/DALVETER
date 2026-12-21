#!/usr/bin/env python3
"""Static APK audit for the ARENA Android Ultra Super Lab.

Extracts package metadata, permissions, exported components, backup/network
configuration flags, signing certificate digests and high-signal secret
patterns from an APK using androguard. Emits JSON to --out or stdout.

This is a static heuristic audit: absence of findings does not prove that an
application is secure.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import re
import sys
import zipfile
from pathlib import Path

SECRET_PATTERNS = [
    ("aws_access_key_id", re.compile(r"AKIA[0-9A-Z]{16}")),
    ("google_api_key", re.compile(r"AIza[0-9A-Za-z_\-]{35}")),
    ("private_key_block", re.compile(r"-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----")),
    ("generic_bearer_token", re.compile(r"(?i)bearer\s+[A-Za-z0-9_\-\.=]{20,}")),
    ("jwt", re.compile(r"eyJ[A-Za-z0-9_\-]{10,}\.[A-Za-z0-9_\-]{10,}\.[A-Za-z0-9_\-]{10,}")),
    ("url_with_credentials", re.compile(r"https?://[^\s\"':]+:[^\s\"':]+@[^\s\"']+")),
]


def audit_apk(path: Path) -> dict:
    from androguard.core.apk import APK

    apk = APK(str(path))
    result: dict = {
        "file": path.name,
        "size_bytes": path.stat().st_size,
        "sha256": hashlib.sha256(path.read_bytes()).hexdigest(),
        "package": apk.get_package(),
        "version_name": apk.get_androidversion_name(),
        "version_code": apk.get_androidversion_code(),
        "min_sdk": apk.get_min_sdk_version(),
        "target_sdk": apk.get_target_sdk_version(),
        "permissions": sorted(apk.get_permissions() or []),
        "main_activity": apk.get_main_activity(),
    }

    try:
        cert_sha256 = []
        signature_present = None
        # androguard 4.x removed validate_certificates(); get_certificates()
        # parses the signer(s) of whichever signature scheme is present.
        try:
            from cryptography.hazmat.primitives.serialization import Encoding

            certs = apk.get_certificates() or []
            for cert in certs:
                cert_sha256.append(hashlib.sha256(cert.public_bytes(Encoding.DER)).hexdigest())
            signature_present = bool(certs)
        except Exception:  # noqa: BLE001 - fall back to raw scheme blobs
            for getter_name in ("get_certificates_der_v3", "get_certificates_der_v2"):
                getter = getattr(apk, getter_name, None)
                if getter is None:
                    continue
                try:
                    blobs = getter() or []
                    for blob in blobs:
                        cert_sha256.append(hashlib.sha256(blob).hexdigest())
                    if blobs:
                        signature_present = True
                except Exception:  # noqa: BLE001
                    continue
        result["signature_present"] = signature_present
        result["signing_cert_sha256"] = cert_sha256
        result["signature_note"] = (
            "signature_present only reports that signer certificate(s) exist; "
            "chain validity and APK signature verification are not performed here"
        )
    except Exception as exc:  # noqa: BLE001 - report, never crash the audit
        result["signing_cert_sha256_error"] = str(exc)

    manifest = apk.get_android_manifest_xml()
    exported, dangerous_flags = [], []
    if manifest is not None:
        ns = "{http://schemas.android.com/apk/res/android}"
        app = manifest.find("application")
        if app is not None:
            result["allow_backup"] = app.get(f"{ns}allowBackup")
            result["debuggable"] = app.get(f"{ns}debuggable")
            result["uses_cleartext_traffic"] = app.get(f"{ns}usesCleartextTraffic")
            result["network_security_config"] = app.get(f"{ns}networkSecurityConfig")
            for tag in ("activity", "service", "receiver", "provider"):
                for node in app.findall(tag):
                    name = node.get(f"{ns}name")
                    is_exported = node.get(f"{ns}exported")
                    has_intent_filter = any(
                        child.tag == "intent-filter" for child in node
                    )
                    if is_exported == "true" or (is_exported is None and has_intent_filter):
                        exported.append({"type": tag, "name": name, "explicit": is_exported == "true"})
        for perm in manifest.findall("uses-permission"):
            pname = perm.get("{http://schemas.android.com/apk/res/android}name", "")
            if pname in {
                "android.permission.READ_SMS",
                "android.permission.RECEIVE_SMS",
                "android.permission.SYSTEM_ALERT_WINDOW",
                "android.permission.REQUEST_INSTALL_PACKAGES",
                "android.permission.MANAGE_EXTERNAL_STORAGE",
            }:
                dangerous_flags.append(pname)

    result["exported_components"] = exported
    result["sensitive_permissions"] = dangerous_flags

    strings: list[str] = []
    try:
        with zipfile.ZipFile(path) as zf:
            names = zf.namelist()
            result["dex_files"] = [n for n in names if n.endswith(".dex")]
            result["native_libs"] = sorted(n for n in names if n.startswith("lib/") and n.endswith(".so"))
            result["asset_count"] = sum(1 for n in names if n.startswith("assets/"))
            for name in names:
                if name.endswith((".xml", ".json", ".js", ".properties", ".txt")) or name == "resources.arsc":
                    try:
                        strings.append(zf.read(name).decode("utf-8", "ignore"))
                    except Exception:  # noqa: BLE001
                        continue
    except zipfile.BadZipFile:
        result["zip_error"] = "not a valid zip"

    findings = []
    blob = "\n".join(strings)
    for label, pattern in SECRET_PATTERNS:
        for match in pattern.finditer(blob):
            findings.append({"kind": label, "excerpt": match.group(0)[:80]})
    result["heuristic_secret_findings"] = findings
    result["disclaimer"] = (
        "Static heuristic audit. Absence of findings does not prove security. "
        "No dynamic analysis, no data transmission outside the runner."
    )
    return result


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("--out", type=Path, default=None)
    args = parser.parse_args()
    if not args.apk.exists():
        print(f"APK not found: {args.apk}", file=sys.stderr)
        return 2
    try:
        result = audit_apk(args.apk)
    except Exception as exc:  # noqa: BLE001 - a report must always be produced
        result = {"available": False, "file": str(args.apk), "error": repr(exc)}
    text = json.dumps(result, indent=2, ensure_ascii=False) + "\n"
    if args.out:
        args.out.parent.mkdir(parents=True, exist_ok=True)
        args.out.write_text(text)
    else:
        sys.stdout.write(text)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
