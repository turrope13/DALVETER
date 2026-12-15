# DALVETER FINAL 01 — актуальный порядок сборки

Исходная точка: CYCLE 125. Предыдущие инструкции 016 ниже сохранены как история. В FINAL 01 оба локальных launcher работают только с уже установленными инструментами и офлайн-кешами. SDK и лицензии не загружаются и не принимаются автоматически. Подробный перечень — [FINAL_RELEASE_01.md](docs/FINAL_RELEASE_01.md).

1. Подготовить доверенные JDK 17, Gradle 8.9, Android Platform 35, Build Tools 34.0.0, кеш AGP 8.7.3 и всех зависимостей. Для JNI отдельно требуются локальные NDK, CMake, Ninja и исходники llama.cpp. Проверить права и лицензии.
2. Сначала получить диагностически полезную штатную debug-сборку без Robolectric:

```bash
python3 scripts/local/android-preflight.py --mode debug
bash scripts/local/build-android.sh debug --assemble-only
```

3. Полный debug-прогон требует отдельной папки `DV_ROBOLECTRIC_DIR` с четырьмя проверенными JAR, перечисленными в `scripts/diagnostic/robolectric-lock.json`. Имена и SHA-512 совпадают с ранее закреплёнными в `scripts/ci/cache-robolectric-sdks.sh`. При отсутствии или несовпадении хотя бы одного файла скрипт останавливается.

```bash
export DV_ROBOLECTRIC_DIR=/absolute/path/to/verified-robolectric-jars
python3 scripts/diagnostic/offline_inputs.py robolectric "$DV_ROBOLECTRIC_DIR"
bash scripts/local/build-android.sh debug
```

4. Если штатная сборка блокируется, диагностический путь 016 использует 17 локальных инструментов из `scripts/diagnostic/tools.json`, проверяемых по SHA-256. В отличие от исторической инструкции, `DV_TOOLS_DIR` обязателен, сетевой fallback удалён, Gradle всегда получает `--offline`. Тесты диагностической сборки требуют `DV_ROBOLECTRIC_DIR`. `DV_OFFLINE=0` больше не включает сетевой режим.

```bash
export DV_TOOLS_DIR=/absolute/path/to/verified-diagnostic-tools
python3 scripts/diagnostic/offline_inputs.py tools "$DV_TOOLS_DIR"
bash scripts/diagnostic/build.sh
# Только после получения реального OUT:
# bash scripts/diagnostic/test.sh "$OUT"
```

Gradle offline и локальный resolver Robolectric не являются сетевой песочницей для самого приложения и произвольного кода зависимостей. Для проверки отсутствия сетевого трафика используйте изолированное окружение с блокировкой исходящего трафика. Не публикуйте debug APK и не заменяйте им пользовательские установки. В FINAL 01 штатная и диагностическая компиляции блокированы отсутствием инструментов, а не подтверждённой ошибкой прикладного Kotlin-кода.

---

# DALVETER · 016

## Отдельная диагностическая сборка 016

Для Linux x86_64 нужны JDK 17 и локальный Gradle 8.9 в PATH, Python 3.11+, Bash, curl, Android Platform 35 и доступные зависимости проекта. JAVA_HOME и ANDROID_HOME указывают на каталоги JDK и SDK. Работайте из корня распакованного проекта. Скрипт не вызывает gradlew. Он создаёт отдельный каталог build/dalveter.XXXXXX и выводит его как Diagnostic directory. Сохраните путь для запуска тестов.

```bash
bash scripts/diagnostic/build.sh
# Подставьте каталог, который напечатал скрипт сборки
OUT=build/dalveter.XXXXXX
bash scripts/diagnostic/test.sh "$OUT"
python3 scripts/local/verify-diagnostic-apk.py "$OUT/DALVETER_DEBUG.apk"
(cd "$OUT" && sha256sum -c DALVETER_DEBUG.sha256)
```

Список внешних инструментов и SHA-256 находятся в scripts/diagnostic/tools.json. Скрипт принимает инструменты с диска через DV_TOOLS_DIR, с сохранением вложенных путей списка. В противном случае загружает их с Google Maven и Maven Central с проверкой SHA-256. В этом запуске использованы DV_OFFLINE=1, DV_TOOLS_DIR и заранее заполненные кеши. DV_OFFLINE ограничивает Gradle и inputs.py. Robolectric отдельно использует локальный кеш или Maven Central. Для полного отключения сети предварительно подготовьте кеши Robolectric и заблокируйте исходящие соединения на уровне среды. Распакованный архив исходников не содержит SDK, JDK и бинарного кеша зависимостей.

В 016 AGP объединяет манифест, ресурсы assets и нативные библиотеки, подготавливает BuildConfig и отладочную подпись. AAPT2 одним проходом link создаёт таблицу ресурсов приложения и R для зависимостей с android-all API 35. KSP генерирует Room, скрипт сверяет схему. D8 преобразует классы в DEX. apksig подписывает пакет локальным Android Debug и проверяет подпись. Для тестов используются те же main.jar, app-classes.jar, манифест и таблица ресурсов. Вывод тестов и превью появятся в отдельном каталоге tests.* внутри OUT. Обычная assembleDebug требует полноценной установки Build Tools. Подпись и время упаковки могут менять SHA-256 при повторной сборке.

