# DALVETER: контроль привязок фото энциклопедии в Lab

База: #108 exact `67126f16efe56c9e7618ce40a4fad0ea2be7b8cb`. Сравнение полных Git деревьев с #95: все 530 файлов app/src/main/assets и app/src/main/res имеют одинаковые пути и blobs; KnowledgeStorage, KnowledgePhotoMetadata и app/build.gradle.kts совпадают отдельно. Взяты без изменений скрипт, тесты, отчёт #107 `1ccc9a16b6b0d6262236e77c67b7eb424967d720`.

Единственная строка конфигурации: в существующем source-only research-tests Lab preflight после release_inventory вызывается `python3 research/audit_android_knowledge_assets.py` без аргумента внешнего пути; дефолт — app/src/main/assets. Аудитор не исполняет файл из каталога и печатает краткую сводку (без персональных данных). Права, checkout, runner, retention, шаблоны команд политики, workflow inputs, расписания и все прежние события/фильтры не меняются. Изменение только ассетов само по себе не включает дополнительный триггер: проверка исполняется при тех же существующих Lab/preflight событиях и ручном запуске. Защита main не менялась и не подтверждена; рабочие ветки не изменялись. APK/AAB, устройство, активное применение merge rules и публикация не запускались.

Проверка exact host: PENDING.
