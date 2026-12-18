# DALVETER №061 · кандидат

Проверенная основа — №060 exact `a7e0be8d3c339cbbc21119918f62459345b67928`, [общий CI](https://github.com/turrope13/DALVETER/actions/runs/50212114016): 1652 PASS / 1 SKIP, Lint без ошибок, host/provenance PASS, отсутствие APK/AAB подтверждено.

[#389](https://github.com/turrope13/DALVETER/pull/389), exact `b8b73c81c15bc018abeb8c41725f67a03537de45`: кнопка в конце раскрытого полевого калькулятора сворачивает форму и возвращает к её заголовку. Уже введённые поля сохраняются. [Целевой CI](https://github.com/turrope13/DALVETER/actions/runs/50212276567/job/154859461550): Kotlin compile и 1/1 Compose/Robolectric на расходе топлива, 360×600 dp / 200%. Остальные отдельные формы, полный экран, физическое устройство и TalkBack NOT_RUN; формулы не менялись.

Перенесены только Kotlin-исходник и тест, отчёт, checkpoint и одно имя ветки в существующем package-free workflow. Не повышать №061 до общего PASS.
