# DALVETER ARMORY — screen privacy, 2026-12-14

References verified from Android Developers:
https://developer.android.com/security/fraud-prevention/activities
https://developer.android.com/reference/kotlin/androidx/compose/ui/window/DialogProperties
https://developer.android.com/guide/components/activities/activity-lifecycle

Changes: window FLAG_SECURE acquired by a main-thread lease for ARMORY documents and backup; reference count avoids overlapping lease releases, preserves a pre-existing secure flag. Other app screens not intentionally affected. Delete confirmation requests SecureFlagPolicy.SecureOn. If the ComponentActivity cannot be resolved or flag acquisition throws, sensitive content stays hidden. This is system-requested screen privacy, not an absolute screenshot/camera guarantee or authentication. No new permissions or dependencies.

On Activity ON_STOP, document panel state is discarded (new composition session; old coroutine scope disposed), password inputs and decrypted import plans are cleared in backup, and previous session tickets rejected. Ciphertext selected for import or prepared for explicit export may remain during system picker use; picker itself is outside app window control. Newly completed encryption/decryption from an obsolete session is not shown or launched. Already confirmed writes and user-selected ciphertext file operations may complete after backgrounding; this is not a transaction rollback. Activity STARTED denotes visible, not necessarily resumed/focused (multi-window, translucent activity). Not a device credential lock. Password strings/record objects in memory cannot be guaranteed erased. Separate biometric/device credential authentication remains pending; both document and backup entry points must be covered to avoid an alternate access path. No attempt to change device security settings.

Fixes: bounded read checks provider result against actual requested byte count. Explicit non-null check when preserving review date in document editor. Existing encrypted file formats unchanged.

Exact source JVM test (Kotlin -jvm-target 17, JDK 21.0.12.1), six scenarios pass including 10000 repeated lifecycle sequences. Actual hashes verified. No Android compile, lifecycle instrumentation, screen capture, picker or end-to-end cryptographic test; full check-all not run. No APK, no GitHub write, no new third-party components, no additional cost.
