#!/usr/bin/env python3
"""CI-ready audit tool for the DALVETER Knowledge Encyclopedia catalog & CC photos.

Validates:
1. catalog-v1.json structure, revision, unique IDs, required fields, valid categories.
2. photo-credits.json parity with catalog imageAssetPath & strict KnowledgePhotoMetadata.kt rules:
   - assetPath == "knowledge/photos/<64-hex-sha256>.webp"
   - file exists on disk and actual SHA-256 matches metadata sha256
   - identityReviewed == True
   - license in allowed CC set & licenseUrl matches canonical creativecommons.org pattern
   - non-blank author, description, transformations, https sourceUrl & originalUrl
3. --self-test mode for isolated CI verification.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import re
import sys
import tempfile
from pathlib import Path
from urllib.parse import urlparse

ALLOWED_CATEGORIES = {
    "FISH", "BIRDS", "MAMMALS", "PLANTS", "TRACKS", "GEAR", "GUIDES",
    "SEASONAL", "SAFETY", "REGULATIONS", "FUNGI", "INSECTS",
    "ARACHNIDS", "AMPHIBIANS", "REPTILES",
}

ALLOWED_LICENSES = {
    "CC-BY-SA-2.5": r"/licenses/by-sa/2\.5(?:/deed\.[a-zA-Z-]+)?/?$",
    "CC-BY-2.5": r"/licenses/by/2\.5(?:/deed\.[a-zA-Z-]+)?/?$",
    "CC-BY-SA-3.0-NL": r"/licenses/by-sa/3\.0/nl(?:/deed\.[a-zA-Z-]+)?/?$",
    "CC-BY-SA-3.0-DE": r"/licenses/by-sa/3\.0/de(?:/deed\.[a-zA-Z-]+)?/?$",
    "CC-BY-SA-2.0-DE": r"/licenses/by-sa/2\.0/de(?:/deed\.[a-zA-Z-]+)?/?$",
    "Public-domain": r"/publicdomain/mark/1\.0/?$",
    "CC0-1.0": r"/publicdomain/zero/1\.0(?:/deed\.[a-zA-Z-]+)?/?$",
    "CC-BY-2.0": r"/licenses/by/2\.0(?:/deed\.[a-zA-Z-]+)?/?$",
    "CC-BY-SA-2.0": r"/licenses/by-sa/2\.0(?:/deed\.[a-zA-Z-]+)?/?$",
    "CC-BY-3.0": r"/licenses/by/3\.0(?:/deed\.[a-zA-Z-]+)?/?$",
    "CC-BY-4.0": r"/licenses/by/4\.0(?:/deed\.[a-zA-Z-]+)?/?$",
    "CC-BY-SA-3.0": r"/licenses/by-sa/3\.0(?:/deed\.[a-zA-Z-]+)?/?$",
    "CC-BY-SA-4.0": r"/licenses/by-sa/4\.0(?:/deed\.[a-zA-Z-]+)?/?$",
}

SHA256_RE = re.compile(r"^[a-f0-9]{64}$")


def _is_https_url(value: object) -> bool:
    if not isinstance(value, str) or not value.strip():
        return False
    parsed = urlparse(value.strip())
    return parsed.scheme == "https" and bool(parsed.netloc)


def _validate_photo_record(
    article_id: str,
    record: dict,
    assets_root: Path,
    errors: list[str],
    referenced_files: set[str],
) -> None:
    for field in ("assetPath", "sha256", "author", "license", "sourceUrl", "originalUrl", "licenseUrl", "description", "transformations"):
        val = record.get(field)
        if not isinstance(val, str) or not val.strip():
            errors.append(f"[{article_id}] Missing or blank photo credit field: {field}")
            return

    digest = record["sha256"]
    asset_path = record["assetPath"]
    if not SHA256_RE.match(digest):
        errors.append(f"[{article_id}] Invalid sha256 format: {digest}")
        return
    expected_path = f"knowledge/photos/{digest}.webp"
    if asset_path != expected_path:
        errors.append(f"[{article_id}] assetPath mismatch: {asset_path} != {expected_path}")
        return
    if record.get("identityReviewed") is not True:
        errors.append(f"[{article_id}] identityReviewed is not true")
        return

    lic = record["license"]
    if lic not in ALLOWED_LICENSES:
        errors.append(f"[{article_id}] Disallowed license: {lic}")
        return
    lic_parsed = urlparse(record["licenseUrl"])
    if (
        lic_parsed.scheme != "https"
        or lic_parsed.netloc != "creativecommons.org"
        or lic_parsed.query
        or lic_parsed.fragment
        or not re.match(ALLOWED_LICENSES[lic], lic_parsed.path)
    ):
        errors.append(f"[{article_id}] Invalid canonical licenseUrl for {lic}: {record['licenseUrl']}")
        return

    if not _is_https_url(record["sourceUrl"]) or not _is_https_url(record["originalUrl"]):
        errors.append(f"[{article_id}] sourceUrl or originalUrl is not a valid https URL")
        return

    disk_file = assets_root / asset_path
    if not disk_file.is_file():
        errors.append(f"[{article_id}] Missing .webp asset on disk: {asset_path}")
        return
    actual_sha = hashlib.sha256(disk_file.read_bytes()).hexdigest()
    if actual_sha != digest:
        errors.append(f"[{article_id}] SHA-256 mismatch for {asset_path}: actual={actual_sha} expected={digest}")
        return
    referenced_files.add(disk_file.name)


def audit_repository(repo_root: Path) -> dict:
    assets_root = repo_root / "app/src/main/assets"
    catalog_path = assets_root / "knowledge/catalog-v1.json"
    credits_path = assets_root / "knowledge/photo-credits.json"
    photos_dir = assets_root / "knowledge/photos"

    errors: list[str] = []
    warnings: list[str] = []

    if not catalog_path.is_file():
        return {"passed": False, "errors": [f"Missing catalog: {catalog_path}"], "warnings": []}
    if not credits_path.is_file():
        return {"passed": False, "errors": [f"Missing photo credits: {credits_path}"], "warnings": []}

    catalog = json.loads(catalog_path.read_text(encoding="utf-8"))
    credits = json.loads(credits_path.read_text(encoding="utf-8"))

    revision = catalog.get("revision")
    articles = catalog.get("articles", [])
    if not isinstance(revision, int) or revision < 1:
        errors.append(f"Invalid catalog revision: {revision}")
    if not isinstance(articles, list) or not articles:
        errors.append("Catalog articles list is empty or invalid")

    seen_ids: set[str] = set()
    by_category: dict[str, int] = {}
    photos_by_category: dict[str, int] = {}
    referenced_files: set[str] = set()
    articles_with_photo = 0

    for idx, art in enumerate(articles):
        art_id = art.get("id")
        if not isinstance(art_id, str) or not art_id.strip():
            errors.append(f"Article at index {idx} has missing/blank id")
            continue
        if art_id in seen_ids:
            errors.append(f"Duplicate article id: {art_id}")
        seen_ids.add(art_id)

        cat = art.get("category")
        if cat not in ALLOWED_CATEGORIES:
            errors.append(f"[{art_id}] Unknown category: {cat}")
        else:
            by_category[cat] = by_category.get(cat, 0) + 1

        for req in ("title", "summary", "body"):
            if not isinstance(art.get(req), str) or not art[req].strip():
                errors.append(f"[{art_id}] Missing/blank field: {req}")

        img_path = art.get("imageAssetPath")
        if img_path:
            articles_with_photo += 1
            if cat in ALLOWED_CATEGORIES:
                photos_by_category[cat] = photos_by_category.get(cat, 0) + 1
            credit = credits.get(art_id)
            if not isinstance(credit, dict):
                errors.append(f"[{art_id}] imageAssetPath set ({img_path}) but missing in photo-credits.json")
            else:
                if credit.get("assetPath") != img_path:
                    errors.append(f"[{art_id}] catalog imageAssetPath ({img_path}) != credit assetPath ({credit.get('assetPath')})")
                _validate_photo_record(art_id, credit, assets_root, errors, referenced_files)
                for g_idx, g_row in enumerate(credit.get("gallery", []) or []):
                    if isinstance(g_row, dict):
                        _validate_photo_record(f"{art_id}#gallery[{g_idx}]", g_row, assets_root, errors, referenced_files)

    # Check credits referencing non-existent article IDs
    for cid in credits:
        if cid not in seen_ids:
            warnings.append(f"photo-credits.json contains entry for unknown article id: {cid}")

    # Check orphan .webp files
    orphan_files = []
    if photos_dir.is_dir():
        for f in sorted(photos_dir.glob("*.webp")):
            if f.name not in referenced_files:
                orphan_files.append(f.name)
    if orphan_files:
        warnings.append(f"Found {len(orphan_files)} unreferenced .webp file(s) in knowledge/photos/")

    return {
        "passed": len(errors) == 0,
        "revision": revision,
        "total_articles": len(articles),
        "articles_with_verified_photo": articles_with_photo,
        "photo_coverage_percent": round(100.0 * articles_with_photo / len(articles), 1) if articles else 0.0,
        "credit_entries": len(credits),
        "by_category": dict(sorted(by_category.items())),
        "photos_by_category": dict(sorted(photos_by_category.items())),
        "error_count": len(errors),
        "warning_count": len(warnings),
        "errors": errors[:50],
        "warnings": warnings[:25],
    }


def run_self_test() -> int:
    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        photos_dir = root / "app/src/main/assets/knowledge/photos"
        photos_dir.mkdir(parents=True, exist_ok=True)
        payload = b"RIFF\x10\x00\x00\x00WEBPVP8 "
        digest = hashlib.sha256(payload).hexdigest()
        (photos_dir / f"{digest}.webp").write_bytes(payload)
        asset_path = f"knowledge/photos/{digest}.webp"

        valid_catalog = {
            "revision": 42,
            "articles": [
                {
                    "id": "fungi-test-boletus",
                    "title": "Белый гриб",
                    "category": "FUNGI",
                    "summary": "Трубчатый гриб.",
                    "body": "Подробное описание.",
                    "imageAssetPath": asset_path,
                }
            ],
        }
        valid_credits = {
            "fungi-test-boletus": {
                "assetPath": asset_path,
                "sha256": digest,
                "identityReviewed": True,
                "author": "Test Author",
                "license": "CC-BY-SA-4.0",
                "licenseUrl": "https://creativecommons.org/licenses/by-sa/4.0/",
                "sourceUrl": "https://commons.wikimedia.org/wiki/File:Test.jpg",
                "originalUrl": "https://upload.wikimedia.org/wikipedia/commons/test.jpg",
                "description": "Boletus edulis photo",
                "transformations": "Converted to WebP",
            }
        }
        (root / "app/src/main/assets/knowledge/catalog-v1.json").write_text(json.dumps(valid_catalog), encoding="utf-8")
        (root / "app/src/main/assets/knowledge/photo-credits.json").write_text(json.dumps(valid_credits), encoding="utf-8")

        res_ok = audit_repository(root)
        assert res_ok["passed"], f"Expected valid repo to pass: {res_ok}"

        mark = json.loads(json.dumps(valid_credits))
        record = mark["fungi-test-boletus"]
        record["license"] = "Public-domain"
        credit_file = root / "app/src/main/assets/knowledge/photo-credits.json"
        credit_file.write_text(json.dumps(mark), encoding="utf-8")
        assert not audit_repository(root)["passed"], "Mismatched deed accepted"
        record["licenseUrl"] = "https://creativecommons.org/publicdomain/mark/1.0/"
        credit_file.write_text(json.dumps(mark), encoding="utf-8")
        assert audit_repository(root)["passed"]
        credit_file.write_text(json.dumps(valid_credits), encoding="utf-8")

        # Case 2: corrupted SHA-256 on disk
        (photos_dir / f"{digest}.webp").write_bytes(payload + b"corrupt")
        res_bad_sha = audit_repository(root)
        assert not res_bad_sha["passed"] and any("SHA-256 mismatch" in e for e in res_bad_sha["errors"]), res_bad_sha

        # Restore bytes, break license
        (photos_dir / f"{digest}.webp").write_bytes(payload)
        bad_credits = json.loads(json.dumps(valid_credits))
        bad_credits["fungi-test-boletus"]["license"] = "ALL-RIGHTS-RESERVED"
        (root / "app/src/main/assets/knowledge/photo-credits.json").write_text(json.dumps(bad_credits), encoding="utf-8")
        res_bad_lic = audit_repository(root)
        assert not res_bad_lic["passed"] and any("Disallowed license" in e for e in res_bad_lic["errors"]), res_bad_lic

        # Duplicate article ID
        dup_catalog = json.loads(json.dumps(valid_catalog))
        dup_catalog["articles"].append(dup_catalog["articles"][0])
        (root / "app/src/main/assets/knowledge/catalog-v1.json").write_text(json.dumps(dup_catalog), encoding="utf-8")
        (root / "app/src/main/assets/knowledge/photo-credits.json").write_text(json.dumps(valid_credits), encoding="utf-8")
        res_dup = audit_repository(root)
        assert not res_dup["passed"] and any("Duplicate article id" in e for e in res_dup["errors"]), res_dup

    print(json.dumps({"self_test": "PASSED", "cases": 6}, ensure_ascii=False))
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description="Audit DALVETER knowledge catalog and CC photos.")
    parser.add_argument("--root", type=Path, default=Path("."), help="Repository root directory")
    parser.add_argument("--self-test", action="store_true", help="Run isolated unit self-tests")
    args = parser.parse_args()

    if args.self_test:
        return run_self_test()

    report = audit_repository(args.root)
    print(json.dumps(report, ensure_ascii=False, indent=2))
    return 0 if report["passed"] else 1


if __name__ == "__main__":
    sys.exit(main())
