# DALVETER №051 — дневник погоды и производительность сводки выездов

Проверенная основа — exact №050 `bdc5431886f2f3f1dd1adf6abc26362aa3282684), [общий CI](https://github.com/turrope13/DALVETER/actions/runs/50179367541) PASS.

- [#357](https://github.com/turrope13/DALVETER/pull/357) exact `bbca901b0334af4bc943bfe9a564a9d9083a841a`: сводка длительности не строит промежуточный список и использует точный широкий расчёт только при переполнении. [5/5, 400 контрольных историй](https://github.com/turrope13/DALVETER/actions/runs/50179777518/job/154749293930), 10 000→0 широких операций для обычной синтетической истории. Ни батарея, ни время на устройстве не измерялись.
- [#358](https://github.com/turrope13/DALVETER/pull/358) exact `1fa9181c5580a8cdca0e516d2385d91c3f0b8e20`: обратный диапазон дат обозначается как ошибка фильтра; обе даты можно поменять местами, остальные параметры сохраняются. [1/1 Compose/Robolectric](https://github.com/turrope13/DALVETER/actions/runs/50180282137/job/154751065414), использует реальные DatePickerDialog в тестовой среде. Не изменяет сохранённые наблюдения.

Шесть точных source/test paths. Донорские workflow исключены; существующий package-free CI получает точный trigger для №051. Общий CI №051 ещё не подтверждён; APK/AAB, устройство и публикация NOT_RUN.
