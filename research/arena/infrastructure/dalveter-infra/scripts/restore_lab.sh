#!/usr/bin/env bash
# DALVETER PERSISTENT LAB — единый сценарий обнаружения/восстановления после рестарта контейнера.
# ЭТАП 002 §4. Использование:
#   restore_lab.sh status    — быстрый статус (что цело, что потеряно)
#   restore_lab.sh manifest  — пересчитать контрольные суммы (после осознанных изменений)
#   restore_lab.sh verify    — сверить скрипты/квитанции/ worktree с манифестом
#   restore_lab.sh restore   — ПОЛНОЕ восстановление: worktree, скрипты, SSH-ключ, JDK/Gradle/SDK
#   restore_lab.sh restore --fast  — без перекачки тулчейна (только worktree/скрипты/ключ)
# Правила: единственный источник истины — JuiceFS (/home/user); /var/tmp — толькорабочее,
# восстанавливаемое. Приватный SSH-ключ хранится в /home/user/.git-credentials (исключён
# из снапшотов) и НИКОГДА не выводится.
set -euo pipefail

INFRA=/home/user/dalveter-infra
SCRIPTS=$INFRA/scripts
MANIFEST=$INFRA/lab_manifest.json
CHECKPOINT=$INFRA/checkpoint.json
WT=/var/tmp/dalveter/wt/base-f8dc
LAB=/var/tmp/dalveter/lab
RUNS=/var/tmp/dalveter/runs
CACHE=/home/user/.cache/dalveter-runs
REPO_CLONE=/home/user/dalveter
BASE_SHA=f8dc7d312d63ab0385e71ed73fb45a1ba7d06940
SSH_BACKUP=/home/user/.git-credentials

cmd=${1:-status}
fast=${2:-}

log() { printf '[%s] %s\n' "$(date -u +%H:%M:%S)" "$*"; }

toolchain_ok() {
  [ -x "$LAB/jdk/bin/java" ] && [ -x "$LAB/gradle-8.9/bin/gradle" ] && [ -d "$LAB/android-sdk/platforms" ]
}

status() {
  log "uptime: $(uptime -p 2>/dev/null || uptime)"
  if [ -d "$WT" ]; then
    log "worktree: OK ($(git -C "$WT" rev-parse --short HEAD 2>/dev/null || echo '?'))"
  else
    log "worktree: MISSING ($WT)"
  fi
  if toolchain_ok; then log "toolchain: OK ($( "$LAB/jdk/bin/java" -version 2>&1 | head -1 ))"; else log "toolchain: MISSING"; fi
  log "scripts in lab: $(ls "$LAB"/*.py "$LAB"/*.sh 2>/dev/null | wc -l || true) files; infra backup: $(ls "$SCRIPTS" 2>/dev/null | wc -l || true) files"
  log "receipts cache: $(ls "$CACHE" 2>/dev/null | wc -l || true) files"
  log "runs dir: $(ls "$RUNS" 2>/dev/null | wc -l || true) files"
  [ -f "$SSH_BACKUP" ] && grep -q 'arena CI ssh private key' "$SSH_BACKUP" 2>/dev/null && log "ssh key backup: present" || log "ssh key backup: absent"
  [ -f "$MANIFEST" ] && log "manifest: present" || log "manifest: ABSENT (run: restore_lab.sh manifest)"
}

