"""Run an isolated OpenCode session against the shared loopback endpoint (§4).

Isolation: dedicated work dir, no credentials in env, cwd-scoped, hard timeout.
No git push, no GitHub tokens — integration stays with the Arena agent.
"""
import os, subprocess, time, shutil
from pathlib import Path
import resource_guard

OC_BIN = Path.home() / ".npm-global/lib/node_modules/opencode-linux-x64/bin/opencode"
OC_CONFIG_DIR = Path.home() / ".cache/opencode-config"
WORK_ROOT = Path.home() / ".cache/dalveter-lab/agent-lab/work"
OPCODE_TIMEOUT_DEFAULT = 300

# env allowlist: strip credentials/tokens for the child process
ENV_ALLOW = {"PATH", "HOME", "LANG", "LC_ALL", "TERM", "XDG_CONFIG_HOME", "NO_PROXY"}

def _clean_env():
    env = {k: v for k, v in os.environ.items() if k in ENV_ALLOW}
    env["XDG_CONFIG_HOME"] = str(OC_CONFIG_DIR)
    env["NO_PROXY"] = "127.0.0.1,localhost"
    env.pop("OPENAI_API_KEY", None)
    return env

def run_task(task_id: str, prompt: str, timeout_s: int = 300) -> dict:
    ok, why = resource_guard.can_start()
    if not ok:
        return {"ok": False, "stage": "guard", "reason": why}
    wd = WORK_ROOT / task_id
    wd.mkdir(parents=True, exist_ok=True)
    cfg = Path.home() / ".cache/opencode-config"  # provider config must be visible
    # opencode reads opencode.json from cwd — copy project config if present
    src_cfg = Path.home() / "agent-exp1/opencode.json"
    if src_cfg.exists() and not (wd / "opencode.json").exists():
        shutil.copy2(src_cfg, wd / "opencode.json")
    scoped = (f"Working directory: {wd}. Create files ONLY inside this directory. "
              f"Use the write tool to CREATE a NEW file (never edit). " + prompt)
    t0 = time.time()
    try:
        r = subprocess.run([str(OC_BIN), "run", scoped], cwd=wd, env=_clean_env(),
                           capture_output=True, text=True, timeout=timeout_s)
        elapsed = time.time() - t0
        out = (r.stdout or "") + (r.stderr or "")
        created = sorted(p.name for p in wd.iterdir()
                         if p.is_file() and p.name != "opencode.json")
        return {"ok": r.returncode == 0, "rc": r.returncode,
                "elapsed_s": round(elapsed, 1), "files": created,
                "tail": out[-400:], "workdir": str(wd)}
    except subprocess.TimeoutExpired:
        return {"ok": False, "stage": "timeout", "elapsed_s": time.time() - t0,
                "workdir": str(wd)}
