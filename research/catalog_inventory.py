#!/usr/bin/env python3
"""Export declared Maven coordinates for OSV; not a resolved SBOM."""
import argparse
import json
import re
import tomllib
from pathlib import Path


def inventory(catalog):
    versions = catalog.get('versions', {})
    packages = set()
    unresolved = []
    for alias, lib in sorted(catalog.get('libraries', {}).items()):
        if isinstance(lib, str):
            parts = lib.split(':')
            module, version = (':'.join(parts[:2]), parts[2]) if len(parts) == 3 else (None, None)
        else:
            module = lib.get('module')
            if not module and lib.get('group') and lib.get('name'):
                module = lib['group'] + ':' + lib['name']
            version = lib.get('version')
            if isinstance(version, dict):
                version = versions.get(version.get('ref', ''))
        if not isinstance(module, str) or not re.fullmatch(r'[\w.-]+:[\w.-]+', module) or not isinstance(version, str) or not re.fullmatch(r'[0-9][\w.-]*', version):
            unresolved.append(alias)
            continue
        packages.add((module, version))
    return {'queries': [{'package': {'ecosystem': 'Maven', 'name': name}, 'version': version} for name, version in sorted(packages)], 'unresolved_aliases': unresolved, 'scope': 'declared direct libraries only; BOM, plugins and transitive resolution are excluded'}


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('catalog', type=Path)
    args = p.parse_args()
    print(json.dumps(inventory(tomllib.loads(args.catalog.read_text(encoding='utf-8'))), indent=2))


if __name__ == '__main__':
    main()
