# DALVETER — обязательные правила использования Super Lab в новых чатах

Контрольная точка технической работы: e9d6f026e7350bfad7326f0d3b1db8f1c08cbcf8 (15.12.2026). Пользователь приостановил расширение лаборатории; до нового задания не добавлять инструменты, не менять код и не запускать новые задачи. Это не запрещает использование уже созданной лаборатории в последующих явно порученных задачах DALVETER.

## Восстановление контекста в начале каждого чата
1. Открыть https://github.com/turrope13/DALVETER и проверить актуальный main, открытые PR, их head SHA и последние результаты CI. Лаборатория находится в PR #2, ветка development/github-super-lab-20261215; проверять актуальный head, не использовать исторический SHA как вечную последнюю версию. Не объединять ветки автоматически, учитывать параллельную разработку.
2. Прочитать AGENTS.md в ветке лаборатории, этот файл, research/SUPER_LAB_HANDOFF.md, research/ANDROID_DEVELOPMENT_KIT.md, research/AGENT_KIT_LOCK.json и последний отчёт этапа. Для поиска решений использовать research/SOURCE_REGISTRY.json и research/PRIORITY_REVISIONS.json. Сверить новые результаты Actions, а не только исторические отчёты.
3. Для любой задачи DALVETER применять подходящие уже добавленные инструменты, не устанавливая всё заново и не запуская нерелевантные проверки. Если инструмент недоступен в текущей среде, использовать подходящий проверенный аналог и явно указать ограничение. Не считать наличие ссылки установкой.

## Рабочий инструментарий
| Задача | Инструменты и применение |
|---|---|
| Контекст, поиск, агентная работа | Context Mode (при доступном MCP), OpenCode при разрешённом бесплатном доступе, ограниченные выборки, точечное чтение, сводки тестов. Не утверждать экономию токенов без замеров. |
| Официальные знания Android | Android CLI 1.1.17205650, подписанный пакет и SHA-256 в research/probe_android_cli.sh; docs search/fetch подтверждены на GitHub Linux x86_64. Использовать фиксированные публичные запросы без исходников и персональных данных. Не применять команды сборки, SDK-мутации, устройств и эмулятора до разрешения. |
| Методология | Superpowers, Android Skills, Agent Skills Android — через шесть адаптированных проектных SKILL.md и зафиксированные upstream-ссылки, а не как якобы установленные оригинальные плагины. |
| Архитектура и UI | Now in Android, Architecture Samples, Compose Samples, Architecture Templates, Compose Android Template — референсы с проверкой лицензий, совместимости и необходимости. Не заменять приложение шаблоном. |
| Карты, погода, знания, полевые инструменты, планирование | Выбирать узкие решения из каталога, включая Mapsforge, MapLibre, BRouter, Trail Sense, Coil, Vico и другие; не дублировать зависимости, соблюдать права на код и данные, сохранять офлайн-режим. |
| Качество Kotlin | Detekt с текущим регрессионным порогом, ktlint без подавления ошибок, точечные исправления. Полный ktlint пока FAIL, Detekt raw exit 2, порог PASS. |
| Безопасность | Semgrep, Gitleaks, MobSFscan, OSV, pip-audit, Zizmor, ShellCheck, actionlint, проверка манифеста, лицензий и происхождения. Применять релевантные проверки, не утверждать полную безопасность. |
| Тестирование | Существующие host JVM/C++/Python/SQLite тесты, scripts/lab, scripts/local, scripts/qa, Robolectric только в режиме без упаковки. Записывать PASS/FAIL/BLOCKED/NOT_RUN. |
| Сохранение | GitHub Actions, небольшие обратимые коммиты и подробные отчёты с точными SHA, командами, результатами и ссылками. Не делать force push и не сливать непроверенный код. |

Шесть локальных навыков в .agents/skills/: dalveter-development-kit, dalveter-android-tools, dalveter-android-security, dalveter-compose-quality, dalveter-offline-storage, dalveter-engineering-verification. Читать нужный SKILL.md явно, даже если агент не обнаружил его автоматически. Проверка: python3 research/audit_agent_kit.py; онлайн-верификация — только при необходимости и разрешённом доступе.

## Последние подтверждённые результаты
- 134 источника, 19 проверенных ревизий и корневых лицензий, 23 workflow-файла, 6 локальных навыков, 7 зафиксированных upstream SKILL.md.
- Android CLI version/help: https://github.com/turrope13/DALVETER/actions/runs/49620627750; docs search/fetch: https://github.com/turrope13/DALVETER/actions/runs/49621409336.
- Контроль источников: https://github.com/turrope13/DALVETER/actions/runs/49622023263 — PASS.
- Semgrep: https://github.com/turrope13/DALVETER/actions/runs/49622023342 — PASS после уточнения правила BaseLoader; не означает полной безопасности YAML.
- Detekt порог: https://github.com/turrope13/DALVETER/actions/runs/49622023337 — PASS, не означает отсутствия замечаний.
- JVM IntegritySummary (70 сценариев) и route-document (15 сценариев), provenance, shell-analysis, workflow-security: PASS; общий Kotlin lint FAIL: https://github.com/turrope13/DALVETER/actions/runs/49622023237.
- Context Mode/OpenCode: ранее проверены установка и MCP-проба без модели. Реальная автономность, экономия лимитов, обнаружение навыков агентами и установка оригинальных плагинов не подтверждены.

## Постоянные ограничения
DALVETER только латиницей, Россия, RuStore, бюджет 0 рублей, без платных API/моделей/раннеров, без DroidBridge. Не собирать APK/AAB, не запускать эмулятор и установку приложения до явно разрешённого этапа. Не менять main через непроверенное слияние. Сохранять пользовательские данные и функциональность. Работать максимально крупными качественными блоками в рамках поручения, с проверками и сохранением результатов. Не выдавать неподтверждённое за выполненное.

## Отложенные предложения (НЕ подключены)
GitNexus, ast-grep, OpenRewrite, Kotest, Jazzer, Compose Lints, Dependency Analysis Gradle Plugin, CodeGraphContext, PIT Kotlin, Gradle Profiler, Kotlin Analysis API. Konsist и Reviewdog уже присутствуют в каталоге, но практическая активация не подтверждена. Собственные Code Intelligence, Auto Repair, Test Factory и Integration Engine — будущие направления, не готовые подсистемы. Не начинать их интеграцию без нового задания пользователя.

## Короткое задание для нового чата
Продолжай работу над DALVETER с актуального GitHub. Перед любыми изменениями открой PR #2, прочитай AGENTS.md и research/CROSS_CHAT_LAB_POLICY.md, проверь актуальные ветки и CI. Используй весь подходящий уже созданный инструментарий Super Lab, Context Mode, Android CLI и локальные навыки. Соблюдай ограничения, сохраняй изменения и подтверждённые результаты. Новые инструменты не устанавливай без отдельного поручения.
