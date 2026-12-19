package com.dsh.finance;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.util.TypedValue;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.HashMap;
import java.util.Map;

/**
 * Темы-пресеты и доступ к цветовым ролям M3.
 *
 * <p>Пресеты: системная (следует за системой), светлая Material You и два тёмных
 * (Indigo &amp; Navy, Emerald &amp; Slate). Каждый пресет — отдельный style, который
 * переопределяет роли {@code m3_*}/{@code fin_*}, поэтому вся разметка обходится
 * без дублей: она ссылается на {@code ?attr/...}.
 *
 * <p>Динамический цвет (обои Material You) доступен только на API 31+; ниже
 * него пресет «Light Material You» отдаёт статичную светлую палитру.
 *
 * <p>Разметка цвет берёт из темы, а Canvas — нет, поэтому {@link Palette} умеет
 * доставать цвет по имени роли: из {@code @color/presets_*} для статичных
 * пресетов и из {@link DynamicColors} для динамических.
 */
public final class ThemeX {

    /** Следует системной теме; ночью — тёмная палитра. */
    public static final int SYSTEM = 0;
    /** Светлая Material You; на API 31+ берёт цвета обоев. */
    public static final int LIGHT_MY = 1;
    /** Тёмный пресет Indigo & Navy. */
    public static final int DARK_INDIGO = 2;
    /** Тёмный пресет Emerald & Slate. */
    public static final int DARK_EMERALD = 3;

    /** Совместимость со значениями Prefs из версии 1.1. */
    public static final int LIGHT = LIGHT_MY;
    public static final int DARK = DARK_INDIGO;

    /** Стабильные id палитр — ключи кэша {@link Palette}. */
    static final int ID_LIGHT = 1;
    static final int ID_DARK_INDIGO = 2;
    static final int ID_DARK_EMERALD = 3;
    static final int ID_DYNAMIC_LIGHT = 4;
    static final int ID_DYNAMIC_DARK = 5;

    /** Имена ролей, доступные и разметке, и Canvas. */
    static final String[] ROLES = {
            "primary", "on_primary", "primary_pressed", "primary_container", "on_primary_container",
            "secondary", "on_secondary", "secondary_container", "tertiary",
            "surface", "surface_container", "surface_container_high",
            "on_surface", "on_surface_variant", "outline", "outline_variant",
            "scrim", "state_layer",
            "income", "income_container", "expense", "expense_container",
            "balance_start", "balance_end", "chart_track", "nav_bg", "row_pressed"
    };

    private ThemeX() {}

    /** Приводит значение Prefs к известному пресету (защита от мусора и старых версий). */
    public static int normalize(int raw) {
        switch (raw) {
            case SYSTEM:
            case LIGHT_MY:
            case DARK_INDIGO:
            case DARK_EMERALD:
                return raw;
            default:
                return SYSTEM;
        }
    }

