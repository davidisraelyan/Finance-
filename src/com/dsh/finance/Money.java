package com.dsh.finance;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Форматирование денег и дат. Суммы хранятся в копейках (long). */
public final class Money {

    private static final Locale RU = new Locale("ru", "RU");
    private static final DecimalFormatSymbols SYM = DecimalFormatSymbols.getInstance(RU);
    private static final DecimalFormat NO_DEC = new DecimalFormat("#,##0", SYM);
    private static final DecimalFormat WITH_DEC = new DecimalFormat("#,##0.00", SYM);

    private static final SimpleDateFormat DAY_FULL =
            new SimpleDateFormat("d MMMM yyyy", RU);
    private static final SimpleDateFormat DAY_SHORT =
            new SimpleDateFormat("d MMM", RU);
    private static final SimpleDateFormat MONTH =
            new SimpleDateFormat("LLLL yyyy", RU);

    private Money() {}

    /** 123456 -> "1 234,56" */
    public static String plain(long cents) {
        boolean whole = cents % 100 == 0;
        return (whole ? NO_DEC : WITH_DEC).format(cents / 100.0);
    }

    /** 123456 -> "1 234,56 ₽" */
    public static String rub(long cents) {
        return plain(cents) + " \u20BD";
    }

    /** 123456 -> "+1 234,56 ₽" / "−1 234,56 ₽" */
    public static String signed(long cents, boolean income) {
        return (income ? "+" : "\u2212") + rub(Math.abs(cents));
    }

    public static String dayFull(long ms) {
        return DAY_FULL.format(new Date(ms));
    }

    public static String dayShort(long ms) {
        return DAY_SHORT.format(new Date(ms));
    }

    public static String month(long ms) {
        String s = MONTH.format(new Date(ms));
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** "Сегодня" / "Вчера" / "12 дек" */
    public static String dayLabel(long ms) {
        Calendar today = Calendar.getInstance();
        Calendar that = Calendar.getInstance();
        that.setTimeInMillis(ms);
        if (sameDay(today, that)) return "Сегодня";
        today.add(Calendar.DAY_OF_YEAR, -1);
        if (sameDay(today, that)) return "Вчера";
        return dayShort(ms);
    }

    private static boolean sameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    /** Парсит "1 234,56" / "1234.5" в копейки. Возвращает 0 при ошибке. */
    public static long parseCents(String raw) {
        if (raw == null) return 0;
        String s = raw.trim().replace("\u00A0", "").replace(" ", "").replace(',', '.');
        if (s.isEmpty()) return 0;
        int dot = s.indexOf('.');
        String intPart = dot < 0 ? s : s.substring(0, dot);
        String frac = dot < 0 ? "" : s.substring(dot + 1);
        if (frac.length() > 2) frac = frac.substring(0, 2);
        while (frac.length() < 2) frac += "0";
        if (intPart.isEmpty()) intPart = "0";
        if (intPart.length() > 12) return 0;
        try {
            return Long.parseLong(intPart) * 100L + Long.parseLong(frac);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
