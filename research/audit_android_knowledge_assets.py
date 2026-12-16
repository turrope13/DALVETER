#!/usr/bin/env python3
"""Audit checked-in Android encyclopedia assets; no Gradle, external requests or APK."""
import argparse
import hashlib
import json
import re
from pathlib import Path

PHOTO = re.compile(r"knowledge/photos/([a-f0-9]{64})\.webp")


def audit(assets):
    knowledge = assets / "knowledge"
    articles = json.loads((knowledge / "catalog-v1.json").read_text(encoding="utf-8"))["articles"]
    credits = json.loads((knowledge / "photo-credits.json").read_text(encoding="utf-8"))
    issues = []
    referenced = set()
    article_ids = set()
    covers = 0
    galleries = 0

    def verify(row):
        if not isinstance(row, dict):
            return None, "invalid-credit-row"
        path = row.get("assetPath")
        if not isinstance(path, str):
            return None, "invalid-photo-path"
        match = PHOTO.fullmatch(path)
        if not match or row.get("sha256") != match[1] or row.get("identityReviewed") is not True:
            return None, "photo-path-digest-or-review-mismatch"
        file = assets / path
        if not file.is_file() or file.is_symlink():
            return path, "missing-photo-file"
        if hashlib.sha256(file.read_bytes()).hexdigest() != match[1]:
            return path, "photo-bytes-digest-mismatch"
        return path, None

    for article in articles:
        aid = article["id"]
        if aid in article_ids:
            issues.append("duplicate-article-id")
        article_ids.add(aid)
        cover = article.get("imageAssetPath")
        if not cover:
            if aid in credits:
                issues.append("credit-without-catalog-cover")
            continue
        row = credits.get(aid)
        path, error = verify(row)
        if path != cover:
            issues.append("catalog-cover-does-not-match-credit")
        if error:
            issues.append(error)
        if path is not None:
            referenced.add(path)
        covers += 1
        if isinstance(row, dict):
            seen = {path}
            gallery = row.get("gallery", [])
            if not isinstance(gallery, list):
                issues.append("invalid-gallery")
                continue
            if len(gallery) > 31:
                issues.append("gallery-exceeds-runtime-limit")
            for photo in gallery:
                gallery_path, error = verify(photo)
                if error:
                    issues.append(error)
                if gallery_path in seen:
                    issues.append("duplicate-gallery-path")
                seen.add(gallery_path)
                if gallery_path is not None:
                    referenced.add(gallery_path)
                galleries += 1

    if set(credits) - article_ids:
        issues.append("credit-article-not-in-catalog")
    # Flag inventory drift for review; do not infer that unreferenced files are safe to remove.
    files = {p.relative_to(assets).as_posix() for p in (knowledge / "photos").glob("*.webp")}
    if files - referenced:
        issues.append("unreferenced-photo-file")
    return {"articles": len(articles), "covers": covers, "gallery_rows": galleries,
            "photo_files": len(files), "issues": sorted(issues)}


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--assets", type=Path, default=Path("app/src/main/assets"))
    result = audit(cli.parse_args().assets)
    print(json.dumps(result, ensure_ascii=False, sort_keys=True))
    return bool(result["issues"])


if __name__ == "__main__":
    raise SystemExit(main())
