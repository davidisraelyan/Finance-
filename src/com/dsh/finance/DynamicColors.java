package com.dsh.finance;

import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Build;

import java.util.HashMap;
import java.util.Map;

/**
 * Динамический цвет Material You (DynamicColors) без AndroidX.
 *
 * <p>На API 31+ значения ролей берутся из системных токенов обоев
 * ({@code android:color/system_accent1_600} и т.д.), а роли, которых система
 * не публикует (контейнеры, outline, state layer), считаются из них тонально —
 * палитра остаётся связной, а не набором разрозненных цветов.
 *
 * <p>До API 31 системных токенов нет — {@link #available()} возвращает false,
 * и приложение уходит на статичную светлую палитру пресета.
 */
public final class DynamicColors {

    /** Включено ли в системе то, из чего вообще можно собрать палитру. */
    static boolean available() {
        return Build.VERSION.SDK_INT >= 31 && primarySeed() != 0;
    }

    /** Метка актуальности: меняться — значит сбросить кэш {@link ThemeX.Palette}. */
    static long stamp() {
        return SEED_STAMP;
    }

    private static final int SYS_ACCENT1_600 = 0x010600a6;
    private static final int SYS_ACCENT2_600 = 0x010600a9;
    private static final int SYS_ACCENT3_600 = 0x010600ac;
    private static final int SYS_NEUTRAL2_600 = 0x010600b4;
    private static final int SYS_NEUTRAL2_100 = 0x010600b7;

    private static int seedCache = -1;
    private static long SEED_STAMP = 1L;
    private static final Map<String, Integer> CACHE = new HashMap<>();

    private DynamicColors() {}

    private static int sysColor(int resId, int fallback) {
        try {
            return Resources.getSystem().getColor(resId, null);
        } catch (Resources.NotFoundException e) {
            // ресурса нет в этой сборке Android — используем fallback
            return fallback;
        }
    }

    /** Опорный цвет: акцент 1 из системной палитры обоев. */
    private static int primarySeed() {
        if (seedCache == -1) {
            int c = sysColor(SYS_ACCENT1_600, 0);
            seedCache = c != 0 ? c : 0;
            if (seedCache != 0) SEED_STAMP++;
        }
        return seedCache;
    }

    static int role(int paletteId, String role) {
        Integer v = CACHE.get(role);
        if (v != null) return v;
        int out = compute(paletteId, role);
        CACHE.put(role, out);
        return out;
    }

