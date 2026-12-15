"""Host tests: verify offline inputs and the build launcher contract with synthetic tools."""
import hashlib
import importlib.util
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
spec = importlib.util.spec_from_file_location('offline_inputs', ROOT / 'scripts/diagnostic/offline_inputs.py')
inputs = importlib.util.module_from_spec(spec)
spec.loader.exec_module(inputs)


class OfflineInputsTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.path = Path(self.temp.name)
        self.data = b'synthetic tool'
        self.sha = hashlib.sha256(self.data).hexdigest()

    def test_valid(self):
        (self.path / 'nested').mkdir()
        (self.path / 'nested/tool.jar').write_bytes(self.data)
        self.assertEqual(inputs.verify(self.path, {'nested/tool.jar': self.sha}, 'sha256'), [])

    def test_missing_and_corrupt_reported(self):
        (self.path / 'bad.jar').write_bytes(b'wrong')
        self.assertEqual(inputs.verify(self.path, {'bad.jar': self.sha, 'missing.jar': self.sha}, 'sha256'),
                         ['Hash mismatch: bad.jar', 'Missing: missing.jar'])

    def test_invalid_lock_paths(self):
        for name in ('../escape', '/absolute', 'x/../../escape', '.', 'a//b', 'a\\b'):
            with self.subTest(name=name):
                self.assertEqual(inputs.verify(self.path, {name: self.sha}, 'sha256'), [f'Invalid lock path: {name}'])

    def test_invalid_digest(self):
        self.assertEqual(inputs.verify(self.path, {'x': 'no'}, 'sha256'), ['Invalid lock digest: x'])

    def test_empty_lock(self):
        self.assertEqual(inputs.verify(self.path, {}, 'sha256'), ['Empty input lock'])

    def test_missing_directory(self):
        self.assertTrue(inputs.verify(self.path / 'none', {'x': self.sha}, 'sha256'))

    def test_sha512(self):
        (self.path / 'sdk.jar').write_bytes(self.data)
        self.assertEqual(inputs.verify(self.path, {'sdk.jar': hashlib.sha512(self.data).hexdigest()}, 'sha512'), [])

    def test_robolectric_lock_matches_prior_pins(self):
        pairs = re.findall(r'^    cache_sdk (\S+) ([a-f0-9]{128}) &',
                           (ROOT / 'scripts/ci/cache-robolectric-sdks.sh').read_text(), re.M)
        expected = {f'android-all-instrumented-{ver}.jar': sha for ver, sha in pairs}
        self.assertEqual(inputs.lock('robolectric'), (expected, 'sha512'))
        self.assertEqual(len(expected), 4)

    def test_existing_tool_lock(self):
        entries, algorithm = inputs.lock('tools')
        self.assertEqual(algorithm, 'sha256')
        self.assertEqual(len(entries), 17)
        self.assertTrue(all(re.fullmatch('[a-f0-9]{64}', sha) for sha in entries.values()))


class BuildLauncherTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.local = self.root / 'scripts/local'; self.local.mkdir(parents=True)
        self.diag = self.root / 'scripts/diagnostic'; self.diag.mkdir()
        shutil.copyfile(ROOT / 'scripts/local/build-android.sh', self.local / 'build-android.sh')
        shutil.copyfile(ROOT / 'scripts/diagnostic/offline_inputs.py', self.diag / 'offline_inputs.py')
        # Synthetic preflight and executable, not an Android build.
        (self.local / 'android-preflight.py').write_text('raise SystemExit(0)\n')
        self.bin = self.root / 'bin'; self.bin.mkdir()
        gradle = self.bin / 'gradle'
        gradle.write_text('#!/bin/bash\nif [[ "$*" == "--offline --version" ]]; then echo "Gradle 8.9"; else printf "%s\\n" "$@" > "$TRACE"; fi\n')
        gradle.chmod(0o700)
        self.trace = self.root / 'trace'
        self.sdk = self.root / 'sdk'; self.sdk.mkdir()
        (self.sdk / 'sdk.jar').write_bytes(b'sdk')
        (self.diag / 'robolectric-lock.json').write_text(json.dumps({'sdk.jar': hashlib.sha512(b'sdk').hexdigest()}))
        self.env = dict(os.environ, PATH=str(self.bin)+os.pathsep+os.environ['PATH'], TRACE=str(self.trace))
        self.env.pop('DV_ROBOLECTRIC_DIR', None)

    def invoke(self, *args, with_sdk=False):
        env = dict(self.env)
        if with_sdk: env['DV_ROBOLECTRIC_DIR'] = str(self.sdk)
        return subprocess.run(['bash', str(self.local / 'build-android.sh'), *args], env=env,
                              capture_output=True, text=True, timeout=10)

    def test_assemble_only_does_not_require_test_sdk(self):
        r = self.invoke('debug', '--assemble-only')
        self.assertEqual(r.returncode, 0, r.stderr)
        args = self.trace.read_text().splitlines()
        self.assertIn('--offline', args)
        self.assertIn('--no-parallel', args)
        self.assertIn(':app:assembleDebug', args)
        self.assertNotIn(':app:testDebugUnitTest', args)
        self.assertNotIn(':app:lintDebug', args)

    def test_default_requires_local_sdk(self):
        r = self.invoke('debug')
        self.assertNotEqual(r.returncode, 0)
        self.assertFalse(self.trace.exists())

    def test_corrupt_sdk_blocks_build(self):
        (self.sdk / 'sdk.jar').write_bytes(b'corrupt')
        r = self.invoke('debug', with_sdk=True)
        self.assertEqual(r.returncode, 2)
        self.assertFalse(self.trace.exists())

    def test_full_build_keeps_all_tasks(self):
        r = self.invoke('debug', with_sdk=True)
        self.assertEqual(r.returncode, 0, r.stderr)
        args = self.trace.read_text().splitlines()
        self.assertIn('--offline', args)
        self.assertEqual(args[-3:], [':app:assembleDebug', ':app:testDebugUnitTest', ':app:lintDebug'])

    def test_disallowed_option(self):
        r = self.invoke('debug', '--online')
        self.assertEqual(r.returncode, 64)
        self.assertFalse(self.trace.exists())


if __name__ == '__main__':
    unittest.main()
