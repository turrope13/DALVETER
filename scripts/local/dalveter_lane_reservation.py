"""Offline bookkeeping for DALVETER agent lanes. Never starts an agent or changes Git refs."""
import argparse
import json
import os
from pathlib import Path
import re
import sqlite3
import subprocess
import sys
from contextlib import closing

_TASK = re.compile(r"[a-z0-9][a-z0-9-]{0,63}\Z")
_PART = re.compile(r"[A-Za-z0-9_.-]{1,160}\Z")
_RESERVED = {"con", "prn", "aux", "nul", *(f"com{i}" for i in range(1, 10)),
             *(f"lpt{i}" for i in range(1, 10))}
_APP_ID = 0x444C564C
_REGULAR_MODES = {b"000000", b"100644", b"100755"}


class LaneError(ValueError):
    """Unsafe or unverified lane input."""


def _task(task):
    if not _TASK.fullmatch(task):
        raise LaneError("task must be 1–64 lowercase ASCII letters, digits or hyphens")


def _path(path):
    parts = path.split("/")
    if not 1 <= len(path) <= 1024 or any(
        not _PART.fullmatch(part) or part.endswith(".") or part.startswith("-")
        or part.lower() == ".git" or part.partition(".")[0].lower() in _RESERVED
        for part in parts
    ):
        raise LaneError("unsafe or unsupported repository path")
    return path


def _contains(prefix, target):
    return target == prefix or target.startswith(prefix + "/")


def _overlaps(a, b):
    a, b = a.lower(), b.lower()  # validation restricts paths to ASCII
    return _contains(a, b) or _contains(b, a)


def _no_case_aliases(paths):
    seen = {}
    for path in paths:
        parts = path.split("/")
        for i in range(1, len(parts) + 1):
            part = "/".join(parts[:i])
            if seen.setdefault(part.lower(), part) != part:
                raise LaneError("inconsistent letter case in repository path")


def _prefixes(paths):
    paths = tuple(paths)
    if not 1 <= len(paths) <= 64:
        raise LaneError("provide 1–64 explicit path prefixes")
    paths = tuple(sorted(map(_path, paths)))
    _no_case_aliases(paths)
    if any(_overlaps(a, b) for i, a in enumerate(paths) for b in paths[i + 1:]):
        raise LaneError("duplicate or overlapping prefixes in one list")
    return paths


def _git(repo, *args, allowed=(0,)):
    # A parent's GIT_DIR, pathspec rules, custom diff or partial-clone fetch
    # must not silently change what this local verification observes.
    env = {k: v for k, v in os.environ.items() if not k.startswith("GIT_")}
    env.update(GIT_CONFIG_NOSYSTEM="1", GIT_CONFIG_GLOBAL=os.devnull,
               GIT_NO_LAZY_FETCH="1", GIT_TERMINAL_PROMPT="0", LC_ALL="C")
    result = subprocess.run(
        ["git", "--no-replace-objects", "-c", "protocol.allow=never",
         "-c", "core.fsmonitor=false", "-C", str(repo), *args],
        env=env, capture_output=True, timeout=30, check=False,
    )
    if result.returncode not in allowed:
        raise LaneError(f"local Git check failed ({args[0]})")
    return result


def _worktree(repo):
    repo = Path(repo).resolve(strict=True)
    root = Path(os.fsdecode(_git(repo, "rev-parse", "--show-toplevel").stdout.rstrip(b"\n"))).resolve()
    if repo != root:
        raise LaneError("repo must be the root of its Git worktree")
    # Include the shared git-dir (a linked worktree can put it outside its root).
    git_dir = Path(os.fsdecode(_git(repo, "rev-parse", "--path-format=absolute",
                                   "--git-common-dir").stdout.rstrip(b"\n"))).resolve()
    return root, git_dir


