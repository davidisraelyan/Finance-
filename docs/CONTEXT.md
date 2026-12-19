# Контекст проекта «Финансы»

См. также корневой `AGENTS.md` (краткие правила, сборка, git, роли чатов) и профильные
`docs/DESIGN.md`, `docs/BACKEND.md`. Ниже — полная картина, чтобы новый чат мог сразу работать.

## 1. Что это

Локальное Android-приложение для учёта личных финансов. Пользователь добавляет операции
расхода/дохода с категорией, датой и заметкой; видит баланс, список по дням, аналитику за
месяц/всё время (круговой график по категориям, итоги, средний расход в день), настройки
(тема, WebDAV-синхронизация, экспорт/импорт JSON через Google Drive/файл, резервная копия и
восстановление SQLite, очистка). Синхронизация и файловые операции — только по действию
пользователя. Приложение не содержит аналитики и не передаёт данные третьим лицам.

- Пакет: `com.dsh.finance`, `versionName 1.1`, `versionCode 2`.
- `minSdk 26`, `targetSdk 34`. `compileSdk` не используется.
- Язык и стек: **только Java 8** (`-source 8 -target 8`), платформенные `android.*` View,
  `Activity`/`AlertDialog` (не AppCompat!), `SQLiteOpenHelper`, Canvas. Без Kotlin, Gradle,
  AndroidX/Jetpack, сторонних библиотек. Иконка — vector drawable `ic_launcher`.
- Единственное разрешение: `android.permission.INTERNET`.
- Язык интерфейса — русский.

## 2. Структура репозитория

```
/storage/emulated/0/Finance
├── AGENTS.md                 — правила и навигация (читается чатами автоматически)
├── README.md                 — описание для пользователя/разработчика (поддерживать актуальным)
├── AndroidManifest.xml       — манифест, тема @style/Theme.Finance
├── build.sh                  — сборка без Gradle (aapt2 → javac → d8 → aapt → zipalign → apksigner)
├── ks.jks                    — ключ подписи (pass123, alias k), не коммитить (уже в .gitignore)
├── docs/                     — контекст, дизайн-система, бэкенд (эти файлы)
├── res/
│   ├── layout/               — 10 разметок (см. §4)
│   ├── drawable/             — 26 XML: 19 bg_* (shape/selector) + 7 ic_* (vector)
│   ├── values/               — strings.xml (80 строк), colors.xml (светлая палитра), styles.xml
│   ├── values-night/         — colors.xml (тёмная палитра)
│   └── xml/network_security_config.xml
└── src/com/dsh/finance/      — 14 Java-файлов, ~2100 строк
```

Артефакты и секреты (`.gitignore`): `/build/`, `*.apk`, `*.idsig`, `*.idsig`, `*.ap_`, `*.dex`,
`*.jks`, `*.keystore`, `*.p12`, `*.pem`, `shot_*.png`, `docs/screenshots/`, `*.log`, `*.tmp`,
`*.swp`, `.idea/`, `.vscode/`. Папка `docs/` коммитится.

Ветка одна — `main`. Последний исходный коммит: `594a03d` «Финансы 1.1: вкладки, тёмная тема,
аналитика, синхронизация и БД». История: `git log --oneline`.

## 3. Java-классы (`src/com/dsh/finance/`)

