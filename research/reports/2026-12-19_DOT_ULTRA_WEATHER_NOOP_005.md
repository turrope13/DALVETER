# DALVETER: keep the weather observation revision on an unchanged save

Parent: ee0892ed182b2ff774dabb12b0479c330156deb5 (Android source-only run 50405227607: 1760 pass, 1 skip, 0 Lint errors, 133 warnings / 30 info; both package-absence receipts and artifact SHA-256 verified).

A weather editor that confirmed an unchanged observation previously advanced updatedAt and caused a false edit conflict for a second editor. Compare the normalized candidate to the stored row under the existing transaction, after checking the expected revision. A whitespace-only change to a trimmed field no longer advances the revision. Actual changes still advance it, stale drafts still fail, and the missing linked-place repair remains enabled. Photo checks and confirmation/read-back behavior are unchanged. This does not claim that the SharedPreferences layer skips its write.

RED: unchanged confirmation returned success but changed the memory-backed record and its revision. GREEN: 28 host repository scenarios and 62 host cache scenarios, including continued linked-place repair and a real subsequent edit. A Robolectric SharedPreferences reopen case is added for Android CI; it was not run locally. No APK/AAB or device execution.
