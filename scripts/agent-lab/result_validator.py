"""Objective result checks — never trust model self-report (§4/§7)."""
import json, py_compile, tempfile
from pathlib import Path

def validate_python_file(path: Path) -> dict:
    if not path.exists():
        return {"ok": False, "reason": "missing"}
    try:
        py_compile.compile(str(path), doraise=True, cfile=os.devnull if False else None)
    except Exception as e:
        # py_compile with cfile None writes __pycache__; use compile() instead
        try:
            compile(path.read_text(encoding="utf-8"), str(path), "exec")
        except Exception as e2:
            return {"ok": False, "reason": f"syntax: {e2}"}
    return {"ok": True}

def validate_python_function(path: Path, fn: str, cases: list) -> dict:
    """Exec the file and run assertion cases: [(args_tuple, expected), ...]."""
    if not path.exists():
        return {"ok": False, "reason": "missing"}
    src = path.read_text(encoding="utf-8")
    try:
        compile(src, str(path), "exec")
    except Exception as e:
        return {"ok": False, "reason": f"syntax: {e}"}
    ns = {}
    try:
        exec(compile(src, str(path), "exec"), ns)
    except Exception as e:
        return {"ok": False, "reason": f"exec: {e}"}
    f = ns.get(fn)
    if not callable(f):
        return {"ok": False, "reason": f"no function {fn}"}
    for args, expected in cases:
        got = f(*args)
        if got != expected:
            return {"ok": False, "reason": f"{fn}{args}={got!r} != {expected!r}"}
    return {"ok": True, "cases": len(cases)}

def validate_json_file(path: Path) -> dict:
    if not path.exists():
        return {"ok": False, "reason": "missing"}
    try:
        json.loads(path.read_text(encoding="utf-8"))
        return {"ok": True}
    except Exception as e:
        return {"ok": False, "reason": str(e)}

import os  # noqa: E402  (used above)