def _commit(repo, sha):
    fmt = _git(repo, "rev-parse", "--show-object-format").stdout.strip()
    length = {b"sha1": 40, b"sha256": 64}.get(fmt)
    if length is None or len(sha) != length or not re.fullmatch(r"[a-f0-9]+", sha):
        raise LaneError("expected a full lowercase commit SHA for this repository")
    if _git(repo, "cat-file", "-t", sha).stdout != b"commit\n":
        raise LaneError("SHA is not a commit")


def _tree_scope(repo, sha, paths):
    # Compare requested path components against tracked spelling/mode, even when
    # an existing case alias is absent from the candidate's diff.
    expected = {}
    for path in paths:
        parts = path.split("/")
        for i in range(1, len(parts) + 1):
            part = "/".join(parts[:i])
            expected[part.lower()] = (part, i < len(parts) or expected.get(part.lower(), ("", False))[1])
    raw = _git(repo, "ls-tree", "-rtz", "--full-tree", sha).stdout
    for item in raw.split(b"\0"):
        if not item:
            continue
        meta, raw_path = item.split(b"\t", 1)
        entry = raw_path.decode("utf-8", errors="surrogateescape")
        match = expected.get(entry.casefold())
        if match is None:
            continue
        requested, must_be_dir = match
        if entry != requested:
            raise LaneError("tracked repository path uses different letter case")
        mode = meta.split()[0]
        if mode not in {b"040000", b"100644", b"100755"} or (must_be_dir and mode != b"040000"):
            raise LaneError("reservation touches a non-directory ancestor, symlink or submodule")


def _ledger_path(path, root, git_dir):
    path = Path(path)
    if not path.is_absolute() or path.is_symlink():
        raise LaneError("use an absolute non-symlink ledger path")
    path = path.resolve()
    if path.is_relative_to(root) or path.is_relative_to(git_dir):
        raise LaneError("keep the ledger outside the checkout and its Git data")
    if not path.parent.is_dir() or (path.exists() and not path.is_file()):
        raise LaneError("ledger requires an existing directory and regular file or unused name")
    if any(path.with_name(path.name + suffix).is_symlink() for suffix in ("-journal", "-wal", "-shm")):
        raise LaneError("refusing symlinked SQLite sidecar")
    return path


def _connect(path, readonly=False):
    conn = sqlite3.connect(path.as_uri() + ("?mode=ro" if readonly else "?mode=rwc"),
                           uri=True, isolation_level=None, timeout=10)
    try:
        conn.execute("PRAGMA trusted_schema=OFF")
        if not readonly:
            conn.execute("BEGIN IMMEDIATE")
        app_id = conn.execute("PRAGMA application_id").fetchone()[0]
        if app_id == 0 and not readonly and not conn.execute("SELECT 1 FROM sqlite_schema").fetchone():
            conn.execute("CREATE TABLE lane (task TEXT PRIMARY KEY, base TEXT NOT NULL, "
                         "approved TEXT NOT NULL, paths TEXT NOT NULL)")
            conn.execute(f"PRAGMA application_id={_APP_ID}")
        elif app_id != _APP_ID:
            raise LaneError("not a DALVETER lane ledger")
        return conn
    except BaseException:
        conn.close()
        raise


def reserve(repo, ledger, task, verified_base, approved, paths):
    """Record an operator-approved baseline and path scope. Exact retry is safe."""
    _task(task)
    approved, paths = _prefixes(approved), _prefixes(paths)
    if not all(any(_contains(prefix, path) for prefix in approved) for path in paths):
        raise LaneError("requested path not within an approved prefix (case-sensitive)")
    root, git_dir = _worktree(repo)
    _commit(root, verified_base)
    _tree_scope(root, verified_base, (*approved, *paths))
    ledger = _ledger_path(ledger, root, git_dir)
    approved_json, paths_json = json.dumps(approved), json.dumps(paths)
    try:
        with closing(_connect(ledger)) as conn:
            same = conn.execute("SELECT base, approved, paths FROM lane WHERE task=?", (task,)).fetchone()
            if same is not None and same != (verified_base, approved_json, paths_json):
                raise LaneError("task ID already has a different reservation")
            if same is None:
                for other, raw in conn.execute("SELECT task, paths FROM lane"):
                    occupied = _prefixes(json.loads(raw))
                    _no_case_aliases((*occupied, *paths))
                    if any(_overlaps(a, b) for a in occupied for b in paths):
                        raise LaneError(f"requested paths overlap task {other}")
                conn.execute("INSERT INTO lane VALUES (?,?,?,?)", (task, verified_base, approved_json, paths_json))
            conn.commit()
    except sqlite3.Error as exc:
        raise LaneError("cannot reserve in the local ledger") from exc
    return list(paths)


