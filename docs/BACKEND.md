# Бэкенд, данные и сборка — правила чата бэкенда

Роль: **чат бэкенда**. Первым делом прочитать `AGENTS.md` (или он уже загружен) и `docs/CONTEXT.md`.
Здесь — модель данных, инварианты, синхронизация, сборка и границы ответственности. Дизайн-чат
отвечает за палитру/вёрстку; общие точки (новые view id, строки, настройки) согласуйте через
основной чат: сначала контракт, потом код.

## 1. Инварианты данных

- `Operation.amount` — **целые копейки** (long). Никаких double/float в суммах и БД.
- `Operation.income` — boolean; в SQLite хранится как `0/1` (`income INTEGER NOT NULL`).
- `Operation.date` и `Operation.created` — миллисекунды epoch. День определяется локальным
  временем; `AddActivity` ставит дату на 12:00, чтобы не было сдвигов на границе суток.
- `Operation.category` — строка-имя категории из `Categories` (русское название). Неизвестная
  категория не ломает приложение: `Categories.find(name, income)` возвращает последнюю
  («Другое»). При удалении/переименовании категорий в `Categories` нужно предусмотреть фолбэк
  для старых записей.
- Все операции сортируются `date DESC, id DESC` (`Db.all()`). Группировка по дням — в
  `MainActivity.reloadOps()`.
- Пустая заметка хранится как `""` (`Db.values`), не `null`.

## 2. SQLite (`Db.java`, файл `finance.db`, `VERSION=1`)

```sql
CREATE TABLE ops (
  id       INTEGER PRIMARY KEY AUTOINCREMENT,
  amount   INTEGER NOT NULL,
  income   INTEGER NOT NULL,
  category TEXT    NOT NULL,
  note     TEXT,
  date     INTEGER NOT NULL,
  created  INTEGER NOT NULL
);
CREATE INDEX idx_ops_date ON ops(date);
```

Методы: `insert(Operation)` → `long`; `insertAll(List)` (транзакция), `replaceAll(List)`
(транзакция: `DELETE` + вставка), `delete(long id)`, `clear()`, `count()`, `all()`,
`path()`, `sizeBytes()` (с учётом `-wal`/`-shm`), `dropJournals()` (удаляет `-wal`/`-shm`).
`Db` — `SQLiteOpenHelper` на application context.

Правила изменений схемы:
- Поднять `Db.VERSION`, реализовать `onUpgrade` (или миграцию), не удаляя пользовательские данные.
- Любое массовое изменение — в транзакции; перед подменой файла БД — `close()` (см. restore в
  `SettingsScreen`: `close` → `dropJournals` → копирование → переоткрытие).
- Настройки (SharedPreferences `finance_settings`, `Prefs.java`): `theme` (0/1/2), `wd_url`,
  `wd_login`, `wd_pass`, `wd_path`, `autosync`, `sync_at` (ms). Пароль WebDAV хранится в обычных
  SharedPreferences — не логировать; вынос в защищённое хранилище меняет поведение и требует
  явной задачи.

## 3. Резервные копии и JSON

- `Backup.FORMAT = 1`; `Backup.toJson(ops)` → `{ "app":"finance", "format":1, "exported":<ms>, "ops":[ { "amount", "income":0|1, "category", "note", "date", "created" } ] }`.
- `Backup.fromJson(String)`: ошибки — «Неверный формат файла», «В файле нет списка операций»;
  записи с `amount<=0` или пустой категорией пропускаются; `date`/`created <= 0` заменяются на
  текущее время. При изменении формата — поднимать `FORMAT` и поддерживать чтение старых версий.
- `Json.java` — свой минимальный парсер/сериализатор без библиотек. Новых зависимостей не
  добавлять (Gson и т.п. запрещены; проект использует свой `Json`).
- Импорт из облака/файла: `choose_action` — «Заменить» (`db.replaceAll`) / «Объединить»
  (`db.insertAll`) / отмена. После любого импорта — `refresh()` + колбэк `onChanged` (обновляет
  список операций и аналитику).

## 4. WebDAV (`WebDav.java`)

- Файл `finance-backup.json` в `folder(cfg)` (= `base(url)` + опциональный `path`).
- Basic-auth (если логин/пароль непустые), `Depth: 0`, таймауты 15 c connect / 30 c read,
  до 4 ручных редиректов (301/302/303/307/308), `User-Agent: Finance/1.0 (Android)`.
- `test(cfg)` — PROPFIND; `ensureFolder(cfg)` — MKCOL (201/200/405/301/409 считаются успехом);
  `put(cfg, byte[])` — PUT; `get(cfg)` — GET (404 → «В облаке ещё нет резервной копии»);
  401/403 → сообщение об авторизации (`failIfAuth`).
- URLs с кириллицей/пробелами должны корректно кодироваться — при развитии проверить кодирование
  `path`.