| Файл | Строк | Назначение |
|------|------:|------------|
| `Operation.java` | 16 | POJO операции: `id`, `amount` (в копейках, long), `income` (boolean), `category`, `note`, `date`, `created` (ms). `cat()` → `Categories.find(category, income)`. |
| `Categories.java` | 73 | Справочник категорий: `Cat{name, emoji, color, income}`, списки `EXPENSE` (11) и `INCOME` (6); `forType(income)`, `find(name, income)` (фолбэк — последняя категория «Другое»), `find(name)`. |
| `Money.java` | 90 | Форматирование (ru-RU): `plain(cents)` = «1 234,56»; `rub(cents)` = «1 234,56 ₽»; `signed` = «+…/−… ₽»; `dayFull` «d MMMM yyyy», `dayShort` «d MMM», `month` «LLLL yyyy» с заглавной; `dayLabel` «Сегодня»/«Вчера»/«d MMM»; `parseCents(String)` → копейки (0 при ошибке). |
| `ThemeX.java` | 35 | Тёмная тема без AppCompat: константы `SYSTEM=0`, `LIGHT=1`, `DARK=2`; `wrap(base)` переопределяет `uiMode` через `createConfigurationContext` (вызывать в `attachBaseContext`), `isDark()`, `apply(activity)` — выбирает `Theme.Finance`/`Theme.Finance.Dark` до `super.onCreate()`. |
| `Prefs.java` | 76 | SharedPreferences-файл `finance_settings`: `theme`, `wd_url`, `wd_login`, `wd_pass`, `wd_path`, `autosync`, `sync_at`. Геттеры/сеттеры и `webdavCfg(ctx)` → `WebDav.Cfg`. |
| `Db.java` | 143 | SQLite-хранилище `finance.db` (v1): таблица `ops` и индекс `idx_ops_date`. Методы: `insert`, `insertAll`, `replaceAll`, `delete(id)`, `clear`, `count`, `all()` (сортировка `date DESC, id DESC`), `path()`, `sizeBytes()` (с `-wal`/`-shm`), `dropJournals()`. |
| `Backup.java` | 77 | JSON-формат резервной копии: `FORMAT=1`; `toJson(ops)` → `{app:"finance", format:1, exported:ms, ops:[{amount, income:0\|1, category, note, date, created}]}`; `fromJson(String)` валидирует корень/список, пропускает записи с `amount<=0` или пустой категорией, подставляет `now` для `date`/`created <= 0`. Ошибки: «Неверный формат файла», «В файле нет списка операций». |
| `Json.java` | 216 | Минимальный JSON-сериализатор/парсер без зависимостей (`write(Object)`, `parse(String)`), null/String/Boolean/числа/Map/List, `\uXXXX`-экранирование. |
| `WebDav.java` | 180 | WebDAV-клиент на `HttpURLConnection` + Basic-auth (`Base64.NO_WRAP`), файл `finance-backup.json`; `Cfg(url, login, password, path)` с `ready()` (непустой url), `base`, `folder`, `fileUrl`; `exec`: таймауты 15 c/30 c, `Depth: 0`, до 4 редиректов вручную, `User-Agent: Finance/1.0 (Android)`; `test()` (PROPFIND), `ensureFolder()` (MKCOL; 201/200/405/301/409 — ок), `put(cfg, bytes)` (PUT), `get(cfg)` (GET; 404 → «В облаке ещё нет резервной копии»), `failIfAuth` для 401/403. |
| `DonutChart.java` | 141 | Кастомный круговой график на Canvas: `Slice{label, value, color}`, `setData(List<Slice>, title, value)`, анимация `ValueAnimator` 650 мс (DecelerateInterpolator), толщина кольца 26dp, зазор 2.2dp, в центре заголовок 12sp и сумма 22sp bold, пустое состояние `no_data`, цвета `chart_track`/`text_primary`/`text_secondary`. |
| `MainActivity.java` | 299 | Главный экран: `activity_main.xml` (`content` + разделитель + `nav` 64dp). При старте создаёт/инфлейтит `screen_ops`, `screen_stats`, `screen_settings`, `StatsScreen`, `SettingsScreen`, `buildNav()` из `ic_nav_ops/stats/plus/settings`, `showTab(key)`, `onBackPressed` возвращает на вкладку `ops`. События: `REQ_ADD=100` → `AddActivity`, `onResume` перезагружает активную вкладку, `autoSyncIfNeeded()` (при `Prefs.autoSync` и готовом WebDAV выгружает JSON в фоне). `settings.onChanged` → `reloadOps()` + `stats.reload()`. Список операций: заголовок месяца, баланс, суммы доходов/расходов, `ops_count`, группировка по дням (`item_day_header` с суммой дня) и `item_operation`; удаление — диалог `confirmDelete`. |
| `AddActivity.java` | 146 | Экран новой операции (`activity_add.xml`): сумма (`amount`), переключатель типа (`tab_expense`/`tab_income`), сетка категорий 3 колонки (`GridLayout`, фон `bg_chip_expense`/`bg_chip_income`, выбранная — `on_accent` текст, ячейка 46dp, зазор 6dp), дата (`date_row`/`date_value`, `DatePickerDialog`, ставит 12:00), заметка (`note`), сохранение (`save` → `db.insert(op)`, `finish()`), «Назад» (`back`). Валидация: тосты `err_amount`, `err_category`. |
| `StatsScreen.java` | 191 | Вкладка «Аналитика» (`screen_stats.xml`): переключатель периода `period_month`/`period_all` (`monthOnly=true` по умолчанию), `reload()` считает доходы/расходы/баланс/средний расход в день, суммы по категориям, сортирует срезы по убыванию, передаёт в `chart.setData(slices, "Расходы", Money.plain(expense))`; легенда — топ-5 (точка 9dp, название, процент жирным); блок `breakdown` — все категории (`item_stat`: эмодзи, название, сумма, доля %); пустые состояния `chart_empty`/`breakdown_empty`; `stylePeriod()` красит выбранную кнопку в `accent`. |
| `SettingsScreen.java` | 423 | Вкладка «Настройки» (`screen_settings.xml`): `theme_system/light/dark` (галочка `✓`, `Prefs.theme` + `recreate()`); WebDAV-строка `webdav_row` → диалог `dialog_webdav` (`wd_url/login/pass/path`), проверка `WebDav.test` в фоне; `sync_auto` Switch → `Prefs.autoSync`; `webdav_upload`/`webdav_download` (JSON `Backup.toJson`, `WebDav.put/get`, `Prefs.lastSync`, при импорте диалог `choose_action`: «Заменить» / «Объединить» / отмена); Google Drive через SAF: `drive_export` (`ACTION_CREATE_DOCUMENT`, имя `finance-backup-ГГГГ-ММ-ДД.json`, тип `application/json`), `drive_import` (`ACTION_OPEN_DOCUMENT`) — request codes `101`/`102`; БД: `db_backup` (`ACTION_CREATE_DOCUMENT`, `finance-ГГГГ-ММ-ДД.db`), `db_restore` (`ACTION_OPEN_DOCUMENT`, с подтверждением `confirm_clear` и заменой файла БД через `close`/`dropJournals`/copy/переоткрытие), `db_clear` (подтверждение → `db.clear()`), request codes `103`/`104`; `refresh()` обновляет галочки темы, состояние WebDAV/время последней выгрузки, размер/путь/количество операций, `info_version`, `info_db_version`; `about_row` → диалог `about_text`; `run(label, Job)` — фоновый поток с `sync_status` («…»), тостами и обновлением. `requireWebdav()` — тост `need_webdav` и открытие диалога, если URL не задан. |

