# DALVETER: синтетическая генерация через JNI в Android ART

База: [PR #69](https://github.com/turrope13/DALVETER/pull/69), `3729e586b8e3ed7521a09acae53352042c70b608`. Не изменяет приложение, PR #68 или main.

- Linux host доказательство из PR #69: [проверка](https://github.com/turrope13/DALVETER/actions/runs/49911942667/job/153827237668). Host прогон не доказывает работу Android linker/ART/NDK.
- Производственная связка: `app/src/main/java/ru/dikora/app/data/ai/AiProviderArchitecture.kt` (`LlamaCppRuntime`, `System.loadLibrary("dikora_llama_jni")`) и `app/src/main/cpp/llama_jni.cpp`. Новый Android harness повторяет загрузку и JNI сигнатуры, компилирует именно существующий production CMake target тем же NDK 26.3.11579264. Он не загружает Kotlin слой приложения и не проверяет UI.
- `RealQwenInferenceTest` в Robolectric остаётся условным тестом. Он требует настоящий pinned Qwen GGUF в 491 400 032 байта и доступную нативную библиотеку; иначе JUnit отмечает пропуск. Здесь настоящие веса не используются.
- Тот же генератор из PR #69 без изменения байта исходника и те же 26 816 байт GGUF. SHA-256 `bfa3ec1e279469297f4e5a473dd319dd876c1bdd1ba4f42371356692674ba311` проверяется перед упаковкой, затем вновь при чтении Android asset в Instrumentation. Матрицы из нулей/единиц, словарь искусственный, пользовательских данных нет. Источник upstream и MIT notice закреплены в PR #69.
- Проверяется реальное выполнение CPU Android API 35 x86_64 под KVM: load, tokenize, decode, выбор двух токенов, повторный decode, байты `XX`, EOS и очистка model/context. Android и Linux используют общие assertions. SDK tools: [Android SDK CLI](https://developer.android.com/build/building-cmdline), [Instrumentation](https://developer.android.com/reference/android/app/Instrumentation), [zipalign](https://developer.android.com/tools/zipalign).
- Запускается только изолированный временный test harness APK под отдельным идентификатором. Нет разрешений, интернет модели не нужен, app APK/AAB не собираются, test harness APK и временный ключ не выгружаются; runner удаляет их. Нет подписи ключом выпуска или публикации. Стандартный GitHub runner без платных ресурсов.
- **NOT_RUN**: ARM64/runtime на устройстве, настоящий Qwen, качество русскоязычных ответов, пользовательский интерфейс, release.
- Откат: revert тестового PR, без миграций и изменения пользовательских данных.

## Доказательство
- [Android PASS](https://github.com/turrope13/DALVETER/actions/runs/49912468875/job/153829116075), source `f271134d2ee4d41ee63b5c3004494f77f211e305`: KVM установлен и доступен, Android API/ABI прошли предикаты, ELF Machine X86-64, `INSTRUMENTATION_CODE: -1` (success), `dalveter_native_smoke=ANDROID_35_X86_64_GENERATED_XX`, SHA fixture внутри Android совпал. GitHub artifacts: ни одного файла. После запуска удалён временный push-trigger; test harness и fixture не изменены.
