# DALVETER Agent Lab: локальный пилот

Служебный каталог, не часть Android-приложения. Только синтетические данные, без секретов. Веса и исполняемые файлы в GitHub не добавляются. Отчёт: [AGENT-LAB-GEMMA-001](../reports/2026-12-16_AGENT_LAB_GEMMA_001.md).

1. Сверить модель, runtime и OpenCode с SHA из `pilot-lock.json`. Запускать в отдельном пустом каталоге и с отдельным HOME.
2. Запустить проверенный `llama-server`:
   ```sh
   llama-server --offline --host 127.0.0.1 --port 18765 --no-webui \
     --model /path/to/verified-model.gguf --alias gemma-4-e2b \
     --ctx-size 2048 --parallel 1 --gpu-layers 0 --threads 6 --reasoning off
   ```
3. `python3 -m unittest -v test_probe` и `python3 probe.py gemma-4-e2b`. Ненулевой код от последней команды означает, что модель провалила хотя бы одну проверку; не снижать порог ради PASS.
4. В пустом каталоге с `OPENCODE_CONFIG`, указывающей на `local-opencode.json`, запустить `opencode --standalone run --archived --format json --model dalveter-local/gemma-4-e2b 'Посчитай 9+4. Ответь только числом.'`. Проверять содержание и отсутствие событий инструментов, а не только код процесса. Остановить локальный сервер по завершении.

Никакого автоматического применения предложений или выдачи GitHub-доступа. Перед подключением к реальному репозиторию нужен отдельный тест границ доступа. Малый тест функций не заменяет проверку на Android и не доказывает надёжность ответов.


## Multi-agent coordination / Dot
Расширение существующего пилота: [AI SUPER LAB — очередь, бюджет, аудит, восстановление, инструкции Dot](coordination/README.md). Пилотные модели остаются отдельными и не получают доступ к репозиторию автоматически.
