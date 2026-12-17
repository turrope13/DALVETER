#!/usr/bin/env python3
"""Single-coordinator, offline-first task ledger. Never launches a model or merges."""
import argparse
import contextlib
import datetime as dt
import json
import re
import sqlite3
import shutil
import subprocess
import sys
from pathlib import Path
from github_report import fetch, verify_run

HERE = Path(__file__).resolve().parent
AGENTS = json.loads((HERE / "providers.json").read_text())
SHA = re.compile(r"[a-f0-9]{40}\Z")
ID = re.compile(r"[A-Za-z0-9][A-Za-z0-9_-]{0,63}\Z")
SAFE_PATH = re.compile(r"[A-Za-z0-9_.@+/-]{1,300}\Z")
ACTIVE = ("assigned", "submitted", "reviewed", "blocked")
CHECKS = {"PASS", "FAIL", "BLOCKED", "NOT_RUN"}
PROVIDER_BLOCKED = "BLOCKED_UNAVAILABLE"

def require(condition, message):
    if not condition:
        raise ValueError(message)

def provider_can_admit(info):
    # Manual channel and explicit availability are checked before the quota ledger.
    return info.get("channel") == "manual" and info.get("activation") != PROVIDER_BLOCKED

def utc():
    return dt.datetime.now(dt.timezone.utc)

def manual_quota_state(row):
    """Classify persisted quota without trusting counter types or an invalid clock."""
    if row is None:
        return "HOLD_UNKNOWN"
    if (type(row["remaining"]) is not int or not 0 <= row["remaining"] <= 100
            or type(row["slots"]) is not int or not 0 <= row["slots"] <= 10):
        return "HOLD_INVALID"
    try:
        until = dt.datetime.fromisoformat(row["until"])
        if until.utcoffset() is None:
            return "HOLD_INVALID"
        if until <= utc():
            return "HOLD_STALE"
    except (TypeError, ValueError, OverflowError):
        return "HOLD_INVALID"
    if row["remaining"] <= 10:
        return "HOLD_RESERVE"
    return "HOLD_SLOTS" if row["slots"] <= 0 else "OPERATOR_ATTESTED_MANUAL"

def stamp():
    return utc().isoformat(timespec="seconds")

def read_json(path):
    p = Path(path)
    require(p.stat().st_size <= 2_000_000, "JSON input too large")
    return json.loads(p.read_text(encoding="utf-8"))

def path_ok(path):
    return (isinstance(path, str) and SAFE_PATH.fullmatch(path)
            and all(p not in {"", ".", ".."} for p in path.split("/"))
            and not path.startswith((".git/", ".github/", "research/agent-lab/coordination/"))
            and path not in {".github", "AGENTS.md", "research/agent-lab/coordination"}
            and path != ".git" and not path.casefold().endswith((".apk", ".aab", ".jks", ".keystore", ".pem", ".p12", ".key"))
            and not any(p.casefold() == ".git" or p.casefold().startswith(".env") for p in path.split("/")))

def overlapping(a, b):
    return a == b or a.startswith(b + "/") or b.startswith(a + "/")

def safe_sha(value):
    return isinstance(value, str) and SHA.fullmatch(value)

