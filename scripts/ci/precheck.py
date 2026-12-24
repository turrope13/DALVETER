#!/usr/bin/env python3
"""DALVETER pre-push checker (ACCELERATION ENGINE, level A).

Usage:
  precheck.py --staged              # files staged for the next commit
  precheck.py --last-commit         # files of HEAD
  precheck.py --range origin/main..HEAD
  precheck.py file1.kt file2.xml    # explicit files

Checks (fast, no network, no full compilation):
  1. git diff --check (whitespace/conflict markers) over the change set
  2. XML well-formedness (ElementTree)
  3. JSON well-formedness (json module)
  4. YAML well-formedness (PyYAML if available)
  5. Kotlin syntax pass via ktlint binary if present (syntax-level
     messages FAIL; style messages are reported as warnings only)
  6. Resource reference check: R.drawable.X / R.raw.X referenced from
     changed Kotlin files must exist under app/src/main/res
  7. Gradle property sanity (dalveterNativeAi must be true/false)

This is NOT a substitute for compilation or tests: it only catches the
class of trivial breakage that previously burned six CI runs.
Exit codes: 0 = pass (warnings allowed), 1 = failure, 2 = usage error.
"""
from __future__ import annotations

import argparse
import json
import os
import re
import shutil
import subprocess
import sys
import xml.etree.ElementTree as ET

REPO_ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
KTLINT_CANDIDATES = [
    os.path.expanduser("~/.cache/dalveter-lab/tools/ktlint"),
    shutil.which("ktlint") or "",
]

CONFLICT_MARKERS = re.compile(r"^(<{7}|={7}|>{7})( |$)")
DRAWABLE_REF = re.compile(r"\bR\.drawable\.([A-Za-z0-9_]+)")
RAW_REF = re.compile(r"\bR\.raw\.([A-Za-z0-9_]+)")
NATIVE_AI_FLAG = re.compile(r"dalveterNativeAi[\"']?\s*[:=]\s*[\"']?([A-Za-z0-9]+)")

# Pitfalls actually hit in this project — cheap pattern guards for classes of
# errors that only a full compile would otherwise catch (level A remains a
# supplement to compilation, never a replacement).
KNOWN_MISTAKES = [
    (
        re.compile(r"androidx\.compose\.ui\.platform\.CompositionLocalProvider"),
        "CompositionLocalProvider lives in androidx.compose.runtime, not .ui.platform",
    ),
]


try:
    import tree_sitter  # type: ignore
    import tree_sitter_kotlin  # type: ignore

    _TS_LANG = tree_sitter.Language(tree_sitter_kotlin.language())
    _TS_PARSER = tree_sitter.Parser(_TS_LANG)
except Exception:  # optional dependency
    _TS_PARSER = None

# Compose-scope heuristics (tree-sitter AST): heuristics, NOT a type checker (§5).
_COMPOSABLE_ANNS = {"Composable", "androidx.compose.runtime.Composable"}
_STATE_DELEGATES = {"remember", "mutableStateOf", "mutableIntStateOf", "mutableStateListOf"}
_COMPOSABLE_CALL_HINTS = {"remember", "mutableStateOf", "mutableIntStateOf", "derivedStateOf", "LaunchedEffect", "rememberCoroutineScope"}
# Canonical Compose components: calling them from a plain function is always a compile error (§5).
_HARD_COMPOSABLE = {
    "Text", "Row", "Column", "Box", "Spacer", "Icon", "Surface", "Card", "Button",
    "TextButton", "OutlinedButton", "IconButton", "Image", "Canvas", "LazyColumn",
    "LazyRow", "AlertDialog", "Divider", "HorizontalDivider", "TextField",
    "OutlinedTextField", "BasicTextField", "Scaffold", "TopAppBar", "FloatingActionButton",
}


def check_known_mistakes(files: list[str]) -> None:
    for f in files:
        if not f.endswith((".kt", ".kts")):
            continue
        path = os.path.join(REPO_ROOT, f)
        if not os.path.isfile(path):
            continue
        with open(path, encoding="utf-8", errors="replace") as fh:
            for i, line in enumerate(fh, 1):
                for pattern, hint in KNOWN_MISTAKES:
                    if pattern.search(line):
                        failures.append(f"{f}:{i}: known pitfall — {hint}")

failures: list[str] = []
warnings: list[str] = []


def run_git(*args: str) -> str:
    out = subprocess.run(
        ["git", *args], cwd=REPO_ROOT, capture_output=True, text=True, check=True
    )
    return out.stdout


