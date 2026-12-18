# DALVETER · isolated scoped restore metadata codec · 2026-12-18

## Scope and provenance

Ported exactly from donor commit `9a1b68d6bde95970b28b96bb817bbfc7ae46db09` (`test(backup): prototype canonical scoped MAP Room restore metadata`) into local commit `5adeb5e0` on `arena/dalveter-super-lab-20261218`.

Added:

- `app/src/main/java/ru/dikora/app/data/backup/RestoreScopedOperationMetadata.kt`
- `app/src/test/java/ru/dikora/app/data/backup/RestoreScopedOperationMetadataTest.kt`
- `scripts/local/check-restore-scoped-metadata.sh` — standalone JVM/JUnit runner, no network, Android, packaging, or restore admission.

The donor commit explicitly describes itself as “Isolated codec and JVM tests only; no journal/admission or public restore integration.” The port preserves that boundary. Both ported blobs are byte-identical to the donor; [provenance.log](2026-12-18_SCOPED_METADATA_CODEC_001/provenance.log) also confirms that there are no production references outside the codec and its test. The new script is only a test entry point.

## Verification

Executed in the isolated worktree `/home/user/DALVETER-codec-worktree` with the cached Kotlin 2.0.21/JDK 17 toolchain:

| Check | Result | Raw log |
|---|---|---|
| Direct `kotlinc` compilation + `JUnitCore` | **PASS — OK (6 tests)** | [junit-direct.log](2026-12-18_SCOPED_METADATA_CODEC_001/junit-direct.log) |
| `bash scripts/local/check-restore-scoped-metadata.sh` | **PASS — OK (6 tests), exit 0** | [junit-script.log](2026-12-18_SCOPED_METADATA_CODEC_001/junit-script.log) |

The six tests cover canonical round-trip, operation-ID binding, unsupported versions/scope, noncanonical fields, torn/extended/corrupt records, and encoder rejection of malformed metadata.

## Boundaries and NOT_RUN

- This is an experimental codec, not a restore implementation. It does not create or consume a journal, acquire an exclusive lease, verify real snapshots, admit a restore, or enable the public restore screen.
- The source correctly describes SHA-256 as corruption detection, not tamper resistance. Callers must still independently pin and verify references and actual snapshots; successful decoding is not authorization.
- **NOT_RUN:** full Android Gradle test suite, Android Lint, device/emulator restore, remote GitHub Actions, APK/AAB, and release validation. The direct JVM result is not a claim about Android integration.
- The genuine `DALVETER_ASSETS_FINAL.zip` remains unverified; archive comparison remains **NOT_RUN**. No substitute archive or gate suppression was introduced.
- GitHub push/PR remains **BLOCKED** by unavailable write authentication. No `main` change, automatic merge, APK/AAB, paid resource, Codex, DroidBridge, or Figma connector was used.

## Next gate

Keep the codec isolated until a separately reviewed operation-specific admission design exists. If that design is later approved, add real manifest/reference readback and fail-closed recovery tests before connecting it to any restore path.
