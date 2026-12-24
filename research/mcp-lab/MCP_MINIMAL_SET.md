# MCP MINIMAL SET (ЭТАП015 §8/§41-E)
Дата: 2026-12-24 · Бюджет 0₽

## Фактическая поддержка Arena
- В сессии доступны **connectors** (dropbox, figma, gmail, google_drive) — НЕ произвольные MCP-серверы.
- Нативного подключения MCP-серверов (stdio/HTTP) в Arena Agent Mode **не обнаружено** → не предполагаем (§8).
- Вывод: MCP-интеграции невозможны → используем CLI/локальные скрипты (fallback §8).

## Выбранный минимальный набор (замена MCP — прямые инструменты)
| Функция MCP | Инструмент | Статус |
|---|---|---|
| Kotlin docs search | ctx_query + libs.versions.toml (mcp.kotlinlang.org — недоступен из сессии) | INTEGRATED |
| Codebase graph | ctx_query {sym,file,search} (FTS5) + grep | INTEGRATED |
| SQLite inspect | sqlite3 CLI (тестовые базы) | INTEGRATED |
| C++/JNI LSP | clangd host (при задаче §13) | DISCOVERED |
| GitHub | git CLI + web (API rate-limited) | INTEGRATED |
| ADB/устройства | прямой adb (при наличии стенда; DroidBridge запрещён) | BLOCKED (нет устройства) |
| Semgrep | локальный CLI (OSS), при задаче §17 | DISCOVERED |

## Ограничения (§8)
Не устанавливать несколько серверов с одинаковыми функциями; локальный stdio/loopback; без широких токенов;
без секретов; без платных API; @latest запрещён; проверка RAM/CPU перед каждым подключением.