class Ledger:
    def __init__(self, path):
        self.db = sqlite3.connect(path, timeout=15, isolation_level=None)
        self.db.row_factory = sqlite3.Row
        self.db.executescript("""
            PRAGMA foreign_keys=ON;
            CREATE TABLE IF NOT EXISTS tasks (
                id TEXT PRIMARY KEY, spec TEXT NOT NULL, priority INTEGER NOT NULL,
                state TEXT NOT NULL, agent TEXT, assigned_at TEXT,
                result TEXT, review TEXT, evidence TEXT);
            CREATE TABLE IF NOT EXISTS quota (
                agent TEXT PRIMARY KEY, remaining INTEGER NOT NULL,
                slots INTEGER NOT NULL, until TEXT NOT NULL, source TEXT NOT NULL);
            CREATE TABLE IF NOT EXISTS events (
                seq INTEGER PRIMARY KEY, time TEXT NOT NULL, task TEXT,
                action TEXT NOT NULL, detail TEXT NOT NULL);
        """)

    @contextlib.contextmanager
    def transaction(self):
        self.db.execute("BEGIN IMMEDIATE")
        try:
            yield
        except BaseException:
            self.db.rollback()
            raise
        else:
            self.db.commit()

    def event(self, task, action, detail=""):
        self.db.execute("INSERT INTO events(time,task,action,detail) VALUES(?,?,?,?)",
                        (stamp(), task, action, detail))

    def row(self, task):
        row = self.db.execute("SELECT * FROM tasks WHERE id=?", (task,)).fetchone()
        require(row is not None, "Unknown task")
        return row

    def validate_spec(self, spec):
        require(isinstance(spec, dict), "Task must be an object")
        require(set(spec) == {"id", "title", "base", "priority", "files", "acceptance", "depends"}, "Invalid spec keys")
        require(isinstance(spec["id"], str) and ID.fullmatch(spec["id"]), "Invalid ID")
        require(safe_sha(spec["base"]), "Exact base SHA required")
        require(type(spec["priority"]) is int and 1 <= spec["priority"] <= 12, "Priority 1..12")
        require(isinstance(spec["title"], str) and 0 < len(spec["title"]) <= 200, "Invalid title")
        require(isinstance(spec["acceptance"], str) and 0 < len(spec["acceptance"]) <= 2000, "Invalid acceptance")
        files = spec["files"]
        require(isinstance(files,list) and 0 < len(files) <= 40 and all(path_ok(p) for p in files), "Invalid file scope")
        require(len(set(files)) == len(files), "Duplicate scope")
        deps = spec["depends"]
        require(isinstance(deps,list) and len(deps)<=20 and all(isinstance(d,str) for d in deps) and len(set(deps)) == len(deps), "Invalid dependencies")
    def _insert(self, spec):
        self.validate_spec(spec)
        for dep in spec["depends"]:
            self.row(dep)
        self.db.execute("INSERT INTO tasks(id,spec,priority,state) VALUES(?,?,?,'queued')",
                        (spec["id"], json.dumps(spec, ensure_ascii=False), spec["priority"]))
        self.event(spec["id"], "queued")

    def add(self, spec):
        with self.transaction():
            self._insert(spec)

    def seed(self, specs):
        require(isinstance(specs, list) and 0 < len(specs) <= 200, "Invalid batch size")
        with self.transaction():
            for spec in specs:
                self.validate_spec(spec)
                existing = self.db.execute("SELECT spec FROM tasks WHERE id=?", (spec["id"],)).fetchone()
                if existing:
                    require(json.loads(existing["spec"]) == spec, "Seed task ID conflict")
                else:
                    self._insert(spec)


    def attest(self, agent, remaining, slots, hours, source):
        require(provider_can_admit(AGENTS.get(agent, {})), "Provider unavailable")
        require(type(remaining) is int and 0 <= remaining <= 100, "Quota percentage 0..100")
        require(type(slots) is int and 0 <= slots <= 10 and 0 < hours <= 24, "Bound slots/validity")
        require(source and len(source) <= 300, "Quota/zero-cost evidence reference required")
        until = (utc()+dt.timedelta(hours=hours)).isoformat()
        with self.transaction():
            self.db.execute("INSERT OR REPLACE INTO quota VALUES(?,?,?,?,?)", (agent, remaining, slots, until, source))
            self.event(None, "quota_attested", agent)

    def claim(self, agent):
        batch = self.claim_many(agent, 1)
        return batch[0] if batch else None

    def claim_many(self, agent, limit):
        """Atomically reserve up to limit eligible tasks; does not dispatch any model."""
        require(provider_can_admit(AGENTS.get(agent, {})), "Provider unavailable")
        require(type(limit) is int and 1 <= limit <= 10, "Batch limit 1..10")
        with self.transaction():
            q = self.db.execute("SELECT * FROM quota WHERE agent=?", (agent,)).fetchone()
            require(manual_quota_state(q) == "OPERATOR_ATTESTED_MANUAL",
                    "HOLD: quota invalid, unknown, stale, exhausted or <=10%")
            active = list(self.db.execute("SELECT * FROM tasks WHERE state IN (?,?,?,?)", ACTIVE))
            global_available = 48 - len(active)
            provider_available = AGENTS[agent]["parallel"] - sum(r["agent"] == agent for r in active)
            require(global_available > 0, "Global active limit")
            require(provider_available > 0, "Agent parallel limit")
            cap = min(limit, q["slots"], global_available, provider_available)
            locked = [p for r in active for p in json.loads(r["spec"])["files"]]
            batch = []
            for row in self.db.execute("SELECT * FROM tasks WHERE state='queued' ORDER BY priority,id"):
                spec = json.loads(row["spec"])
                if any(self.row(dep)["state"] != "accepted" for dep in spec["depends"]):
                    continue
                if any(overlapping(a,b) for a in spec["files"] for b in locked):
                    continue
                self.db.execute("UPDATE tasks SET state='assigned',agent=?,assigned_at=? WHERE id=?", (agent,stamp(),row["id"]))
                self.event(row["id"], "assigned", agent)
                locked.extend(spec["files"])
                batch.append(spec | {"agent":agent, "branch":"agent/"+row["id"], "dispatch":"MANUAL_REQUIRED",
                    "instructions":"Read AGENTS.md. Only assigned files. Return patch/commit and test evidence; no secrets, packaging, paid calls or merges."})
                if len(batch) >= cap:
                    break
            self.db.execute("UPDATE quota SET slots=slots-? WHERE agent=?", (len(batch),agent))
            return batch

    def submit(self, task, agent, head, repo):
        require(safe_sha(head), "Exact head SHA required")
        with self.transaction():
            r = self.row(task)
            require(r["state"] == "assigned" and r["agent"] == agent, "Not assigned to agent")
            spec = json.loads(r["spec"])
            base = spec["base"]
            require(head != base, "Empty result")
            def git(*args):
                p = subprocess.run(["git","--no-replace-objects","-C",str(repo),*args],
                                   capture_output=True,timeout=30,check=True)
                return p.stdout
            git("merge-base","--is-ancestor",base,head)
            names = git("diff","--name-only","--no-renames","-z",base,head).decode("utf-8").split("\0")[:-1]
            require(names and all(path_ok(n) and any(n == p or n.startswith(p+"/") for p in spec["files"]) for n in names), "Diff violates ownership")
            require(len(names) <= 100, "Diff too broad")
            for name in names:
                entry = git("ls-tree","-z",head,"--",name)
                require(entry.startswith((b"100644 blob ",b"100755 blob ")), "Deleted/linked/non-regular output")
                require(int(git("cat-file","-s",head+":"+name)) <= 256*1024, "Oversized output")
                blob=git("cat-file","blob",head+":"+name)
                require(len(blob)<=256*1024 and b"\0" not in blob,"Binary or oversized output")
                try:
                    blob.decode("utf-8")
                except UnicodeDecodeError as exc:
                    raise ValueError("Non-UTF-8 output") from exc
            # Do not execute or apply a result; security review remains independent.
            self.db.execute("UPDATE tasks SET state='submitted',result=? WHERE id=?",
                            (json.dumps({"head":head,"files":names}),task))
            self.event(task,"submitted",head)

    def review(self, task, reviewer, head, verdict, reference):
        require(reviewer in AGENTS and verdict in {"PASS","FAIL"} and reference and len(reference)<=300, "Invalid review")
        with self.transaction():
            r = self.row(task)
            require(r["state"] == "submitted" and r["agent"] != reviewer, "Independent reviewer required")
            require(json.loads(r["result"])["head"] == head, "Stale review")
            self.db.execute("UPDATE tasks SET state=?,review=? WHERE id=?", ("reviewed" if verdict=="PASS" else "blocked",
                json.dumps({"reviewer":reviewer,"head":head,"verdict":verdict,"ref":reference}),task))
            self.event(task,"review_"+verdict,reviewer)

    def accept(self, task, evidence, get=fetch):
        # Input must be collected by Dot from trusted CI, never from worker output.
        require(set(evidence)=={"head","run","checks"} and safe_sha(evidence["head"]), "Invalid evidence")
        require(isinstance(evidence["run"],str) and re.fullmatch(r"https://github\.com/turrope13/DALVETER/actions/runs/[0-9]+",evidence["run"]), "Exact Actions run URL required")
        checks=evidence["checks"]
        require(isinstance(checks,dict) and set(checks)=={"tests","security","scope","no_packaging"} and all(v in CHECKS for v in checks.values()), "Mandatory checks missing")
        require(all(v=="PASS" for v in checks.values()), "Quality gate failed")
        require(verify_run(evidence["run"], evidence["head"], get), "GitHub run/jobs not successful on exact head")
        with self.transaction():
            r=self.row(task)
            require(r["state"]=="reviewed" and json.loads(r["result"])["head"]==evidence["head"],"Stale or unreviewed evidence")
            self.db.execute("UPDATE tasks SET state='accepted',evidence=? WHERE id=?",(json.dumps(evidence),task))
            self.event(task,"accepted",evidence["head"])

    def reset(self, task, reason):
        require(reason and len(reason)<=300, "Explicit stop/recovery evidence required")
        with self.transaction():
            r=self.row(task)
            require(r["state"] in ACTIVE,"Task is not active")
            self.db.execute("UPDATE tasks SET state='queued',agent=NULL,assigned_at=NULL,result=NULL,review=NULL,evidence=NULL WHERE id=?",(task,))
            self.event(task,"reset",reason)

    def report(self):
        tasks=[dict(r) for r in self.db.execute("SELECT id,state,agent,assigned_at FROM tasks ORDER BY id")]
        q={r["agent"]:dict(r) for r in self.db.execute("SELECT agent,remaining,slots,until FROM quota")}
        return {"generated_at":stamp(),"budget_rub":0,"provider_calls_by_lab":0,
                "tasks":tasks,"providers":{
                    agent: {"channel":info["channel"],"activation":"NOT_VERIFIED_BY_LAB","quota":q.get(agent)}
                    if provider_can_admit(info) else
                    {"channel":info["channel"],"activation":PROVIDER_BLOCKED,"quota":None}
                    for agent,info in AGENTS.items()},
                "counts":{s:sum(t["state"]==s for t in tasks) for s in ("queued",*ACTIVE,"accepted")}}

    def packet(self, task):
        row = self.row(task)
        spec = json.loads(row["spec"])
        # Minimal Context Mode handoff: no source text, credentials or conversation history.
        return {"task":spec,"state":row["state"],"agent":row["agent"],
                "context_mode":"use existing verified MCP if available; source reads bounded by assigned paths",
                "max_source_bytes":24000,"result":"Return changed paths, exact commit SHA and test references; no auto-merge."}

    def backup(self, target):
        require(not Path(target).exists(), "Checkpoint already exists")
        # Dot is sole ledger owner; checkpoint is local/private, never automatically uploaded.
        with sqlite3.connect(target) as dst:
            self.db.backup(dst)

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--db",required=True)
    sub=p.add_subparsers(dest="command",required=True)
    a=sub.add_parser("add"); a.add_argument("spec")
    a=sub.add_parser("seed"); a.add_argument("specs")
    a=sub.add_parser("attest"); a.add_argument("agent"); a.add_argument("remaining",type=int); a.add_argument("slots",type=int); a.add_argument("hours",type=int); a.add_argument("source")
    a=sub.add_parser("claim"); a.add_argument("agent")
    a=sub.add_parser("claim-many"); a.add_argument("agent"); a.add_argument("limit",type=int)
    a=sub.add_parser("submit"); a.add_argument("task"); a.add_argument("agent"); a.add_argument("head"); a.add_argument("repo")
    a=sub.add_parser("review"); a.add_argument("task"); a.add_argument("reviewer"); a.add_argument("head"); a.add_argument("verdict"); a.add_argument("reference")
    a=sub.add_parser("accept"); a.add_argument("task"); a.add_argument("evidence")
    a=sub.add_parser("reset"); a.add_argument("task"); a.add_argument("reason")
    a=sub.add_parser("checkpoint"); a.add_argument("target")
    a=sub.add_parser("packet"); a.add_argument("task")
    sub.add_parser("doctor")
    sub.add_parser("report")
    a=p.parse_args()
    l=Ledger(a.db)
    try:
        if a.command=="add": l.add(read_json(a.spec))
        elif a.command=="seed": l.seed(read_json(a.specs))
        elif a.command=="attest": l.attest(a.agent,a.remaining,a.slots,a.hours,a.source)
        elif a.command=="claim": print(json.dumps(l.claim(a.agent),ensure_ascii=False,indent=2))
        elif a.command=="claim-many": print(json.dumps(l.claim_many(a.agent,a.limit),ensure_ascii=False,indent=2))
        elif a.command=="submit": l.submit(a.task,a.agent,a.head,a.repo)
        elif a.command=="review": l.review(a.task,a.reviewer,a.head,a.verdict,a.reference)
        elif a.command=="accept": l.accept(a.task,read_json(a.evidence))
        elif a.command=="reset": l.reset(a.task,a.reason)
        elif a.command=="checkpoint": l.backup(a.target)
        elif a.command=="packet": print(json.dumps(l.packet(a.task),ensure_ascii=False,indent=2))
        elif a.command=="doctor":
            print(json.dumps({"installed_on_path":{c:bool(shutil.which(c)) for c in
                ("git","gh","opencode","gemini","qwen","codex","claude","llama-server","context-mode")},
                "model_calls":0,"authentication":"NOT_RUN","billing":"UNVERIFIED"},indent=2))
        else: print(json.dumps(l.report(),ensure_ascii=False,indent=2))
    except (ValueError,sqlite3.Error,subprocess.SubprocessError,OSError) as exc:
        print("BLOCKED:",str(exc),file=sys.stderr)
        return 1
    finally:
        l.db.close()
    return 0

if __name__=="__main__":
    sys.exit(main())