## 4. Ресурсы

### Разметка (`res/layout/`)
- `activity_main.xml` — корневой `LinearLayout`: `FrameLayout#content` (weight 1), разделитель 1dp `stroke`, `LinearLayout#nav` 64dp.
- `screen_ops.xml` — `ScrollView#ops_scroll`: заголовок «Финансы» 26sp, `month`, карточка баланса (`bg_balance`: подпись «Баланс» 13sp, `balance` 32sp bold, доходы/расходы с точками-индикаторами и `income_sum`/`expense_sum`), заголовок «Операции» + `ops_count`, `list` (LinearLayout) и `list_empty`.
- `screen_stats.xml` — `ScrollView#stats_scroll`: заголовок 26sp, сегмент периода (`bg_segment_holder` 46dp, `period_month`/`period_all`), карточка графика `bg_card` (заголовок 17sp, `chart_row`: `DonutChart#chart` 150dp + `legend`, `chart_empty`), карточка итогов (`total_income` — `income`-цвет, `total_expense` — `expense`-цвет, `total_balance` 18sp bold, `avg_day` 12sp), карточка «Подробно по категориям» (`breakdown`, `breakdown_empty`).
- `screen_settings.xml` — `ScrollView#settings_scroll`: секции-карточки `bg_card` — «Внешний вид» (3 строки 52dp с галочками), «Синхронизация» (WebDAV-строка, `sync_auto`, кнопки загрузки/скачивания 50dp, `sync_status`, блок Google Drive с пояснением `drive_hint`), «База данных» (`db_path`, `db_size`, `db_count`, `db_backup`, `db_restore`, `db_clear` красным `expense`), «О приложении» (`info_version`, `info_db_version`, `about_row`).
- `activity_add.xml` — шапка с `back` и заголовком «Новая операция» 19sp bold; `ScrollView`: сегмент типа 52dp (`tab_expense`/`tab_income`), поле суммы с «₽», `categories` (GridLayout), строка даты (`date_row`/`date_value`, кнопка «Изменить»), `note`, кнопка `save`.
- `dialog_webdav.xml` — 4 `EditText` 52dp (`bg_input`, 14sp): `wd_url`, `wd_login`, `wd_pass`, `wd_path` (внутри контейнера с отступами 20dp).
- `item_operation.xml` — строка `bg_row` 14dp/12dp: эмодзи 42dp в круге `bg_circle_soft`, название 15sp bold, подпись 12sp, сумма 15sp bold.
- `item_day_header.xml` — день 12sp bold, линия `stroke`, сумма дня 12sp secondary.
- `item_nav.xml` — иконка 24dp + подпись 11sp bold, фон `bg_nav_item`, `clickable/focusable`.
- `item_stat.xml` — эмодзи 32dp в круге, название 14sp bold, сумма 14sp bold, доля 13sp secondary (ширина 54dp).

