package com.dsh.finance;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Справочник категорий с цветами и иконками. */
public final class Categories {

    public static final class Cat {
        public final String name;
        public final String emoji;
        public final int color;
        public final boolean income;

        Cat(String name, String emoji, int color, boolean income) {
            this.name = name;
            this.emoji = emoji;
            this.color = color;
            this.income = income;
        }
    }

    public static final List<Cat> EXPENSE;
    public static final List<Cat> INCOME;

    static {
        List<Cat> e = new ArrayList<>();
        e.add(new Cat("Продукты", "\uD83D\uDED2", 0xFFFF8A3D, false));
        e.add(new Cat("Кафе", "\uD83C\uDF54", 0xFFFF5C7A, false));
        e.add(new Cat("Транспорт", "\uD83D\uDE8C", 0xFF2E9BFF, false));
        e.add(new Cat("Жильё", "\uD83C\uDFE0", 0xFF7C5CFF, false));
        e.add(new Cat("Здоровье", "\uD83D\uDC8A", 0xFF14B8A6, false));
        e.add(new Cat("Одежда", "\uD83D\uDC55", 0xFFE05C8A, false));
        e.add(new Cat("Развлечения", "\uD83C\uDFAC", 0xFFF2B705, false));
        e.add(new Cat("Связь", "\uD83D\uDCF1", 0xFF5C7CFA, false));
        e.add(new Cat("Образование", "\uD83D\uDCDA", 0xFF8E6BD6, false));
        e.add(new Cat("Подарки", "\uD83C\uDF81", 0xFF21A366, false));
        e.add(new Cat("Другое", "\uD83D\uDCE6", 0xFF9AA3B2, false));
        EXPENSE = Collections.unmodifiableList(e);

        List<Cat> i = new ArrayList<>();
        i.add(new Cat("Зарплата", "\uD83D\uDCBC", 0xFF17B26A, true));
        i.add(new Cat("Фриланс", "\uD83D\uDCBB", 0xFF2E9BFF, true));
        i.add(new Cat("Инвестиции", "\uD83D\uDCC8", 0xFF7C5CFF, true));
        i.add(new Cat("Кэшбэк", "\uD83D\uDCB0", 0xFFF2B705, true));
        i.add(new Cat("Подарки", "\uD83C\uDF81", 0xFFE05C8A, true));
        i.add(new Cat("Другое", "\u2795", 0xFF9AA3B2, true));
        INCOME = Collections.unmodifiableList(i);
    }

    private Categories() {}

    public static List<Cat> forType(boolean income) {
        return income ? INCOME : EXPENSE;
    }

    public static Cat find(String name, boolean income) {
        for (Cat c : forType(income)) {
            if (c.name.equals(name)) return c;
        }
        for (Cat c : forType(!income)) {
            if (c.name.equals(name)) return c;
        }
        return forType(income).get(forType(income).size() - 1);
    }

    public static Cat find(String name) {
        for (Cat c : EXPENSE) if (c.name.equals(name)) return c;
        for (Cat c : INCOME) if (c.name.equals(name)) return c;
        return EXPENSE.get(EXPENSE.size() - 1);
    }
}
