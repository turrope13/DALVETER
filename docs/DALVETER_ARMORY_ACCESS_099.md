# DALVETER ARMORY — consolidated development package 099–106
2026-12-14. Parent Candidate 028. Source-only work, no APK/AAB or GitHub writes. Budget zero.

## Development
099: design one UI access gate for document and backup entry points; fail closed if a protected Android lock screen is unavailable.
100: process-local credential session, no saved grant. One pending challenge, accept successful system result only within 120 seconds; 5-minute absolute access window. Pause clears active grant; manual lock. Lifecycle and elapsedRealtime, no persistent PIN or password.
101: platform KeyguardManager.createConfirmDeviceCredentialIntent + ActivityResult; API deprecated since 29 but used for credential-only compatibility with minSdk 26. This is system PIN/pattern/password confirmation, not a BiometricPrompt integration. No separate biometrics. UI gate, not a user-authentication-bound Android Keystore key; not protection against compromised app process. Does not change device settings.
102: both document and backup tools use access gate. Privacy transitions now RESUMED/PAUSE rather than STARTED/STOP; invalidated session tickets suppress stale results. Document content destroyed on lock. Backup password and decrypted import plans cleared; previously selected encrypted files may remain. Already confirmed writes and user-selected ciphertext export may complete. Reauthentication required after system picker. FLAG_SECURE retained from prior stage. Actual Android behavior not tested.
103: document overview counts; selectable 7/30/90-day viewing horizons; six filters (all, attention, past date, near, unknown, needs review), sorted by end date, paginated results. No legal inference or scheduled notifications.
104: offline guide, nine original short articles in four topics: safety, documents, privacy and educational general physics. Five-item temporary safety checklist. No weapon operating parameters, shooting optimization or ammunition-selection instructions. Official addresses available for explicit copy; no account access, network request, or user data transfer. Current text not a legal determination.
105: UI wiring in HuntingFieldPanel, documents, backup and guide; preserve encrypted storage and DVB1 formats; no new dependencies.
106: consolidated host regression: exact 11 source/test file SHA256 matched phone; compiled all six Kotlin core files and five test files together on Kotlin/JVM 1.9.0, JDK 21.0.12.1, target JVM 17. 42/42 scenarios passed (11 document, 9 backup, 6 privacy, 11 access/overview, 5 guide); 16 new scenarios. Two groups include 10000 repeated lifecycle sequences each; checklist all 32 subsets. Full project check-all and Android compile/instrumentation not performed. Source archive and restore verified separately.

## References
https://developer.android.com/reference/android/app/KeyguardManager
https://developer.android.com/guide/components/activities/activity-lifecycle
https://rosguard.gov.ru/page/index/oruzhejnaya-gramotnost
https://36.rosguard.gov.ru/Page/Index/pravila-xraneniya-nosheniya-i-transportirovki-oruzhiya
https://24.rosguard.gov.ru/News/Article/informaciya-dlya-grazhdan-po-polucheniyu-spravki-o-nalichiiotsutstvii-grazhdanskogo-oruzhiya?print=true
Official portal links also included: https://fpko.rosguard.gov.ru/, https://pravo.gov.ru/, https://mchs.gov.ru/.
No third-party source copied. No external API or paid service.

## Remaining
Real Android acceptance: credential success/cancel/no secure screen, rotation/process death, background/manual/timeout, picker export/import and cancellation, secure dialog and screen capture. Verify API 26–35 behavior; evaluate modern Android BiometricPrompt after toolchain availability. Notification privacy/opt-in, portable backup recovery with unreadable local store, authentication-bound encryption design, general accessibility and release audit. No automatic claim of full application readiness.
