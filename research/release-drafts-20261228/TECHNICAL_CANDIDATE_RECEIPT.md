# DALVETER 1.1.0 / 28.12.2026
Source: f0a09b3541bd97165bc117a2caa0d0ec6d89205f
Source tree: ff14b9474d141f4d2b76cbfc039ab7f90ee6831a
Separate private test package: ru.dikora.app.acceptancepilot, code2, version1.1.0, min26 target35.
Not production signing, not RuStore certification, not a physical device acceptance.

| Build | CI | Bytes | SHA-256 | Checks |
|---|---|---:|---|---|
| no-native diagnostic | 52278720606 / 161673354399 | 94167967 | bcc20f2ab8bff4ebdec9c3c6c1f8979f746ecda94ffee7e4f7cb85fb6d71e481 | build, debug signature, manifest0, actual fresh API35 emulator guest/dock offline |
| ARM64 with JNI | 52279225114 / 161675050138 | 97684144 | 4e27649b0bb7ab31998238737ebd3e2b68a0f1e9631dd03c894118193c172413 | build, debug signature, manifest0, sole ABI ARM64, JNI, ELF/RELRO/16 KiB package alignment; actual phone runtime NOT RUN |

CI public repo stored only RSA/AES-GCM encrypted capsule; root locally decrypted, verified SHA256, size, APK signer and package identity. Raw packages stored owner-only in Drive. Different ephemeral debug certificates: do not uninstall or replace user's existing normal/pilot installation without data preservation; not a production update signature.
JDK17 version pinned, wrapper8.9 distribution+jar official digest, platform35r2, build tools34 exact publisher Google archive+Git blob and corroborating SHA256. F-Droid independent signature EXPKEYSIG, not a release-grade current signature. Native NDK r26d exact Google SHA1+length/corroborating SHA256, CMake3.22.1 Google exact blob/digests, llama cpp exact signed Git commit c07d437bbd417f42b122e767ad42b3298767dca0 and licensed source. Dependency cache hashes observed, not independently verified full dependency trust closure.
Mobile Qwen requires separate official GGUF 491400032 bytes SHA74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db; license Apache2, downloaded and verified on cloud only, not real app inference.
No physical phone, public weather/AI, actual notification delivery, full restore or rights/production release acceptance. Full technical regression at 14:05: 5 main shards RC0, one shard695 tests one failure, isolated/Lint not yet final; aggregate NOT accepted. Do not equate packaging success with release.

## Additional actual verification 14:17 MSK

Unsigned production ARM64 technical check CI52281685474/job161683268574: assembleRelease success7m05, R8 mapping, production package ru.dikora.app, unsigned as expected, all native checks and 16KiB package alignment, manifest findings0; no signing/distribution/runtime/release accepted. Source exact same f0a09b. Raw unsigned package erased. Actual sha448cd9cf92615189c4183a6ffc41207e51aafc272cff8bd9f6f16c78ca047003. The isolated full-regression job had three of four exact tests RC0, freshDark200 RC1, Lint RC0 and zero errors. Shard4 diagnostic 695 cases, 694 pass, one ComposeTimeoutException at CommunitySwissTabRailUiTest.loadErrorKeepsRealTabsAndRetryRecovers line96, failure identity of original shard4 not known. Full release regression remains HOLD. Twelve-route smoke first failed preflight before navigation; diagnostic rerun records exact predicates. Knowledge mandatory caveat target3 actual green CI52281418476 and selector7 CI52274422369 individually; combined source-only e0890797cde7fda77388b8912eb9e0ac644c7384, targeted10 pending, not packaged in delivered builds.
