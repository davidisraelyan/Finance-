package com.dsh.finance;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Локальное хранилище операций на SQLite. */
public class Db extends SQLiteOpenHelper {

    public static final String FILE = "finance.db";
    public static final int VERSION = 1;

    private final Context appCtx;

    public Db(Context ctx) {
        super(ctx.getApplicationContext(), FILE, null, VERSION);
        appCtx = ctx.getApplicationContext();
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE ops ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "amount INTEGER NOT NULL,"
                + "income INTEGER NOT NULL,"
                + "category TEXT NOT NULL,"
                + "note TEXT,"
                + "date INTEGER NOT NULL,"
                + "created INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX idx_ops_date ON ops(date)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldV, int newV) {
        // v1 — первая версия схемы
    }

    public long insert(Operation op) {
        return getWritableDatabase().insert("ops", null, values(op));
    }

    private ContentValues values(Operation op) {
        ContentValues v = new ContentValues();
        v.put("amount", op.amount);
        v.put("income", op.income ? 1 : 0);
        v.put("category", op.category);
        v.put("note", op.note == null ? "" : op.note);
        v.put("date", op.date);
        v.put("created", op.created > 0 ? op.created : System.currentTimeMillis());
        return v;
    }

    public void insertAll(List<Operation> ops) {
        SQLiteDatabase d = getWritableDatabase();
        d.beginTransaction();
        try {
            for (Operation op : ops) d.insert("ops", null, values(op));
            d.setTransactionSuccessful();
        } finally {
            d.endTransaction();
        }
    }

    public void replaceAll(List<Operation> ops) {
        SQLiteDatabase d = getWritableDatabase();
        d.beginTransaction();
        try {
            d.delete("ops", null, null);
            for (Operation op : ops) d.insert("ops", null, values(op));
            d.setTransactionSuccessful();
        } finally {
            d.endTransaction();
        }
    }

    public void delete(long id) {
        getWritableDatabase().delete("ops", "id = ?", new String[]{String.valueOf(id)});
    }

    public void clear() {
        getWritableDatabase().delete("ops", null, null);
    }

    public int count() {
        Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM ops", null);
        try {
            return c.moveToFirst() ? c.getInt(0) : 0;
        } finally {
            c.close();
        }
    }

    public List<Operation> all() {
        List<Operation> out = new ArrayList<>();
        Cursor c = getReadableDatabase().query(
                "ops", null, null, null, null, null, "date DESC, id DESC");
        try {
            while (c.moveToNext()) {
                Operation o = new Operation();
                o.id = c.getLong(c.getColumnIndexOrThrow("id"));
                o.amount = c.getLong(c.getColumnIndexOrThrow("amount"));
                o.income = c.getInt(c.getColumnIndexOrThrow("income")) == 1;
                o.category = c.getString(c.getColumnIndexOrThrow("category"));
                o.note = c.getString(c.getColumnIndexOrThrow("note"));
                o.date = c.getLong(c.getColumnIndexOrThrow("date"));
                o.created = c.getLong(c.getColumnIndexOrThrow("created"));
                out.add(o);
            }
        } finally {
            c.close();
        }
        return out;
    }

    /** Путь к файлу базы на устройстве. */
    public String path() {
        return appCtx.getDatabasePath(FILE).getAbsolutePath();
    }

    /** Размер базы вместе с журналами WAL. */
    public long sizeBytes() {
        File f = appCtx.getDatabasePath(FILE);
        long size = f.length();
        File wal = new File(f.getAbsolutePath() + "-wal");
        File shm = new File(f.getAbsolutePath() + "-shm");
        if (wal.exists()) size += wal.length();
        if (shm.exists()) size += shm.length();
        return size;
    }

    /** Удаляет журналы WAL/SHM — нужно после подмены файла базы. */
    public void dropJournals() {
        File f = appCtx.getDatabasePath(FILE);
        new File(f.getAbsolutePath() + "-wal").delete();
        new File(f.getAbsolutePath() + "-shm").delete();
    }
}
