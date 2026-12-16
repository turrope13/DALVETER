# CONNECT-CANCEL-001 — 2026-12-16

Base 3c52e4203b4569c7fd52ba9c0db42ab10853abd1 (PR #13); isolated branch development/connect-cancel-20261216. At review, parent host run 49746406806 field group PASS including met-forecast, seven of eight jobs successful and data job active. Knowledge ART candidate Android 49746033334 and emulator 49746033310 still compiling; do not cancel. Detekt weather source 49746380469 FAIL 14043/14037, ten rule budgets exceeded; no baseline change.

## Changes
CONNECT encrypted backup/restore previously checked cancellation after PBKDF2 and restore header I/O. Check before any I/O or KDF, after header read, after ciphertext read and decryption and after terminal EOF. Preserve authenticated format DVC2, AES-GCM, random salts/nonces, KDF parameters, bounds, staged restore and existing cleanup behavior. No weakening of integrity. KDF and blocking reads themselves are not interruptible by this callback. Four regression cases cover no output before cancellation, no input consumption, cancellation after header before invalid-password KDF, and cancellation after ciphertext read without committed/staging data. Existing round-trip/tampering/truncation tests retained.

## Verification
New host/Detekt pending. Existing Kotlin/JVM host and GitHub Actions reused; no new dependencies, no live external service, no paid resources, Figma, DroidBridge or release publishing. Context Mode runtime unavailable; bounded reads used. No autonomous merge. Validate CONNECT host group and full same-SHA release candidate before acceptance. Prior refs retained for rollback.
