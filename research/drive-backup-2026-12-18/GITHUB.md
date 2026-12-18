# Google Drive backup mirrored to GitHub

**Дата зеркалирования:** 2026-12-18  
**Ветка:** `arena/f693796a-dalveter`  
**PR:** https://github.com/turrope13/DALVETER/pull/436

## Outer ZIP (Drive → workspace)

| Поле | Значение |
|---|---|
| Drive file | `DALVETER_backup_2026-12-18.zip` |
| Drive id | `1Ey_VknzJKOK95Vudgo26ToN3vurkxsjP` |
| Bytes | 53330910 |
| SHA-256 | `448b785142968142c6a910617c358875ce4c0b07594080d9a09343690790c798` |
| Drive view | https://drive.google.com/file/d/1Ey_VknzJKOK95Vudgo26ToN3vurkxsjP/view?usp=drivesdk |

SHA-256 повторно посчитан после download и совпал с Drive `sha256Checksum` и с заявленным в предыдущей сессии.

Полный zip **не** коммитится в git (53 MiB > GitHub 50 MiB warning). Он выкладывается как GitHub Release asset на эту ветку (draft, не product release).

## Extracted into this directory (git)

Проверены SHA-256 из вложенного `SHA256SUMS.txt`:

- `README.md`
- `SHA256SUMS.txt`
- `local-commits.txt` — 10 коммитов супер-лаба на базе `origin/pr/422`
- `local-commits.patch` — `git format-patch --stdout --binary origin/pr/422..HEAD`

Не распаковывались в рабочее дерево и не применялись:

- `source-head.zip` (git archive HEAD супер-лаба)
- `local-history.bundle`

Они остаются внутри outer ZIP / Release asset. Не накатывать patch на `arena/f693796a-dalveter`: другая база (`main` `8ebff2b`, не `origin/pr/422`).
