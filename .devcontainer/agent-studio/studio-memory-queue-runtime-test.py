import tempfile
import unittest
import runpy
from pathlib import Path
from contextlib import nullcontext

base = Path(__file__).parent
r = runpy.run_path(str(base / "studio-memory-queue-runtime.py"))
q = runpy.run_path(str(base / "studio-memory-queue.py"))
M = 1024 * 1024


class RuntimeTest(unittest.TestCase):
    def sample(self, reader):
        return r["preflight"](["interactive", "gradle", "heavy"], q["advise"],
                              reader, lambda: None, nullcontext)

    def test_memory_drops_after_first_sample(self):
        values = iter([4000*M, 808*M])
        self.assertEqual(["defer", "defer", "forbidden"],
                         [row["decision"] for row in self.sample(lambda: next(values))["queue"]])

    def test_second_sample_unknown(self):
        values = iter([4000*M])
        def reader():
            try:
                return next(values)
            except StopIteration:
                raise OSError("sample unavailable")
        self.assertIsNone(self.sample(reader)["available_mib"])

    def test_consistent_samples_admit_only_first(self):
        self.assertEqual(["admit", "defer", "forbidden"],
                         [row["decision"] for row in self.sample(lambda: 4000*M)["queue"]])

    def test_lock_exclusive_and_released_after_failure(self):
        with tempfile.TemporaryDirectory() as directory:
            with self.assertRaises(RuntimeError):
                with r["runtime_lock"](directory):
                    result = r["preflight"](["gradle"], q["advise"],
                                            lambda: self.fail("busy must not sample"), lambda: None,
                                            lambda: r["runtime_lock"](directory))
                    self.assertEqual("busy", result["state"])
                    raise RuntimeError("forced failure")
            with r["runtime_lock"](directory):
                pass

    def test_unsafe_directory_and_symlink_fail_closed(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            shared = root / "shared"
            shared.mkdir()
            shared.chmod(0o755)
            with self.assertRaises(PermissionError):
                with r["runtime_lock"](shared):
                    self.fail("shared directory admitted")
            (root / "dalveter-studio-memory.lock").symlink_to(shared)
            with self.assertRaises(OSError):
                with r["runtime_lock"](root):
                    self.fail("symlink admitted")


if __name__ == "__main__":
    unittest.main(verbosity=2)
