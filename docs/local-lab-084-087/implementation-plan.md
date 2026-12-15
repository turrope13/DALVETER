# 084–087: backup safety, host verification
- 084: reproduce unsafe staging overwrite/deletion and symlink following; require exclusively created staging files; adapt the two production callers to a fresh private directory.
- 085: bound experimental checkpoint stream reads, distinguish EOF (-1) from malformed values; validate cancellation and prior generation integrity.
- 086: execute real host checkpoint and reference integrity tests, without enabling restoration.
- 087: integrate in LOCAL LAB, compare protected paths and hashes, package full and merge-only versions. No UI, resources, map or route changes; no new dependencies.
