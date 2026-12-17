# DALVETER Multi-Agent Studio · ACP/MCP, этап 1

## Наблюдаемые факты

- Android Studio **Rabbit 3, 2026.2.3** в существующем Codespace открылся через XFCE и **закрытый** туннель noVNC. GitHub показал Private, noVNC показал Connected (encrypted), видны рабочий стол, стартовый экран IDE и **Settings → Tools → AI → Agents**. Телеметрия отклонена. Marketplace показал Google Antigravity, Codex, GitHub Copilot; локальные агенты можно добавлять через JSON. UI помечает функцию preview в этой сборке; доступ аккаунта и отсутствие расходов не следуют из видимости карточки.
- Android CLI `1.1.17205650` уже установлен с официальными Android command-line tools. Команда `sdkmanager --version` в этом дистрибутиве запускает CLI и сообщает её версию. SDK 35/NDK 26.3.11579264/JDK 17/Gradle 8.9 и CLI lint/static инструменты отражены в [отчёте 003](2026-12-17_CLOUD_SUPER_LAB_003.md). Никаких команд установки на Android, Gradle-пакетов или IDE-эмулятора.
- Context Mode 2.2.21: синтетический MCP stdio initialize/tools/list PASS (9 инструментов), без сетевой модели и данных проекта. Context7 через подключённый инструмент вернул публичные материалы спецификации ACP (JSON-RPC, initialize/session/new/session/update). Это не автоматическое подключение Context7 к каждому агенту IDE.
- Два параллельных протокольных теста с фиксированными ответами `NAVIGATION` и `BACKUP` прошли на компьютере Дота. Они не обращаются к моделям, файлам проекта и MCP, не выполняют команды и не являются результатом реальных ИИ-правок. Живые независимые инженерные задачи ведутся отдельными агентами/ветками DALVETER и учитываются отдельно.

## Нулевая стоимость: политика подключения

| Агент | Решение |
| --- | --- |
| OpenCode | Установлен 2.5.1. Использовать `opencode acp` через проверку initialize-only в чистом HOME. Без настроенного и разрешённого бесплатного провайдера не отправлять `session/prompt`, не указывать API-ключи и не использовать тарифицируемые запасные модели. |
| Antigravity | Доступен в официальном реестре Studio; Google AI Pro в поддерживаемом регионе может дать включённую квоту. Ранее для аккаунта указан российский регион; Россия отсутствует в опубликованном списке поддержки. Не менять регион и не обходить ограничения. Не заявлять о подключении/проверке тарифа аккаунта. |
| Gemini CLI | Google прекратил потребительский доступ для Free/Google AI Pro/Ultra с 18 июня 2026; не устанавливать устаревший клиент как решение для этой подписки и не переходить на API или Enterprise. |
| GitHub Copilot CLI | Документирован ACP `copilot --acp --stdio` и ограниченный Free, но Codespaces не даёт право на Copilot. Официальные экспортные ограничения включают Россию; не авторизовывать для неподдерживаемого режима. |
| OpenAI Codex | Android Studio показывает адаптер, ChatGPT Plus включает Codex в поддерживаемых регионах. OpenAI не указывает Россию в списке поддержки; не настраивать API-ключ, не изменять регион, не считать видимость карточки рабочей авторизацией. |
| Qwen | ACP `--acp` документирован, бесплатный Qwen OAuth прекращён 15 апреля 2026. Не подключать платный хостинг. Локальная модель отдельный эксперимент, не включена. |

## Безопасная конфигурация и запуск

1. В `Tools → AI → Agents → JSON` объединить **только два именованных fixture-блока** из [примера](../../.devcontainer/agent-studio/acp-fixtures.example.json) с существующими настройками. Не стирать другие записи. Абсолютная папка `/workspaces/DALVETER` относится к этому Codespace. Оба MCP-флага выключены по умолчанию у fixture; не давать агенту терминал, запись и секреты.
2. Проверка без IDE: `python3 .devcontainer/agent-studio/acp-smoke.py`. Опционально `--opencode-init` запускает отдельный чистый процесс OpenCode и передаёт **только initialize**, без проекта и без prompt. Никакого автоматического переключения на модель. Нет демонстрации живой авторизованной облачной модели.
3. Для реальных задач: зафиксировать подтверждённый исходный SHA, назначить уникальную ветку/worktree и список допустимых путей, проверять пересечение путей и фактический diff; независимый проверяющий сравнивает результаты. Любые попытки записи в соседнюю ветку, использования закрытых данных, добавления ключей, онлайн-модели с непроверенной квотой либо упаковки отменять. Слияние только после исходникового CI и проверки. При 2 vCPU — один тяжёлый Gradle одновременно; два лёгких протокольных курса допустимы.
4. Проверенные MCP-серверы добавлять по одному и под разрешения конкретного агента. На этом этапе Context7 используется только для запросов к публичным документам, не для выгрузки исходников. Context Mode MCP готов к отдельным временным синтетическим сессиям; не делится индексом между изолированными задачами без подтверждения.

Источники: [Android BYOA](https://developer.android.com/blog/posts/ai-agents-android-studio-integration), [OpenCode ACP](https://opencode.ai/docs/cli/acp), [ACP v1](https://github.com/agentclientprotocol/agent-client-protocol), [формат acp.json](https://www.jetbrains.com/help/ai-assistant/acp.html), [Google: переход с Gemini CLI](https://developers.googleblog.com/an-important-update-transitioning-gemini-cli-to-antigravity-cli/), [регионы Antigravity](https://antigravity.google/docs/faq/), [возможности Copilot Free](https://docs.github.com/en/copilot/get-started/plans), [правила GitHub](https://docs.github.com/en/site-policy/other-site-policies/github-and-trade-controls#github-copilot), [Codex по подписке ChatGPT](https://help.openai.com/en/articles/11369540-using-codex-with-your-chatgpt-plan), [регионы OpenAI](https://help.openai.com/en/articles/7947663-chatgpt-and-openai-api-supported-countries-and-territories), [Qwen Code](https://github.com/QwenLM/qwen-code/blob/main/docs/users/support/tos-privacy.md).

APK/AAB, публичные порты и платные покупки не создавались. Ключи, токены и настройки аккаунта не записаны в Git.
