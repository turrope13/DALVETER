"""Linux standalone process. Sizes exclude HTTP, media, backups and filesystem block rounding."""
import json
import resource
import tempfile
from pathlib import Path
from time import monotonic

from .coverage import summarize
from .multilab import DAY, REGION, run


if __name__ == "__main__":
    started = monotonic()
    with tempfile.TemporaryDirectory() as work:
        root = Path(work) / "pilot"
        result = run(root)
        result["coverage"] = summarize(root / "desk.sqlite", REGION, DAY)
        result["file_bytes"] = {str(f.relative_to(root)): f.stat().st_size
                                for f in sorted(root.rglob("*")) if f.is_file()}
        full, delta = [batch["bytes"] for batch in result["batches"]]
        result["traffic_scenario_bytes"] = full + 30 * delta
        result["disk_apparent_bytes"] = sum(result["file_bytes"].values())
        result["peak_process_kib_linux"] = resource.getrusage(resource.RUSAGE_SELF).ru_maxrss
        result["elapsed_seconds"] = round(monotonic()-started, 3)
        print(json.dumps(result, indent=2, ensure_ascii=False))
