package com.dsh.finance;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.os.Build;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Вкладка «Настройки»: тема, синхронизация, база данных, информация. */
public final class SettingsScreen {

    public static final int REQ_DRIVE_EXPORT = 101;
    public static final int REQ_DRIVE_IMPORT = 102;
    public static final int REQ_DB_BACKUP = 103;
    public static final int REQ_DB_RESTORE = 104;

    private interface Job {
        String run() throws Exception;
    }

    private final Activity a;
    private final Db db;

    private final TextView themeSystemMark;
    private final TextView themeLightMark;
    private final TextView themeIndigoMark;
    private final TextView themeEmeraldMark;
    private final Switch dynamicSwitch;
    private final View dynamicRow;
    private final TextView webdavState;
    private final TextView syncStatus;
    private final TextView dbPath;
    private final TextView dbSize;
    private final TextView dbCount;
    private final TextView infoVersion;
    private final TextView infoDbVersion;
    private final Switch syncAuto;

    private boolean ignoreSwitch = false;

    /** Вызывается после изменения данных (импорт, очистка). */
    public Runnable onChanged;

    public SettingsScreen(final Activity a, View root, Db db) {
        this.a = a;
        this.db = db;

        themeSystemMark = root.findViewById(R.id.theme_system_mark);
        themeLightMark = root.findViewById(R.id.theme_light_mark);
        themeIndigoMark = root.findViewById(R.id.theme_indigo_mark);
        themeEmeraldMark = root.findViewById(R.id.theme_emerald_mark);
        dynamicSwitch = root.findViewById(R.id.dynamic_switch);
        dynamicRow = root.findViewById(R.id.dynamic_row);
        webdavState = root.findViewById(R.id.webdav_state);
        syncStatus = root.findViewById(R.id.sync_status);
        dbPath = root.findViewById(R.id.db_path);
        dbSize = root.findViewById(R.id.db_size);
        dbCount = root.findViewById(R.id.db_count);
        infoVersion = root.findViewById(R.id.info_version);
        infoDbVersion = root.findViewById(R.id.info_db_version);
        syncAuto = root.findViewById(R.id.sync_auto);

        root.findViewById(R.id.theme_system).setOnClickListener(v -> setTheme(ThemeX.SYSTEM));
        root.findViewById(R.id.theme_light).setOnClickListener(v -> setTheme(ThemeX.LIGHT));
        root.findViewById(R.id.theme_indigo).setOnClickListener(v -> setTheme(ThemeX.DARK_INDIGO));
        root.findViewById(R.id.theme_emerald).setOnClickListener(v -> setTheme(ThemeX.DARK_EMERALD));
        dynamicSwitch.setOnCheckedChangeListener((b, checked) -> {
            if (ignoreSwitch) return;
            Prefs.dynamicColor(a, checked);
            a.recreate();
        });

        root.findViewById(R.id.webdav_row).setOnClickListener(v -> showWebdavDialog());
        root.findViewById(R.id.webdav_upload).setOnClickListener(v -> uploadToCloud());
        root.findViewById(R.id.webdav_download).setOnClickListener(v -> downloadFromCloud());

        root.findViewById(R.id.drive_export).setOnClickListener(v -> exportToDrive());
        root.findViewById(R.id.drive_import).setOnClickListener(v -> importFromDrive());

        root.findViewById(R.id.db_backup).setOnClickListener(v -> backupDb());
        root.findViewById(R.id.db_restore).setOnClickListener(v -> restoreDb());
        root.findViewById(R.id.db_clear).setOnClickListener(v -> clearDb());

        root.findViewById(R.id.about_row).setOnClickListener(v ->
                new AlertDialog.Builder(a)
                        .setTitle(R.string.info_about)
                        .setMessage(R.string.about_text)
                        .setPositiveButton(R.string.close, null)
                        .show());

        syncAuto.setOnCheckedChangeListener((b, checked) -> {
            if (ignoreSwitch) return;
            Prefs.autoSync(a, checked);
        });

        refresh();
    }

    // ---------- состояние ----------

