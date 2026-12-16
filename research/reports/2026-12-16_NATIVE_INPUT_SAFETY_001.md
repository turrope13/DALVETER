# NATIVE-INPUT-SAFETY-001

Date: 2026-12-16. Base 407db8da02d4c48b08df523606a901ba3eb4f0b2, PR #38 (planner/Gitleaks candidate). Branch development/native-input-safety-20261216; dedicated native AI and tool-validation direction, independent of Arena PR #37.

## Changes
- JNI nativeEval: validate positive count, actual array length and 4096-token context ceiling before copying. Copy exactly the requested prefix with GetIntArrayRegion instead of potentially copying or pinning the entire input Java array during llama decode; check pending Java exception. Retain context-capacity checks, token vocabulary and decode-failure guards under mutex. JNI signatures unchanged.
- Preserve user privacy by removing local model path and potentially path-bearing load exception text from DALVETER's own native load logs. Third-party logging not changed or audited as complete.
- Add six direct and four boundary assertions for JNI input sizes including huge array/count, zero, negative, and capacity edge. Fix old native basic assertion count label to actual explicit count. Preserve deterministic 10,000-case randomized policy comparison.
- Prior native host run 49788627588: sanitizers PASS, host Cppcheck PASS, JNI analysis FAIL because missing jni.h, android/log.h, llama.h and standard library headers. Existing verified llama source provisioning reused (commit c07d437bbd417f42b122e767ad42b3298767dca0, exact tree and MIT license content checked by script); exact NDK 26.3.11579264, JDK and host/ARM64 compiler syntax gates with real headers. Configuration diagnostics remain visible and Cppcheck warning/performance/portability/error gates run for host and Android, without rule suppression or claiming linked binary verification.
- Activate existing research registry and agent-kit integrity validation, provenance/Gitleaks, Actionlint and native safety on this isolated branch. No Gradle/APK/AAB, release or device operation.

## Lab
Existing Clang/ASan/UBSan, Cppcheck (signed Ubuntu packages), Android NDK, llama.cpp MIT verified provisioning, Gitleaks and agent-kit auditor selected over new dependencies. No copied third-party code or changed library revision. Host-only runner; no paid resources.

## Validation
- Prior run 49788627588 evidence inspected: failure was missing includes, not proof of a memory defect.
- First CI: native ASan/UBSan PASS (17 direct assertions, 10,000 randomized cases and 11 boundaries); exact host JNI and ARM64 API 26 compiler gates PASS; Cppcheck semantic host FAIL on returnDanglingLifetime at NewStringUTF(desc), after real headers supplied. Research kit, Actionlint, Gitleaks/provenance PASS. Follow-up CI PASS; see exact SHA below. Verify exact source SHA and report ASan/UBSan, Cppcheck host/ARM64, compiler header syntax, agent kit, actionlint and Gitleaks. No invented PASS.
- JNI live inference, Android build, emulator/device, UI tests NOT_RUN.

Next: fix any real tool findings; keep raw error details and no auto-merge. Continue toward unified candidate integration after review. 

## JNI analyzer follow-up
First source SHA `d5b1682f8ffccede03b4eeacb260cab23f5a6775`, run [49797572297](https://github.com/turrope13/DALVETER/actions/runs/49797572297): Cppcheck reports that NewStringUTF returns a pointer to stack char buffer. Oracle JNI specification explicitly describes creation of a new Java String from the provided modified UTF-8 input (https://docs.oracle.com/en/java/javase/24/docs/specs/jni/functions.html#newstringutf); output is a JVM string reference, not input pointer. Use the JNI dispatch table directly to express this documented API contract and explicitly check pending Java exceptions; no suppression or analyzer budget change. Revalidate against host and Android headers. This change does not establish arbitrary UTF-8 validity or actual device inference.

## Confirmed final source evidence
Tested source SHA: `c869865f2230cdc17a5ef3471c05bf766b2ae035`. First source/workflow SHA: `d5b1682f8ffccede03b4eeacb260cab23f5a6775`.
- [Native host safety run 49797904499](https://github.com/turrope13/DALVETER/actions/runs/49797904499): 2/2 jobs PASS. ASan + UBSan: 17 native policy assertions, 10,000 deterministic randomized cases and 11 boundary assertions PASS (10 assertions added across two runners). Cppcheck 2.13.0 host policy PASS; exact llama source commit/tree provisioned successfully. Host JNI compiler syntax PASS, exact NDK 26.3.11579264 API 26 ARM64 compiler syntax PASS, Cppcheck host and Android configurations PASS. No suppression and no packaging. Compiler validates system headers; configuration diagnostics separate from semantic error gate.
- [Provenance/Gitleaks run 49797904524](https://github.com/turrope13/DALVETER/actions/runs/49797904524): PASS on final source SHA.
- [Research integrity run 49797572449](https://github.com/turrope13/DALVETER/actions/runs/49797572449): PASS on previous source SHA; 6 registry tests, 7 kit tests, 19 verified registry pins, 5 locked local skills, 7/7 upstream blobs checked, errors empty. The kit and workflow were unchanged by the JNI-only follow-up.
- [Actionlint run 49797572370](https://github.com/turrope13/DALVETER/actions/runs/49797572370): PASS on previous source SHA; workflow unchanged by JNI-only follow-up.
- [PR #39](https://github.com/turrope13/DALVETER/pull/39), draft, source candidate not merged. Arena #37 continues independently on main-based branch; no changes to that branch.

Native model runtime inference, actual data/model workload, Android packaging and emulator/device NOT_RUN. Host compiler syntax and sanitizers are not a substitute for device testing. Subsequent evidence-only commit leaves tested source identical. Next: integrate after independent review and run device/native runtime only when authorized.