manifest() {
  mkdir -p "$SCRIPTS"
  python3 - "$SCRIPTS" "$MANIFEST" "$BASE_SHA" <<'PY'
import hashlib, json, os, sys, time, subprocess
scripts_dir, out_path, base_sha = sys.argv[1], sys.argv[2], sys.argv[3]
files = {}
for name in sorted(os.listdir(scripts_dir)):
    p = os.path.join(scripts_dir, name)
    if os.path.isfile(p):
        files[name] = hashlib.sha256(open(p, 'rb').read()).hexdigest()
def sh(cmd):
    try: return subprocess.check_output(cmd, shell=True, text=True, timeout=20).strip()
    except Exception: return None
wt = '/var/tmp/dalveter/wt/base-f8dc'
manifest = {
    "created_utc": time.strftime('%Y-%m-%dT%H:%M:%SZ', time.gmtime()),
    "base_sha": base_sha,
    "worktree_sha": sh(f"git -C {wt} rev-parse HEAD") if os.path.isdir(wt) else None,
    "ci_branch": "arena/ci-k2-tests",
    "ci_commit": "954fea931",
    "scripts_sha256": files,
    "receipts_count": len(os.listdir('/home/user/.cache/dalveter-runs')) if os.path.isdir('/home/user/.cache/dalveter-runs') else 0,
    "toolchain": {"jdk": "temurin-17 (restorable via Adoptium API)", "gradle": "8.9", "android_cmdline_tools": "latest via dl.google.com", "robolectric": "downloaded by Gradle via -ProbolectricRepoUrl (GCS Maven Central mirror)"},
}
json.dump(manifest, open(out_path, 'w'), indent=2, ensure_ascii=False)
print(f"manifest written: {out_path} ({len(files)} scripts)")
PY
}

verify() {
  [ -f "$MANIFEST" ] || { log "FAIL: no manifest"; return 1; }
  python3 - "$MANIFEST" "$SCRIPTS" <<'PY'
import hashlib, json, os, sys
m = json.load(open(sys.argv[1])); scripts_dir = sys.argv[2]
bad = []
for name, want in m.get("scripts_sha256", {}).items():
    p = os.path.join(scripts_dir, name)
    if not os.path.isfile(p): bad.append(f"missing:{name}"); continue
    got = hashlib.sha256(open(p, 'rb').read()).hexdigest()
    if got != want: bad.append(f"changed:{name}")
print("verify scripts:", "OK" if not bad else "FAIL " + ", ".join(bad))
sys.exit(1 if bad else 0)
PY
  local wt_sha
  wt_sha=$(git -C "$WT" rev-parse HEAD 2>/dev/null || echo missing)
  log "worktree sha: $wt_sha (expect $(python3 -c "import json;print(json.load(open('$MANIFEST')).get('worktree_sha'))"))"
  log "receipts: $(ls "$CACHE" | wc -l || true) (manifest: $(python3 -c "import json;print(json.load(open('$MANIFEST')).get('receipts_count'))"))"
}

