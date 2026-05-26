# Voice Concierge

Краткий мануал по подключению и запуску проекта.

## Что нужно установить

- Android Studio
- JDK 17, обычно уже идет вместе с Android Studio
- Android SDK с платформой Android 14 / API 34
- Git или GitHub Desktop
- Телефон Android 8.0+ или эмулятор

## Как скачать проект

Через GitHub Desktop:

1. Открыть страницу репозитория на GitHub.
2. Нажать **Code**.
3. Выбрать **Open with GitHub Desktop**.
4. Выбрать папку, куда скачать проект.
5. Нажать **Clone**.

Через терминал:

```bash
git clone https://github.com/kirillalashnikov23-maker/voice-concierge-app.git
cd voice-concierge-app
```

## Как открыть в Android Studio

1. Открыть Android Studio.
2. Нажать **Open**.
3. Выбрать папку проекта `voice-concierge-app`.
4. Дождаться Gradle Sync.
5. Если Android Studio попросит установить SDK или Gradle-компоненты, согласиться.

Файл `local.properties` не хранится в Git. Android Studio создаст его автоматически и пропишет путь к Android SDK.

## Как собрать проект

В Android Studio:

1. Выбрать конфигурацию **app**.
2. Нажать **Build > Make Project**.

Через терминал Windows:

```powershell
.\gradlew.bat assembleDebug
```

Готовый debug APK будет в папке:

```text
app/build/outputs/apk/debug/
```

## Как запустить на телефоне

1. Включить на телефоне режим разработчика.
2. Включить **USB debugging**.
3. Подключить телефон по USB.
4. В Android Studio выбрать устройство.
5. Нажать **Run**.

При первом запуске приложению нужно выдать разрешения:

- микрофон;
- контакты, если нужны звонки и SMS по имени контакта;
- уведомления;
- доступ к уведомлениям в системных настройках, если нужна работа с уведомлениями;
- accessibility service, если нужна автоматизация Telegram.

## Как отправлять изменения на GitHub

Через GitHub Desktop:

1. Изменить файлы проекта.
2. Открыть GitHub Desktop.
3. Проверить список изменений.
4. В поле **Summary** написать короткое описание, например `Update settings screen`.
5. Нажать **Commit to main**.
6. Нажать **Push origin**.

## Что не нужно заливать в Git

Эти файлы и папки уже добавлены в `.gitignore`:

- `.gradle/`
- `.idea/`
- `.kotlin/`
- `build/`
- `app/build/`
- `outputs/`
- `local.properties`
- APK/AAB-файлы
- keystore/signing-файлы
