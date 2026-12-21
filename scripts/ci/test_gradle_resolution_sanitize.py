"""Synthetic tests; no project data, credentials, or network."""
import io
import unittest

from gradle_resolution_sanitize import bounded_lines, first_failure


def parse(*lines):
    return first_failure(io.StringIO("\n".join(lines))).format()


class SafeGradleReport(unittest.TestCase):
    def test_exact_agp_marker_and_http_code(self):
        self.assertEqual(
            parse(
                "> Could not GET 'https://dl.google.com/dl/android/maven2/com/android/application/"
                "com.android.application.gradle.plugin/8.7.3/com.android.application.gradle.plugin"
                "-8.7.3.pom?secret=synthetic-secret'. Received status code 403 from server: "
                "authentication response synthetic-body",
                "\tat /home/private/synthetic/path",
            ),
            "gradle_failure group=com.android.application artifact=com.android.application.gradle.plugin "
            "version=8.7.3 hostname=dl.google.com status=403 type=http",
        )

    def test_first_complete_failure_wins_and_dns_is_classified(self):
        self.assertEqual(
            parse(
                "   > Could not get resource 'https://repo.maven.apache.org/maven2/org/robolectric/"
                "robolectric/4.14.1/robolectric-4.14.1.pom'.",
                "      > Could not HEAD 'https://repo.maven.apache.org/maven2/org/robolectric/"
                "robolectric/4.14.1/robolectric-4.14.1.pom'.",
                "         > java.net.UnknownHostException: internal-auth-host.synthetic",
                "   > Could not get resource 'https://dl.google.com/dl/android/maven2/com/android/tools/"
                "build/gradle/8.7.3/gradle-8.7.3.pom'.",
            ),
            "gradle_failure group=org.robolectric artifact=robolectric "
            "version=4.14.1 hostname=repo.maven.apache.org status=- type=dns",
        )

    def test_untrusted_or_non_artifact_urls_are_never_printed(self):
        self.assertEqual(
            parse(
                "> Could not GET 'https://myuser:mysecret@dl.google.com/maven2/a/b/1/b-1.pom'. "
                "Received status code 401 from server: synthetic-body",
                "> Could not GET 'https://dl.google.com.synthetic/maven2/com/android/tools/build/"
                "gradle/8.7.3/gradle-8.7.3.pom'.",
            ),
            "gradle_failure group=- artifact=- version=- hostname=- status=- type=unclassified",
        )

    def test_bare_marker_is_not_a_claim_about_network_or_status(self):
        self.assertEqual(
            parse(
                "Plugin [id: 'com.android.application', version: '8.7.3', apply: false] "
                "was not found in any of the following sources:"
            ),
            "gradle_failure group=com.android.application artifact=com.android.application.gradle.plugin "
            "version=8.7.3 hostname=- status=- type=plugin_marker_unresolved",
        )

    def test_more_specific_repository_failure_replaces_generic_marker(self):
        self.assertEqual(
            parse(
                "Plugin [id: 'com.android.application', version: '8.7.3', apply: false] "
                "was not found in any of the following sources:",
                "> Could not GET 'https://plugins.gradle.org/m2/org/jetbrains/kotlin/android/"
                "org.jetbrains.kotlin.android.gradle.plugin/2.0.21/"
                "org.jetbrains.kotlin.android.gradle.plugin-2.0.21.pom#synthetic-secret'.",
                "   > Read timed out",
            ),
            "gradle_failure group=org.jetbrains.kotlin.android artifact=org.jetbrains.kotlin.android.gradle.plugin "
            "version=2.0.21 hostname=plugins.gradle.org status=- type=timeout",
        )

    def test_gradle_metadata_and_pinned_compose_bom(self):
        self.assertEqual(
            parse(
                "> Could not HEAD 'https://dl.google.com/dl/android/maven2/androidx/compose/"
                "compose-bom/2024.12.01/compose-bom-2024.12.01.module'. "
                "Received status code 502 from server: synthetic-body",
            ),
            "gradle_failure group=androidx.compose artifact=compose-bom "
            "version=2024.12.01 hostname=dl.google.com status=502 type=http",
        )

    def test_provider_not_allowed_without_explicit_diagnostic_scope(self):
        self.assertEqual(
            parse(
                "> Could not GET 'https://maven-central.storage-download.googleapis.com/maven2/"
                "org/robolectric/robolectric/4.14.1/robolectric-4.14.1.pom'.",
            ),
            "gradle_failure group=- artifact=- version=- hostname=- status=- type=unclassified",
        )

    def test_explicit_mirror_allowlist_affects_reporting_only(self):
        item = first_failure(io.StringIO(
            "> Could not GET 'https://maven-central.storage-download.googleapis.com/maven2/"
            "org/robolectric/robolectric/4.14.1/robolectric-4.14.1.pom'. "
            "Received status code 302 from server: synthetic-location"
        ), allow_google_central=True)
        self.assertEqual(
            item.format(),
            "gradle_failure group=org.robolectric artifact=robolectric version=4.14.1 "
            "hostname=maven-central.storage-download.googleapis.com status=302 type=http",
        )

    def test_coordinate_shaped_value_at_approved_host_is_never_copied(self):
        actual = parse(
            "> Could not GET 'https://dl.google.com/dl/android/maven2/com/android/application/"
            "com.android.application.gradle.plugin.token-marker/8.7.3/com.android.application."
            "gradle.plugin.token-marker-8.7.3.pom'. Received status code 403 from server: redacted"
        )
        self.assertEqual(
            actual,
            "gradle_failure group=UNKNOWN artifact=UNKNOWN version=UNKNOWN "
            "hostname=dl.google.com status=403 type=http",
        )

    def test_known_second_failure_never_replaces_unknown_first(self):
        self.assertEqual(
            parse(
                "  > Could not get resource 'https://repo.maven.apache.org/maven2/"
                "com/synthetic/private-string/9.9/private-string-9.9.pom'.",
                "    > Could not GET 'https://repo.maven.apache.org/maven2/"
                "com/synthetic/private-string/9.9/private-string-9.9.pom'. "
                "Received status code 404 from server: redacted",
                "  > Could not GET 'https://repo.maven.apache.org/maven2/org/robolectric/"
                "robolectric/4.14.1/robolectric-4.14.1.pom'. Received status code 429 from server: redacted",
            ),
            "gradle_failure group=UNKNOWN artifact=UNKNOWN version=UNKNOWN "
            "hostname=repo.maven.apache.org status=404 type=http",
        )

    def test_same_level_exception_does_not_classify_a_request(self):
        self.assertEqual(
            parse(
                "  > Could not GET 'https://repo.maven.apache.org/maven2/org/robolectric/"
                "robolectric/4.14.1/robolectric-4.14.1.pom'.",
                "  > java.net.UnknownHostException: unrelated",
            ),
            "gradle_failure group=org.robolectric artifact=robolectric version=4.14.1 "
            "hostname=repo.maven.apache.org status=- type=repository_resolution",
        )

    def test_a_different_nested_url_does_not_lend_its_status(self):
        self.assertEqual(
            parse(
                "  > Could not get resource 'https://repo.maven.apache.org/maven2/org/robolectric/"
                "robolectric/4.14.1/robolectric-4.14.1.pom'.",
                "    > Could not HEAD 'https://dl.google.com/dl/android/maven2/com/android/tools/build/"
                "gradle/8.7.3/gradle-8.7.3.pom'. Received status code 403 from server: redacted",
            ),
            "gradle_failure group=org.robolectric artifact=robolectric version=4.14.1 "
            "hostname=repo.maven.apache.org status=- type=repository_resolution",
        )

    def test_overlong_line_halts_scan_before_later_failure(self):
        stream = io.BytesIO(
            b"x" * 100_000 + b"\n"
            b"> Could not HEAD 'https://dl.google.com/dl/android/maven2/com/android/tools/build/"
            b"gradle/8.7.3/gradle-8.7.3.pom'. Received status code 403 from server: redacted\n"
        )
        self.assertEqual(
            first_failure(bounded_lines(stream)).format(),
            "gradle_failure group=- artifact=- version=- hostname=- status=- type=unclassified",
        )
        self.assertLess(stream.tell(), 10_000)


if __name__ == "__main__":
    unittest.main()
