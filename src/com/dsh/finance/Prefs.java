package com.dsh.finance;

import android.content.Context;
import android.content.SharedPreferences;

/** Настройки приложения (SharedPreferences). */
public final class Prefs {

    private static final String FILE = "finance_settings";
    private static final String K_THEME = "theme";
    private static final String K_DYNAMIC = "dynamic_color";
    private static final String K_WD_URL = "wd_url";
    private static final String K_WD_LOGIN = "wd_login";
    private static final String K_WD_PASS = "wd_pass";
    private static final String K_WD_PATH = "wd_path";
    private static final String K_AUTOSYNC = "autosync";
    private static final String K_SYNC_AT = "sync_at";

    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static int theme(Context c) {
        return ThemeX.normalize(sp(c).getInt(K_THEME, ThemeX.SYSTEM));
    }

    public static void theme(Context c, int value) {
        sp(c).edit().putInt(K_THEME, ThemeX.normalize(value)).apply();
    }

    /**
     * Динамический цвет (обои Material You). По умолчанию включён: он влияет только
     * на светлый пресет, а на API 31+ ниже него приложение просто остаётся на
     * статичной палитре.
     */
    public static boolean dynamicColor(Context c) {
        return sp(c).getBoolean(K_DYNAMIC, true);
    }

    public static void dynamicColor(Context c, boolean v) {
        sp(c).edit().putBoolean(K_DYNAMIC, v).apply();
    }

    /** Доступен ли динамический цвет и включён ли он пользователем. */
    public static boolean dynamicColorReady(Context c) {
        return dynamicColor(c);
    }

    public static String webdavUrl(Context c) {
        return sp(c).getString(K_WD_URL, "");
    }

    public static String webdavLogin(Context c) {
        return sp(c).getString(K_WD_LOGIN, "");
    }

    public static String webdavPassword(Context c) {
        return sp(c).getString(K_WD_PASS, "");
    }

    public static String webdavPath(Context c) {
        return sp(c).getString(K_WD_PATH, "");
    }

    public static void webdav(Context c, String url, String login, String pass, String path) {
        sp(c).edit()
                .putString(K_WD_URL, url == null ? "" : url.trim())
                .putString(K_WD_LOGIN, login == null ? "" : login.trim())
                .putString(K_WD_PASS, pass == null ? "" : pass)
                .putString(K_WD_PATH, path == null ? "" : path.trim())
                .apply();
    }

    public static boolean autoSync(Context c) {
        return sp(c).getBoolean(K_AUTOSYNC, false);
    }

    public static void autoSync(Context c, boolean v) {
        sp(c).edit().putBoolean(K_AUTOSYNC, v).apply();
    }

    public static long lastSync(Context c) {
        return sp(c).getLong(K_SYNC_AT, 0);
    }

    public static void lastSync(Context c, long ms) {
        sp(c).edit().putLong(K_SYNC_AT, ms).apply();
    }

    public static WebDav.Cfg webdavCfg(Context c) {
        return new WebDav.Cfg(webdavUrl(c), webdavLogin(c), webdavPassword(c), webdavPath(c));
    }
}
