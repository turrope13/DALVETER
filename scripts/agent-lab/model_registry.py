"""Model registry: sha256, size, status — no secrets, no git-stored weights (§4)."""
import json, hashlib
from pathlib import Path

REG = Path.home() / ".cache/dalveter-lab/agent-lab/models.json"
MODELS = {
    "qwen2.5-0.5b-q4km": {
        "path": str(Path.home() / ".cache/dalveter-lab/models/qwen2.5-0.5b-instruct-q4_k_m.gguf"),
        "sha256": "74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db",
        "bytes": 491400032, "license": "Apache-2.0", "class": "TEST-MODEL-0.5B",
        "role": "file-creation/simple tasks only; NOT a DALVETER engineering agent",
    }
}

def verify(model_id: str) -> dict:
    m = MODELS[model_id]
    p = Path(m["path"])
    if not p.exists():
        return {"ok": False, "reason": "missing"}
    h = hashlib.sha256()
    with p.open("rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    ok = h.hexdigest() == m["sha256"] and p.stat().st_size == m["bytes"]
    return {"ok": ok, "sha256": h.hexdigest()}

def save_registry():
    REG.parent.mkdir(parents=True, exist_ok=True)
    REG.write_text(json.dumps(MODELS, indent=1), encoding="utf-8")

if __name__ == "__main__":
    for mid in MODELS:
        print(mid, verify(mid))