restore() {
  log "=== PERSISTENT LAB RESTORE ($( [ "$fast" = --fast ] && echo fast || echo full )) ==="
  # 1. worktree
  if [ ! -d "$WT" ]; then
    log "worktree missing -> prune + add --detach $BASE_SHA"
    git -C "$REPO_CLONE" worktree prune || true
    mkdir -p "$(dirname "$WT")"
    git -C "$REPO_CLONE" worktree add --detach "$WT" "$BASE_SHA"
    # re-apply CI branch state if it existed in manifest
    if [ -f "$MANIFEST" ] && python3 -c "import json,sys; sys.exit(0 if json.load(open('$MANIFEST')).get('ci_commit') else 1)" 2>/dev/null; then
      log "note: CI branch arena/ci-k2-tests re-created by push from receipts; local worktree stays detached at base"
    fi
  fi
  # CI-ветка живёт в общем refs/ JuiceFS-клона (коммиты в общем object-store) — переключаемся, если есть
  if git -C "$WT" show-ref --verify --quiet refs/heads/arena/ci-k2-tests 2>/dev/null; then
    cur=$(git -C "$WT" rev-parse HEAD)
    tip=$(git -C "$WT" rev-parse arena/ci-k2-tests)
    if [ "$cur" != "$tip" ]; then
      git -C "$WT" switch arena/ci-k2-tests >/dev/null 2>&1 || git -C "$WT" checkout arena/ci-k2-tests >/dev/null 2>&1 || true
      log "switched to arena/ci-k2-tests: $(git -C "$WT" rev-parse --short HEAD)"
    fi
  fi
  log "worktree sha: $(git -C "$WT" rev-parse HEAD)"
  # 2. scripts from JuiceFS backup
  mkdir -p "$LAB" "$RUNS"
  cp -f "$SCRIPTS"/* "$LAB/" 2>/dev/null || true
  chmod +x "$LAB"/*.py "$LAB"/*.sh 2>/dev/null || true
  log "scripts restored: $(ls "$LAB"/*.py "$LAB"/*.sh 2>/dev/null | wc -l || true) files"
  # 3. ssh key -> ~/.ssh (private key NEVER printed)
  if grep -q 'arena CI ssh private key' "$SSH_BACKUP" 2>/dev/null; then
    mkdir -p ~/.ssh && chmod 700 ~/.ssh
    grep -v '^#' "$SSH_BACKUP" > ~/.ssh/id_ed25519
    chmod 600 ~/.ssh/id_ed25519
    # public key may be absent in backup; regenerate deterministically is impossible — keep pub if exists
    [ -f /var/tmp/dalveter/ssh/id_ed25519.pub ] && cp -f /var/tmp/dalveter/ssh/id_ed25519.pub ~/.ssh/id_ed25519.pub || true
    log "ssh private key restored to ~/.ssh/id_ed25519 (not printed)"
  else
    log "ssh key backup absent — push path needs key re-issue"
  fi
  # 4. toolchain
  if [ "$fast" = --fast ]; then
    log "fast mode: toolchain untouched"
  elif toolchain_ok; then
    log "toolchain already OK"
  else
    log "downloading toolchain (Temurin 17, Gradle 8.9, Android cmdline-tools)..."
    mkdir -p "$LAB"
    if [ ! -x "$LAB/jdk/bin/java" ]; then
      curl -fsSL -o "$LAB/jdk.tgz" "https://api.adoptium.net/v3/binary/latest/17/ga/linux/x64/jdk/hotspot/normal/eclipse"
      mkdir -p "$LAB/jdk-extract" && tar -xzf "$LAB/jdk.tgz" -C "$LAB/jdk-extract"
      jdir=$(ls -d "$LAB/jdk-extract"/jdk-* | head -1)
      ln -sfn "$jdir" "$LAB/jdk" && rm -f "$LAB/jdk.tgz"
      log "jdk: $("$LAB/jdk/bin/java" -version 2>&1 | head -1)"
    fi
    if [ ! -x "$LAB/gradle-8.9/bin/gradle" ]; then
      curl -fsSL -o "$LAB/gradle.zip" "https://services.gradle.org/distributions/gradle-8.9-bin.zip"
      (unzip -q "$LAB/gradle.zip" -d "$LAB" || python3 -m zipfile -e "$LAB/gradle.zip" "$LAB") && rm -f "$LAB/gradle.zip"
      log "gradle: $("$LAB/gradle-8.9/bin/gradle" --version | grep Gradle | head -1)"
    fi
    if [ ! -d "$LAB/android-sdk/platforms" ]; then
      mkdir -p "$LAB/android-sdk/cmdline-tools"
      curl -fsSL -o "$LAB/cmdtools.zip" "https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"
      (unzip -q "$LAB/cmdtools.zip" -d "$LAB/android-sdk/cmdline-tools" || python3 -m zipfile -e "$LAB/cmdtools.zip" "$LAB/android-sdk/cmdline-tools")
      mv "$LAB/android-sdk/cmdline-tools/cmdline-tools" "$LAB/android-sdk/cmdline-tools/latest" 2>/dev/null || true
      rm -f "$LAB/cmdtools.zip"
      export ANDROID_HOME="$LAB/android-sdk" JAVA_HOME="$LAB/jdk"
      yes | "$LAB/android-sdk/cmdline-tools/latest/bin/sdkmanager" --licenses >/dev/null 2>&1 || true
      "$LAB/android-sdk/cmdline-tools/latest/bin/sdkmanager" "platforms;android-35" "build-tools;34.0.0" "platform-tools" >/dev/null
      log "android sdk: $(ls "$LAB/android-sdk/platforms")"
    fi
  fi
  # 5. verify
  [ -f "$MANIFEST" ] && verify || log "manifest absent — run manifest after restore"
  # 6. queue
  [ -f "$CHECKPOINT" ] && log "task queue:" && python3 -c "import json;[print('  -',t['id'],t['status'],t['title']) for t in json.load(open('$CHECKPOINT'))['queue']]"
  log "=== RESTORE DONE ==="
}

case "$cmd" in
  status) status ;;
  manifest) manifest ;;
  verify) verify ;;
  restore) restore ;;
  *) echo "usage: $0 status|manifest|verify|restore [--fast]"; exit 2 ;;
esac
