#!/usr/bin/env python3
"""Coordinated, two-sample RAM preflight; this never launches another task."""
import argparse
from contextlib import contextmanager
import errno
import fcntl
import json
import os
from pathlib import Path
import runpy
import stat
import time


@contextmanager
def runtime_lock(runtime_dir):
    directory = os.open(runtime_dir, os.O_RDONLY | os.O_DIRECTORY | os.O_NOFOLLOW)
    try:
        owner = os.fstat(directory)
        if owner.st_uid != os.getuid() or owner.st_mode & 0o077:
            raise PermissionError("Runtime directory must be private and owned by this user")
        fd = os.open("dalveter-studio-memory.lock", os.O_RDWR | os.O_CREAT | os.O_NOFOLLOW | os.O_NONBLOCK,
                     0o600, dir_fd=directory)
        try:
            info = os.fstat(fd)
            if not stat.S_ISREG(info.st_mode) or info.st_uid != os.getuid() or info.st_mode & 0o077 or info.st_nlink != 1:
                raise PermissionError("Unsafe runtime lock")
            try:
                fcntl.flock(fd, fcntl.LOCK_EX | fcntl.LOCK_NB)
            except OSError as error:
                if error.errno in {errno.EACCES, errno.EAGAIN}:
                    raise BlockingIOError("Another cooperating preflight is active") from error
                raise
            yield
        finally:
            os.close(fd)
    finally:
        os.close(directory)


def preflight(queue, advise, read, pause, lock):
    try:
        with lock():
            first = advise(queue, read)
            if not any(row["decision"] == "admit" for row in first["queue"]):
                return first
            pause()
            second = advise(queue, read)
            if second["available_mib"] is None:
                return second
            return advise(queue, lambda: min(first["available_mib"], second["available_mib"]) * 1024 * 1024)
    except BlockingIOError as error:
        return {"state": "busy", "reason": str(error)}
    except OSError as error:
        return {"state": "unknown", "reason": str(error)}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("queue", nargs="+", choices=["interactive", "gradle", "heavy"])
    args = parser.parse_args()
    if not (runtime := os.environ.get("XDG_RUNTIME_DIR")) or not Path(runtime).is_absolute():
        result = {"state": "unknown", "reason": "No absolute XDG_RUNTIME_DIR"}
    else:
        model = runpy.run_path(str(Path(__file__).with_name("studio-memory-queue.py")))
        result = preflight(args.queue, model["advise"],
                           lambda: model["headroom"](Path("/proc"), Path("/sys/fs/cgroup")),
                           lambda: time.sleep(1), lambda: runtime_lock(runtime))
    print(json.dumps(result, ensure_ascii=False))
    return 0 if any(row["decision"] == "admit" for row in result.get("queue", ())) else 2


if __name__ == "__main__":
    raise SystemExit(main())
