# DALVETER — точная статическая репетиция Lab preflight

- Объект проверки: финальный SHA [PR #84](https://github.com/turrope13/DALVETER/pull/84) `20d2cb8d9be6ff54c3e75c233125af4089772384`. Проверена именно эта версия: оба job сделали отдельный checkout этого SHA и проверили равенство `git rev-parse HEAD` до анализа.
- [Репетиция 49920451275](https://github.com/turrope13/DALVETER/actions/runs/49920451275) — PASS. Хостовый push SHA `74c355eaf71f95e96679758a8356428e565248d9` содержал лишь временный harness в отдельной ветке. Harness взял оба job и команды [существующего Lab preflight](https://github.com/turrope13/DALVETER/blob/20d2cb8d9be6ff54c3e75c233125af4089772384/.github/workflows/dalveter-lab-preflight.yml#L32-L75), заменив только триггер на один свой push ref и прибив checkout к исходному SHA. В объекте проверки harness отсутствовал.

## Доказательства

| Проверка | Результат |
|---|---|
| [Research tests и инвентаризация](https://github.com/turrope13/DALVETER/actions/runs/49920451275/job/153857344389) | 133 Python-теста, OK. Реестр: 134 записи, 19 подтверждённых ревизий с корневыми лицензиями, 114 кандидатов не проверены, у одной подтверждённой ревизии лицензия не подтверждена. 36 архивных файлов без замечаний. |
| Политика исходного манифеста | 0 findings. Проверялся исходный XML, не merged/packaged manifest и не поведение Android. |
| Структура release inventory | 97 записей, 14 гейтов, 0 структурных замечаний. Исторический статус: 16 host PASS, 81 host NOT_RUN, 97 Android NOT_RUN; этот инвентарь не сертифицирует текущую версию. |
| [Политика Actions на всём дереве](https://github.com/turrope13/DALVETER/actions/runs/49920451275/job/153857344951) | 18 fixtures OK, 32 действующих workflow, 0 findings. Пять прежних несовпадений из #84 больше не воспроизводятся. |
| actionlint | PASS, закреплённый upstream `03d0035246f3e81f36aed592ffb4bebf33a03106` (1.7.7). |
| Zizmor | PASS с прежним `--offline`: официальный v1.16.3, tarball SHA256 `f0070985e94dd7b29e30abe249f6c7b2f14078c35a8f2de78e2d6ce89de0c132` проверен. Вывод: `No findings to report. Good job! (51 suppressed)`. Это ноль **отображённых** замечаний, не ноль всех сигналов. Уровни/строки 51 подавленного сигнала в прежнем режиме не выводятся; настройки проверки не менялись и дополнительные подавления не добавлены. |

Отдельная приёмка на реальном PR → main и обязательность status checks не установлены/не менялись. Gradle, APK/AAB, эмулятор, физическое устройство, release-подпись, публикация и платные ресурсы не использованы. #79, #84, main и настройки не тронуты. Эта ветка сохраняет отчёт без временного workflow в итоговом дереве.
