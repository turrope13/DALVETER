# DALVETER — P0 COMPLETE RECOVERY REPORT

Started 2026-12-20 12:41:57 UTC / 15:41:57 MSK. **Work in progress; not a new Android baseline.**

## Protection and baseline
- Exact historical full application: `a28df30e785680366023fd6aee92583c6b74b0ef`, 1801 PASS / 1 FAIL / 1 SKIP, Lint 0 errors / 116 warnings / 30 informational. Do not mix with this cycle. See [previous recovery](2026-12-20_PETRO_ENV_RECOVERY.md).
- Exact first candidate: `d955c7f34f3ab13eed70a466cac9f8dd064603ad`, verified tree `3d172ef49f6916f478317987987176a4996eac6e`. No existing Actions run at this source SHA. GitHub public branch inventory verified before work:

| Branch | Start SHA |
|---|---|
| `petro/integration-20261220` | `d32a67b1e487d233e4a07464ee99d8df2c5b7d45` |
| `petro/design-ultra-lab-20261220` | `b33aad092264b42d0a31ceb941d778ed75defe38` |
| `petro/map-diagnostic-20261220` | `d955c7f34f3ab13eed70a466cac9f8dd064603ad` |
| `petro/gps-unverified-20261220` | `0ad14745bc864fd362a56998489911519e3b67ff` |
| `petro/knowledge-unverified-20261220` | `0c5b55e14d1f8791dd5573125c745f23705661c9` |
| `petro/nav-caption-unverified-20261220` | `4ac10202b31505d0ea0acadd5fcdd9dc8ffbdfe1` |
| `petro/qwen-receipt-unverified-20261220` | `6dbceb278fe80a566175f3d499a14a89a3e22a8b` |
| `petro/recovery-unverified-20261220` | `4155513acdaa4d61b4da85c7dfb6f07811c6f482` |
| `petro/weather-unverified-20261220` | `872431fdee311675e054e989f8a9f8602a7c9fef` |

## New runtime evidence (d955)
- New Dot Cloud: Debian 13.7; 20 GiB workspace, initially about 40 KiB used; about 9.2 GiB available RAM, no swap. Old toolchains and caches not in the usual locations. The fresh VM exposed no `oom_kill` evidence; historic OOM/root cause is unknown. Historical Kotlin stop was a missing generated `R.jar`, not a proven AGP/RAM issue.
- Official Google AGP marker and sample Maven Central POM returned HTTP/2 200 via managed network without redirects; certificate verification left on. This tests access, not AGP configuration/compilation.
- Four independent host commands executed with exit 0: SQLite journal Python tests **12/12**, QA Python tests **309/309**, starter basemap **7/7** geometry samples, Pacific map wrapping **1/1** source check. Static QA transcript SHA-256 `bca20ec369afa1f0295bb0ff053718e851e76bfca506de6466584473fbe185e7`, wrap transcript SHA-256 `c6fa4cda29e5606ad117f07f0578ca00da078fcd359cfe8b285003e6221fe6fa`. These are **not** tests launched by Android/JVM or Robolectric.
- Independent read-only corroboration: 36/36 upstream reference file blobs and license evidence checked; 134 registry records (19 pinned with evidence, 114 not verified, one with unconfirmed license). This is a source inventory, not legal clearance or a command-run result.

