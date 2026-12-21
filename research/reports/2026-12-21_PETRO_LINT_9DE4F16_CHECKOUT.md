# DALVETER ТЗ‑03 · точный Lint CI остановился до Gradle

[50808160888, job 156799120210](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50808160888/job/156799120210), публичный стандартный Ubuntu 24.04, image 20261129.29.1, один запуск. Контроллер `527092cd20c94e957f8b4fbeaf81f4bcde177af3` / tree `cd1691d3333a33dc7c37ee2b1eafd17e4972430a`, единственное снятие запрета после audita `a3ab7fc9`. Целевой app SHA `9de4f16bb925a9ef0a43f1774e86a9a7c54efe54`.

Фактический результат: `tz03_lint=BLOCKED stage=checkout seconds=0 offline_phase=NOT_ENTERED comparator=NOT_RUN`, exit **2**. Поле seconds=0 сбрасывается для checkout и не измеряет длительность его отдельных операций. App Lint не стартовал; свежего XML и количества ошибок/предупреждений нет. Запуск не следует смешивать с отдельными прежними локальными тайм-аутами анализатора.

Независимо обнаружено достаточное вероятное препятствие: официальный образ [делает JDK доступным для записи](https://github.com/actions/runner-images/blob/ubuntu24/20261129.29/images/ubuntu/scripts/build/install-java-tools.sh#L70-L71) и [делает Android SDK доступным для записи](https://github.com/actions/runner-images/blob/ubuntu24/20261129.29/images/ubuntu/scripts/build/install-android-sdk.sh#L119-L120), в то время как контроллер требует проверенный read-only инструментарий под отдельным worker. Не доказано, что именно эта подкоманда уже выполнилась в прошлой попытке. Следующий контроллер должен отдельно называть фазу и использовать приватно запечатанные проверенные инструменты, а не снимать read-only/сетевую проверку или менять системные файлы runner.

APK/AAB не создавались; historical comparison и ТЗ‑03 остаются HOLD/BLOCKED. Raw checkout логи не опубликованы.

## GREEN · реальный офлайн Lint на том же приложении

[50810056981, job 156805577381](https://github.com/turrope13/DALVETER-test-builds/actions/runs/50810056981/job/156805577381), attempt 1, стандартный публичный Ubuntu 24.04, job success в 16:30:42 МСК. Активный контроллер `e95fad89388d203ac95ebf3eb6c76a574bec529e` / tree `8fddf388afcaf27cb3cc6f311b4ad2a910135cdb` удаляет только буквальный guard независимого `07eec7fb`. Тот же app `9de4f16bb925a9ef0a43f1774e86a9a7c54efe54`, tree `9e93e7e40ee20462507ee5eb587ed5dbbcf41f25`.

- В этот раз отдельная проверенная запечатанная установка JDK/Gradle/API35/BT34 прошла. Warm **241 с**, действительный `:app:lintDebug` в отдельном loopback-only проходе **252 с**, Gradle **0**, integrity **3/3**, packages **0**. Тесты JVM не запускались этим workflow; ранее 37 целевых тестов отдельны.
- Свежий XML прошёл строгую проверку: **0 fatal, 0 error, 115 предупреждений, 30 информационных замечаний**. SHA-256 закрытого XML `4ee3de284dfb31323c7bca3ece8b473e0c28a8fc4b1b2ed7df8b0ff8dbcbfe7f`. Сырые XML/логи и артефакты не опубликованы.
- `comparator=NOT_RUN historical_comparison=HOLD`: прежние 116 предупреждений не доказывают, что ушло ровно одно и не появилось новых, поскольку не сравнивались соответствующие ID/проверенные входы. Изучение предупреждений, сравнение и release Lint остаются отдельными. ТЗ‑03 не помечено полным PASS, а результат `lintDebug` не переносится на новый `c71a3b3d` или другие SHA.
