"""RAM/parallelism guard before starting agent work (§4)."""
import os, subprocess, time

MIN_AVAIL_MB = int(os.environ.get("AGENT_MIN_AVAIL_MB", "450"))
MAX_CONCURRENT = int(os.environ.get("AGENT_MAX_CONCURRENT", "1"))

def avail_mb() -> int:
    with open("/proc/meminfo") as f:
        for line in f:
            if line.startswith("MemAvailable:"):
                return int(line.split()[1]) // 1024
    return 0

def llama_rss_mb() -> int:
    try:
        out = subprocess.run(["ps", "-o", "rss=", "-C", "llama-server"],
                             capture_output=True, text=True, timeout=10).stdout
        return sum(int(x) for x in out.split()) // 1024
    except Exception:
        return 0

def running_agents() -> int:
    try:
        out = subprocess.run(["pgrep", "-c", "-f", "opencode"],
                             capture_output=True, text=True, timeout=10).stdout.strip()
        return int(out or 0)
    except Exception:
        return 0

def can_start() -> tuple[bool, str]:
    avail = avail_mb()
    if avail < MIN_AVAIL_MB:
        return False, f"MemAvailable {avail}MB < {MIN_AVAIL_MB}MB"
    if running_agents() >= MAX_CONCURRENT:
        return False, f"concurrent agents {running_agents()} >= {MAX_CONCURRENT}"
    return True, f"avail={avail}MB llama_rss={llama_rss_mb()}MB"
