# DALVETER · DOT ULTRA · первый интеграционный цикл

- Source checkpoint: 95ab77848b18d92fe5aed21b5788d7b08c799706; predecessor 105582a18c582f303de2e961f1ec1b8f812bd7a6 ([PR #436](https://github.com/turrope13/DALVETER/pull/436)); verified reference b4a1bfcac90081cbec77f8469b892661a655542f ([PR #422](https://github.com/turrope13/DALVETER/pull/422)).
- #436 was 29 commits / 130 files ahead; it is a candidate, not an accepted baseline. [Its run 50367368358](https://github.com/turrope13/DALVETER/actions/runs/50367368358) compiled app/tests; 1747 passed, 1 failed, 1 skipped. Exact failure: RouteSearchPolicyTest.kt:26 passed unnormalized uppercase to internal ranking. The coordinate exclusion was not the failure. Production callers normalize.
- Verified Google Drive archive 18,817,711 bytes, SHA-256 bcce049388a54294948d79ae809ff1d2f7273f6e696ab9b287262802e5aa6e26. ZIP CRC, unique/safe paths and absence of symlinks checked. Android app/src against exact #436: 1022 identical blobs, 8 changed, 3 archive-only, 309 GitHub-only. Did not transplant web app, archive or workflows. Newer Arena 5cbef2d not received; older fallback archive not used as source.
- Existing cloud tools reused: Debian 13 x86-64, 9 logical CPUs, 9.7 GiB RAM, no KVM, JDK 17, Gradle 8.9, Kotlin 2.0.21, SDK 35, NDK 26.3.11579264, CMake 3.22.1 and Robolectric cache.
- Offline Gradle package-free task graph passed; full exact combined Android JVM and Lint results are pending. Baseline native compilation is reported separately from JVM results.

| Change or check | Evidence | Provenance / limitation |
|---|---|---|
| Route search test at the actual normalizing entry point | RED 1 failure, GREEN 2/2 | Corrects test only; coordinates still excluded, duplicate ID check retained |
| Reject malformed continuation before recorder mutation | RED on empty malformed snapshot; GREEN 19/19; session 17/17; store 37/37 | Selective source+test adaptation of 4300f517ff85f5e22df3683fca1e3d3b64e9354d |
| Preserve cancellation at internal restore I/O boundaries | RED 84 pass/3 fail, GREEN 87/87; no manifest published for failed fixture | Selective adaptation of df3e0b524ad11dfd5c91847ac6f257a07f80a1b6; incomplete evidence retained, public restore disabled |
| Reject oversized and underflowed fishing measurements | Reviewer RED 4 pass/2 fail; independent GREEN 6/6 | Archive 618b3faf scoped adaptation, host journal declarations; existing values preserved |
| Recognize only exact guarded Super Lab Gradle commands | 21 policy tests pass, 33 workflows / 0 findings | No workflow edits; APK task and removed guard still rejected |
| Existing GPX cancellation checked, not duplicated | Export 15/15, preview 14/14 and 5 synthetic provider controls | Actual SAF, physical delivery, installation and live process death NOT_RUN |
| Native llama.cpp on unchanged #436 native tree | NDK/CMake ARM64/API26, 41 build steps; 11 exact JNI exports; all LOAD segments 16 KiB aligned; host 19 PASS; ASan/UBSan PASS | Library SHA-256 48e390a4d6d0fcaa6328ef63686c972cf2dd22061bcea845470580ffc09df47d; LSan, device loading and GGUF inference NOT_RUN |

No packaging, merge, or release publication. Source checks are not device acceptance. Remaining priority: post-integration Android compile/JVM/Lint, archive deltas other than the scoped diary change, data integrity and offline map checks. Do not equate public restore gates with full restoration.
