"""Synthetic-only tests; no downloads and no execution of extracted files.

From the repo root:
  python3 -m unittest discover -s scripts/local -p test_dalveter_verify_toolchain.py
"""
from contextlib import redirect_stderr, redirect_stdout
from dataclasses import replace
from email.message import Message
import hashlib
import io
import os
import signal
import stat
import tarfile
import tempfile
import unittest
import zipfile
from pathlib import Path
from unittest.mock import Mock, patch
from urllib.error import HTTPError, URLError

import dalveter_verify_toolchain as toolchain
from dalveter_verify_toolchain import Archive, checked_snapshot, fresh_install, unpack


def make_tar(file, *, link="../bin/java", extra=None):
    with tarfile.open(fileobj=file, mode="w:gz") as archive:
        entry = tarfile.TarInfo("zulu-synthetic/bin/java")
        data = b"not an executable program\n"
        entry.size = len(data)
        entry.mode = stat.S_ISUID | 0o777
        archive.addfile(entry, io.BytesIO(data))
        entry = tarfile.TarInfo("zulu-synthetic/alias/java")
        entry.type = tarfile.SYMTYPE
        entry.linkname = link
        archive.addfile(entry)
        if extra is not None:
            entry = tarfile.TarInfo(extra)
            archive.addfile(entry)


def make_zip(file, *, extra=None, symlink=None):
    with zipfile.ZipFile(file, "w") as archive:
        archive.writestr("android-14/aapt2", "inert synthetic bytes")
        if symlink is not None:
            link = zipfile.ZipInfo("android-14/alias")
            link.create_system = 3
            link.external_attr = (stat.S_IFLNK | 0o777) << 16
            archive.writestr(link, symlink)
        if extra is not None:
            archive.writestr(extra, "bad")


def pin(raw, kind):
    spec = {
        "tar": ("zulu*", "jdk-17", ("bin/java",)),
        "zip": ("android-14", "android-sdk/build-tools/34.0.0", ("aapt2",)),
    }[kind]
    return Archive(f"synthetic.{kind}", len(raw), hashlib.sha256(raw).hexdigest(),
                   kind, *spec)


@unittest.skipUnless(os.name == "posix" and os.uname().sysname == "Linux", "Linux-only helper")
class ToolchainTests(unittest.TestCase):
    def check(self, builder, kind, expect_error=False, **kwargs):
        buffer = io.BytesIO()
        builder(buffer, **kwargs)
        raw = buffer.getvalue()
        spec = pin(raw, kind)
        with tempfile.TemporaryDirectory() as work:
            root = Path(work)
            asset = root / spec.name
            asset.write_bytes(raw)
            dest = root / "dest"
            if expect_error:
                with self.assertRaises(ValueError):
                    with checked_snapshot(asset, spec) as verified:
                        unpack(verified, spec, dest)
                self.assertFalse(dest.exists())
                return
            with checked_snapshot(asset, spec) as verified:
                unpack(verified, spec, None)
            self.assertFalse(dest.exists())
            with checked_snapshot(asset, spec) as verified:
                unpack(verified, spec, dest)
            target = dest.joinpath(*spec.entrypoints[0].split("/"))
            self.assertTrue(target.is_file())
            self.assertTrue(target.stat().st_mode & 0o111)
            self.assertFalse(target.stat().st_mode & stat.S_ISUID)
            if kind == "tar":
                alias = dest / "alias/java"
                self.assertTrue(alias.is_symlink())
                self.assertEqual(alias.read_bytes(), target.read_bytes())

    def test_internal_tar_symlink_and_normalized_modes(self):
        self.check(make_tar, "tar")

    def test_absolute_or_escaping_tar_links_and_entries(self):
        for link in ("../../outside", "/absolute"):
            with self.subTest(link=link):
                self.check(make_tar, "tar", True, link=link)
        self.check(make_tar, "tar", True, extra="zulu-synthetic/../outside")

    def test_zip_entry_mapping_and_traversal(self):
        self.check(make_zip, "zip")
        self.check(make_zip, "zip", True, extra="android-14/../../outside")
        self.check(make_zip, "zip", True, extra="C:/outside")
        self.check(make_zip, "zip", True, symlink="aapt2", extra="android-14/alias/payload")

    def test_same_size_corruption_and_input_symlink_fail(self):
        spec = pin(b"correct", "zip")
        with tempfile.TemporaryDirectory() as work:
            root = Path(work)
            asset = root / spec.name
            asset.write_bytes(b"corrupt")
            with self.assertRaises(ValueError):
                with checked_snapshot(asset, spec):
                    self.fail("unexpected verified archive")
            asset.write_bytes(b"correct")
            alias = root / "alias"
            alias.symlink_to(asset)
            with self.assertRaises(OSError):
                with checked_snapshot(alias, spec):
                    self.fail("unexpected symlink input")

    def test_atomic_install_never_replaces_existing_directory(self):
        with tempfile.TemporaryDirectory() as work:
            root = Path(work)
            dest = root / "new"
            with self.assertRaises(FileExistsError):
                with fresh_install(dest) as stage:
                    (stage / "unpublished").write_bytes(b"transient")
                    dest.mkdir()
                    (dest / "sentinel").write_bytes(b"original")
            self.assertEqual(sorted(p.name for p in root.iterdir()), ["new"])
            self.assertEqual((dest / "sentinel").read_bytes(), b"original")
            with fresh_install(root / "installed") as stage:
                (stage / "verified").write_bytes(b"test")
                self.assertFalse((root / "installed").exists())
            self.assertEqual((root / "installed/verified").read_bytes(), b"test")

    def test_refuses_to_mutate_configured_android_sdk(self):
        with tempfile.TemporaryDirectory() as work:
            sdk = Path(work)
            with patch.dict(os.environ, {"ANDROID_HOME": str(sdk)}):
                with self.assertRaises(ValueError):
                    with fresh_install(sdk / "nested"):
                        self.fail("unexpected installation inside existing SDK")
            self.assertEqual(list(sdk.iterdir()), [])