Не публикуйте debug APK и не заменяйте им рабочую установку. Для испытаний используйте отдельное устройство без ценных данных. Ниже сохранены команды стандартной сборки и история 015.

---

# Сборка DALVETER без GitHub

Понадобятся JDK 17, Gradle 8.9 в PATH, Python 3.11+, Android SDK Platform 35, Build Tools 34.0.0 и platform-tools. Лицензию SDK должен принять уполномоченный пользователь. Задайте JAVA_HOME и ANDROID_HOME. В текущем облачном окружении пути к локальным инструментам задаёт `source /workspace/scratch/env/set`. В архив внешние инструменты не включены.

В дистрибутиве 013 стандартная ссылка обёртки Gradle перенаправляла на GitHub. Не используйте её для загрузки. В проверенной среде применён каталог /opt/gradle из официального образа gradle:8.9-jdk17 для Linux amd64 после проверки SHA-256 слоя. Репозитории зависимостей — Google Maven и Maven Central. Для строго автономного запуска предварительно заполните локальные кеши Gradle и Robolectric.

```bash
python3 scripts/local/android-preflight.py --mode debug
bash scripts/local/check-all.sh
bash scripts/local/build-android.sh debug
```

Для локальных тестов нужен kotlinc 2.0.21. Параметр debug у скрипта отключает нативную модель и запрещает release. Нативная сборка требует локальных исходников llama.cpp b4445 с проверенной лицензией по пути app/src/main/cpp/llama.cpp, NDK 26.3.11579264, CMake 3.22.1 и Ninja. Проверить совместимость NDK и JNI с 16 КБ на итоговых бинарных файлах.

```bash
python3 scripts/local/android-preflight.py --mode native
bash scripts/local/build-android.sh native
gradle --offline -PdalveterNativeAi=true :app:lintRelease :app:assembleRelease
```

Не передавайте ключи в исходники или журнал. Шаг assembleRelease сам по себе не подтверждает наличие подписи владельца. Сверьте сертификат с предыдущей версией. Установка тестового APK на устройство с другой подписью может быть невозможна. Для тестов используйте отдельное устройство без ценных данных. Не удаляйте пользовательскую установку.
## Дополнительный диагностический путь 015

Был собран отдельный APK с отключённой сборкой JNI llama.cpp. Это альтернативная локальная компиляция для диагностики, она не удостоверяет успех assembleDebug. Результат содержит прикладные код, Room и ресурсы. Штатный assembleDebug после подготовки SDK остаётся обязательной проверкой.

1. Gradle 8.9 с `-PdalveterNativeAi=false` выполнил задачи generateDebugBuildConfig, processDebugMainManifest, processDebugManifestForPackage, mergeDebugAssets, mergeDebugNativeLibs, validateSigningDebug модуля app. Из debugRuntimeClasspath взяты JAR и classes.jar с libs/*.jar внутри AAR. В тестовый classpath отдельно вошли зависимости debugUnitTestRuntimeClasspath.
2. AAPT2 8.7.3-12006047 из Google Maven выполнил compile и link для ресурсов приложения и библиотек с API 35 из org.robolectric:android-all:15-robolectric-12650502. Для финальной компоновки использованы стабильные ID первого прохода, объединённый манифест AGP и файлы mergeDebugAssets. В тестовом варианте использовано отдельное объединение с activity из ui-test-manifest.
3. Компилятор Kotlin 2.0.21 с плагином Compose той же версии скомпилировал src/main/java с jvmTarget 17. Для Room использованы symbol-processing 2.0.21-1.0.28 в режиме KSP1, language-version 1.9 только при обработке JournalDatabase.kt, и room-compiler 2.6.1. Сверена схема. Сгенерированные Java классы собраны javac 17.
4. D8 8.7.18 из Google Maven выполнил преобразование классов и библиотек в DEX с параметрами --debug --min-api 26. Добавлены ресурсы из JAR, включая сервисы корутин и символы Mapsforge. Код тестов не включён. Для ресурсов resources.arsc используется выравнивание 4 байта, для несжатых .so — 16384 байта. Диагностическую подпись выполнил apksig 8.7.3 с локальным debug.keystore от AGP. Релизная подпись не применялась.
5. Для сверки полученного файла выполните `python3 scripts/local/verify-diagnostic-apk.py /путь/к/DALVETER_DEBUG.apk`. Скрипт проверяет контрольные суммы DEX, классы и упакованные данные. Проверка подписи выполняется отдельно apksigner verify --verbose. Тесты Robolectric выполняются на JVM. Они не устанавливают APK.

Дистрибутивы инструментов, пользовательские пути, ключи подписи и результаты компиляции исключены из исходного ZIP. При другой отладочной подписи нельзя обновлять пользовательскую установку поверх имеющейся. Не удаляйте её ради теста.
