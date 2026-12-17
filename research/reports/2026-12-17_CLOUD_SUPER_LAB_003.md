# DALVETER CLOUD SUPER LAB · проверка существующего Codespace

17 декабря 2026, Codespace supreme-spoon-vgg765467rq2p45x, ветка lab/cloud-super-lab. Новый Codespace не создавался. Нулевой бюджет Codespaces ($0/$0, Usage blocked на платное превышение) проверен через GitHub. При проверке: x86_64, 2 vCPU, 7,8 ГиБ RAM, диск 32 ГиБ, 19 ГиБ свободно до новых CLI. Числовой остаток месячных часов не подтверждён.

На машине найден локальный e3285458c4f12833af28c03b5681149f264e2fad (на один коммит впереди origin 6787b57). Изменения Dockerfile и собственный лабораторный отчёт сохранены обычным fast-forward push; SHA e328545 подтверждён через git ls-remote. Повторную пересборку не запускал. Проверил уже работающую машину; повторная воспроизводимость всех установок после rebuild не доказана.

## Фактически проверенные возможности

- Android Studio build AI-262.10968.63.2623.17128235, JBR 25.0.4.1, ранее установлен. Первый Xvfb без сеанса не показал окно за отведённое время. В изолированном Xvfb + DBus + XFCE увидел окно с WM_CLASS jetbrains-studio, тест завершился 0. Название окна было пустым: открытие/синхронизация проекта, Android Emulator и работа профилировщика не проверялись. Другой проект не открывался; запущенный тестовый процесс завершён.
- XFCE 4.18.1, TigerVNC 1.12.0 и noVNC 1.3.0: X11 PASS, окно панели/рабочего стола и локальный HTTP vnc.html PASS, RFB banner PASS. В процессе слушали только 127.0.0.1 и ::1; временные слушатели закрыты. Порты не публиковались. Пересылку кадра через браузер и подключение с телефона не проверял.
- SSH OpenSSH 9.2p1: sshd -t PASS; существующий listener 2222 внутри Codespace. Настройки доступа не менялись, публичный порт не создавался, вход из внешнего клиента не проверялся.
- Android Platform 35, Build Tools 34.0.0, NDK 26.3.11579264 (clang 17.0.2), CMake в SDK 3.22.1 (системный 3.25.1), command-line tools 1.1.17205650. Java 17.0.16 и Gradle 8.9 фактически запускаются. Kotlin приложения 2.0.21; embedded Kotlin Gradle 1.9.23. Отдельный системный kotlinc не дублировал.
- Node 18.20.4 — системный, Node 24.24.0 — в постоянной папке. OpenCode 2.5.1 версия PASS, провайдеров/моделей не вызывал. Context Mode пакет 2.2.21: изолированный MCP stdio initialize и tools/list PASS (9 инструментов, serverInfo сообщает dev), без исходников, доступа к аккаунтам и вызова модели.
- Semgrep 1.152.0 уже был в постоянной папке, версия проверена; pip-audit найден. Установлены и проверены Gitleaks 8.30.0, OSV Scanner 2.7.0, Detekt CLI 1.23.8 и ktlint 1.5.0. Первичные GitHub assets двух JAR не имели SHA-256; использован Maven Central с сильной суммой и артефактом из того же координатного выпуска. Сканирование продуктового дерева, загрузку базы OSV и автоформатирование не запускал.
- VS Code Java extension выбирал Java 25 для импортирования Gradle 8.9 и сообщал несовместимость. Для Gradle import задана имеющаяся Java 17 в devcontainer и workspace settings; версия Gradle не менялась. Файл проверен как JSON. Общий IDE import после настройки не засчитан до завершения.

## Пины проверенных файлов

| Файл | SHA-256 издателя |
| --- | --- |
| gitleaks_8.30.0_linux_x64.tar.gz | 79a3ab579b53f71efd634f3aaf7e04a0fa0cf206b7ed434638d1547a2470a66e |
| osv-scanner_linux_amd64 (v2.7.0) | 160c6253e2922e9e0a6a9771c5c4c40a4b3c6090b34a3cdd5e80c96cc2e4218b |
| detekt-cli-1.23.8-all.jar | 3afe89a11120303c73c9bdda3d8fe558dd9070a6937d27819ddc04b275381245 |
| ktlint-cli-1.5.0-all.jar | a27854622198800f50971a049dcdba38f2105d47e7e7258786c7d28045c5735d |

Бинарники: /workspaces/.dalveter-cloud/verified-tools/. Пины Gitleaks/OSV — GitHub Release asset SHA-256, пины JAR — Maven Central release metadata. Бинарники, кеши, секреты и сырые журналы в Git не добавлялись. Журналы /tmp/dalveter-*.log проверял выборочно; наличие старых ERROR не означает непрохождение текущих version checks.

## Последний проверенный продукт

Кандидат №040, точный 74a21cd2f9b69116037624ca40bd641025a281d0: [публичный package-free CI](https://github.com/turrope13/DALVETER/actions/runs/50117432422) 1565 PASS / 1 SKIP, Lint 0 ошибок. Это не меняет лабораторную ветку. Проверка того же SHA запущена в отдельном Codespace worktree; локальные результаты записываются отдельно. APK/AAB, реальное устройство, релиз и платные API — NOT_RUN.

Официальные источники: [GitHub Codespaces](https://docs.github.com/en/billing/concepts/product-billing/github-codespaces), [настройка Java для Gradle import](https://github.com/redhat-developer/vscode-java/wiki/JDK-Requirements), [Android Studio](https://developer.android.com/studio), [Detekt 1.23.8](https://central.sonatype.com/artifact/io.gitlab.arturbosch.detekt/detekt-cli/1.23.8), [ktlint 1.5.0](https://central.sonatype.com/artifact/com.pinterest.ktlint/ktlint-cli/1.5.0).

### Локальная проверка в Codespace

На точном SHA №040 пройдены 10 исходниковых проверок Python. Состояние компиляции фиксируется отдельно; общий GitHub CI не считается локальной компиляцией.