def collect_files(args: argparse.Namespace) -> list[str]:
    if args.range:
        out = run_git("diff", "--name-only", "--diff-filter=d", args.range)
    elif args.staged:
        out = run_git("diff", "--cached", "--name-only", "--diff-filter=d")
    elif args.last_commit:
        out = run_git("show", "--name-only", "--format=", "HEAD")
    elif args.files:
        return args.files
    else:
        out = run_git("diff", "--name-only", "--diff-filter=d", "HEAD")
        out += run_git("diff", "--cached", "--name-only", "--diff-filter=d")
    return [l.strip() for l in out.splitlines() if l.strip()]


def check_whitespace(files: list[str]) -> None:
    args = ["diff", "--check"]
    if args_staged_flag:
        args.append("--cached")
    res = subprocess.run(["git", *args], cwd=REPO_ROOT, capture_output=True, text=True)
    for line in (res.stdout + res.stderr).splitlines():
        if line.strip():
            failures.append(f"git diff --check: {line.strip()}")
    for f in files:
        path = os.path.join(REPO_ROOT, f)
        if not os.path.isfile(path):
            continue
        try:
            with open(path, encoding="utf-8", errors="replace") as fh:
                for i, line in enumerate(fh, 1):
                    if CONFLICT_MARKERS.match(line):
                        failures.append(f"{f}:{i}: conflict marker")
        except OSError as exc:
            warnings.append(f"{f}: unreadable ({exc})")


def check_xml(files: list[str]) -> None:
    for f in files:
        if not f.endswith(".xml"):
            continue
        path = os.path.join(REPO_ROOT, f)
        if not os.path.isfile(path):
            continue
        try:
            ET.parse(path)
        except ET.ParseError as exc:
            failures.append(f"{f}: XML parse error: {exc}")


def check_json(files: list[str]) -> None:
    for f in files:
        if not f.endswith(".json"):
            continue
        path = os.path.join(REPO_ROOT, f)
        if not os.path.isfile(path):
            continue
        try:
            with open(path, encoding="utf-8") as fh:
                json.load(fh)
        except (json.JSONDecodeError, OSError) as exc:
            failures.append(f"{f}: JSON error: {exc}")


def check_yaml(files: list[str]) -> None:
    try:
        import yaml  # type: ignore
    except ImportError:
        warnings.append("PyYAML not available — YAML checks skipped")
        return
    for f in files:
        if not (f.endswith(".yml") or f.endswith(".yaml")):
            continue
        path = os.path.join(REPO_ROOT, f)
        if not os.path.isfile(path):
            continue
        try:
            with open(path, encoding="utf-8") as fh:
                list(yaml.safe_load_all(fh))
        except Exception as exc:  # noqa: BLE001 — report any YAML failure
            failures.append(f"{f}: YAML error: {exc}")


STYLE_TAG = re.compile(r"\((standard|android|experimental|ktlint)[:\w-]*\)")
KTLINT_NOISE = ("Summary error count", "can be autocorrected", "WARN com.pinterest", "rule:")


def check_kotlin_syntax(files: list[str]) -> None:
    kt_files = [
        f for f in files if f.endswith((".kt", ".kts")) and os.path.isfile(os.path.join(REPO_ROOT, f))
    ]
    if not kt_files:
        return
    ktlint = next((c for c in KTLINT_CANDIDATES if c and os.path.isfile(c)), None)
    if not ktlint:
        warnings.append("ktlint not found — Kotlin syntax check skipped")
        return
    res = subprocess.run(
        [ktlint, "--relative", "--reporter=plain", *kt_files],
        cwd=REPO_ROOT, capture_output=True, text=True,
    )
    output = (res.stdout + res.stderr).strip()
    if not output:
        return
    style_count = 0
    syntax_hits: list[str] = []
    located = re.compile(r"^.+:\d+:\d+: .+")
    summary_line = re.compile(r"^[\w-]+:[\w-]+: \d+$")
    # Group output into blocks: each finding starts at a "file:line:col:" line and
    # may span continuation lines (the rule tag often lands at the very end of a
    # multi-line message quoting source code).
    blocks: list[list[str]] = []
    for line in output.splitlines():
        stripped = line.strip()
        if not stripped or any(n in stripped for n in KTLINT_NOISE) or summary_line.match(stripped):
            continue
        if located.match(stripped):
            blocks.append([stripped])
        elif blocks:
            blocks[-1].append(stripped)
    for block in blocks:
        if any(STYLE_TAG.search(l) for l in block):
            style_count += 1
        else:
            syntax_hits.append(block[0])
    for hit in syntax_hits[:20]:
        failures.append(f"kotlin syntax: {hit}")
    if len(syntax_hits) > 20:
        failures.append(f"kotlin syntax: … {len(syntax_hits) - 20} more parser errors")
    if style_count:
        warnings.append(
            f"ktlint style findings: {style_count} (project is not ktlint-formatted — not blocking; "
            f"first: {next((l for l in output.splitlines() if STYLE_TAG.search(l)), '')[:120]})"
        )


