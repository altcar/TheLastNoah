package com.lastnoah.theapp;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/** SQLite-paginated channel storage.
 *  Only 30 channels in memory at a time. */
public class ChannelDB extends SQLiteOpenHelper {
    private static final String DB = "noah_iptv.db";
    private static final int VER = 1;
    private static final String TBL = "channels";
    private static final int PAGE_SIZE = 30;

    public ChannelDB(Context ctx) { super(ctx, DB, null, VER); }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TBL
                + "(id INTEGER PRIMARY KEY, name TEXT, url TEXT, logo TEXT, grp TEXT)");
        db.execSQL("CREATE INDEX idx_grp ON " + TBL + "(grp)");
    }
    @Override public void onUpgrade(SQLiteDatabase db, int a, int b) {
        db.execSQL("DROP TABLE IF EXISTS " + TBL);
        onCreate(db);
    }

    public void clearAll() { getWritableDatabase().delete(TBL, null, null); }

    public void insertBatch(List<Channel> chs) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        for (Channel ch : chs) {
            ContentValues cv = new ContentValues();
            cv.put("name", ch.name);
            cv.put("url", ch.url);
            cv.put("logo", ch.logo);
            cv.put("grp", ch.group);
            db.insert(TBL, null, cv);
        }
        db.setTransactionSuccessful();
        db.endTransaction();
    }

    public List<Channel> getPage(String filter, int page) {
        List<Channel> out = new ArrayList<Channel>(PAGE_SIZE);
        String where = filter.isEmpty() ? null : "name LIKE ?";
        String[] args = filter.isEmpty() ? null : new String[]{"%" + filter + "%"};
        int offset = page * PAGE_SIZE;

        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.query(TBL, null, where, args, null, null,
                "grp ASC, name ASC", offset + "," + PAGE_SIZE);
        while (c.moveToNext()) {
            Channel ch = new Channel();
            ch.id = c.getLong(0);
            ch.name = c.getString(1);
            ch.url = c.getString(2);
            ch.logo = c.getString(3);
            ch.group = c.getString(4);
            out.add(ch);
        }
        c.close();
        return out;
    }

    public int count(String filter) {
        String where = filter.isEmpty() ? null : "name LIKE ?";
        String[] args = filter.isEmpty() ? null : new String[]{"%" + filter + "%"};
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT COUNT(*) FROM " + TBL + (where == null ? "" : " WHERE " + where),
                args);
        int n = 0;
        if (c.moveToFirst()) n = c.getInt(0);
        c.close();
        return n;
    }

    public int totalPages(String filter) {
        return (int) Math.ceil((double) count(filter) / PAGE_SIZE);
    }

    public List<String> getGroups() {
        List<String> g = new ArrayList<String>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT DISTINCT grp FROM " + TBL + " ORDER BY grp ASC", null);
        while (c.moveToNext()) {
            String s = c.getString(0);
            if (s != null && !s.isEmpty()) g.add(s);
        }
        c.close();
        return g;
    }

    public static class Channel {
        public long id;
        public String name = "";
        public String url = "";
        public String logo = "";
        public String group = "";
    }
}