# DALVETER №068 · кандидат

Проверенная основа — №067 exact `9ec6075e14e96816055baf13dd72db3c70588f2c`: [общий CI](https://github.com/turrope13/DALVETER/actions/runs/50231739007), Android 1668 PASS / 1 SKIP, Lint без ошибок, host/provenance PASS. Work сравнил XML [№066](https://github.com/turrope13/DALVETER/actions/runs/50226617728/artifacts/17197094090) и [№067](https://github.com/turrope13/DALVETER/actions/runs/50231739007/artifacts/17197793502): два добавленных `MutableCollectionMutableState`, производственный экран и тест.

Состояние указывает на `List<String>` вместо `ArrayList<String>`; функции по-прежнему заменяют значение новым списком. Не добавлено подавлений, не ослаблены проверки и не изменён алгоритм. Проверяем восстановление позиции чтения, полный CI и возврат Lint к прежнему уровню; до результата ничего из этого не объявлять. APK/AAB не создавать в общем CI.
