package com.dsh.finance;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Минимальный JSON (запись и разбор) — без сторонних библиотек. */
public final class Json {

    private Json() {}

    // ---------- запись ----------

    public static String write(Object value) {
        StringBuilder sb = new StringBuilder();
        write(sb, value);
        return sb.toString();
    }

    private static void write(StringBuilder sb, Object v) {
        if (v == null) {
            sb.append("null");
        } else if (v instanceof String) {
            quote(sb, (String) v);
        } else if (v instanceof Boolean) {
            sb.append(v.toString());
        } else if (v instanceof Integer || v instanceof Long || v instanceof Short) {
            sb.append(v.toString());
        } else if (v instanceof Double || v instanceof Float) {
            double d = ((Number) v).doubleValue();
            if (!Double.isInfinite(d) && !Double.isNaN(d) && d == Math.rint(d)) {
                sb.append(Long.toString((long) d));
            } else {
                sb.append(Double.toString(d));
            }
        } else if (v instanceof Map) {
            sb.append('{');
            boolean first = true;
            for (Object raw : ((Map<?, ?>) v).entrySet()) {
                Map.Entry<?, ?> e = (Map.Entry<?, ?>) raw;
                if (!first) sb.append(',');
                first = false;
                quote(sb, String.valueOf(e.getKey()));
                sb.append(':');
                write(sb, e.getValue());
            }
            sb.append('}');
        } else if (v instanceof List) {
            sb.append('[');
            boolean first = true;
            for (Object o : (List<?>) v) {
                if (!first) sb.append(',');
                first = false;
                write(sb, o);
            }
            sb.append(']');
        } else {
            quote(sb, v.toString());
        }
    }

    private static void quote(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        sb.append('"');
    }

    // ---------- разбор ----------

    public static Object parse(String s) throws Exception {
        Reader r = new Reader(s);
        r.skip();
        if (r.end()) throw new Exception("Пустой JSON");
        return r.value();
    }

    private static final class Reader {
        private final String s;
        private int i;

        Reader(String s) {
            this.s = s == null ? "" : s;
        }

        boolean end() {
            return i >= s.length();
        }

        void skip() {
            while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
        }

        Object value() throws Exception {
            skip();
            if (end()) throw new Exception("Неожиданный конец JSON");
            char c = s.charAt(i);
            if (c == '{') return object();
            if (c == '[') return array();
            if (c == '"') return string();
            if (c == 't') { expect("true"); return Boolean.TRUE; }
            if (c == 'f') { expect("false"); return Boolean.FALSE; }
            if (c == 'n') { expect("null"); return null; }
            return number();
        }

        void expect(String word) throws Exception {
            if (!s.startsWith(word, i)) throw new Exception("Ожидалось " + word);
            i += word.length();
        }

        Map<String, Object> object() throws Exception {
            Map<String, Object> m = new LinkedHashMap<>();
            i++;
            skip();
            if (!end() && s.charAt(i) == '}') { i++; return m; }
            while (true) {
                skip();
                String key = string();
                skip();
                if (end() || s.charAt(i) != ':') throw new Exception("Ожидалось :");
                i++;
                m.put(key, value());
                skip();
                if (end()) throw new Exception("Объект не закрыт");
                char ch = s.charAt(i);
                if (ch == ',') { i++; continue; }
                if (ch == '}') { i++; return m; }
                throw new Exception("Ожидалось , или }");
            }
        }

        List<Object> array() throws Exception {
            List<Object> l = new ArrayList<>();
            i++;
            skip();
            if (!end() && s.charAt(i) == ']') { i++; return l; }
            while (true) {
                l.add(value());
                skip();
                if (end()) throw new Exception("Массив не закрыт");
                char ch = s.charAt(i);
                if (ch == ',') { i++; continue; }
                if (ch == ']') { i++; return l; }
                throw new Exception("Ожидалось , или ]");
            }
        }

        String string() throws Exception {
            if (end() || s.charAt(i) != '"') throw new Exception("Ожидалась строка");
            i++;
            StringBuilder sb = new StringBuilder();
            while (true) {
                if (end()) throw new Exception("Строка не закрыта");
                char c = s.charAt(i++);
                if (c == '"') return sb.toString();
                if (c == '\\') {
                    if (end()) throw new Exception("Обрыв экранирования");
                    char e = s.charAt(i++);
                    switch (e) {
                        case '"': sb.append('"'); break;
                        case '\\': sb.append('\\'); break;
                        case '/': sb.append('/'); break;
                        case 'n': sb.append('\n'); break;
                        case 'r': sb.append('\r'); break;
                        case 't': sb.append('\t'); break;
                        case 'b': sb.append('\b'); break;
                        case 'f': sb.append('\f'); break;
                        case 'u':
                            if (i + 4 > s.length()) throw new Exception("Битый \\u");
                            sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                            i += 4;
                            break;
                        default: sb.append(e);
                    }
                } else {
                    sb.append(c);
                }
            }
        }

        Object number() throws Exception {
            int start = i;
            if (!end() && (s.charAt(i) == '-' || s.charAt(i) == '+')) i++;
            while (!end()) {
                char c = s.charAt(i);
                if ((c >= '0' && c <= '9') || c == '.' || c == 'e' || c == 'E' || c == '-' || c == '+') {
                    i++;
                } else {
                    break;
                }
            }
            String num = s.substring(start, i);
            if (num.isEmpty()) throw new Exception("Не число: " + num);
            if (num.indexOf('.') < 0 && num.indexOf('e') < 0 && num.indexOf('E') < 0) {
                return Long.parseLong(num);
            }
            return Double.parseDouble(num);
        }
    }
}
