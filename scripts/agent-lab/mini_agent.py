#!/usr/bin/env python3
"""Minimal OpenAI-compatible tool-calling agent (ЭТАП013 §10/§9).

Why: OpenCode's system prompt is ~7.4K tokens (caused ContextOverflow at -c4096)
and its process costs 200-350MB RSS. This client keeps the system prompt at a
few hundred tokens, runs in stdlib python only, and scopes all file tools to a
single working directory (no shell, no network, no credentials).

Usage: mini_agent.py --workdir DIR --task "..." [--max-steps N] [--timeout S]
Exit code 0 iff final state VALID (task marked done by validator callback CLI).
"""
import argparse, json, os, sys, time, urllib.request
from pathlib import Path

ENDPOINT = os.environ.get("LLAMA_ENDPOINT", "http://127.0.0.1:8081/v1/chat/completions")
MODEL = os.environ.get("LLAMA_MODEL", "qwen")

SYSTEM = ("You are a file worker. Tools: write_file(path, content), read_file(path), "
          "done(note). Rules: write only inside the working directory; never use shell; "
          "create complete files; call done when finished.")

TOOLS = [
 {"type": "function", "function": {"name": "write_file", "description": "Create or overwrite a file inside workdir",
   "parameters": {"type": "object", "properties": {"path": {"type": "string"}, "content": {"type": "string"}},
                  "required": ["path", "content"]}}},
 {"type": "function", "function": {"name": "read_file", "description": "Read a file inside workdir",
   "parameters": {"type": "object", "properties": {"path": {"type": "string"}}, "required": ["path"]}}},
 {"type": "function", "function": {"name": "done", "description": "Finish the task",
   "parameters": {"type": "object", "properties": {"note": {"type": "string"}}, "required": ["note"]}}},
]

def call_llm(messages, tools, timeout):
    body = json.dumps({"model": MODEL, "messages": messages, "tools": tools,
                       "temperature": 0.2, "max_tokens": 1200}).encode()
    req = urllib.request.Request(ENDPOINT, data=body,
                                 headers={"Content-Type": "application/json"})
    try:
        with urllib.request.urlopen(req, timeout=timeout) as r:
            return json.load(r)["choices"][0]["message"]
    except urllib.error.HTTPError as e:
        body = e.read().decode()[:500]
        raise RuntimeError(f"LLM HTTP {e.code}: {body}") from None

def safe_path(workdir: Path, rel: str) -> Path:
    p = (workdir / rel).resolve()
    if not str(p).startswith(str(workdir.resolve())):
        raise ValueError(f"path escapes workdir: {rel}")
    return p

def run(workdir: Path, task: str, max_steps: int, timeout: float) -> dict:
    messages = [{"role": "system", "content": SYSTEM},
                {"role": "user", "content": f"Working directory: {workdir}. Task: {task}"}]
    files_written, notes = [], []
    t0 = time.time()
    for step in range(max_steps):
        if time.time() - t0 > timeout:
            return {"ok": False, "reason": "timeout", "steps": step}
        msg = call_llm(messages, TOOLS, timeout)
        tc = msg.get("tool_calls") or []
        if not tc:
            # prose-only answer: record it and nudge with a USER message so the
            # list never ends with two assistant messages (server rejects that)
            messages.append({"role": "assistant", "content": msg.get("content") or ""})
            messages.append({"role": "user",
                             "content": "Use a tool: call done(note) if finished, "
                                        "or write_file/read_file to continue."})
            continue
        # exactly ONE assistant message per model turn (server rejects doubles)
        messages.append({"role": "assistant", "content": msg.get("content") or "",
                         "tool_calls": tc})
        for call in tc:
            fn = call["function"]["name"]
            try:
                args = json.loads(call["function"]["arguments"])
            except json.JSONDecodeError as e:
                messages.append({"role": "tool", "tool_call_id": call["id"],
                                 "content": json.dumps({"error": f"bad json: {e}"})})
                continue
            if fn == "write_file":
                try:
                    p = safe_path(workdir, args["path"])
                    if p == workdir.resolve() or p.is_dir():
                        raise ValueError("path is the workdir or a directory")
                    p.parent.mkdir(parents=True, exist_ok=True)
                    p.write_text(args["content"], encoding="utf-8")
                    files_written.append(args["path"])
                    out = {"ok": True, "bytes": len(args["content"])}
                except Exception as e:
                    out = {"ok": False, "error": str(e)[:200]}
            elif fn == "read_file":
                try:
                    p = safe_path(workdir, args["path"])
                    out = {"ok": True, "content": p.read_text(encoding="utf-8")[:4000]} \
                        if p.is_file() else {"ok": False, "error": "missing"}
                except Exception as e:
                    out = {"ok": False, "error": str(e)[:200]}
            elif fn == "done":
                notes.append(args.get("note", ""))
                messages.append({"role": "assistant", "content": msg.get("content") or "",
                                 "tool_calls": tc})
                messages.append({"role": "tool", "tool_call_id": call["id"],
                                 "content": json.dumps({"ok": True})})
                return {"ok": True, "done": True, "note": args.get("note", ""),
                        "files": files_written, "steps": step + 1,
                        "elapsed_s": round(time.time() - t0, 1)}
            else:
                out = {"error": "unknown tool"}
            messages.append({"role": "tool", "tool_call_id": call["id"],
                             "content": json.dumps(out)})
    return {"ok": bool(files_written), "done": False, "files": files_written,
            "steps": max_steps, "elapsed_s": round(time.time() - t0, 1),
            "reason": "max_steps"}

if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--workdir", required=True)
    ap.add_argument("--task", required=True)
    ap.add_argument("--max-steps", type=int, default=8)
    ap.add_argument("--timeout", type=float, default=240)
    a = ap.parse_args()
    wd = Path(a.workdir); wd.mkdir(parents=True, exist_ok=True)
    res = run(wd, a.task, a.max_steps, a.timeout)
    print(json.dumps(res, ensure_ascii=False))
    sys.exit(0 if res.get("ok") else 1)
