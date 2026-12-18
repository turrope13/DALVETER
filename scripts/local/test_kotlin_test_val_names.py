#!/usr/bin/env python3
"""Reject duplicate val names in the same Kotlin function scope (Conflicting declarations)."""
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[2] / "app/src/test"
FUN = re.compile(r"\bfun\s+(\w+)\s*\(")
VAL = re.compile(r"\bval\s+(\w+)\s*=")
STRING = re.compile(r'"(?:\\.|[^"\\])*"')


def code_line(line: str) -> str:
    return STRING.sub('""', line.split("//", 1)[0])


def function_bodies(text: str) -> list[tuple[str, list[str]]]:
    lines = text.splitlines()
    out: list[tuple[str, list[str]]] = []
    i = 0
    while i < len(lines):
        match = FUN.search(lines[i])
        if not match:
            i += 1
            continue
        name = match.group(1)
        j = i
        while j < len(lines) and "{" not in code_line(lines[j]):
            j += 1
        if j >= len(lines):
            break
        depth = 0
        body: list[str] = []
        while j < len(lines):
            depth += code_line(lines[j]).count("{") - code_line(lines[j]).count("}")
            body.append(lines[j])
            j += 1
            if depth <= 0:
                break
        out.append((name, body))
        i = j
    return out


def scope_duplicates(body: list[str]) -> list[str]:
    """Flag duplicate vals in the function body itself (depth 1), not if/else or lambdas."""
    depth = 0
    counts: dict[str, int] = {}
    dupes: list[str] = []
    for line in body:
        stripped = code_line(line)
        if depth == 1:
            for match in VAL.finditer(stripped):
                name = match.group(1)
                counts[name] = counts.get(name, 0) + 1
                if counts[name] == 2:
                    dupes.append(name)
        depth += stripped.count("{") - stripped.count("}")
    return dupes


def main() -> None:
    dupes: list[str] = []
    for path in sorted(ROOT.rglob("*.kt")):
        text = path.read_text(encoding="utf-8")
        rel = path.relative_to(ROOT.parents[2])
        for name, body in function_bodies(text):
            for val in scope_duplicates(body):
                dupes.append(f"{rel} fun {name}() val {val}")
    if dupes:
        raise SystemExit("FAIL conflicting test vals:\n" + "\n".join(dupes))
    print("PASS no conflicting val names in Kotlin test function scopes")


if __name__ == "__main__":
    main()
