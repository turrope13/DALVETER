# DALVETER
Сохранить существующие цвета и токены DikoraTheme, читаемые подписи и цели касания от 48 dp. Проверять ширины 320, 360, 390, 480, 600, 840 dp и масштаб 100–200% в двух темах. Использовать Unslop UI для редактуры, принципы Emil Kowalski для ненавязчивого движения. Не применять веб-макет взамен Compose.

Матрица DalveterLayoutMatrixTest создаёт кадры Robolectric через Canvas для главной и отдельной панели полевых калькуляторов. Установить DV_CAPTURE_DIR в новый каталог, запустить TOOLCHAIN/test-android.sh --offline --tests '*DalveterLayoutMatrixTest', затем python3 TOOLCHAIN/check_frames.py с путём к каталогу. Проверяется первый видимый экран. Скрытые узлы, прокрутка, физический дисплей и TalkBack требуют отдельной проверки.
