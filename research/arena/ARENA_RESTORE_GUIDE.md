# ARENA_RESTORE_GUIDE — восстановление DALVETER (ЭТАП 004)

## A. Быстрое восстановление рабочей базы

```bash
git clone git@github.com:turrope13/DALVETER.git   # SSH (Deploy Key или ваш ключ)
cd DALVETER
git fetch origin arena/archive-20261222-full
git checkout arena/archive-20261222-full   # архив: evidence/infra/registries/checkpoints
```

Проверка целостности:
```bash
cd research/arena
sha256sum -c ARENA_FILE_CHECKSUMS.sha256    # ожидается 74 OK
python3 -m json.tool ARENA_ARCHIVE_MANIFEST.json > /dev/null && echo manifest-ok
```

## B. Ключевые ветки (после клонирования)

```bash
git log --oneline -1 main                          # 8ebff2bdd — база, не трогать
git log --oneline -1 arena/ci-prod-003             # e7be17628 — GREEN 1878/0/0/1
git log --oneline -1 arena/ci-k2-tests             # 96d45665e
git show origin/arena/ci-receipts:receipts/receipt.md   # квитанция CI (если fetch)
```

Восстановление рабочего worktree этапа003:
```bash
git worktree add wt-prod arena/ci-prod-003
cd wt-prod && git status   # ожидается чисто
```

## C. Среда (JDK/Gradle/SDK) — через restore_lab.sh

Источник: `research/arena/infrastructure/dalveter-infra/restore_lab.sh`
(3 исторические версии сохранены в `infrastructure/lab-script-variants/`;
актуальная проверенная = `infrastructure/dalveter-infra/scripts/restore_lab.sh`, VERIFY-PASS ×2).

```bash
cp -r research/arena/infrastructure/dalveter-infra ~/
~/dalveter-infra/restore_lab.sh restore    # качает pinned-архивы, раскладывает в .cache/dalveter-lab
source ~/dalveter-infra/scripts/env-lab.sh # JAVA_HOME/ANDROID_HOME/GRADLE_USER_HOME
```

Pinned-зависимости (§9: версии; SHA в `evidence/06_GitHub_Refs_and_CI.zip` и Drive `05_SHA256SUMS.txt`):
- zulu17.70.201-ca-jdk17.0.21.1-linux_x64.tar.gz
- gradle-8.9-bin.zip / gradle-8.9.zip
- build-tools_r34-linux.zip, platform-35_r02.zip, android-ndk-r26d-linux.zip, cmake-3.22.1-linux.zip

Запуск проверки (БЕЗ сборки APK — запрет §12):
```bash
./gradlew testDebugUnitTest lintDebug \
  -I gradle/verify-no-packaging.init.gradle \
  -I gradle/arena-tests.init.gradle --no-parallel --max-workers=1
```

## D. Уникальные восстановления

1. **gemini-lab история** (нет в DALVETER):
   ```bash
   git bundle verify research/arena/recovery/DALVETER-gemini-lab.bundle
   git clone research/arena/recovery/DALVETER-gemini-lab.bundle gemini-lab   # main=351d5e4
   ```
2. **petro-ветки из DALVETER_1419.bundle** (включая `recovery-unverified@9b59acd6`,
   отличающуюся от удалённой `332cce84`):
   ```bash
   # prerequisites: 050aa607 (= refs/drive-bundle/archive/050aa607…, есть удалённо) и 807b0a66
   # → bundle verify/fetch выполнять из ПОЛНОГО клона DALVETER (не depth-1)
   git bundle verify research/arena/recovery/DALVETER_1419.bundle
   git fetch research/arena/recovery/DALVETER_1419.bundle 'refs/heads/*:refs/heads/petro-bundle/*'
   ```
   `DALVETER-gemini-lab.bundle` — самодостаточный («complete history», main `351d5e4` НЕ в DALVETER),
   verify проходит в любом клоне.
3. **K2-эксперименты/квитанции**: `research/arena/evidence/k2-runs-20261218-21/` (35 файлов).
4. **Патчи портов этапа003**: `research/arena/infrastructure/port-patches/port{A,B3,C3,D3,E3,F3}.patch`
   (`git apply --3way portF3.patch` на базе f8dc7d31 — но-оп/инверсия: см. PARALLEL_DEV_REGISTRY §F).
5. **PR-аудит**: `research/arena/registries/PARALLEL_DEV_REGISTRY.md` (§F = вердикты #423–437).

## E. Google Drive (второй уровень)

https://drive.google.com/drive/folders/14MVj2fcbgc5x2cQTC6-toB2HL7n04X4C
Сверка: `05_SHA256SUMS.txt` + `01_Содержание с ссылками.csv` + `03_Где найти файлы из архивов.csv`.

## F. Чего НЕВОЗМОСТНО восстановить (задокументировано честно, §2)

- `/var/tmp/dalveter/*` до рестарта 2026-12-21 (lab, gradle-home, home, toolchain) — УТРАЧЕНО рестартом;
  восстановлено частично в `~/.cache/dalveter-lab` через restore_lab.sh. Содержимое утраченного
  gradle-home/home (кэши, tmp-файлы) невосстановимо; значимые наработки вырезаны в архив ДО потери.
- Логи транспортных событий/тайминги вне сохранённых квитанций.