    public void refresh() {
        int mode = Prefs.theme(a);
        themeSystemMark.setText(mode == ThemeX.SYSTEM ? "\u2713" : "");
        themeLightMark.setText(mode == ThemeX.LIGHT ? "\u2713" : "");
        themeIndigoMark.setText(mode == ThemeX.DARK_INDIGO ? "\u2713" : "");
        themeEmeraldMark.setText(mode == ThemeX.DARK_EMERALD ? "\u2713" : "");

        boolean dynAvailable = Build.VERSION.SDK_INT >= 31 && DynamicColors.available();
        dynamicRow.setVisibility(dynAvailable ? View.VISIBLE : View.GONE);
        if (dynAvailable) {
            ignoreSwitch = true;
            dynamicSwitch.setChecked(Prefs.dynamicColor(a));
            ignoreSwitch = false;
        }

        WebDav.Cfg cfg = Prefs.webdavCfg(a);
        if (cfg.ready()) {
            long last = Prefs.lastSync(a);
            String when = last > 0
                    ? "последняя выгрузка: " + Money.dayFull(last)
                    : "ещё не выгружалось";
            webdavState.setText(cfg.url + (cfg.path.isEmpty() ? "" : " · " + cfg.path) + " · " + when);
        } else {
            webdavState.setText(R.string.webdav_not_set);
        }

        ignoreSwitch = true;
        syncAuto.setChecked(Prefs.autoSync(a));
        ignoreSwitch = false;

        dbPath.setText(db.path());
        dbSize.setText(formatSize(db.sizeBytes()));
        dbCount.setText(String.valueOf(db.count()));

        try {
            PackageInfo pi = a.getPackageManager().getPackageInfo(a.getPackageName(), 0);
            infoVersion.setText(pi.versionName + " (" + pi.versionCode + ")");
        } catch (Exception e) {
            infoVersion.setText("—");
        }
        infoDbVersion.setText("v" + Db.VERSION);
    }

    private String formatSize(long bytes) {
        Locale ru = new Locale("ru", "RU");
        if (bytes < 1024) return bytes + " Б";
        if (bytes < 1024 * 1024) return String.format(ru, "%.1f КБ", bytes / 1024.0);
        return String.format(ru, "%.1f МБ", bytes / (1024.0 * 1024.0));
    }

    private void setTheme(int mode) {
        Prefs.theme(a, mode);
        a.recreate();
    }

    // ---------- фоновая задача ----------

    private void run(final String busy, final Job job) {
        syncStatus.setVisibility(View.VISIBLE);
        syncStatus.setText(busy);
        new Thread(() -> {
            String okMsg = null;
            String errMsg = null;
            try {
                okMsg = job.run();
            } catch (Exception e) {
                errMsg = e.getMessage() == null ? e.toString() : e.getMessage();
            }
            final String ok = okMsg;
            final String err = errMsg;
            a.runOnUiThread(() -> {
                if (err != null) {
                    syncStatus.setText("Ошибка: " + err);
                    Toast.makeText(a, err, Toast.LENGTH_LONG).show();
                } else {
                    String text = ok == null ? a.getString(R.string.done) : ok;
                    syncStatus.setText(text);
                    Toast.makeText(a, text, Toast.LENGTH_SHORT).show();
                }
                refresh();
                if (onChanged != null) onChanged.run();
            });
        }).start();
    }

    // ---------- WebDAV ----------

