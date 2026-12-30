# DALVETER / AI Assistant & Context Lab — отчёт для Петро

## 1. Инструменты

- Git 2.56.1, ripgrep 15.2.0, Kotlin/JVM, JUnit XML и локальный разбор логов. SQLite 3.53.1 с FTS5 доступен. Отдельная база FTS и AST-поиск для этой правки не потребовались.
- Context Mode 2.2.25, https://github.com/mksglu/context-mode#install-codex . Проверены SHA512 пакета, setup для Codex и прямые MCP-вызовы ctx_index/ctx_search через stdio в изолированном HOME. Автохуки активной сессии не включались. После EOF сервер завершился по SIGTERM. Установка временная.
- Исходники индексировались локально. Для проверенного процесса strace не показал сетевых вызовов. Это наблюдение для двух операций, без гарантии для других функций. Глобальные настройки не менялись. Платные API и покупки не использовались.

## 2. Измерения и ограничения

- Срез AiSearchEngine.kt во время работы — 15 242 байта, 32 фрагмента. Ответ индексации 56 байт, поиск seasonConstraint 1 153 байта, две операции за 73 мс. Это размер вывода, не расход токенов. Синтетическая проверка — 22 778 байт на входе и 71 байт результата поиска.
- Облако — 2 CPU, 8 ГиБ, JDK 21, SDK 35, Build Tools 34.0.0. Кэш Gradle изначально пуст. Gradle 8.9 скачан отдельно с проверкой SHA256 после отказа соединения wrapper. Начальный запуск с NDK остановлен, использован штатный профиль без native AI.
- Журнал — проверены 1 266 веток, main отстаёт от V129 на 170 коммитов. Проверены материалы Gemini C014, затем отдельно изменены Compose и поиск. В C014 ключ пропускал body и sourceTitle, поиск игнорировал отрицательные токены. Код C014 не переносился.

## 3. Версии

- V129 — 98d77dcc1823f554bbe687b69eb090dbf91eba03.
- База PR — 012b2ddea6ddb08fb692669c1c42979675ca1695. Единственное изменение после контрольной точки касается workflow V129.
- Итоговый SHA кода и тестов — 6bce5b4c5f6e7fd404b9146abc7d171b1dadb93c. Сам отчёт добавляется отдельным коммитом.
- https://github.com/turrope13/DALVETER/tree/codex/ai-assistant-quality
- https://github.com/turrope13/DALVETER/pull/442 — черновик, без автослияния. main и ветки Петро не изменялись.

## 4. Изменённые файлы

Пути Kotlin приведены относительно ru/dikora/app в app/src/main/java и app/src/test/java.

- AGENTS.md — карта вызовов, команды и правила повторного использования результатов.
- data/ai/EncyclopediaQuery.kt — нормализация NFC, ё/е, словоформы, алиасы, отрицания и список видов. EncyclopediaIndex.find хранит до 2 000 публичных записей в памяти, сравнивает всю запись и копию полей, резервирует место для каждого названного вида в пределах четырёх результатов.
- data/ai/AiDialogueContext.kt — extract исключает отрицаемые виды.
- data/ai/AiSearchEngine.kt — search учитывает полярность запроса и отбрасывает исключённые заголовки.
- data/ai/AiDomainSpecialists.kt — evaluateFishing запрашивает уточнение вместо выбора первого вида.
- data/ai/AiLocalEngine.kt — answerKnowledge различает отсутствие данных и устаревшие материалы, выводит статус, область проверки, дату и безопасный HTTPS-адрес. Регион сам по себе не подтверждает разрешение.
- ui/screens/AiAssistantScreen.kt — защита правок от повторного стартового вопроса после восстановления, компактное поле и кнопка 48 dp.
- data/ai/AiEncyclopediaQualityTest.kt — регрессии языка, нескольких видов, изменений каталога и границ достоверности.
- ui/AiAssistantDraftUiTest.kt — восстановление многострочного черновика при 320 × 470 dp и шрифте 200%.
- FINAL_REPORT_FOR_PETRO.md — этот отчёт.
- AI_TEST_COMPARISON.tsv — все 40 падений общего запуска с результатом каждого метода в двух изолированных запусках.

## 5. Проверки

