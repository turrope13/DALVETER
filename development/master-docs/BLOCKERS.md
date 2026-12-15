# Ограничения
Официальный account/rateLimits/read вернул 401, актуальны только ручные показания на момент сообщения. Figma MCP Starter ранее достиг лимита. Реальный вывод Qwen и мастер-копия на устройстве не проверены. Аудит функций, лицензий, материалов RuStore и Android-проверки не завершены. READY_FOR_FINAL_APK не выдан.

В новом контейнере нет Android SDK/Gradle и Context Mode MCP. Локальный Kotlin/JVM и FTS5 доступны. Полная Android-регрессия и устройство остаются NOT_RUN. QUOTA_UNKNOWN, Codex не запускался.

## 20261215_02
20261215_02: Android SDK/Gradle отсутствуют. Два новых теста Compose NOT_RUN, реальный GPS/SAF, permission revoke и поворот на устройстве NOT_RUN. QUOTA_UNKNOWN.

## 20261215_03
Реальный Android SAF и поворот/убийство процесса NOT_RUN; требуется Android SDK/Gradle. Ошибка провайдера может оставить частичный файл назначения; исходник не меняется.

## 20261215_04
Android SDK/Gradle недоступны; тест подтверждения удаления, GPS lifecycle и SAF NOT_RUN.

## 20261215_05
SDK/Gradle и аппаратные проверки по-прежнему недоступны. Полная Android-регрессия NOT_RUN.

## 20261215_06
SDK/Gradle и аппаратные проверки недоступны. Полная Android-регрессия и реальные миграции NOT_RUN.

## 20261215_07
Публичное восстановление остаётся BLOCKED: доказуемая транзакционность Room + SharedPreferences не подтверждена. Реальные миграции/Android NOT_RUN.


## 20261215_08
INTELLIGENCE_COMPLETE: бинарная загрузка Dropbox недоступна в контейнере. TOOLS_018: Permission denied на устройстве. Независимое подтверждение прав и Android-регрессия остаются открыты.


## 20261215_09
Android SDK/Gradle/cache/NDK/pinned llama.cpp отсутствуют (preflight BLOCKED). Интегрированные host AI и model-header прерваны таймаутом; повторить отдельно. Полный Android NOT_RUN.


## 20261215_10
Таймауты host engines/model-header из 09 сняты (444/925/12 PASS). Android preflight BLOCKED: SDK/Gradle/NDK/llama.cpp отсутствуют; wiring и UI не скомпилированы.


## 20261215_11
Android SDK/Gradle отсутствуют; 4 дополнительных JVM-набора прерваны при параллельном запуске, требуется последовательная повторная проверка.


## 20261215_12
Android SDK/Gradle отсутствуют. Внешние агенты отсутствуют; DNS не работает. Изоляция агентских процессов не доказана.

## 20261215_13
013: Android SDK/Compose-сборка, реальные сетевые запросы и тесты устройства не проверены. QUOTA_UNKNOWN.
