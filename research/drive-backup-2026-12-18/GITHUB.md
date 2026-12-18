# Google Drive backup — provenance only (not in the product tree)

**PR:** https://github.com/turrope13/DALVETER/pull/436  
**Ветка:** `arena/f693796a-dalveter`

The 53 MiB outer ZIP is **not** part of the application product. It was removed from HEAD so review diffs stay source-sized. Bytes remain:

- Google Drive `1Ey_VknzJKOK95Vudgo26ToN3vurkxsjP` SHA-256 `448b785142968142c6a910617c358875ce4c0b07594080d9a09343690790c798`
- Git history of this branch at `259dd25` (`research/drive-backup-2026-12-18/DALVETER_backup_2026-12-18.zip`)
- Draft tag `arena-drive-backup-2026-12-18` (asset upload to uploads.github.com failed from the sandbox)

## Kept in git (small)

- `README.md`, `SHA256SUMS.txt` — inner artifact checksums
- `local-commits.txt` — ten super-lab commit ids
- `local-commits.patch` — format-patch vs `origin/pr/422`

Do not copy the ZIP into `app/`. Do not treat history blob as an Android acceptance artifact.