PASS — python research/audit_agent_kit.py (0 ошибок, 5 локальных навыков, 7 закреплённых источников, 0 проверенных upstream blobs).
PASS — git diff --check 012b2dd.
FAIL на этапе подготовки — в системной Java отсутствовал jlink (4 мин 32 с), затем Temurin не доверял сертификату прокси Maven (2 мин 48 с). Исправлено локальным JDK и системным хранилищем доверенных сертификатов без отключения TLS.

Команды в облаке, Gradle 8.9 и Temurin 21 с проверкой SHA256

```bash
export JAVA_HOME=/tmp/jdk ANDROID_HOME=/tmp/sdk
export JAVA_TOOL_OPTIONS="-Djavax.net.ssl.trustStore=/etc/ssl/certs/java/cacerts -Dhttps.proxyHost=proxy -Dhttps.proxyPort=8080"
verify_dalveter() {
  /tmp/gradle-8.9/bin/gradle --no-parallel --max-workers=1 -Dorg.gradle.jvmargs=-Xmx5g -PdalveterNativeAi=false -Pkotlin.compiler.execution.strategy=in-process -I gradle/verify-no-packaging.init.gradle "$@"
}
verify_dalveter :app:testDebugUnitTest --tests '*AiEncyclopediaQualityTest' --tests '*AiSearchAndAnalyticsIntegrityTest' --tests '*AiAssistantDraftUiTest'
verify_dalveter :app:testDebugUnitTest
verify_dalveter :app:lintDebug
```

PASS — целевой запуск, exit 0, 3 мин 37,507 с. JUnit XML — 32 теста, 0 ошибок, 0 пропусков. Из них 7 новых поисковых, 9 существующих проверок целостности и 16 Compose/Robolectric SDK 34. Восстановление на 320 × 470 dp при 200% прошло за 0,225 с. Выполнено 6 задач Gradle, 25 актуальны. Полный лог 17 700 байт.

FAIL — общий запуск, exit 1, 30 мин 31,315 с, лог 821 999 байт. В 713 XML-отчётах 3 543 теста, 3 473 прошли, 40 упали, 30 пропущены. Среди падений 18 AppNotIdleException, 16 AssertionError и 6 IllegalStateException. Из чата упал restoresSeparateDraftsAndClearsOnlyTheSentDraft на ожидании покоя Compose при восстановлении. Порог 60 с не менялся.
PASS — :app:lintDebug, exit 0, 7 мин 29,813 с, 56 предупреждений и 32 информационных сообщения. В изменённых файлах совпадений с location отчёта Lint нет.

FAIL — verify_dalveter :app:testDebugUnitTest --tests '*AiAssistantDraftUiTest' после Lint. Из 16 прошли 14, два тайм-аута на emulateSavedInstanceStateRestore(), включая новый тест. Старый случай уже есть в research/FLAKY_TESTS_REGISTRY.md. Время 2 мин 51,864 с.

Контроль 40 падений — классы изолированы по схеме V129. В ветке за 2 мин 8,535 с и в отдельном worktree базы за 6 мин 24,509 с один и тот же результат FAIL. Прошли 29, у остальных 11 совпадают имена и сообщения ошибок. Пять требуют NEXT, четыре ожидают 59 записей вместо 61, два ожидают миниатюры. Старый тест черновиков прошёл в обоих случаях. Это сравнение поднабора, полный прогон базы не выполнялся.

Серия из пяти запусков AiAssistantDraftUiTest с новой JVM для класса — PASS, PASS, PASS, FAIL, FAIL (25,159 / 13,897 / 15,362 / 75,677 / 74,307 с). По 16 тестов. Новый случай 5/5, прежний с двумя диалогами 3/5. В обоих падениях AppNotIdleException на восстановлении. Серия не отменяет предыдущие сбои.

Команды повторной диагностики. В /tmp/basetests по одному шаблону на строку, как в первом столбце AI_TEST_COMPARISON.tsv с добавлением *. Все временные файлы относятся к этой облачной сессии.

