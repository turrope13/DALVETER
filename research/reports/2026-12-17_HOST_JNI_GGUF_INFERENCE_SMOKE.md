# DALVETER: генерация токенов через host JNI без Android-пакета

База: [PR #68](https://github.com/turrope13/DALVETER/pull/68), `dfe536331b2368de9c7a066a1d7b27190b99e9a0`.

До проверки: `dalveter-jni-source.yml` выполняет `-fsyntax-only` host и Android NDK; `dalveter-native-android-validation.yml` проверяет ELF/ABI, экспортируемые JNI-символы, выравнивание и зависимости. Самопроверка `scripts/ci/test-native-verification.sh` подставляет `readelf` и `nm`. `inference_policy_test.cpp` проверяет логику над данным массивом logits, не нейросеть. `RealQwenInferenceTest` проверяет приложение с настоящей моделью только при наличии точных весов (~491 МБ) и загружаемого JNI, иначе JUnit фиксирует пропуск. Это отдельная проверка, новый smoke её не заменяет.

## Фикстура и источники

- GGUF v3, 26 816 байт, SHA-256 `bfa3ec1e279469297f4e5a473dd319dd876c1bdd1ba4f42371356692674ba311`. Генератор на стандартной библиотеке Python. Все F32 веса состоят из нулей либо единиц; словарь — шесть служебных/тестовых записей и 256 маркеров байтов. Нет обученного файла, корпуса, пользовательских данных или внешних зависимостей генератора. Размер и SHA привязаны к формату исходной фикстуры; бинарник не коммитится и не публикуется.
- Источники формата и схемы: [GGUF загрузчик на точном commit b4445](https://github.com/ggml-org/llama.cpp/blob/c07d437bbd417f42b122e767ad42b3298767dca0/ggml/src/ggml.c), [имена архитектур и полей](https://github.com/ggml-org/llama.cpp/blob/c07d437bbd417f42b122e767ad42b3298767dca0/src/llama-arch.cpp), [Llama tensor loader](https://github.com/ggml-org/llama.cpp/blob/c07d437bbd417f42b122e767ad42b3298767dca0/src/llama.cpp). Загрузчик взят через существующий pinned provision в CI; SHA commit `c07d437bbd417f42b122e767ad42b3298767dca0`, tree `7c5456dd885cd2a53d71400869c9c0de6423d24a`. [MIT upstream](https://github.com/ggml-org/llama.cpp/blob/c07d437bbd417f42b122e767ad42b3298767dca0/LICENSE), текст уже хранится в приложении и сверяется provisioning-скриптом.
- Не заимствовали веса upstream Stories: публичный вариант используется upstream как fixture, но для выбранной GGUF-конверсии не требуется разрешать вопрос наследования лицензии или происхождения обучающих данных, если сгенерировать известные байты локально.

## Проверка

JDK 17 загружает Linux `.so`, слинкованную из фактического `llama_jni.cpp` тем же CMake target. Отдельный Java test-only класс с теми же JNI сигнатурами проверяет init, load, создание context, запрет sample до decode, точную токенизацию `Y`, два вызова decode/sample с переносом состояния и генерацию `XX`, байты, EOS и невозможность повторного sample после освобождения. CPU, 1 поток. Android-код не меняется. Тестовые файлы находятся вне исходников приложения, нет загрузки бинарных артефактов и запуска Gradle/APK. Откат — revert тестового PR.

- [Первый прогон](https://github.com/turrope13/DALVETER/actions/runs/49908483950/job/153814807748) слинковал JNI, сверил fixture и загрузил все 12 тензоров; тестовое ожидание только строки `llama` оказалось ошибочным: `llama_model_desc` в b4445 возвращает архитектуру, тип и формат. Исправлено только ожидание теста.
- [Host PASS](https://github.com/turrope13/DALVETER/actions/runs/49908703841/job/153815595169), commit `b87c5ffc503cabcf82c8c28fd8175f21f4c13bb1`: pinned source сверён, fixture SHA совпал, модель и контекст освобождены, вывод `DALVETER host JNI generated XX from synthetic GGUF`, APK/AAB отсутствуют. После этого в workflow убран временный push-trigger экспериментальной ветки, тестовый код не изменён.
- **NOT_RUN**: та же проверка на Android ARM64/телефоне, реальные веса Qwen, качество ответов, релизная сборка. Host дымовой тест не заменяет ABI/телефон и не квалифицирует продукт в целом.
