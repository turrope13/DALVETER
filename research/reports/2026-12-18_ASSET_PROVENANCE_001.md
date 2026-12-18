# DALVETER · asset provenance and host gate · 2026-12-18

## Result

The historical `integration/upstream/DALVETER_ASSETS_FINAL.zip` dependency has been removed from the default full host gate without disabling resource checks. The default check now verifies all 82 vector resources against committed Git-blob and SHA-256 provenance, Android XML shape and Kotlin references. The historical archive comparison remains available only through an explicit `--archive PATH` option.

`bash scripts/local/check-all.sh` completed with **exit 0** in 1692.314 seconds after this change. The integrated-vector check reports `upstream archive NOT_RUN`; this is not a claim that the missing historical archive was verified.

## Archive search

- Local remote inventory contained 552 refs. Targeted `git log --all --full-history` queries for `integration/upstream/DALVETER_ASSETS_FINAL.zip`, `integration/upstream/DALVETER_LOCAL_094.zip` and their root-level names returned no commits.
- Trees at `8ebff2bdd9d4c63fc9f07615ef762fc7c4ce871c`, `287b9fd474cf432811ba97b49bae955c3805c253`, `54db9a6feb51f1a867d0215edb91c35209474401`, `184a6e6fa311a8304229a612d22522e3577a8bff`, `862ec0b47e527edd9ac4d8b8869c4cd6f99dd76e`, `a84efe7f0e9b09780307a697cb98cc7570e39bc9` and `b4a1bfcac90081cbec77f8469b892661a655542f` contained no matching ZIP.
- GitHub REST `commits?path=...` queries for the two integration paths and two root-level archive names returned empty lists.
- Public exact-name web searches returned no relevant DALVETER archive. `integration/upstream/DALVETER_LOCAL_094.sha256` is only a checksum pointer to `DALVETER_LOCAL_094.zip`; the ZIP itself is absent.
- This was not an exhaustive scan of every historical branch tree or a private/authorized external source. No credentials were available, and no archive was fabricated or substituted.

## Why the current application does not need the ZIP at runtime

- All 82 resources listed by `RESOURCE_MANIFEST.json` exist under `app/src/main/res/drawable`.
- Every resource is valid vector XML and has a Kotlin `R.drawable` reference.
- All 82 current files are byte-identical to the same files in Git commit `8ebff2bdd9d4c63fc9f07615ef762fc7c4ce871c` and in PR #422 base `b4a1bfcac90081cbec77f8469b892661a655542f`.
- Application Kotlin/code references the drawable resources, not the ZIP. The ZIP was referenced only by the host provenance script and manifest metadata.

## Verification

- `python3 scripts/local/check-integrated-vectors.py`: **82 PASS**, exit 0; [integrated-vectors.log](2026-12-18_ASSET_PROVENANCE_001/integrated-vectors.log).
- `bash scripts/local/check-all.sh`: **exit 0**; [check-all.log](2026-12-18_ASSET_PROVENANCE_001/check-all.log).
- No APK/AAB, emulator, device test, AAPT2 validation, Android Lint or RuStore validation was performed by this host gate.
- Historical archive byte comparison and full license/provenance review remain **NOT_RUN** until a genuine authorized archive is supplied.

## Reproduction

```bash
python3 scripts/local/check-integrated-vectors.py
# Optional, only with a genuine authorized archive:
python3 scripts/local/check-integrated-vectors.py --archive /path/to/DALVETER_ASSETS_FINAL.zip
```

The provenance manifest is `integration/upstream/integrated-vector-provenance.json`; it records the source Git commit, Git blob IDs and SHA-256 hashes rather than pretend archive contents.