    private void showWebdavDialog() {
        View v = LayoutInflater.from(a).inflate(R.layout.dialog_webdav, null);
        final EditText url = v.findViewById(R.id.wd_url);
        final EditText login = v.findViewById(R.id.wd_login);
        final EditText pass = v.findViewById(R.id.wd_pass);
        final EditText path = v.findViewById(R.id.wd_path);
        url.setText(Prefs.webdavUrl(a));
        login.setText(Prefs.webdavLogin(a));
        pass.setText(Prefs.webdavPassword(a));
        path.setText(Prefs.webdavPath(a));

        new AlertDialog.Builder(a)
                .setTitle(R.string.webdav)
                .setView(v)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.ok, (d, w) -> {
                    Prefs.webdav(a, url.getText().toString(), login.getText().toString(),
                            pass.getText().toString(), path.getText().toString());
                    refresh();
                    final WebDav.Cfg cfg = Prefs.webdavCfg(a);
                    if (cfg.ready()) {
                        run(a.getString(R.string.working), () -> {
                            WebDav.test(cfg);
                            return a.getString(R.string.test_ok);
                        });
                    }
                })
                .show();
    }

    private boolean requireWebdav() {
        if (Prefs.webdavCfg(a).ready()) return true;
        Toast.makeText(a, R.string.need_webdav, Toast.LENGTH_SHORT).show();
        showWebdavDialog();
        return false;
    }

    private void uploadToCloud() {
        if (!requireWebdav()) return;
        final WebDav.Cfg cfg = Prefs.webdavCfg(a);
        run(a.getString(R.string.upload_cloud) + "…", () -> {
            WebDav.put(cfg, Backup.toJson(db.all()).getBytes("UTF-8"));
            Prefs.lastSync(a, System.currentTimeMillis());
            return a.getString(R.string.upload_ok);
        });
    }

    private void downloadFromCloud() {
        if (!requireWebdav()) return;
        final WebDav.Cfg cfg = Prefs.webdavCfg(a);
        run(a.getString(R.string.download_cloud) + "…", () -> {
            byte[] data = WebDav.get(cfg);
            final List<Operation> list = Backup.fromJson(new String(data, "UTF-8"));
            a.runOnUiThread(() -> askImport(list));
            return a.getString(R.string.download_ok) + " (" + list.size() + ")";
        });
    }

    private void askImport(final List<Operation> list) {
        if (list.isEmpty()) {
            Toast.makeText(a, R.string.no_data, Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(a)
                .setTitle(R.string.choose_action)
                .setPositiveButton(R.string.replace, (d, w) -> {
                    db.replaceAll(list);
                    afterDataChange();
                })
                .setNeutralButton(R.string.merge, (d, w) -> {
                    db.insertAll(list);
                    afterDataChange();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void afterDataChange() {
        refresh();
        if (onChanged != null) onChanged.run();
    }

    // ---------- Google Drive через системный выбор файла ----------

    private String stamp() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    private void exportToDrive() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE, "finance-backup-" + stamp() + ".json");
        a.startActivityForResult(i, REQ_DRIVE_EXPORT);
    }

    private void importFromDrive() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "application/json", "text/*", "application/octet-stream"});
        a.startActivityForResult(i, REQ_DRIVE_IMPORT);
    }

    // ---------- бэкап и восстановление файла БД ----------

    private void backupDb() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/octet-stream");
        i.putExtra(Intent.EXTRA_TITLE, "finance-" + stamp() + ".db");
        a.startActivityForResult(i, REQ_DB_BACKUP);
    }

    private void restoreDb() {
        new AlertDialog.Builder(a)
                .setTitle(R.string.db_restore)
                .setMessage(R.string.confirm_clear)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.ok, (d, w) -> {
                    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("*/*");
                    i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/octet-stream", "*/*"});
                    a.startActivityForResult(i, REQ_DB_RESTORE);
                })
                .show();
    }

    private void clearDb() {
        new AlertDialog.Builder(a)
                .setTitle(R.string.db_clear)
                .setMessage(R.string.confirm_clear)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (d, w) -> {
                    db.clear();
                    afterDataChange();
                    Toast.makeText(a, R.string.done, Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    public void handleActivityResult(int req, int res, Intent data) {
        if (res != Activity.RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        switch (req) {
            case REQ_DRIVE_EXPORT:
                run(a.getString(R.string.drive_export) + "…", () -> {
                    writeText(uri, Backup.toJson(db.all()));
                    return a.getString(R.string.done);
                });
                break;
            case REQ_DRIVE_IMPORT:
                run(a.getString(R.string.drive_import) + "…", () -> {
                    final List<Operation> list = Backup.fromJson(readText(uri));
                    a.runOnUiThread(() -> askImport(list));
                    return a.getString(R.string.done) + " (" + list.size() + ")";
                });
                break;
            case REQ_DB_BACKUP:
                run(a.getString(R.string.db_backup) + "…", () -> {
                    copyDbOut(uri);
                    return a.getString(R.string.done);
                });
                break;
            case REQ_DB_RESTORE:
                run(a.getString(R.string.db_restore) + "…", () -> {
                    copyDbIn(uri);
                    return a.getString(R.string.done);
                });
                break;
            default:
                break;
        }
    }

    private void writeText(Uri uri, String text) throws Exception {
        OutputStream out = a.getContentResolver().openOutputStream(uri);
        if (out == null) throw new Exception("Не удалось открыть файл для записи");
        try {
            out.write(text.getBytes("UTF-8"));
            out.flush();
        } finally {
            out.close();
        }
    }

    private String readText(Uri uri) throws Exception {
        InputStream in = a.getContentResolver().openInputStream(uri);
        if (in == null) throw new Exception("Не удалось открыть файл");
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return new String(out.toByteArray(), "UTF-8");
        } finally {
            in.close();
        }
    }

    private void copyDbOut(Uri uri) throws Exception {
        db.close();
        OutputStream out = a.getContentResolver().openOutputStream(uri);
        if (out == null) throw new Exception("Не удалось открыть файл для записи");
        try {
            copy(new FileInputStream(a.getDatabasePath(Db.FILE)), out);
        } finally {
            out.close();
            db.getWritableDatabase();
        }
    }

    private void copyDbIn(Uri uri) throws Exception {
        InputStream in = a.getContentResolver().openInputStream(uri);
        if (in == null) throw new Exception("Не удалось открыть файл");
        try {
            db.close();
            db.dropJournals();
            File target = a.getDatabasePath(Db.FILE);
            copy(in, new FileOutputStream(target));
        } finally {
            in.close();
            db.getWritableDatabase();
        }
    }

    private void copy(InputStream in, OutputStream out) throws Exception {
        try {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.flush();
        } finally {
            in.close();
            out.close();
        }
    }
}