def check_resource_refs(files: list[str]) -> None:
    res_root = os.path.join(REPO_ROOT, "app", "src", "main", "res")
    if not os.path.isdir(res_root):
        warnings.append("app/src/main/res not found — resource check skipped")
        return
    existing_drawables = set()
    existing_raw = set()
    for entry in os.listdir(res_root):
        sub = os.path.join(res_root, entry)
        if not os.path.isdir(sub):
            continue
        if entry.startswith("drawable") or entry.startswith("mipmap"):
            for name in os.listdir(sub):
                existing_drawables.add(os.path.splitext(name)[0])
        elif entry == "raw":
            for name in os.listdir(sub):
                existing_raw.add(os.path.splitext(name)[0])
    for f in files:
        if not f.endswith((".kt", ".kts")):
            continue
        path = os.path.join(REPO_ROOT, f)
        if not os.path.isfile(path):
            continue
        with open(path, encoding="utf-8", errors="replace") as fh:
            text = fh.read()
        for name in DRAWABLE_REF.findall(text):
            if name not in existing_drawables:
                failures.append(f"{f}: R.drawable.{name} not found in res/")
        for name in RAW_REF.findall(text):
            if name not in existing_raw:
                failures.append(f"{f}: R.raw.{name} not found in res/raw/")


def check_gradle_flags(files: list[str]) -> None:
    for f in files:
        if not f.endswith((".kts", ".gradle", ".yml", ".yaml", ".properties")):
            continue
        path = os.path.join(REPO_ROOT, f)
        if not os.path.isfile(path):
            continue
        with open(path, encoding="utf-8", errors="replace") as fh:
            for i, line in enumerate(fh, 1):
                for match in NATIVE_AI_FLAG.finditer(line):
                    if match.group(1) not in ("true", "false"):
                        failures.append(
                            f"{f}:{i}: dalveterNativeAi must be true/false, got {match.group(1)!r}"
                        )


args_staged_flag = False


def _ts_parse(path: str):
    if _TS_PARSER is None:
        return None
    full = os.path.join(REPO_ROOT, path)
    try:
        with open(full, "rb") as fh:
            data = fh.read()
        # tree-sitter-kotlin grammar requires `catch` on the same line as the
        # closing brace of try/…; join continuation lines in the parse COPY only.
        data = re.sub(rb"\n(\s*)catch \(", b" catch (", data)
        return _TS_PARSER.parse(data)
    except OSError:
        return None


def _is_composable_annotated(fn) -> bool:
    mods = next((c for c in fn.children if c.type == "modifiers"), None)
    if mods is None:
        return False
    for ann in mods.children:
        if ann.type != "annotation":
            continue
        text = ann.text.decode("utf-8", "replace") if ann.text else ""
        if any(a in text for a in _COMPOSABLE_ANNS):
            return True
    return False


def _collect_call_names(node, out: set) -> None:
    if node.type == "call_expression":
        fn = next((c for c in node.children if c.type == "identifier"), None)
        if fn is not None and fn.text:
            out.add(fn.text.decode("utf-8", "replace"))
    for child in node.children:
        _collect_call_names(child, out)


def _walk(node):
    for child in node.children:
        yield child
        yield from _walk(child)


