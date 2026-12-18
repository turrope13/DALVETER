# Независимая проверка сохранения состояния черновика Планировщика

База [#385](https://github.com/turrope13/DALVETER/pull/385), `4ab4b61be0a5d6d578e43a90bd43a207727287fa`. Проверенный тестовый коммит `be4fb5526ffd8e5d8bb7743ec2c15bd023421dc8`. Продукт не изменён.

[CI](https://github.com/turrope13/DALVETER/actions/runs/50208944616/job/154848356227): 2/2 Compose/Robolectric API 34, 0 failures/skips. Настоящий `rememberScopedPlannerDraftValue` через StateRestorationTester: тот же plan ID получает сохранённый null вместо ненулевого места, WALK enum и старую ожидаемую ревизию 100 вместо обновлённой 200; другой plan ID, поданный только при восстановлении, отвергает весь старый черновик и использует новые значения. Без APK/AAB, 0 ₽. Полный редактор, устройство/реальное завершение процесса, Android Bundle marshalling и серверная CAS-запись не тестировались.

При переносе только `app/src/test/java/ru/dikora/app/ui/PlannerScopedSaverRestoreUiTest.kt`, без веточного workflow.
