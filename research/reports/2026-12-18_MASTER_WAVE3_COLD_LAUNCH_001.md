# MASTER wave 3: холодная изоляция исходного DalveterLaunchTest

Продукт `a9e43f38d351245050392e35292089abcca2cb91`; неизменный blob `app/src/test/java/ru/dikora/app/DalveterLaunchTest.kt`: `67b0968e67c6a2382775cc6aa0745b01a19daa11`. Изолированный диагностический SHA `2dc7d2c456601b4e2e8a2abcc7f7ae074eb5d4c9`, только новый standalone workflow. Исходный [полный прогон 50249812317](https://github.com/turrope13/DALVETER/actions/runs/50249812317/job/154982177834) **FAIL** (Compose wrong-thread frame, вторичные teardown сообщения; точная причина не доказана).

Один холодный стандартный Ubuntu runner без restore Gradle cache попробовал оба исходных метода класса с теми же флагами исходников и Robolectric SDK 34. [50257273349/job 155006927504](https://github.com/turrope13/DALVETER/actions/runs/50257273349/job/155006927504) **PASS 2/2**: allDestinationsAndBackStack, startupProfileAndReturn, 0 failures/errors/skips. [JUnit, точные SHA и граф](https://github.com/turrope13/DALVETER/actions/runs/50257273349/artifacts/17209187294). Граф задач и отсутствие APK/AAB — PASS; 0 ₽. Изменений теста, продукта, main или integration нет. Полная проверка не повторялась.

Это только отсутствие воспроизведения в изоляции; не доказывает флейк, причину wrong-thread, исправление или готовность продукта. Отдельная Lint-регрессия полного прогона и его итог этим не меняются.