    static boolean isSystemDark(Context c) {
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    /**
     * Подменяет конфигурацию, чтобы {@code -night} ресурсы включались по выбору
     * пользователя, а не по системной теме. Вызывать в {@code attachBaseContext}.
     * Системный пресет возвращает базу как есть — он следует за системой.
     */
    public static Context wrap(Context base) {
        int mode = normalize(Prefs.theme(base));
        if (mode == SYSTEM) return base;
        Configuration cfg = new Configuration(base.getResources().getConfiguration());
        int night = (mode == DARK_INDIGO || mode == DARK_EMERALD)
                ? Configuration.UI_MODE_NIGHT_YES
                : Configuration.UI_MODE_NIGHT_NO;
        cfg.uiMode = (cfg.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | night;
        return base.createConfigurationContext(cfg);
    }

    /** Id палитры, которую сейчас использует приложение. */
    static int paletteId(Context c) {
        return paletteId(normalize(Prefs.theme(c)), isSystemDark(c), Prefs.dynamicColorReady(c));
    }

    static int paletteId(int mode, boolean night, boolean dynamicReady) {
        boolean dyn = dynamicReady && DynamicColors.available();
        switch (mode) {
            case LIGHT_MY:
                return dyn ? ID_DYNAMIC_LIGHT : ID_LIGHT;
            case DARK_EMERALD:
                return ID_DARK_EMERALD;
            case DARK_INDIGO:
                return ID_DARK_INDIGO;
            case SYSTEM:
            default:
                return night ? ID_DARK_INDIGO : ID_LIGHT;
        }
    }

    /** Ресурс темы для текущего пресета — вызывать до {@code super.onCreate()}. */
    public static int themeRes(Context c) {
        switch (paletteId(c)) {
            case ID_DARK_EMERALD:
                return R.style.Theme_Finance_Emerald;
            case ID_DARK_INDIGO:
                return R.style.Theme_Finance_Indigo;
            default:
                return R.style.Theme_Finance;
        }
    }

    /**
     * Применяет тему к Activity. Вызывать до {@code super.onCreate()}.
     * У динамического пресета статичный style не знает цветов обоев, поэтому
     * системные бары красятся вручную из вычисленной палитры.
     */
    public static void apply(Activity a) {
        int paletteId = paletteId(a);
        a.setTheme(themeRes(a));
        if (paletteId == ID_DYNAMIC_LIGHT || paletteId == ID_DYNAMIC_DARK) {
            a.getWindow().setStatusBarColor(Palette.color(a, paletteId, "surface_container"));
            a.getWindow().setNavigationBarColor(Palette.color(a, paletteId, "nav_bg"));
        }
    }

    /** Цвет роли M3 в текущей теме; при отсутствии атрибута — {@code fallbackColor}. */
    public static int color(Context c, int attr, int fallbackColor) {
        TypedValue tv = new TypedValue();
        if (c.getTheme().resolveAttribute(attr, tv, true)) {
            if (tv.type >= TypedValue.TYPE_FIRST_COLOR_INT && tv.type <= TypedValue.TYPE_LAST_COLOR_INT) {
                return tv.data;
            }
            try {
                return c.getResources().getColor(tv.resourceId, c.getTheme());
            } catch (Resources.NotFoundException e) {
                return fallbackColor;
            }
        }
        return fallbackColor;
    }

    /** Атрибут роли по имени: {@code balance_start} → {@code R.attr.fin_balance_start}. */
    static int attrOf(String role) {
        String name = role.startsWith("balance_") || role.startsWith("chart_")
                ? "fin_" + role
                : role.startsWith("income") || role.startsWith("expense")
                        || role.equals("nav_bg") || role.equals("row_pressed")
                        ? "fin_" + role
                        : "m3_" + role;
        Integer cached = ATTR_CACHE.get(name);
        if (cached != null) return cached;
        int id;
        try {
            id = R.attr.class.getField(name).getInt(null);
        } catch (Exception e) {
            id = 0;
        }
        ATTR_CACHE.put(name, id);
        return id;
    }

    private static final Map<String, Integer> ATTR_CACHE = new HashMap<>();

    /** Цвет роли в текущей теме приложения — для Canvas и программной отрисовки. */
    public static int role(Context c, String role) {
        return Palette.color(c, paletteId(c), role);
    }

    /** Цвет текста по роли. */
    public static void tint(TextView v, int attr, int fallback) {
        v.setTextColor(color(v.getContext(), attr, fallback));
    }

    /** Красит иконку (SRC_IN) — замена прямому getColor(R.color.*). */
    public static void tintIcon(ImageView v, int attr, int fallback) {
        v.setColorFilter(color(v.getContext(), attr, fallback),
                android.graphics.PorterDuff.Mode.SRC_IN);
    }

    /**
     * Палитра ролей. Для статичных пресетов читает {@code @color/presets_*},
     * для динамических — считает из системных токенов обоев и кэширует.
     */
    public static final class Palette {

        private static final Map<String, Integer> CACHE = new HashMap<>();
        private static int cachedPalette = 0;
        private static long cachedStamp = 0;

        private Palette() {}

        /** Имена цветов статичных пресетов: {@code indigo_primary}, {@code emerald_income} и т.д. */
        private static String colorName(int paletteId, String role) {
            switch (paletteId) {
                case ID_DARK_INDIGO:
                    return "indigo_" + role;
                case ID_DARK_EMERALD:
                    return "emerald_" + role;
                default:
                    return "light_" + role;
            }
        }

        static int color(Context c, int paletteId, String role) {
            long stamp = DynamicColors.stamp();
            if (cachedPalette != paletteId || cachedStamp != stamp) {
                CACHE.clear();
                cachedPalette = paletteId;
                cachedStamp = stamp;
            }
            Integer hit = CACHE.get(role);
            if (hit != null) return hit;

            int value;
            if (paletteId == ID_DYNAMIC_LIGHT || paletteId == ID_DYNAMIC_DARK) {
                value = DynamicColors.role(paletteId, role);
            } else {
                int id = c.getResources().getIdentifier(colorName(paletteId, role),
                        "color", c.getPackageName());
                value = id != 0 ? c.getResources().getColor(id) : 0xFF808080;
            }
            CACHE.put(role, value);
            return value;
        }

        /** Роль в текущей теме приложения. */
        public static int of(Context c, String role) {
            return color(c, paletteId(c), role);
        }
    }
}
