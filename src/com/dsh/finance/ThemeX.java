package com.dsh.finance;

import android.content.Context;
import android.content.res.Configuration;

/** Тема: системная / светлая / тёмная. */
public final class ThemeX {

    public static final int SYSTEM = 0;
    public static final int LIGHT = 1;
    public static final int DARK = 2;

    private ThemeX() {}

    /** Подменяет конфигурацию, чтобы -night ресурсы включались по выбору пользователя. */
    public static Context wrap(Context base) {
        int mode = Prefs.theme(base);
        if (mode != LIGHT && mode != DARK) return base;
        Configuration cfg = new Configuration(base.getResources().getConfiguration());
        int night = (mode == DARK)
                ? Configuration.UI_MODE_NIGHT_YES
                : Configuration.UI_MODE_NIGHT_NO;
        cfg.uiMode = (cfg.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | night;
        return base.createConfigurationContext(cfg);
    }

    public static boolean isDark(Context c) {
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    public static void apply(android.app.Activity a) {
        a.setTheme(isDark(a) ? R.style.Theme_Finance_Dark : R.style.Theme_Finance);
    }
}
