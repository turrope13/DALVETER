# Security Ultra Lab (цикл 2026-12-21)

## Подключено и проверено

| Инструмент | Где | Результат цикла |
|------------|-----|-----------------|
| gitleaks 8.24.3 | CI | ран 1: 3, ран 3: **5 находок → триаж: все ложные, реальных секретов 0** (JSON в отчёте) |
| Semgrep (p/secrets, p/android) | CI | ран 1: **0 находок** |
| androguard 4.1.4 + apk_audit.py | CI | манифест/разрешения/exported/сертификаты/эвристика секретов → apk-audit.json |
| scripts/qa/security_audit.py | существующий проектный аудит | использован как есть (178 эвристических предупреждений по прошлому циклу — не дублировался) |
| SBOM (CycloneDX 1.5) | dep_sbom.py + Gradle dependency report | компоненты из фактического резолва |
| Dependency Review / CodeQL | GitHub | 📋 на следующий цикл (включить в workflow) |
| Trivy / OSV-Scanner | — | EVALUATED_BLOCKED локально (бинарники GitHub Releases); приоритет — запуск в CI следующим |

## Триаж находок gitleaks — ЗАВЕРШЁН (ран 3)

Все 5 находок рана 3 классифицированы как **ложные** (реальных секретов 0):

| Правило | Файл | Вердикт |
|---------|------|---------|
| generic-api-key ×2 | `app/src/main/cpp/llama.cpp/.../xxhash.h` (строки `_mm512_srli_epi64`) | шум vendored-зависимости → сканы перенесены **до** провижининга llama.cpp (workflow) |
| generic-api-key ×3 | `GearFavoriteStore.kt`, `JournalFavoriteStore.kt`, `PlannerFavoriteStore.kt` (ключи `favorite_*_ids_v1`) | обычные строки preference-ключей, не секреты |

Ран 1 (3 находки) — тот же класс preference-строк до провижининга.
Статус: скан остаётся не-блокирующим (`continue-on-error`); блокирующий
режим включается после добавления `.gitleaksignore` для подтверждённых FP
(следующий цикл).

## Проверяемые области MASVS (по apk_audit.py)

- ✅ разрешения (список + чувствительные флаги),
- ✅ exported-компоненты (explicit/intent-filter),
- ✅ allowBackup / debuggable / usesCleartextTraffic / networkSecurityConfig,
- ✅ подпись (cert SHA-256, validate_certificates),
- ✅ эвристика секретов в ресурсах,
- 📋 WebView, импорт/экспорт файлов, шифрование/Keystore — статические
  проверки существующим security_audit.py + ручной чеклист MASTG.

## Ограничения честно

- Сканы статические; отсутствие находок ≠ защищённость.
- Приватные исходники и пользовательские данные сторонним сервисам не
  передавались (Semgrep/gitleaks выполнялись на раннере GitHub внутри
  репозитория; внешние SaaS-сканеры не использовались).
- Секреты в Git не коммитились; GH_TOKEN использовался только как
  эфемерный токен Actions для публикации отчёта.
