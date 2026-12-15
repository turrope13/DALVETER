#!/usr/bin/env python3
"""Resolve direct Compose BOM entries from an explicitly supplied Maven POM, without Gradle."""
import json
import re
import sys
import tomllib
import xml.etree.ElementTree as ET
from pathlib import Path
from catalog_inventory import inventory

NS = {"m": "http://maven.apache.org/POM/4.0.0"}

def resolve(catalog, pom):
    root = ET.fromstring(pom)
    expected = catalog["versions"]["composeBom"]
    def field(node, key):
        return node.findtext("m:"+key, namespaces=NS)
    if (field(root, "groupId"), field(root, "artifactId"), field(root, "version")) != ("androidx.compose", "compose-bom", expected):
        raise ValueError("Unexpected BOM identity")
    versions = {}
    for dep in root.findall("m:dependencyManagement/m:dependencies/m:dependency", NS):
        group, name, version = (field(dep, k) for k in ("groupId", "artifactId", "version"))
        if group and name and version and re.fullmatch(r"[0-9][A-Za-z0-9.-]*", version):
            key = group+":"+name
            if key in versions and versions[key] != version:
                raise ValueError("Conflicting versions for "+key)
            versions[key] = version
    result = inventory(catalog)
    pending = []
    for alias in result["unresolved_aliases"]:
        entry = catalog["libraries"][alias]
        module = entry.get("module") if isinstance(entry, dict) else None
        if module and module.startswith("androidx.compose.") and "version" not in entry and module in versions:
            result["queries"].append({"package":{"ecosystem":"Maven","name":module},"version":versions[module]})
        else:
            pending.append(alias)
    result["unresolved_aliases"] = pending
    result["scope"] = "declared direct libraries plus explicit Compose BOM entries; excludes transitive resolution and plugins"
    return result

if __name__ == "__main__":
    catalog = tomllib.loads(Path(sys.argv[1]).read_text(encoding="utf-8"))
    print(json.dumps(resolve(catalog, Path(sys.argv[2]).read_bytes()), indent=2))