```bash
tail -n +2 AI_TEST_COMPARISON.tsv | cut -f1 | sed 's/$/*/' >/tmp/basetests
args=()
while read -r name; do args+=(--tests "$name"); done </tmp/basetests
verify_dalveter -I /tmp/isolate.gradle :app:testDebugUnitTest "${args[@]}"
git worktree add --detach /tmp/v129 012b2dd
(cd /tmp/v129 && verify_dalveter -I /tmp/isolate.gradle :app:testDebugUnitTest "${args[@]}")
for i in 1 2 3 4 5; do
  verify_dalveter -I /tmp/chat.gradle :app:testDebugUnitTest --rerun --tests '*AiAssistantDraftUiTest'
done
args=()
while read -r name; do args+=(--tests "$name"); done < <(grep -E 'ReleaseV11[124]' /tmp/basetests)
verify_dalveter -PdalveterReleaseV1=true -PdalveterReleaseNext=true -I /tmp/isolate.gradle :app:testDebugUnitTest "${args[@]}"
```

/tmp/isolate.gradle

```groovy
gradle.projectsEvaluated {
    gradle.rootProject.allprojects { p ->
        p.tasks.withType(Test).configureEach {
            forkEvery = 1L
            maxParallelForks = 1
            new File('/tmp/basetests').readLines().each { method ->
                include(method.substring(0, method.lastIndexOf('.')).replace('.', '/') + '.class')
            }
        }
    }
}
```

/tmp/chat.gradle

```groovy
gradle.projectsEvaluated {
    gradle.rootProject.allprojects { p ->
        p.tasks.withType(Test).configureEach {
            include 'ru/dikora/app/ui/AiAssistantDraftUiTest.class'
            forkEvery = 1L
            maxParallelForks = 1
        }
    }
}
```

PASS — пять контрактов ReleaseV111, V112 и V114 в профиле V1 + NEXT, 5/5 за 4 мин 56,746 с. Остаются шесть одинаковых с базой проблем миниатюр и размера каталога, а также нестабильность Compose. Общий прогон не считается зелёным.

## 6. Ограничения

- Отрицания и синонимы обрабатываются правилами. Сложные конструкции, неизвестные виды и длинные перечни требуют отдельной проверки. Лимиты на статью при индексировании — 500 символов заголовка, 8 192 текста и 2 048 тематических метаданных.
- Проверяется сохранённая редакционная отметка и пригодность ссылки. Содержание сайта и актуальные региональные правила в сети не проверяются.
- NOT RUN — физическое устройство, визуальный скриншотный аудит, TalkBack, нативная модель, APK/AAB. Проверки Compose выполнялись в Robolectric.
- Папка Google Drive 1OPR6MfwGBKNnv9vRds05wqcv-vdd7phz повторно вернула HTTP 404. Копия туда не записана. Найденная отдельно папка C014 оставлена без изменений.
- Из 8 ГиБ доступной памяти часть использовалась файловым кэшем. Событий OOM kill не зарегистрировано. Лимит Codex в числах не был доступен. Тарифные лимиты не обходились.
- Рабочие журналы облака временные. /tmp/run4 — целевой, /tmp/full — общий, /tmp/lint — Lint, /tmp/retest — класс чата, /tmp/isolated и /tmp/baserun — сравнение, /tmp/chat1…5 — серия, /tmp/nextrun — NEXT. Полные логи с локальными путями и тестовыми данными на GitHub не отправлялись.

## 7. Выборочная интеграция

1. От своей проверенной базы создайте временную ветку и получите git fetch origin codex/ai-assistant-quality.
2. Только интерфейс и его тест — git cherry-pick f265fa19fc1c480f6a07ce9a0e20a9af258357d1.
3. Только поиск, тесты и AGENTS.md — git cherry-pick 6bce5b4c5f6e7fd404b9146abc7d171b1dadb93c. При необходимости объедините инструкции AGENTS.md вручную. Коммит отчёта для приложения не нужен.
4. Повторите проверки раздела 5 на точной интеграционной версии. Сохраните изоляцию WEATHER из workflow V129. До проверки нестабильности Compose автоматическое слияние не рекомендуется.

## 8. Приоритеты

1. Выяснить причину тайм-аута Compose при восстановлении редактора и проверить сохранение фокуса, клавиатуру и TalkBack на устройстве.
2. Сверить тесты числа статей и миниатюр с целевым профилем каталога. Не менять ожидаемые значения без проверки данных.
3. Расширить набор сложных отрицаний и региональных вопросов. Замерить память индекса на полном каталоге.
