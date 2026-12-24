"""SQLite task queue for the lightweight agent orchestrator (§4)."""
import json, sqlite3, time
from pathlib import Path

DB_PATH = Path.home() / ".cache/dalveter-lab/agent-lab/queue.db"
STATUSES = ("QUEUED", "RUNNING", "WAITING", "REVIEW", "VERIFIED", "FAILED", "BLOCKED", "CANCELLED")

def connect():
    DB_PATH.parent.mkdir(parents=True, exist_ok=True)
    con = sqlite3.connect(DB_PATH, timeout=30)
    con.row_factory = sqlite3.Row
    con.execute("PRAGMA journal_mode=WAL")
    con.execute("""CREATE TABLE IF NOT EXISTS tasks(
        id TEXT PRIMARY KEY, priority INTEGER DEFAULT 2, status TEXT DEFAULT 'QUEUED',
        description TEXT, agent TEXT, model TEXT, src_sha TEXT, allowed_files TEXT,
        context_package TEXT, acceptance TEXT, result TEXT, checks TEXT, final_sha TEXT,
        deps TEXT DEFAULT '[]', attempts INTEGER DEFAULT 0, max_attempts INTEGER DEFAULT 2,
        timeout_s INTEGER DEFAULT 300, created_utc REAL, updated_utc REAL, error TEXT)""")
    return con

def add(con, task_id, description, priority=2, deps=(), acceptance="", allowed_files="*",
        timeout_s=300):
    now = time.time()
    con.execute("""INSERT OR IGNORE INTO tasks(id,priority,description,deps,acceptance,
        allowed_files,timeout_s,created_utc,updated_utc)
        VALUES(?,?,?,?,?,?,?,?,?)""",
        (task_id, priority, description, json.dumps(list(deps)), acceptance,
         allowed_files, timeout_s, now, now))
    con.commit()

def claim_next(con):
    """Atomic claim of highest-priority runnable task (deps satisfied)."""
    cur = con.execute("SELECT * FROM tasks WHERE status='QUEUED' ORDER BY priority, created_utc")
    rows = cur.fetchall()
    for r in rows:
        deps = json.loads(r["deps"] or "[]")
        if deps:
            ph = ",".join("?" * len(deps))
            done = con.execute(
                f"SELECT COUNT(*) c FROM tasks WHERE id IN ({ph}) AND status='VERIFIED'",
                deps).fetchone()["c"]
            if done != len(deps):
                continue
        if True:
            row = con.execute("""UPDATE tasks SET status='RUNNING', updated_utc=?
                WHERE id=? AND status='QUEUED' RETURNING *""", (time.time(), r["id"])).fetchone()
            if row:
                con.commit()
                return row
    return None

def update(con, task_id, **fields):
    fields["updated_utc"] = time.time()
    sets = ", ".join(f"{k}=?" for k in fields)
    con.execute(f"UPDATE tasks SET {sets} WHERE id=?", (*fields.values(), task_id))
    con.commit()

def stats(con):
    return {r["status"]: r["n"] for r in con.execute(
        "SELECT status, COUNT(*) n FROM tasks GROUP BY status")}

def list_tasks(con, status=None):
    q = "SELECT id,priority,status,agent,model,attempts,error,description FROM tasks"
    args = ()
    if status:
        q += " WHERE status=?"; args = (status,)
    q += " ORDER BY priority, created_utc"
    return [dict(r) for r in con.execute(q, args)]