class FixtureResponse(io.BytesIO):
    def __init__(self, data, *, url="https://release-assets.githubusercontent.com/synthetic.zip", lengths=()):
        super().__init__(data)
        self.status = 200
        self.url = url
        self.headers = Message()
        for value in lengths:
            self.headers["Content-Length"] = value

    def geturl(self):
        return self.url


class NoReadRedirectBody(io.BytesIO):
    def read(self, *args):
        raise AssertionError("a redirect body must never be consumed")


def redirect_error(url, *locations):
    headers = Message()
    for location in locations:
        headers["Location"] = location
    return HTTPError(url, 302, "synthetic redirect", headers, NoReadRedirectBody())


@unittest.skipUnless(os.name == "posix" and os.uname().sysname == "Linux", "Linux-only helper")
class DownloadTests(unittest.TestCase):
    def setUp(self):
        self.body = b"synthetic pinned archive bytes"
        self.spec = pin(self.body, "zip")
        self.source = toolchain.ArchiveSource(
            "https://services.gradle.org/distributions/synthetic.zip",
            ("release-assets.githubusercontent.com",),
            ("services.gradle.org", "github.com", "release-assets.githubusercontent.com"),
        )
        self.work = tempfile.TemporaryDirectory()
        self.addCleanup(self.work.cleanup)
        environment = patch.dict(os.environ, {}, clear=True)
        environment.start()
        self.addCleanup(environment.stop)
        self.root = Path(self.work.name)
        self.target = self.root / self.spec.name

    def fetch(self, response):
        with patch.object(toolchain, "open_archive_response", return_value=response):
            with toolchain.archive_directory(self.root) as parent:
                return toolchain.fetch_archive(parent, self.spec, self.source)

    def test_exact_lock_matches_offline_pins_and_rejects_modified_lock(self):
        self.assertEqual([spec for spec, _ in toolchain.load_archive_sources()], list(toolchain.ARCHIVES))
        (self.root / "dalveter-linux-x64-toolchain.lock.json").write_text("{}", encoding="utf-8")
        with patch.object(toolchain, "__file__", str(self.root / "dalveter_verify_toolchain.py")):
            with self.assertRaisesRegex(ValueError, "reviewed lock"):
                list(toolchain.load_archive_sources())

    def test_unconfigured_proxy_allows_only_pinned_https_hops_without_credentials_or_body_drain(self):
        middle = "https://github.com/gradle/gradle-distributions/releases/download/v8/synthetic.zip"
        final = "https://release-assets.githubusercontent.com/synthetic.zip?sig=synthetic"
        first, second = redirect_error(self.source.url, middle), redirect_error(middle, final)
        response = FixtureResponse(self.body, url=final, lengths=(str(self.spec.size),))
        opener = Mock()
        opener.open.side_effect = [first, second, response]
        with patch.object(toolchain.urlrequest, "build_opener", return_value=opener) as factory:
            with toolchain.archive_directory(self.root) as parent:
                self.assertTrue(toolchain.fetch_archive(parent, self.spec, self.source))
        proxy, redirects = factory.call_args.args
        self.assertEqual(proxy.proxies, {})
        self.assertIsInstance(redirects, toolchain.NoAutomaticRedirect)
        body = NoReadRedirectBody(b"not to be drained")
        headers = Message()
        headers["Location"] = final
        with self.assertRaises(HTTPError) as stopped:
            redirects.http_error_302(toolchain.urlrequest.Request(middle), body, 302, "synthetic", headers)
        stopped.exception.close()
        self.assertTrue(body.closed)
        self.assertTrue(first.fp.closed and second.fp.closed)
        requests = [call.args[0] for call in opener.open.call_args_list]
        self.assertEqual([request.full_url for request in requests], [self.source.url, middle, final])
        self.assertTrue(all(not request.has_header(header)
                            for request in requests for header in ("Authorization", "Proxy-authorization")))
        self.assertEqual(self.target.read_bytes(), self.body)

    def test_effective_proxy_connect_uses_origin_tls_and_never_auth_headers(self):
        env = {"HTTPS_PROXY": "http://ignored.invalid:8080",
               "https_proxy": "http://effective.invalid:3128",
               "NO_PROXY": "*", "no_proxy": "localhost"}
        origin = "services.gradle.org"
        response = FixtureResponse(self.body)
        response.code, response.reason = 200, "OK"
        response.info = lambda: response.headers
        with patch.dict(os.environ, env), patch.object(toolchain.http.client, "HTTPSConnection") as connector:
            connection = connector.return_value
            connection.sock = None
            connection.getresponse.return_value = response
            with toolchain.open_archive_response(self.source) as result:
                self.assertEqual(result.read(), self.body)
            self.assertEqual(connector.call_args.args, ("effective.invalid:3128",))
            connection.set_tunnel.assert_called_once_with(origin, headers={})
            method, request_path, data, headers = connection.request.call_args.args
            self.assertEqual((method, request_path, data), ("GET", "/distributions/synthetic.zip", None))
            self.assertEqual(headers["Host"], origin)
            self.assertTrue({"authorization", "proxy-authorization"}.isdisjoint(h.lower() for h in headers))

    def test_proxy_policy_rejects_unsafe_or_unsupported_routes_before_opener(self):
        environments = [
            {"HTTPS_PROXY": f"http://proxy.invalid{suffix}"}
            for suffix in ("/", "/path", "?query", "?", "#fragment", "#", ":0", ":99999", ":")
        ] + [
            {"HTTPS_PROXY": endpoint}
            for endpoint in ("http://synthetic:secret@proxy.invalid:3128", "http://@proxy.invalid",
                             "https://proxy.invalid:3128", "socks5://proxy.invalid:3128",
                             "proxy.invalid:3128", "http://proxy%2einvalid:3128",
                             "http://proxy.invalid:3128\n", "http://[::1]/path")
        ] + [
            {"ALL_PROXY": "socks5h://proxy.invalid:1080"},
            {"HTTP_PROXY": "http://proxy.invalid:3128"},
            {"https_proxy": "", "HTTPS_PROXY": "http://ignored.invalid:3128",
             "ALL_PROXY": "socks5h://proxy.invalid:1080"},
        ]
        for env in environments:
            with self.subTest(env=env), patch.dict(os.environ, env):
                with patch.object(toolchain.urlrequest, "build_opener") as factory:
                    with self.assertRaisesRegex(ValueError, "credential-free HTTP CONNECT"):
                        toolchain.open_archive_response(self.source)
                    factory.assert_not_called()

    def test_pinned_origin_intermediate_and_final_no_proxy_entries_fail_closed(self):
        for no_proxy in ("*", ".gradle.org", "github.com:443", "127.0.0.1, release-assets.githubusercontent.com"):
            with self.subTest(no_proxy=no_proxy):
                env = {"HTTPS_PROXY": "http://proxy.invalid:3128", "NO_PROXY": no_proxy}
                with patch.dict(os.environ, env), patch.object(toolchain.urlrequest, "build_opener") as factory:
                    with self.assertRaisesRegex(ValueError, "proxy bypass"):
                        toolchain.open_archive_response(self.source)
                    factory.assert_not_called()

    def test_credential_free_proxy_default_port_and_ipv6_authority_are_normalized(self):
        for endpoint, authority in (("http://proxy.invalid", "proxy.invalid:80"),
                                    ("http://[2001:db8::1]:3128", "[2001:db8::1]:3128")):
            with self.subTest(endpoint=endpoint), patch.dict(os.environ, {"HTTPS_PROXY": endpoint}):
                self.assertEqual(toolchain.download_proxy(self.source), authority)

    def test_redirect_policy_rejects_each_untrusted_hop_before_opening_it(self):
        for location in (
            "http://github.com/synthetic.zip",
            "https://downloads.invalid/synthetic.zip",
            "https://user:secret@github.com/synthetic.zip",
            "https://github.com:444/synthetic.zip",
            "https://github.com./synthetic.zip",
            "https://github.com/synthetic.zip\n",
            "https://github.com\\@downloads.invalid/file",
            "https://github.com/synthetic.zip#fragment",
        ):
            with self.subTest(location=location):
                opener = Mock()
                opener.open.side_effect = redirect_error(self.source.url, location)
                with patch.object(toolchain.urlrequest, "build_opener", return_value=opener):
                    with self.assertRaises(ValueError):
                        toolchain.open_archive_response(self.source)
                self.assertEqual(opener.open.call_count, 1)

    def test_redirect_loop_and_duplicate_location_are_bounded(self):
        for locations, expected_calls in [((self.source.url,), toolchain.MAX_REDIRECTS + 1),
                                         ((self.source.url, self.source.url), 1)]:
            with self.subTest(locations=locations):
                opener = Mock()
                opener.open.side_effect = [redirect_error(self.source.url, *locations)
                                           for _ in range(toolchain.MAX_REDIRECTS + 1)]
                with patch.object(toolchain.urlrequest, "build_opener", return_value=opener):
                    with self.assertRaises(ValueError):
                        toolchain.open_archive_response(self.source)
                self.assertEqual(opener.open.call_count, expected_calls)

    def test_final_peer_length_and_digest_fail_without_file_or_partial(self):
        invalid = (
            FixtureResponse(self.body, url="https://github.com/synthetic.zip"),
            FixtureResponse(self.body, lengths=(str(self.spec.size + 1),)),
            FixtureResponse(self.body, lengths=(str(self.spec.size), str(self.spec.size))),
            FixtureResponse(self.body[:-1]),
            FixtureResponse(self.body + b"!"),
            FixtureResponse(b"!" * self.spec.size),
        )
        for i, response in enumerate(invalid):
            with self.subTest(response=i):
                with self.assertRaises(ValueError):
                    self.fetch(response)
                self.assertEqual(list(self.root.iterdir()), [])

    def test_existing_object_is_reused_or_rejected_without_opening_network(self):
        self.target.write_bytes(self.body)
        with patch.object(toolchain, "open_archive_response") as network:
            with toolchain.archive_directory(self.root) as parent:
                self.assertFalse(toolchain.fetch_archive(parent, self.spec, self.source))
                self.target.write_bytes(b"!" * self.spec.size)
                with self.assertRaises(ValueError):
                    toolchain.fetch_archive(parent, self.spec, self.source)
                self.assertEqual(self.target.read_bytes(), b"!" * self.spec.size)
                self.target.unlink()
                self.target.symlink_to(self.root / "unrelated")
                with self.assertRaises(OSError):
                    toolchain.fetch_archive(parent, self.spec, self.source)
                self.assertTrue(self.target.is_symlink())
            network.assert_not_called()

    def test_file_appearing_during_download_is_not_overwritten(self):
        response = FixtureResponse(self.body)
        original_read = response.read

        def read(n):
            if not self.target.exists():
                self.target.write_bytes(b"synthetic concurrent destination")
            return original_read(n)

        response.read = read
        with self.assertRaises(FileExistsError):
            self.fetch(response)
        self.assertEqual(self.target.read_bytes(), b"synthetic concurrent destination")
        self.assertEqual(list(self.root.iterdir()), [self.target])

    def test_refuses_symlink_ancestors_unsafe_directory_and_sdk_location(self):
        actual = self.root / "actual"
        descendant = actual / "descendant"
        descendant.mkdir(parents=True)
        alias = self.root / "alias"
        alias.symlink_to(actual, target_is_directory=True)
        with patch.object(toolchain, "open_archive_response") as network:
            for path in (alias, alias / "descendant", actual / "..", self.root / "missing"):
                with self.subTest(path=path):
                    with self.assertRaises((ValueError, OSError)):
                        with toolchain.archive_directory(path):
                            self.fail("unsafe archive path admitted")
            descendant.chmod(0o777)
            with self.assertRaises(ValueError):
                with toolchain.archive_directory(descendant):
                    self.fail("world writable archive path admitted")
            descendant.chmod(0o700)
            with patch.dict(os.environ, {"ANDROID_HOME": str(actual)}):
                with self.assertRaisesRegex(ValueError, "tool or cache"):
                    with toolchain.archive_directory(descendant):
                        self.fail("existing SDK path admitted")
            with toolchain.archive_directory(self.root) as parent:
                for name in ("../outside.zip", "actual/outside.zip", "/outside.zip"):
                    with self.subTest(name=name), self.assertRaises(ValueError):
                        toolchain.fetch_archive(parent, replace(self.spec, name=name), self.source)
            network.assert_not_called()
        self.assertEqual(list(descendant.iterdir()), [])

    def test_archive_directory_rejects_dot_when_working_directory_is_filesystem_root(self):
        previous = os.open(".", os.O_RDONLY | os.O_DIRECTORY)
        try:
            os.chdir("/")
            with self.assertRaisesRegex(ValueError, "filesystem root"):
                with toolchain.archive_directory(Path(".")):
                    self.fail("filesystem root accepted through a relative alias")
        finally:
            os.fchdir(previous)
            os.close(previous)

    def test_download_cli_redacts_operating_system_paths(self):
        missing = self.root / "synthetic-private-directory"
        out, err = io.StringIO(), io.StringIO()
        with patch.object(toolchain, "open_archive_response") as network, redirect_stdout(out), redirect_stderr(err):
            self.assertEqual(toolchain.main(["--archives", str(missing), "--download"]), 1)
            network.assert_not_called()
        self.assertEqual(err.getvalue(), "STOP bootstrap: archive download failed\n")
        self.assertEqual(out.getvalue(), "")
        self.assertFalse(missing.exists())

    def test_deadline_cleans_staged_bytes_and_restores_handler(self):
        response = FixtureResponse(self.body)
        ordinary_read = response.read

        def until_alarm(n):
            if response.tell() > 0:
                signal.raise_signal(signal.SIGALRM)
            return ordinary_read(min(3, n))

        response.read = until_alarm
        handler = signal.getsignal(signal.SIGALRM)
        with self.assertRaisesRegex(ValueError, "deadline"):
            self.fetch(response)
        self.assertEqual(signal.getsignal(signal.SIGALRM), handler)
        self.assertEqual(signal.getitimer(signal.ITIMER_REAL), (0.0, 0.0))
        self.assertEqual(list(self.root.iterdir()), [])

    def test_partial_batch_keeps_only_already_confirmed_files(self):
        specs = [replace(self.spec, name=f"synthetic-{i}.zip") for i in range(4)]
        out, err = io.StringIO(), io.StringIO()
        with patch.object(toolchain, "load_archive_sources", return_value=[(spec, self.source) for spec in specs]):
            with patch.object(toolchain, "open_archive_response",
                              side_effect=[FixtureResponse(self.body), URLError("synthetic signed URL")]) as get:
                with patch.object(toolchain, "unpack") as unpacker, redirect_stdout(out), redirect_stderr(err):
                    self.assertEqual(toolchain.main(["--archives", str(self.root), "--download"]), 1)
                unpacker.assert_not_called()
                self.assertEqual(get.call_count, 2)
        self.assertIn(f"DOWNLOADED {specs[0].name}", out.getvalue())
        self.assertIn(f"STOP {specs[1].name}: archive transport failed", err.getvalue())
        self.assertNotIn("signed URL", err.getvalue())
        self.assertEqual([p.name for p in self.root.iterdir()], [specs[0].name])

    def test_verify_and_install_do_not_resolve_any_download_source(self):
        buffer = io.BytesIO()
        make_zip(buffer)
        raw = buffer.getvalue()
        spec = pin(raw, "zip")
        self.target.write_bytes(raw)
        with patch.object(toolchain, "ARCHIVES", (spec,)):
            with (patch.object(toolchain, "load_archive_sources") as lock,
                  patch.object(toolchain, "open_archive_response") as network,
                  patch.dict(os.environ, {"HTTPS_PROXY": "invalid-proxy", "NO_PROXY": "*"}),
                  redirect_stdout(io.StringIO())):
                self.assertEqual(toolchain.main(["--archives", str(self.root), "--verify-only"]), 0)
                self.assertEqual(toolchain.main(["--archives", str(self.root), "--install",
                                                 str(self.root / "installed")]), 0)
            lock.assert_not_called()
            network.assert_not_called()
        self.assertTrue((self.root / "installed" / spec.destination / "aapt2").is_file())


if __name__ == "__main__":
    unittest.main()
