# DOT ULTRA 012 — export records whose titles exceed the picker locator limit

Base `9f99143232b53f85c402866ee1443baa3b697e6f`; draft #437. The export request stored a full filename suggestion, but its own decoder rejects suggestions longer than 160 UTF-16 units. Returning a destination while that request is active therefore yielded an unusable locator, even when the record title was valid. Only the serialized suggestion is bounded now; an emoji is never split at the cap. The record ID, type/module, privacy workflow, original title, and filename sanitization used to open the picker are unchanged. Decoder limits are unchanged.

- Exact host RED: a 300-character title lost the locator with the original code. GREEN using repository-pinned Android 15 Robolectric android-all JSON on JVM: long and short suggestion, Unicode boundary, identity and flag, rejection of oversized raw filename and ID.
- Added Robolectric regression through the export gate and synthetic picker result. Physical provider/SAF and process death not run. No APK/AAB or workflow changes.
