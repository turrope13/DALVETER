# DALVETER — совпадения в другой вкладке очереди чтения

17.12.2026, 19:44 МСК. База ветки №034 `987066a5c1862e4e10a854d62907a9a464979d8e`, рабочая ветка `validation/dot-knowledge-reading-queue-matches-20261217`.

Раньше при поиске в очереди «К чтению» пустая текущая вкладка говорила «Совпадений нет», хотя соседняя вкладка показывала ненулевой счётчик. Теперь подсказка называет вкладку, где есть результаты, и даёт кнопку перейти к ним без изменения запроса, региона или состава избранного. Для настоящего нуля и пустого региона прежние сообщения сохранены. Подсказка помечена как polite live region. Алгоритм, порядок, лимиты, данные, контент и лицензии сохранены.

- Изменены `app/src/main/java/ru/dikora/app/data/knowledge/KnowledgeReadingQueue.kt`, `app/src/main/java/ru/dikora/app/ui/screens/KnowledgeReadingQueueDialog.kt`, `app/src/test/java/ru/dikora/app/ui/screens/KnowledgeReadingQueueMatchesTest.kt`. Только синтетические локальные записи; без внешних материалов.
- Первоначальный Compose прогон [50096695912](https://github.com/turrope13/DALVETER/actions/runs/50096695912) остановился на AppNotIdleException при вводе в Dialog и не является RED. Чистое решение пустого состояния извлечено из прежних сообщений для надёжной проверки.
- RED `6816f48d080900a754d4a79bec4148c821b43b39`: [50102236682](https://github.com/turrope13/DALVETER/actions/runs/50102236682) два ожидаемых FAIL на отсутствии перехода в обе стороны, проверка настоящего нуля/региона PASS. Dry-run без APK PASS.
- GREEN `1f6b7f061e4354ba0c7acb4ab9119638e94e1923`: [50103597699](https://github.com/turrope13/DALVETER/actions/runs/50103597699), 3 теста логики интерфейса + 6 тестов очереди = 9 JVM PASS, 0 fail/skip. Android Kotlin/Compose компиляция и отсутствие APK/AAB подтверждены. Нажатие в реальном Dialog, TalkBack, устройство, общий CI нового кандидата и RuStore: NOT_RUN.
- Откат: revert двух продуктовых коммитов, нет миграции. Для интеграции переносить только перечисленные три файла и проверить общий CI по новому SHA; отдельный workflow не переносить.