    private static int base(int paletteId, String role) {
        boolean dark = paletteId == ThemeX.ID_DYNAMIC_DARK;
        int seed = primarySeed();
        switch (role) {
            case "primary":
                return dark ? lighten(seed, 0.42f) : seed;
            case "on_primary":
                return dark ? blend(seed, 0xFF000000, 0.86f) : 0xFFFFFFFF;
            case "primary_pressed":
                return dark ? lighten(seed, 0.30f) : darken(seed, 0.14f);
            case "primary_container":
                return blend(seed, dark ? 0xFF0B1020 : 0xFFFFFFFF, dark ? 0.62f : 0.90f);
            case "on_primary_container":
                return dark ? lighten(seed, 0.80f) : darken(seed, 0.55f);
            case "secondary":
                return desat(rotate(seed, 8f), dark ? 0.52f : 0.46f);
            case "on_secondary":
                return dark ? blend(seed, 0xFF000000, 0.88f) : 0xFFFFFFFF;
            case "secondary_container":
                return blend(secondaryOf(dark), dark ? 0xFF10141F : 0xFFFFFFFF, dark ? 0.72f : 0.88f);
            case "tertiary":
                return desat(rotate(seed, -18f), 0.58f);
            case "surface":
                return dark ? blend(sysColor(SYS_NEUTRAL2_600, 0xFF1A2027), 0xFF000000, 0.15f)
                            : blend(sysColor(SYS_NEUTRAL2_100, 0xFFFAFAFC), 0xFFFFFFFF, 0.30f);
            case "surface_container":
                return dark ? blend(sysColor(SYS_NEUTRAL2_600, 0xFF1A2027), 0xFF000000, 0.35f)
                            : blend(sysColor(SYS_NEUTRAL2_100, 0xFFFAFAFC), 0xFFF4F5F9, 0.12f);
            case "surface_container_high":
                return dark ? lighten(sysColor(SYS_NEUTRAL2_600, 0xFF1A2027), 0.08f)
                            : blend(sysColor(SYS_NEUTRAL2_100, 0xFFFAFAFC), 0xFF000000, 0.07f);
            case "on_surface":
                return dark ? 0xFFECF0F5 : 0xFF14161C;
            case "on_surface_variant":
                return dark ? 0xFF98A2B3 : 0xFF6C7382;
            case "outline":
                return dark ? lighten(sysColor(SYS_NEUTRAL2_600, 0xFF1A2027), 0.16f) : 0xFFE3E6EE;
            case "outline_variant":
                return dark ? lighten(sysColor(SYS_NEUTRAL2_600, 0xFF1A2027), 0.09f) : 0xFFD5DAE6;
            case "scrim":
                return dark ? 0xFF05060A : 0xFF14161C;
            case "state_layer":
                return dark ? lighten(seed, 0.42f) : seed;
            case "income":
                return dark ? 0xFF2ED07E : 0xFF17B26A;
            case "income_container":
                return dark ? blend(0xFF2ED07E, 0xFF000000, 0.72f) : 0xFFE4F7ED;
            case "expense":
                return dark ? 0xFFFF6B60 : 0xFFF04438;
            case "expense_container":
                return dark ? blend(0xFFFF6B60, 0xFF000000, 0.75f) : 0xFFFDE9E7;
            case "balance_start":
                return dark ? blend(seed, 0xFF0B1020, 0.35f) : blend(seed, 0xFFFFFFFF, 0.10f);
            case "balance_end":
                return dark ? blend(seed, 0xFF06080F, 0.70f) : darken(seed, 0.16f);
            case "chart_track":
                return dark ? lighten(sysColor(SYS_NEUTRAL2_600, 0xFF1A2027), 0.12f)
                            : blend(sysColor(SYS_NEUTRAL2_100, 0xFFFAFAFC), 0xFF000000, 0.05f);
            case "nav_bg":
                return dark ? blend(sysColor(SYS_NEUTRAL2_600, 0xFF1A2027), 0xFF000000, 0.45f)
                            : 0xFFFFFFFF;
            case "row_pressed":
                return dark ? lighten(seed, 0.12f) : blend(seed, 0xFFFFFFFF, 0.92f);
            default:
                return 0xFF808080;
        }
    }

    private static int secondaryOf(boolean dark) {
        return desat(rotate(primarySeed(), 8f), dark ? 0.52f : 0.46f);
    }

    private static int compute(int paletteId, String role) {
        int c = base(paletteId, role);
        return c == 0 ? 0xFF808080 : c;
    }

    // ---------------- тональные операции ----------------

    static int blend(int a, int b, float t) {
        if (t < 0f) t = 0f;
        if (t > 1f) t = 1f;
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        return 0xFF000000
                | (((int) (ar + (br - ar) * t)) << 16)
                | (((int) (ag + (bg - ag) * t)) << 8)
                | ((int) (ab + (bb - ab) * t));
    }

    static int lighten(int c, float t) { return blend(c, 0xFFFFFFFF, t); }
    static int darken(int c, float t) { return blend(c, 0xFF000000, t); }

    static int desat(int c, float t) {
        int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
        int gray = (int) (0.299f * r + 0.587f * g + 0.114f * b);
        return blend(c, 0xFF000000 | (gray << 16) | (gray << 8) | gray, t);
    }

    /** Сдвиг оттенка на {@code deg} градусов (для secondary/tertiary). */
    static int rotate(int c, float deg) {
        int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
        float[] hsv = new float[3];
        android.graphics.Color.RGBToHSV(r, g, b, hsv);
        hsv[0] = (hsv[0] + deg + 360f) % 360f;
        return 0xFF000000 | android.graphics.Color.HSVToColor(hsv);
    }
}
