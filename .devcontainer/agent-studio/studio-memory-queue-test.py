"""Synthetic stdlib tests; no processes started and no live counters changed."""
import runpy
import unittest
from pathlib import Path
from unittest.mock import patch

q = runpy.run_path(str(Path(__file__).with_name("studio-memory-queue.py")))
M = q["MIB"]


class QueueTest(unittest.TestCase):
    def decision(self, jobs, reader):
        return [item["decision"] for item in q["advise"](jobs, reader)["queue"]]

    def test_headroom_and_serial_admission(self):
        self.assertEqual(["admit", "defer", "forbidden"],
                         self.decision(["gradle", "interactive", "heavy"], lambda: 4096*M))

    def test_small_job_can_bypass_deferred_gradle(self):
        self.assertEqual(["defer", "admit"], self.decision(["gradle", "interactive"], lambda: 2048*M))
        self.assertEqual(["defer"], self.decision(["interactive"], lambda: 2048*M-1))

    def test_new_invocation_reassesses_after_memory_changes(self):
        samples = iter([808*M, 3072*M])
        self.assertEqual(["defer"], self.decision(["gradle"], lambda: next(samples)))
        self.assertEqual(["admit"], self.decision(["gradle"], lambda: next(samples)))

    def sample(self, files):
        def read(path, *args, **kwargs):
            try:
                return files[str(path)]
            except KeyError:
                raise FileNotFoundError(str(path))
        with patch.object(Path, "read_text", read), patch.object(Path, "is_dir", return_value=True):
            return q["headroom"](Path("/proc"), Path("/cg"))

    def files(self):
        return {"/proc/meminfo": "MemAvailable: 4200000 kB\n",
                "/proc/self/cgroup": "0::/jobs/run\n",
                "/proc/self/mountinfo": "10 9 0:4 / /cg rw - cgroup2 cgroup rw\n",
                "/cg/memory.max": str(4096*M), "/cg/memory.current": str(500*M),
                "/cg/jobs/memory.max": str(3000*M), "/cg/jobs/memory.current": str(1100*M),
                "/cg/jobs/run/memory.max": "max", "/cg/jobs/run/memory.current": str(400*M)}

    def test_parent_limit_applies_even_with_unlimited_leaf(self):
        self.assertEqual(1900*M, self.sample(self.files()))

    def test_host_can_be_more_restrictive(self):
        data = self.files()
        data["/proc/meminfo"] = "MemAvailable: 8192 kB\n"
        self.assertEqual(8*M, self.sample(data))

    def test_missing_counter_or_wrong_mount_fails_closed(self):
        data = self.files()
        del data["/cg/memory.max"]
        self.assertEqual(["unknown", "forbidden"], self.decision(["interactive", "heavy"], lambda: self.sample(data)))
        data = self.files()
        data["/proc/self/mountinfo"] = data["/proc/self/mountinfo"].replace(" / /cg", " /subtree /cg")
        self.assertEqual(["unknown"], self.decision(["gradle"], lambda: self.sample(data)))

    def test_unlimited_visible_hierarchy_is_unsupported(self):
        data = self.files()
        data["/cg/memory.max"] = data["/cg/jobs/memory.max"] = "max"
        self.assertEqual(["unknown"], self.decision(["interactive"], lambda: self.sample(data)))

    def test_invalid_meminfo_and_hybrid_fail_closed(self):
        data = self.files()
        data["/proc/meminfo"] = "MemFree: 10000 kB\n"
        self.assertEqual(["unknown"], self.decision(["gradle"], lambda: self.sample(data)))
        data = self.files()
        data["/proc/self/cgroup"] += "2:memory:/legacy\n"
        self.assertEqual(["unknown"], self.decision(["gradle"], lambda: self.sample(data)))


if __name__ == "__main__":
    unittest.main(verbosity=2)
