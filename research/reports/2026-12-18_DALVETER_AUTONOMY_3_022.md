# DALVETER 3.0-022 · подготовка №047

№046 [#343](https://github.com/turrope13/DALVETER/pull/343), `0599cfb50db197d5acac76574517c37b78db73ab`: [повтор CI на том же SHA](https://github.com/turrope13/DALVETER/actions/runs/50160035961/attempts/2) на момент фиксации `in_progress`; первая попытка FAIL и 4 AppNotIdleException не скрыты. Проверенная основа — №045 до exact-SHA PASS. Причину тайм-аутов исследуют независимо; повтор был один.

№047 подготовлен как Git object `f4181f16daf832d8e7a823c9005f207677eabf6f`, parent `0599cfb50db197d5acac76574517c37b78db73ab`, возможная ветка `validation/parallel-product-candidate-047-20261218`; **не публиковать до полного PASS базы**, свою проверку считать только по exact SHA. Verified five paths and existing package-free trigger. Компоненты:
- [#341](https://github.com/turrope13/DALVETER/pull/341) exact `e58473f7c5ada00decdd7276b6bff56119ba5f14`, 6/6 Compose: предыдущая проверка архива не теряется при отмене или отсутствии файлового диалога, восстановление не разблокировано.
- [#344](https://github.com/turrope13/DALVETER/pull/344) exact `42a99936bc32e0c54d8a3b0d19531cf44f358391`, 26/26: отдельный переносимый Route JSON проходит export→import, связи с выездами по-прежнему в полном диагностическом экспорте и на исходном устройстве.

Ветка Gear blocked ресурсом тестов, нет продуктового донора; проверяют ограниченное извлечение чистого состояния и текущие остатки. #342 debug-only Preview compile PASS, рендер в Studio не подтверждён и не запускался. Никаких APK/AAB, платных возможностей или новых Codespaces.