def check_compose_scope(files: list[str]) -> None:
    """Heuristic AST checks for the defect classes that burned CI runs #135/#136:
    orphaned @Composable annotations, composable calls in plain functions,
    duplicate signatures, and remember-state referenced from another function.
    NOT a type checker; does not replace compilation (§5)."""
    if _TS_PARSER is None:
        warnings.append("tree-sitter-kotlin not installed — compose-scope checks skipped")
        return
    for path in files:
        if not path.endswith(".kt"):
            continue
        tree = _ts_parse(path)
        if tree is None:
            continue
        if tree.root_node.has_error:
            failures.append(f"{path}: kotlin AST parse error (tree-sitter)")
            continue
        fns = []
        for node in tree.root_node.children:
            if node.type != "function_declaration":
                continue
            ident = node.child_by_field_name("name")
            if ident is not None and ident.text:
                fns.append((node, ident.text.decode("utf-8", "replace")))
        composable_fns = {name for node, name in fns if _is_composable_annotated(node)}
        plain_fns = [(node, name) for node, name in fns if name not in composable_fns]
        # Imported and file-declared types are constructors/classes, not composable calls.
        classish = {
            "Regex", "String", "Char", "Byte", "Short", "Int", "Long", "Float", "Double",
            "Boolean", "List", "MutableList", "Map", "MutableMap", "Set", "MutableSet",
            "Pair", "Triple", "ArrayList", "HashMap", "HashSet", "BigDecimal", "BigInteger",
        }
        for node in tree.root_node.children:
            if node.type == "import" and node.text:
                classish.add(node.text.decode("utf-8", "replace").rsplit(".", 1)[-1])
            if node.type in ("class_declaration", "object_declaration", "enum_class", "interface") and node.text:
                head = node.text.decode("utf-8", "replace").split()
                if len(head) > 1:
                    classish.add(head[1])
            if node.type == "property_declaration":
                pass
        for node, _name in fns:
            for sub in _walk(node):
                if sub.type in ("class_declaration", "object_declaration") and sub.text:
                    head = sub.text.decode("utf-8", "replace").split()
                    if len(head) > 1:
                        classish.add(head[1])
        seen = {}
        for node, name in fns:
            params = next((c for c in node.children if c.type == "function_value_parameters"), None)
            count = sum(1 for c in params.children if c.type == "parameter") if params is not None else 0
            key = (name, count)
            if key in seen:
                failures.append(
                    f"{path}:{node.start_point[0] + 1}: duplicate fun signature '{name}' "
                    f"({count} params) — also at line {seen[key]}"
                )
            else:
                seen[key] = node.start_point[0] + 1
        for node, name in plain_fns:
            body = next((c for c in node.children if c.type == "function_body"), None)
            if body is None:
                continue
            calls = set()
            _collect_call_names(body, calls)
            bad = sorted(calls & composable_fns)
            if bad:
                failures.append(
                    f"{path}:{node.start_point[0] + 1}: '{name}' calls @Composable {bad[:3]} "
                    "but is not marked @Composable"
                )
            hard = sorted(calls & _HARD_COMPOSABLE)
            if hard:
                failures.append(
                    f"{path}:{node.start_point[0] + 1}: '{name}' calls Compose {hard[:3]} "
                    "but is not marked @Composable (would fail compilation)"
                )
                continue
            compose_style = {
                c for c in calls
                if c in _COMPOSABLE_CALL_HINTS or (c[:1].isupper() and c not in classish)
            }
            if compose_style and not bad:
                warnings.append(
                    f"{path}:{node.start_point[0] + 1}: '{name}' looks composable "
                    f"({sorted(compose_style)[:3]}) but has no @Composable — verify binding"
                )
        for node, name in fns:
            if name not in composable_fns:
                continue
            body = next((c for c in node.children if c.type == "function_body"), None)
            if body is None:
                continue
            calls = set()
            _collect_call_names(body, calls)
            nav_bases = {
                n.text.decode("utf-8", "replace")
                for n in _walk(body)
                if n.type == "identifier" and n.text and n.text[:1].isupper()
            }
            compose_style = (calls & _COMPOSABLE_CALL_HINTS) | {
                c for c in calls if c[:1].isupper()
            } | nav_bases
            if not compose_style:
                warnings.append(
                    f"{path}:{node.start_point[0] + 1}: @Composable '{name}' contains no "
                    "composable-style calls — possibly an orphaned annotation"
                )
        # Duplicate or conflicting imports (CI #141 class).
        seen_imports = {}
        for node in tree.root_node.children:
            if node.type != "import" or not node.text:
                continue
            text = node.text.decode("utf-8", "replace")
            simple = text.rsplit(".", 1)[-1]
            if text in seen_imports:
                failures.append(
                    f"{path}:{node.start_point[0] + 1}: duplicate import '{text}' (first at line {seen_imports[text]})"
                )
            elif simple in seen_imports:
                failures.append(
                    f"{path}:{node.start_point[0] + 1}: conflicting import name '{simple}' "
                    f"(also imported at line {seen_imports[simple]})"
                )
            else:
                seen_imports[text] = node.start_point[0] + 1
        # @Composable calls inside a Canvas/DrawScope lambda (e.g. MaterialTheme) fail compilation.
        for node, name in fns:
            body = next((c for c in node.children if c.type == "function_body"), None)
            if body is None:
                continue
            for call in _walk(body):
                if call.type != "call_expression":
                    continue
                lambdas = [c for c in call.children if c.type in ("annotated_lambda", "lambda_literal", "function_literal")]
                if not lambdas:
                    continue
                # callee: direct identifier, or inner call_expression (Canvas(mod) { … } nesting)
                callee = next((c for c in call.children if c.type == "identifier"), None)
                if callee is None:
                    inner_call = next((c for c in call.children if c.type == "call_expression"), None)
                    if inner_call is not None:
                        callee = next((c for c in inner_call.children if c.type == "identifier"), None)
                if callee is None or not callee.text:
                    continue
                if callee.text.decode("utf-8", "replace") not in ("Canvas", "drawWithCache"):
                    continue
                for lam in lambdas:
                    inner = set()
                    _collect_call_names(lam, inner)
                    # Navigation bases count too: MaterialTheme.colorScheme is not a call.
                    for ident in _walk(lam):
                        if ident.type == "identifier" and ident.text:
                            inner.add(ident.text.decode("utf-8", "replace"))
                    bad_inner = sorted((inner & _HARD_COMPOSABLE) | (inner & {"MaterialTheme"}))
                    if bad_inner:
                        failures.append(
                            f"{path}:{call.start_point[0] + 1}: '{name}' calls {bad_inner[:3]} inside "
                            "a Canvas/DrawScope lambda — @Composable only from composable context (hoist the value)"
                        )
        state_owner = {}
        for node, name in fns:
            for prop in _walk(node):
                if prop.type != "property_declaration":
                    continue
                deleg = next((c for c in prop.children if c.type == "property_delegate"), None)
                if deleg is None or deleg.text is None:
                    continue
                dtext = deleg.text.decode("utf-8", "replace")
                if not any(d in dtext for d in _STATE_DELEGATES):
                    continue
                vdecl = next((c for c in prop.children if c.type == "variable_declaration"), None)
                if vdecl is None or vdecl.text is None:
                    continue
                state_owner[vdecl.text.decode("utf-8", "replace").strip()] = name
        if state_owner:
            for node, name in plain_fns:
                body = next((c for c in node.children if c.type == "function_body"), None)
                if body is None:
                    continue
                # Local names (parameters, local var/val) shadow foreign state — not leaks.
                params = next((c for c in node.children if c.type == "function_value_parameters"), None)
                locals_ = set()
                if params is not None:
                    for ident in _walk(params):
                        if ident.type == "identifier" and ident.text:
                            locals_.add(ident.text.decode("utf-8", "replace"))
                for sub in _walk(body):
                    if sub.type == "property_declaration":
                        for vd in _walk(sub):
                            if vd.type == "variable_declaration" and vd.text:
                                locals_.add(vd.text.decode("utf-8", "replace").strip())
                    if sub.type == "catch_parameter" and sub.text:
                        locals_.add(sub.text.decode("utf-8", "replace").split(":")[0].strip())
                refs = set()
                for n in _walk(body):
                    if n.type != "identifier" or not n.text:
                        continue
                    # Member access (error.message, from.latitude) — base only, skip the member.
                    parent = n.parent
                    if parent is not None and parent.type == "navigation_expression":
                        first_ident = next(
                            (c for c in parent.children if c.type == "identifier"), None
                        )
                        if first_ident is not n:
                            continue
                    refs.add(n.text.decode("utf-8", "replace"))
                leaked = sorted(
                    r for r in refs & set(state_owner)
                    if state_owner[r] != name and r not in locals_
                )
                if leaked:
                    failures.append(
                        f"{path}:{node.start_point[0] + 1}: '{name}' references remember-state "
                        f"{leaked[:3]} declared in '{state_owner[leaked[0]]}' — scope leak (pass as parameter)"
                    )


def main() -> int:
    global args_staged_flag
    parser = argparse.ArgumentParser(description="DALVETER pre-push checker")
    parser.add_argument("--staged", action="store_true")
    parser.add_argument("--last-commit", action="store_true")
    parser.add_argument("--range", default=None)
    parser.add_argument("files", nargs="*")
    ns = parser.parse_args()
    args_staged_flag = bool(ns.staged)

    files = collect_files(ns)
    if not files:
        print("precheck: no changed files — nothing to do")
        return 0
    print(f"precheck: {len(files)} changed file(s)")
    for f in files:
        print(f"  - {f}")

    check_whitespace(files)
    check_xml(files)
    check_json(files)
    check_yaml(files)
    check_kotlin_syntax(files)
    check_resource_refs(files)
    check_gradle_flags(files)
    check_known_mistakes(files)
    check_compose_scope(files)

    for w in warnings:
        print(f"WARN  {w}")
    if failures:
        print(f"\nprecheck: FAIL ({len(failures)} problem(s))")
        for f in failures:
            print(f"  x {f}")
        return 1
    print("\nprecheck: PASS (syntax-level checks only — compilation/tests still required)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