### Drawable (`res/drawable/`)
Используются: `bg_card` (surface, radius 22dp), `bg_balance` (градиент 315° `balance_start`→`balance_end`, radius 24dp), `bg_row` (selector: surface / `row_pressed`, radius 18dp), `bg_ripple` (нажатие `#1F4C6FFF`, radius 16dp), `bg_segment_holder` (`seg_bg`, radius 16dp) и `bg_segment` (selector: `seg_selected`, radius 13dp), `bg_chip` / `bg_chip_expense` / `bg_chip_income` (selector: выбран — `accent`/`expense`/`income`, иначе `surface2` + stroke 1dp, radius 14dp), `bg_circle_soft` (oval `seg_bg`), `bg_dot_income`/`bg_dot_expense` (овалы), `bg_input` (surface, radius 14dp, stroke), `bg_save` (selector: `accent` / `accent_pressed`, radius 18dp), `bg_nav_item` (selector: `accent_soft` / прозрачный, radius 16dp), `bg_nav_add` — фон центральной кнопки-«плюса», плюс `ic_launcher`, `ic_nav_ops`, `ic_nav_stats`, `ic_nav_settings`, `ic_plus`, `ic_back`.
Не используются сейчас (кандидаты на удаление/применение): `bg_accent_soft`, `bg_chip`, `bg_fab`, `bg_pill_white`, `ic_trash`. См. `docs/DESIGN.md`.

