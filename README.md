# Финансы — учёт личных финансов (Android)

Простое офлайн-приложение для учёта доходов и расходов: без Kotlin, без Gradle,
без AndroidX — только Java, платформенные View, SQLite и Canvas.

- **Пакет:** `com.dsh.finance`
- **minSdk / targetSdk:** 26 / 34
- **Версия:** 1.1 (versionCode 2)
- **Язык интерфейса:** русский
- **Разрешения:** только `INTERNET` (исключительно для синхронизации по WebDAV / Google Drive по действию пользователя)

## Возможности

| Раздел | Что умеет |
|---|---|
| Операции | список по дням с группировкой, баланс за месяц, суммы доходов и расходов, удаление по тапу |
| Добавить | сумма, тип (расход/доход), категория с эмодзи, дата, комментарий |
| Аналитика | кольцевая диаграмма расходов по категориям, легенда, проценты, итоги, средний расход в день, разбивка; период «этот месяц» / «всё время» |
| Настройки | тема (как в системе / светлая / тёмная), WebDAV-синхронизация, Google Drive через системный выбор файла, сведения о базе, копия/восстановление/очистка БД, «О приложении» |

Нижняя панель навигации: **Операции · Аналитика · Добавить · Настройки**.

## Сборка

Нужны `aapt2`, `javac`, `d8`, `zipalign`, `apksigner` и `android.jar`
(на этом устройстве — расширения `android-buildtools` и OpenJDK).

```sh
bash build.sh
```

Скрипт проходит шесть шагов: `aapt2 compile` → `aapt2 link` → `javac` →
`d8` → упаковка `classes.dex` → `zipalign` + подпись. Результат — `Finance.apk`
в корне проекта.

Подпись берётся из локального `ks.jks` (в репозиторий он не попадает — см.
`.gitignore`). Чтобы собрать на другой машине, создайте свой ключ:

```sh
keytool -genkeypair -v -keystore ks.jks -alias k -keyalg RSA \
        -keysize 2048 -validity 10000 -storepass pass123 -keypass pass123 \
        -dname "CN=Finance"
```

и поправьте путь/пароли в `build.sh`, если они отличаются.

Установка на устройство:

```sh
cp Finance.apk /data/local/tmp/ && chmod 644 /data/local/tmp/Finance.apk
pm install -r /data/local/tmp/Finance.apk
```

### Особенности сборки на Android-хосте

- `javac` запускается с `-classpath android.jar`, **без** `-bootclasspath`:
  в `android.jar` нет `LambdaMetafactory`, а JDK-платформа его даёт.
- `zip` в toybox отсутствует, поэтому `classes.dex` добавляется через `aapt add`.
- Обёртка `apksigner` требует `libreadline`, которой нет в окружении, — вызываем
  `java -jar apksigner.jar` напрямую.

## Структура

```
AndroidManifest.xml          манифест (версия, разрешения, тема)
build.sh                     сборка и подпись APK
AGENTS.md                    контекст и правила для новых чатов
docs/                        подробный контекст, дизайн-система, бэкенд
src/com/dsh/finance/
  MainActivity.java          вкладки, список операций, нижняя панель
  AddActivity.java           добавление операции
  StatsScreen.java           экран аналитики
  SettingsScreen.java        настройки, синхронизация, работа с БД
  ThemeX.java                переключение светлой/тёмной темы без AppCompat
  Prefs.java                 настройки в SharedPreferences
  Db.java                    SQLiteOpenHelper, выборки, замена/слияние
  Operation.java             модель операции
  Categories.java            справочник категорий (эмодзи + цвет)
  Money.java                 форматирование сумм и дат
  DonutChart.java            кольцевая диаграмма на Canvas
  WebDav.java                клиент WebDAV (PROPFIND/MKCOL/PUT/GET)
  Backup.java                экспорт/импорт JSON
  Json.java                  мини-парсер и писатель JSON
res/
  layout/                    экраны и элементы списков
  drawable/                  фоны и иконки (векторные)
  values/                    строки, цвета (светлая палитра), стили
  values-night/              тёмная палитра
  xml/network_security_config.xml
```

## Тема

Тёмная тема реализована без AppCompat: `ThemeX.wrap()` подменяет `uiMode` в
конфигурации контекста, а `ThemeX.apply()` выставляет стиль до `super.onCreate()`.
Палитра тёмной темы лежит в `res/values-night/colors.xml` с теми же именами ключей.

## Синхронизация

- **WebDAV.** Адрес, логин, пароль и папка хранятся в `SharedPreferences`.
  Выгрузка — `PUT finance-backup.json`, загрузка — `GET` с последующим выбором
  «заменить / добавить к текущим». Поддерживается автосинхронизация при запуске.
- **Google Drive.** Без OAuth-клиента: используется системный диалог сохранения и
  открытия файла (`ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT`), где Диск
  выбирается как место. Это ограничение указано в интерфейсе.

HTTP без шифрования разрешён только для `localhost` (см.
`res/xml/network_security_config.xml`); для облачных сервисов требуется HTTPS.

## База данных

SQLite, файл `finance.db` в приватном каталоге приложения. В настройках видны
путь, размер и число операций; доступны сохранение копии `.db` в выбранное место,
восстановление из файла и полная очистка (с подтверждением).
