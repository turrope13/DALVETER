#!/usr/bin/env python3
"""Read-only inventory of direct Gradle requirements, not a resolver or build certificate."""
import argparse
import hashlib
import json
import os
import re
import tomllib
from pathlib import Path

SAFE = re.compile(r"[A-Za-z0-9_.+-]+\Z")
HEX = re.compile(r"[a-f0-9]{40}\Z")
AGP = "com.android.application"

def version(entry, versions):
    v = entry.get("version")
    return versions[v["ref"]] if isinstance(v, dict) else v

def coordinates(catalog):
    data = tomllib.loads(catalog.read_text(encoding="utf-8"))
    versions = data["versions"]
    out = []
    for alias, entry in sorted(data.get("plugins", {}).items()):
        plugin = entry["id"]
        v = version(entry, versions)
        out.append(("plugin-marker", alias, plugin, plugin+".gradle.plugin", v))
        if plugin == AGP:
            out.append(("plugin-implementation", alias, "com.android.tools.build", "gradle", v))
    for alias, entry in sorted(data.get("libraries", {}).items()):
        group, artifact = entry["module"].split(":")
        out.append(("library", alias, group, artifact, version(entry, versions)))
    return out

def safe_part(s):
    if not isinstance(s, str) or not SAFE.fullmatch(s) or s in {".", ".."}:
        raise ValueError(f"Unsupported coordinate: {s!r}")
    return s

def digest(file):
    h = hashlib.sha1()
    with file.open("rb") as f:
        for block in iter(lambda: f.read(1024*1024), b""):
            h.update(block)
    return h.hexdigest()

def inventory(catalog, cache):
    rows = []
    for kind, alias, group, artifact, v in coordinates(catalog):
        safe_part(group); safe_part(artifact)
        base = cache / group / artifact
        row = dict(kind=kind, alias=alias, coordinate=f"{group}:{artifact}:{v or '(BOM-managed)'}", files=[], status="BOM_MANAGED")
        if v is not None:
            directory = base / safe_part(v)
            row["status"] = "MISSING"
            if directory.is_dir() and not any(p.is_symlink() for p in (cache,cache/group,base,directory)):
                for folder in sorted(directory.iterdir()):
                    if not folder.is_dir() or folder.is_symlink() or not HEX.fullmatch(folder.name): continue
                    for p in sorted(folder.iterdir()):
                        if not p.is_file() or p.is_symlink() or not p.name.startswith(artifact+"-"): continue
                        if p.suffix not in {".pom", ".module", ".jar", ".aar"}: continue
                        row["files"].append(dict(name=p.name, bytes=p.stat().st_size, sha1_matches=digest(p)==folder.name))
                files = row["files"]
                good = [f for f in files if f["sha1_matches"]]
                meta = any(f["name"].endswith((".pom", ".module")) for f in good)
                binary = any(f["name"].endswith((".jar", ".aar")) and not f["name"].endswith(("-sources.jar","-javadoc.jar")) for f in good)
                metadata_only = kind == "plugin-marker" or alias.endswith("-bom")
                if any(not f["sha1_matches"] for f in files): row["status"] = "HASH_MISMATCH"
                elif meta and (binary or metadata_only): row["status"] = "DIRECT_FILES_PRESENT"
                elif files: row["status"] = "PARTIAL"
        rows.append(row)
    counts = {s:sum(r["status"]==s for r in rows) for s in ("MISSING","PARTIAL","HASH_MISMATCH","DIRECT_FILES_PRESENT","BOM_MANAGED")}
    return dict(counts=counts, direct_requirements=rows, transitive_resolution_verified=False, android_build_confirmed=False)

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--catalog",type=Path, default=Path(__file__).resolve().parents[2]/"gradle/libs.versions.toml")
    p.add_argument("--gradle-home",type=Path, default=Path(os.environ.get("GRADLE_USER_HOME",Path.home()/".gradle")))
    a=p.parse_args()
    report=inventory(a.catalog,a.gradle_home/"caches/modules-2/files-2.1")
    print(json.dumps(report,indent=2,ensure_ascii=False))
    return 2 if any(report["counts"][k] for k in ("MISSING","PARTIAL","HASH_MISMATCH")) else 0

if __name__ == "__main__":
    raise SystemExit(main())
