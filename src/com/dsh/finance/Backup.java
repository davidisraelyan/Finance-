package com.dsh.finance;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Экспорт и импорт операций в JSON (резервная копия для облака). */
public final class Backup {

    public static final int FORMAT = 1;

    private Backup() {}

    public static String toJson(List<Operation> ops) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("app", "finance");
        root.put("format", FORMAT);
        root.put("exported", System.currentTimeMillis());
        List<Object> list = new ArrayList<>();
        for (Operation o : ops) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("amount", o.amount);
            m.put("income", o.income ? 1 : 0);
            m.put("category", o.category);
            m.put("note", o.note == null ? "" : o.note);
            m.put("date", o.date);
            m.put("created", o.created);
            list.add(m);
        }
        root.put("ops", list);
        return Json.write(root);
    }

    @SuppressWarnings("unchecked")
    public static List<Operation> fromJson(String json) throws Exception {
        Object parsed = Json.parse(json);
        if (!(parsed instanceof Map)) throw new Exception("Неверный формат файла");
        Object raw = ((Map<String, Object>) parsed).get("ops");
        if (!(raw instanceof List)) throw new Exception("В файле нет списка операций");
        List<Operation> out = new ArrayList<>();
        for (Object item : (List<Object>) raw) {
            if (!(item instanceof Map)) continue;
            Map<String, Object> m = (Map<String, Object>) item;
            long amount = num(m.get("amount"));
            String category = str(m.get("category"));
            if (amount <= 0 || category.isEmpty()) continue;
            Operation o = new Operation();
            o.amount = amount;
            o.income = num(m.get("income")) == 1;
            o.category = category;
            o.note = str(m.get("note"));
            o.date = num(m.get("date"));
            o.created = num(m.get("created"));
            if (o.date <= 0) o.date = System.currentTimeMillis();
            if (o.created <= 0) o.created = o.date;
            out.add(o);
        }
        return out;
    }

    private static long num(Object v) {
        if (v instanceof Number) return ((Number) v).longValue();
        if (v instanceof String) {
            try {
                return Long.parseLong(((String) v).trim());
            } catch (NumberFormatException e) {
                return 0;
            }
        }
        return 0;
    }

    private static String str(Object v) {
        return v == null ? "" : String.valueOf(v);
    }
}