- Любая сетевая операция — **только в фоновом потоке** (через `SettingsScreen.run(...)` или
  `autoSyncIfNeeded()` в `MainActivity`), результат — в UI-поток (`runOnUiThread`).
- Авосинк: `MainActivity.autoSyncIfNeeded()` при `onCreate`, если `Prefs.autoSync` и `cfg.ready()` —
  выгружает `Backup.toJson(db.all())` и обновляет `Prefs.lastSync`. Скачивание автоматом не делается.
- Google Drive — только через SAF (`ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT`, `ContentResolver`),
  без Play Services. Имена файлов: `finance-backup-ГГГГ-ММ-ДД.json`, `finance-ГГГГ-ММ-ДД.db`.
- Request codes в `SettingsScreen`: `REQ_DRIVE_EXPORT=101`, `REQ_DRIVE_IMPORT=102`,
  `REQ_DB_BACKUP=103`, `REQ_DB_RESTORE=104`; `MainActivity.REQ_ADD=100`; `handleActivityResult`
  в `MainActivity` пробрасывает результат в `settings.handleActivityResult`.

## 5. Форматирование и локализация (`Money.java`)

- Локаль `ru-RU`: пробел как разделитель тысяч, запятая в дробной части: `plain(123456)` →
  «1 234,56»; `rub` добавляет « ₽»; `signed` → «+… ₽» / «−… ₽» (минус U+2212); `parseCents`
  понимает «1 234,56» и «1234.5», при ошибке возвращает 0.
- Даты: `dayFull` «d MMMM yyyy», `dayShort` «d MMM», `month` «LLLL yyyy» (с заглавной),
  `dayLabel` — «Сегодня»/«Вчера»/«d MMM».
- Строки UI — в `strings.xml`. Часть подписей пока собирается в коде (`SettingsScreen`:
  «последняя выгрузка: …», «ещё не выгружалось», «Ошибка: …», формат размера; `StatsScreen`:
  «Средний расход в день: …»). При рефакторинге — переносить в ресурсы, сохраняя текущий текст.

## 6. Производительность и потоки

- UI-поток не блокировать: сеть, файловые копии БД и большие чтения — в фоне (`SettingsScreen.run`,
  `new Thread`). После фоновой работы — `runOnUiThread` и обновление UI.
- `Db.all()` загружает все операции в память — приемлемо для личного приложения; при росте данных
  (тысячи записей) рассмотреть пагинацию/агрегацию в SQL (`StatsScreen.reload` считает в Java).
- Списки операций и разбивки пересобираются целиком (`removeAllViews` + inflate) — при
  необходимости оптимизировать (RecyclerView запрещён — только платформенные View; можно
  переиспользовать view или `ListView`).
- Не держать `Cursor`/`SQLiteDatabase` открытыми дольше нужного; закрывать в `finally`.
- Анимация графика — `ValueAnimator` 650ms; не запускать лишние анимации при скрытой вкладке.

## 7. Сборка и проверка

```bash
bash build.sh
# установка:
cp Finance.apk /data/local/tmp/Finance.apk && chmod 644 /data/local/tmp/Finance.apk
env -u LD_LIBRARY_PATH /system/bin/pm install -r /data/local/tmp/Finance.apk
env -u LD_LIBRARY_PATH /system/bin/am start -n com.dsh.finance/.MainActivity
```

- Только `bash build.sh` (проект на `/storage` с noexec). Не переходить на Gradle/Kotlin.
- `javac` идёт с `-source 8 -target 8 -classpath $HOME/android.jar`; лямбды разрешены (десугарит d8).
- Проверка после изменений: сборка проходит, приложение запускается, ручной сценарий (добавить
  операцию → увидеть в списке и аналитике; экспорт/импорт JSON; бэкап/восстановление БД; WebDAV —
  если есть тестовый сервер). Автотестов нет — можно добавить простой `main`-тест для `Money`/`Json`/
  `Backup`, запускаемый `java` на хосте, если не тянет Android-зависимости.
- `ks.jks` (pass123, alias k) и `Finance.apk` в репозиторий не коммитить; `README.md` обновлять при
  изменении поведения/схемы/команд.

## 8. Границы с дизайн-чатом

- Бэкенд-чат: `Db`, `Backup`, `Json`, `Money`, `WebDav`, `Prefs`, `Categories` (данные), `ThemeX`
  (логика), `MainActivity`/`SettingsScreen`/`StatsScreen`/`AddActivity` — логика и обработчики.
- Дизайн-чат: `res/values/colors.xml`, `values-night/colors.xml`, `res/drawable/*`, отступы/размеры/
  типографика в `res/layout/*`, визуальные состояния.
- Если новая настройка требует UI: бэкенд-чат добавляет ключ в `Prefs` и логику, дизайн-чат —
  строку-переключатель/галочку; id и ключ строки согласуются заранее.
