# DALVETER. Черновик декларации данных и разрешений
Source: f0a09b3541bd97165bc117a2caa0d0ec6d89205f, AndroidManifest 0b8c8f077e1223adf51bf48f69fa4cae69140c85. Не окончательная декларация.
- INTERNET: выбранные сетевые функции; не означает гарантированной работы.
- ACCESS_NETWORK_STATE: доступность сети/офлайн.
- FOREGROUND_SERVICE: выбранная связанная функция с видимым уведомлением.
- FOREGROUND_SERVICE_DATA_SYNC: ConnectBackgroundService, проверить Android15.
- BLUETOOTH maxSdk30: сопряжённое оборудование legacy.
- BLUETOOTH_CONNECT: сопряжённое оборудование. Чувствительное; проверить отказ.
- ACCESS_COARSE_LOCATION: приблизительное положение в выбранном действии. Чувствительное.
- ACCESS_FINE_LOCATION: точное положение по запросу и разрешению. Чувствительное; ручной ввод/отказ.
- POST_NOTIFICATIONS: напоминания. Чувствительное; не гарантия доставки.
- RECEIVE_BOOT_COMPLETED: проверка напоминаний после перезапуска, требуется реальная проверка.
Нет явных CAMERA, READ_CONTACTS, READ_SMS, ACCESS_BACKGROUND_LOCATION, REQUEST_INSTALL_PACKAGES в source manifest. Проверить merged APK, включая permissions зависимостей.
Data map: локальные профиль+настройки; места+маршруты+наблюдения; планы+снаряжение+журнал/фото/заметки+избранное; контакты и напоминания; локальные черновики сообщества; вопросы/история ИИ. Сетевые потенциальные получатели: OSM, Hugging Face, внешний поиск, OpenRouter только с согласием, пользовательский Traccar; обычная погода не активирована, пилот отдельно. Публичный помощник/облачная копия не подтверждены.
Владелец: уточнить цель, добровольность, получателей/страну/правовое основание, сроки хранения и удаления, меры защиты. Community требует правила, модерацию, жалобы/блокировку/support до публичного запуска.
https://www.rustore.ru/help/developers/publishing-and-verifying-apps/app-publication/new-version-app/declare-app-permissions/permission-types
https://www.rustore.ru/help/developers/publishing-and-verifying-apps/app-publication/new-version-app/declare-app-permissions/how-to-declare-permissions