### Строки и цвета
- `res/values/strings.xml` — 80 строк, все пользовательские тексты. При добавлении строк — только сюда, ключи `snake_case`.
- `res/values/colors.xml` — светлая палитра; `res/values-night/colors.xml` — тёмная; полный список и значения — в `docs/DESIGN.md`. Одинаковые имена цветов в обеих папках обязательны.
- `res/xml/network_security_config.xml` — cleartext запрещён глобально, разрешён для `localhost`/`127.0.0.1`.

## 5. Сборка, установка, окружение

`build.sh` (из корня, только `bash build.sh`, т.к. проект на `/storage` с noexec):

1. `aapt2 compile --dir res -o build/flat/res.zip`;
2. `aapt2 link -o build/base.apk -I /system/framework/framework-res.apk --manifest AndroidManifest.xml --java build/gen --min-sdk-version 26 --target-sdk-version 34 build/flat/res.zip`;
3. `javac -nowarn -source 8 -target 8 -encoding UTF-8 -classpath $HOME/android.jar -d build/classes $(find src build/gen -name '*.java')` (лямбды десугарит d8; bootclasspath заменён на classpath);
4. `d8 --release --min-api 26 --lib $ANDROID_JAR --output build/dex ...`;
5. `aapt add build/unsigned.apk classes.dex` (в toybox нет `zip`), `zipalign -f 4`;
6. `apksigner sign --ks ks.jks --ks-pass pass:pass123 --key-pass pass:pass123 --ks-key-alias k --out Finance.apk`, затем `verify`.

Окружение: `BT="$PREFIX/extensions/android-buildtools"`, `LIB="$BT/lib"`, `ANDROID_JAR="$HOME/android.jar"`. Для `aapt2`/`zipalign`/`aapt` нужен `LD_LIBRARY_PATH="$LIB"` (уже в `build.sh`). Системные `am`/`pm`/`screencap`/`input` запускать как `env -u LD_LIBRARY_PATH /system/bin/...`.

Установка: `cp Finance.apk /data/local/tmp/Finance.apk && chmod 644 /data/local/tmp/Finance.apk && env -u LD_LIBRARY_PATH /system/bin/pm install -r /data/local/tmp/Finance.apk`.
Запуск: `env -u LD_LIBRARY_PATH /system/bin/am start -n com.dsh.finance/.MainActivity`.
Скриншот (если accessibility выключен): `env -u LD_LIBRARY_PATH /system/bin/screencap -p /data/local/tmp/shot.png`.

Git: `git add -A && git commit -m "…" && git push`. Автор — `Finance Dev <dev@localhost>`. `Finance.apk`, `build/`, `ks.jks`, скриншоты — в `.gitignore`, не коммитить. `README.md` и `docs/` держать в актуальном состоянии.

## 6. Текущее состояние и точки роста (на 1.1)

- Один файл БД `finance.db`, схема v1 (`onUpgrade` пустой — при изменении схемы поднять `Db.VERSION` и написать миграцию).
- Операции: сумма — целые копейки; дата — ms, время для года/месяца/дня не используется (день определяется локальным временем); редактирования операции нет — только добавление и удаление.
- Аналитика: расходы по категориям за текущий месяц или за всё время; доходы в разбивке не участвуют.
- Синхронизация: WebDAV (один файл `finance-backup.json`), экспорт/импорт JSON через SAF, резервная копия/восстановление SQLite-файла; авосинк — только выгрузка при `onCreate` главного экрана.
- Google Drive — через системный выбор файла (SAF), без Google Play Services.
- Тема: System/Light/Dark через `ThemeX`, палитры в `values`/`values-night`.
- Известные мелочи: часть строк захардкожена в разметке («₽», «Изменить», «Операции») и в `SettingsScreen.java` («последняя выгрузка: …», «ещё не выгружалось», «Ошибка: …», «Б/КБ/МБ»); в `StatsScreen` «Средний расход в день: …» тоже собирается в коде. Это кандидаты на вынос в `strings.xml`.
- 5 drawable не используются (см. §4).
- Тестов и CI нет; проверка — сборка + ручная проверка на устройстве.
