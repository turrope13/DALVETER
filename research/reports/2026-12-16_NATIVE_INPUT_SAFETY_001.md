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
- First CI: native ASan/UBSan PASS (17 direct assertions, 10,000 randomized cases and 11 boundaries); exact host JNI and ARM64 API 26 compiler gates PASS; Cppcheck semantic host FAIL on returnDanglingLifetime at NewStringUTF(desc), after real headers supplied. Research kit, Actionlint, Gitleaks/provenance PASS. Follow-up CI PENDING. Verify exact source SHA and report ASan/UBSan, Cppcheck host/ARM64, compiler header syntax, agent kit, actionlint and Gitleaks. No invented PASS.
- JNI live inference, Android build, emulator/device, UI tests NOT_RUN.

Next: fix any real tool findings; keep raw error details and no auto-merge. Continue toward unified candidate integration after review. 

## JNI analyzer follow-up
First source SHA `d5b1682f8ffccede03b4eeacb260cab23f5a6775`, run [49797572297](https://github.com/turrope13/DALVETER/actions/runs/49797572297): Cppcheck reports that NewStringUTF returns a pointer to stack char buffer. Oracle JNI specification explicitly describes creation of a new Java String from the provided modified UTF-8 input (https://docs.oracle.com/en/java/javase/24/docs/specs/jni/functions.html#newstringutf); output is a JVM string reference, not input pointer. Use the JNI dispatch table directly to express this documented API contract and explicitly check pending Java exceptions; no suppression or analyzer budget change. Revalidate against host and Android headers. This change does not establish arbitrary UTF-8 validity or actual device inference.
