# DALVETER: проверка офлайн-справки о способах ловли на Robolectric

База: `fc7b88e0d01f71ebb8a79243fabe46e0b8610f71` (исправление границ слов; его родитель `05c0330391ef45344b68a03723e17f6c64519d4b`). Этот коммит меняет только тест и отчёт. Обычный `FishingMethodsGuideTest` не изменён.

## Что должно подтверждаться

Один разговор с синтетическим вопросом «Объясни по-русски разницу между спиннингом и поплавочной удочкой», без личных модулей и облака, в режиме ONLY_LOCAL. Тест использует настоящий `AiRepository.askStream`, Android SharedPreferences и экран `AiAssistantScreen`. Установленная модель не нужна. Контрольный вызов проверки готовности реального `LocalLlmProvider` должен обратиться к изолированному каталогу без модели: так тест доказывает, что счётчик обращений работает. После обнуления счётчика для самого запроса ожидаются ноль обращений к файлам модели, ноль чтений каталога знаний и ноль вызовов обратного вызова токенов. Нормальное определение модуля в Core остаётся; это не утверждение, что экспертное ядро вообще не исполнялось.

При новом чтении хранилища квитанция `Saved` должна совпасть с сохранённой парой «вопрос → ответ». Ответ противопоставляет проводку и поплавок, содержит ровно два ожидаемых URL, не содержит черновика действия. При открытии сохранённого ответа интерфейс должен показать «Справка DALVETER · без нейросети» и оба адреса, без пометки Qwen. Адреса находятся в тексте, а не в `AiMessage.sources`; тест не заявляет, что ссылки интерактивны. Фоновые чтения сводки после монтирования экрана не относятся к запросу.

## Ресурсы и лицензии

- [NYSDEC, Fishing Basics](https://dec.ny.gov/things-to-do/freshwater-fishing/learn-to-fish/tips-skills/basics): глубина крепления и индикация поклёвки поплавком.
- [Take Me Fishing, Cast and Retrieve Fishing](https://www.takemefishing.org/how-to-fish/fishing-with-lures/cast-and-retrieve-fishing/): последовательность заброса и проводки искусственной приманки. Это не источники российских правил. Тест проверяет уже присутствующие URL и русскую формулировку DALVETER; тексты, фотографии и другие ресурсы сайтов не копируются. Разрешение на перепубликацию сторонних материалов не проверялось и не предполагается.
- Уже закреплённые инструменты: [JUnit 4.13.2](https://junit.org/junit4/license.html), EPL-1.0; [Robolectric 4.14.1](https://github.com/robolectric/robolectric/blob/robolectric-4.14.1/LICENSE), MIT для Robolectric с сопроводительными уведомлениями в файле лицензии. Ни новые зависимости, ни бинарные файлы в проект не добавлены.

## Запуск после восстановления инструментов (не выполнен)

Нужны JDK 17, заранее подготовленные Gradle 8.9, AGP 8.7.3, SDK 35 и все зависимости проекта. Положить оба заранее проверенных файла в `DV_ROBOLECTRIC_DIR`:

- `android-all-instrumented-14-robolectric-10818077-i7.jar`: рантайм API 34.
- `android-all-instrumented-15-robolectric-12650502-i7.jar`: Robolectric 4.14.1 для ресурсов использует максимальный поддерживаемый SDK ([SandboxManager](https://github.com/robolectric/robolectric/blob/robolectric-4.14.1/robolectric/src/main/java/org/robolectric/internal/SandboxManager.java), [DefaultSdkProvider](https://github.com/robolectric/robolectric/blob/robolectric-4.14.1/robolectric/src/main/java/org/robolectric/plugins/DefaultSdkProvider.java)).

В отдельном чистом окружении заранее проверить JDK и граф задач; не запускать сборку APK/AAB, подпись, инсталляцию или публикацию. Проверка не нуждается в NDK, CMake, модели, сети или аккаунте.

```bash
export JAVA_HOME=/path/to/verified-jdk17
export PATH="$JAVA_HOME/bin:$PATH"
export DV_ROBOLECTRIC_DIR=/path/to/verified-robolectric-jars
java -version
./gradlew --offline --no-daemon --max-workers=1 -PdalveterNativeAi=false :app:testDebugUnitTest \
  --tests 'ru.dikora.app.data.ai.FishingMethodsGuideTest' \
  --tests 'ru.dikora.app.ui.AiAssistantDraftUiTest.reviewedRussianFishingQuestionUsesOfflineGuideWithSourcesWithoutModelPreflight'
```

Приёмка: код возврата 0 и свежие отчёты ровно по 6 обычным тестам и 1 указанному Robolectric-сценарию, без пропусков. Подтверждение Android-устройства этим не заменяется.

## Фактический результат

- Изолированная повторная проверка JUnit на имеющемся OpenJDK 21.0.13.1 (Kotlin 2.0.21, target 17): **6/6 PASS**, код 0. Компилировались исходный справочник, неизменённые тесты и нужные типы из приложения; неиспользуемый Android-тип черновика действия был заменён пустым интерфейсом для host-компиляции. Это не запуск JDK 17.
- Синтаксический разбор полного изменённого Kotlin-файла: **PASS**, без error-узлов. Типизация Compose/Android, новый Robolectric-сценарий, Gradle и физическое Android-устройство: **NOT RUN**.
- Неподтверждённая генерация остаётся за пределами приёмки. Предыдущий отдельный синтетический тест показывал выдачу необоснованного текста и его сохранение. Поток, JNI и реальный Qwen этот коммит не меняет и не подтверждает.