## Staging
One cloud builder owns all heavyweight local tasks. Runtime order: fresh dependency warming with TLS on → verified SDK JARs and clean exact worktree → two map methods + fresh JUnit → candidate-by-candidate → full JVM and Lint → native/device and test APK if gates pass. No APK, no test result claimed for unresolved stages. Standard hosted public GitHub Actions fallback only after review of exact workflow, actionlint, and source/tree gate. Historical CI [50462183788](https://github.com/turrope13/DALVETER/actions/runs/50462183788) is a different SHA, and its Actions cache is not downloaded as a local build artifact. Codespaces paused until a verified free quota.

## Verified target inventory (selection, not execution)

| Group | Exact checkout / run expectation | Status at this checkpoint |
|---|---|---|
| A JVM | `:app:testDebugUnitTest`; 346 declared Kotlin/Java `*Test` classes, 1,801 textual `@Test` annotations, not a result count. | Not yet executed. |
| B Lint | `:app:lintDebug`; save fresh Lint XML and separate return code. | Not yet executed. |
| C Robolectric | 191 of the classified test classes, including one Java test file. Count cases in A, not twice. | SDK dependencies not certified yet. |
| D Compose | 90 classes with Robolectric and Compose test rule. The 5 isolation classes in established CI contain 13 textual `@Test` annotations; not the full Compose set. | Not yet executed. |
| E Local aggregate | Read `scripts/local/check-all.sh`; 105 local bash check scripts plus independent Python and shell checks. Execute remaining independent steps if `set -e` stopped the aggregate. | Aggregate not yet executed. |
| F Python/static | Independent discovery in scripts/local, scripts/lab, scripts/ci, scripts/qa/tests, scripts/knowledge, research, plus direct CLI test files (not discovered by unittest). | Four fresh host checks above; rest not certified. |
| G Kotlin/JVM host | Actual project check scripts and independent `research/run_expanded_host.py` groups, not Android parity. | Not yet executed. |
| H Native | Exact host C++ inference policy and native policy probe under ASan/UBSan separately from Android JNI runtime. | Not yet executed. |
| I Quality/provenance | Source registry and upstream fixture integrity checked as above. Actionlint/Zizmor/language linters report separately with version/exit; missing tools are not passes. | Partial source inventory only. |
| J Practical Android | API35 AVD, exact disposable debug APK, and separately `:app:connectedDebugAndroidTest` (`ExportImageDeviceCodecTest`, two methods, not run by the older AVD smoke). | BLOCKED pending environment, map/source gates, and separate smoke harness bug below. |

Separate CLI-only Python tests, because `unittest discover` does not select them: `test_kotlin_test_val_names.py`, `test_llama_backend_contract.py`, `test_map_wrap_contract.py`, `test_route_gpx_sax.py`, `test_super_lab_contract.py`, `test_superlab_ci_dedupe.py`. Coordinate oracles explicitly need Kotlin and the lock-specified GeographicLib. The alternative `scripts/diagnostic/test.sh` selects Kotlin source, omits the Java Robolectric `MapsforgeSyntheticRasterTest` and does not create full JUnit XML; never use its result as A–D.

**Discovered practical-test mismatch:** `app/build.gradle.kts` on d955 gives debug applicationId `ru.dikora.app.acceptancepilot` while the activity class uses namespace `ru.dikora.app`. Existing `scripts/ci/emulator_smoke.py` hardcodes the old ID for UI matching, launcher and force-stop; it cannot establish that the exact APK was exercised. A standalone fixture pair covering both the wrong-package filter and the distinct launcher component was prepared; **RED not yet run** at this checkpoint, production untouched. Validate APK package and resolved launcher separately on a future fix; do not strip the diagnostic suffix and accidentally hit a previously installed app.

**Result adjudication:** collect each new shard XML before the next, record exact Git tree, UTC interval, actual exit/filters and XML digests; skip/out-of-date/cache/blocked do not count as executed. Use canonical case IDs (test variant, FQCN, testcase name with parameter/API) to deduplicate. A contains C and D; native/Python/host/AVD receipts get separate totals. Earlier failure + later success is a discrepancy, not an unconditional pass.

## Additional measured stages · 15:53 MSK
- **Cloud toolchain:** Azul JDK 17.0.21.1 java+javac, pinned Gradle 8.9 archive 136114148 B, SDK platform 35 rev.2 and Build Tools 34.0.0/AAPT2 verified and run. SDK zip SHA-256 `0988cacad01b38a18a47bac14a0695f246bc76c1b06c0eeb8eb0dc825ab0c8e0`; Build Tools SHA-256 `e858c4b60069d0431051b225d384413b1643e1289b00a4825aed347f25bd510f`. 17 GiB free after provisioning, fresh oom_kill=0. Android NDK/device/real model not tested.
- **AGP partial:** first full-project guarded help failed after 30 s because the inherited JVM proxy was unreachable. Changed to the session-provided standard proxy and default system trust; isolated Gradle task `verifyAgpPoms` exit 0 / 10 s resolved exact Google Maven marker and implementation POM metadata. Marker SHA-256 `9458d46617319576d37fbec2ec7330061ef4b666df8538a375bc53986229b914`, implementation POM SHA-256 `c10a1933d89b11a57593d286530d7fb9884f62aed1afc6390a117baa6bb7be4c`. **Not equivalent to whole AGP JAR/transitives or app compile.** Both official direct Central probes redirected the four Robolectric JAR requests to an unverified destination in this cloud; 0/4. No unapproved source or transport was used. Exact external preflight returned 2 for missing locked SDKs, no XML; full online Gradle still cannot be used in the narrow cloud without the required redirect enforcement.
- **CI attempt 1 (completed, infrastructure failure):** [run 50627439557](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50627439557), [job 156218433225](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50627439557/job/156218433225). Controller `b15f2683b7accd9b615d38fee50b5df16376e3b6`, approved blob `996f16d74486455dac8a7d7b611e0c86c7705236`, PyYAML/Actionlint 1.7.11 and eight Bash blocks PASS before launch. Pre/post exact d955 tree, clean and zero APK/AAB confirmed; Gradle ZIP checksum confirmed. The workflow exited 1 in the input step before any verified Robolectric JAR or exact HTTP status was printed. AGP graph, compile, tests **NOT RUN**; both methods have no fresh cases. Do not equate this hosted failure with the known cloud redirects, which have different evidence. Next candidate must move the AGP graph before Robo prep and log safe status for each approved origin; no unchanged rerun.
- **Actual independent issue fixed:** `check-all` at d955 exited 1 with 42/43 knowledge tests; unused autumn WebP in package assets. [Isolated `78657208a0da890d8c560cc53af81080189fa45a`](https://github.com/turrope13/DALVETER/commit/78657208a0da890d8c560cc53af81080189fa45a), tree `9ce6706a174053c486278992b5d2540e56b1bcfc`: byte-identical archive outside APK plus README, no assertions changed; knowledge **43/43**, exit 0, catalog audit exit 0 / no integrity errors. Content completeness remains separate: 349 active articles without HTTPS, 410 without structured evidence. Candidate not merged. Knowledge and catalog log SHA-256 `9578d369a9a92560be83d4797d2e21f1099b792ca48e8687899e0595f714c17f` / `97ca8d09ea43abce6db90746ee1e43b1246094180e40ff34c6dc093e258c049e`.
- **Host C++:** two exact source probes passed GCC 14.2 ASan/UBSan with leak detection disabled because LeakSanitizer cannot run under the session tracer (19 asserts and 10,000 deterministic cases +7 boundaries). Do not count as Clang, LSan, JNI or Android native/device PASS. **Smoke test RED:** two deliberate failures reproduced with synthetic fixture on d955, proving the mismatching configured package & launcher. No AVD run.

- Under isolated forest candidate `78657208a0da890d8c560cc53af81080189fa45a` (not added to baseline d955 counts), eight selected Python groups passed **463/463**: knowledge 43, SQLite schema 12, journal write guards 11, restore checkpoint 23, MBTiles 34, raster SQL 17, offline build mock 14, QA 309. There were 82 vector XML/SHA/reference checks, successful catalog audit, and two shell tests of synthetic JNI/Robo-cache gates. Offline-build Python test used a stub; it is not an APK or Gradle run. Full `check-all` was not yet repeated on that tree at this checkpoint.
- [Smoke harness patch archived](https://github.com/turrope13/DALVETER/commit/b182e76ce90ea53329273c47fe0802cc5bf69ebe) as inactive candidate. Exact patch blob `f4416ef9809078d068c42246472ad9f8a710c5a3` applied cleanly in a disposable d955 checkout; Python fixture suite **14/14 PASS**, trace SHA-256 `35b88a214163932a00154ceeecfc441782a112857e5c51b03042184f8af3d2c9`. This was not adb, AVD, exact APK, or caller integration. Existing emulator workflow still needs a migration to validated package/launcher inputs and a new review. Known active application source has not changed.
