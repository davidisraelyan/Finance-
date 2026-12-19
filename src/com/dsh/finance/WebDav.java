package com.dsh.finance;

import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Простой клиент WebDAV (Basic-auth): PROPFIND, MKCOL, PUT, GET. */
public final class WebDav {

    public static final String FILE_NAME = "finance-backup.json";

    public static final class Cfg {
        public final String url;
        public final String login;
        public final String password;
        public final String path;

        public Cfg(String url, String login, String password, String path) {
            this.url = url == null ? "" : url.trim();
            this.login = login == null ? "" : login.trim();
            this.password = password == null ? "" : password;
            this.path = path == null ? "" : path.trim();
        }

        public boolean ready() {
            return url.length() > 0;
        }
    }

    private WebDav() {}

    public static String base(Cfg c) {
        String u = c.url;
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        return u;
    }

    public static String folder(Cfg c) {
        String p = c.path.replace('\\', '/');
        while (p.startsWith("/")) p = p.substring(1);
        while (p.endsWith("/")) p = p.substring(0, p.length() - 1);
        String b = base(c);
        return p.isEmpty() ? b : b + "/" + p;
    }

    public static String fileUrl(Cfg c) {
        return folder(c) + "/" + FILE_NAME;
    }

    private static final class Response {
        int code;
        String message = "";
        byte[] body;
    }

    private static Response exec(String method, String url, Cfg c, byte[] body, String contentType)
            throws IOException {
        String target = url;
        IOException last = null;
        for (int hop = 0; hop < 4; hop++) {
            HttpURLConnection conn;
            try {
                conn = (HttpURLConnection) new URL(target).openConnection();
            } catch (IOException e) {
                throw new IOException("Не удалось открыть адрес: " + e.getMessage());
            }
            conn.setRequestMethod(method);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setInstanceFollowRedirects(false);
            conn.setRequestProperty("User-Agent", "Finance/1.0 (Android)");
            if (!c.login.isEmpty() || !c.password.isEmpty()) {
                byte[] pair = (c.login + ":" + c.password).getBytes("UTF-8");
                conn.setRequestProperty("Authorization",
                        "Basic " + Base64.encodeToString(pair, Base64.NO_WRAP));
            }
            conn.setRequestProperty("Depth", "0");
            try {
                if (body != null) {
                    conn.setDoOutput(true);
                    if (contentType != null) conn.setRequestProperty("Content-Type", contentType);
                    conn.setFixedLengthStreamingMode(body.length);
                    OutputStream os = conn.getOutputStream();
                    os.write(body);
                    os.flush();
                    os.close();
                }
                int code = conn.getResponseCode();
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    String loc = conn.getHeaderField("Location");
                    conn.disconnect();
                    if (loc == null) throw new IOException("HTTP " + code + ": нет адреса перенаправления");
                    target = new URL(new URL(target), loc).toString();
                    continue;
                }
                Response r = new Response();
                r.code = code;
                try {
                    String msg = conn.getResponseMessage();
                    if (msg != null) r.message = msg;
                } catch (IOException ignored) {
                    // сообщение может отсутствовать
                }
                InputStream in = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
                if (in != null) r.body = readAll(in);
                conn.disconnect();
                return r;
            } catch (IOException e) {
                last = e;
                conn.disconnect();
                throw e;
            }
        }
        throw last != null ? last : new IOException("Слишком много перенаправлений");
    }

    private static byte[] readAll(InputStream in) throws IOException {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        } finally {
            try {
                in.close();
            } catch (IOException ignored) {
                // закрываем молча
            }
        }
    }

    private static void failIfAuth(int code) throws IOException {
        if (code == 401) throw new IOException("Ошибка доступа: проверьте логин и пароль (401)");
        if (code == 403) throw new IOException("Сервер отказал в доступе (403)");
    }

    /** Проверка подключения: PROPFIND по папке. */
    public static void test(Cfg c) throws IOException {
        if (!c.ready()) throw new IOException("Адрес сервера не задан");
        Response r = exec("PROPFIND", folder(c), c, null, null);
        failIfAuth(r.code);
        if (r.code == 404) throw new IOException("Папка не найдена на сервере (404)");
        if (r.code == 405) return;
        if (r.code >= 400) throw new IOException("HTTP " + r.code + " " + r.message);
    }

    /** Создать папку, если её нет (405/301/409 означают, что уже есть). */
    public static void ensureFolder(Cfg c) throws IOException {
        Response r = exec("MKCOL", folder(c), c, null, null);
        if (r.code == 201 || r.code == 200 || r.code == 405 || r.code == 301 || r.code == 409) return;
        failIfAuth(r.code);
        if (r.code >= 400) throw new IOException("Не удалось создать папку: HTTP " + r.code);
    }

    public static void put(Cfg c, byte[] data) throws IOException {
        ensureFolder(c);
        Response r = exec("PUT", fileUrl(c), c, data, "application/json; charset=utf-8");
        if (r.code >= 200 && r.code < 300) return;
        failIfAuth(r.code);
        throw new IOException("HTTP " + r.code + " " + r.message);
    }

    public static byte[] get(Cfg c) throws IOException {
        Response r = exec("GET", fileUrl(c), c, null, null);
        if (r.code == 404) throw new IOException("В облаке ещё нет резервной копии");
        failIfAuth(r.code);
        if (r.code >= 400) throw new IOException("HTTP " + r.code + " " + r.message);
        return r.body == null ? new byte[0] : r.body;
    }

    public static String describe(Cfg c) {
        return fileUrl(c);
    }
}