def verify(repo, ledger, task, verified_base, candidate):
    """Check the candidate's committed net diff only, using a read-only ledger."""
    _task(task)
    root, git_dir = _worktree(repo)
    ledger = _ledger_path(ledger, root, git_dir)
    _commit(root, verified_base)
    _commit(root, candidate)
    try:
        with closing(_connect(ledger, readonly=True)) as conn:
            row = conn.execute("SELECT base, paths FROM lane WHERE task=?", (task,)).fetchone()
    except sqlite3.Error as exc:
        raise LaneError("cannot read the local ledger") from exc
    if row is None or row[0] != verified_base:
        raise LaneError("task has no reservation for this verified baseline")
    paths = _prefixes(json.loads(row[1]))
    if _git(root, "merge-base", "--is-ancestor", verified_base, candidate, allowed=(0, 1)).returncode != 0:
        raise LaneError("candidate does not descend from the verified baseline")
    raw = _git(root, "diff", "--raw", "--no-abbrev", "-z", "--no-renames", "--no-ext-diff", "--no-textconv",
               "--no-relative", "--ignore-submodules=none", verified_base, candidate, "--").stdout
    fields = raw.split(b"\0")
    if fields.pop() != b"" or len(fields) % 2:
        raise LaneError("cannot parse committed Git diff")
    changed = []
    for meta, path_bytes in zip(fields[::2], fields[1::2]):
        cols = meta.removeprefix(b":").split()
        if not meta.startswith(b":") or len(cols) != 5 or cols[4] not in {b"A", b"D", b"M"} or any(
            mode not in _REGULAR_MODES for mode in cols[:2]
        ):
            raise LaneError("candidate changes a symlink, submodule or unsupported Git entry")
        try:
            path = _path(path_bytes.decode("ascii"))
        except UnicodeDecodeError as exc:
            raise LaneError("unsafe or unsupported repository path") from exc
        if not any(_contains(prefix, path) for prefix in paths):
            raise LaneError(f"candidate changes path outside reservation: {path}")
        changed.append(path)
    _no_case_aliases((*paths, *changed))
    for sha in {verified_base, candidate}:
        _tree_scope(root, sha, (*paths, *changed))
    return sorted(changed)


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="operation", required=True)
    for name in ("reserve", "verify"):
        command = sub.add_parser(name)
        command.add_argument("--repo", required=True, type=Path)
        command.add_argument("--ledger", required=True, type=Path)
        command.add_argument("--task", required=True)
        command.add_argument("--verified-base", required=True)
        if name == "reserve":
            command.add_argument("--approved-prefix", action="append", required=True)
            command.add_argument("--path", action="append", required=True)
        else:
            command.add_argument("--candidate", required=True)
    args = parser.parse_args(argv)
    common = (args.repo, args.ledger, args.task, args.verified_base)
    try:
        if args.operation == "reserve":
            result = reserve(*common, args.approved_prefix, args.path)
        else:
            result = verify(*common, args.candidate)
    except (LaneError, OSError, subprocess.TimeoutExpired) as exc:
        print(f"lane rejected: {exc}", file=sys.stderr)
        return 1
    print(json.dumps({"task": args.task, "verified_base": args.verified_base, "paths": result}))
    return 0


if __name__ == "__main__":
    sys.exit(main())
