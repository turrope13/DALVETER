# ANDROID-CLOUD-TOOLCHAIN-001 · 16.12.2026

- Полный Git clone DALVETER: 47 удалённых веток, 2 375 файлов на исходной контрольной точке PR #46, неглубокого ограничения истории нет. Git connectivity PASS. Изменения для PR #47 сделаны в этой рабочей копии.
- Установлены VS Code 1.151.0, Temurin 17.0.21.1+2, Gradle 8.9, Kotlin CLI 2.0.21, Android Platform 35 r02, Build Tools 34.0.0/35.0.0, ADB 37.0.4, Command-line Tools 19.0, NDK r26d, CMake 3.22.1, Ninja 1.10.2, Emulator 37.4.4.0. Проверены контрольные суммы издателей. Core Tools и Kotlin отвечают на проверку версии.
- NDK/CMake/Ninja: собрана ARM64 ELF-библиотека для Android API 26. Это smoke-тест инструментов, не сборка нативного модуля DALVETER.
- Локально на Kotlin 2.0.21: Navigation 51/51, Cycle044 52/52. GitHub PR #47 отдельно прошёл те же хостовые группы и Android-компиляцию: [run](https://github.com/turrope13/DALVETER/actions/runs/49806435479).
- Локальный Gradle: прямое подключение не разрешило AGP 8.7.3; через доступный прокси задача `compileDebugKotlin --dry-run` PASS, локальный Gradle выполнил обработку ресурсов, манифеста, KSP и `:app:compileDebugKotlin`: **BUILD SUCCESSFUL за 4 мин 13 с; 16 задач выполнены**. Локальная рабочая копия содержала правку навигации PR #47; команда использовала `-PdalveterNativeAi=false`. APK/AAB отсутствуют.
- `emulator -accel-check`: exit 3, KVM недоступен. Системный образ не загружался; загрузка Android и устройство NOT_RUN.
- APK/AAB, подпись, публикация: NOT_RUN. Дополнительные расходы: 0 ₽. Ветка main не менялась. [Скрипты восстановления среды](../../research/toolchain/cloud-linux/README.md).
