package com.dsh.finance;

import android.content.Context;
import android.content.SharedPreferences;

/** Настройки приложения (SharedPreferences). */
public final class Prefs {

    private static final String FILE = "finance_settings";
    private static final String K_THEME = "theme";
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
        return sp(c).getInt(K_THEME, ThemeX.SYSTEM);
    }

    public static void theme(Context c, int value) {
        sp(c).edit().putInt(K_THEME, value).apply();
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
