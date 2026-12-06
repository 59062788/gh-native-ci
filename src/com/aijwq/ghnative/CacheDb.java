package com.aijwq.ghnative;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/** 离线缓存：接口原文 + 抓取时间，断网直接拿来渲染，页面自己标「数据截止」。 */
final class CacheDb extends SQLiteOpenHelper {

    CacheDb(Context c) {
        super(c, "gh_cache.db", null, 1);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS cache (k TEXT PRIMARY KEY, body TEXT, ts INTEGER)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS cache");
        onCreate(db);
    }

    void put(String key, String body) {
        try {
            ContentValues v = new ContentValues();
            v.put("k", key);
            v.put("body", body);
            v.put("ts", System.currentTimeMillis());
            getWritableDatabase().insertWithOnConflict("cache", null, v, SQLiteDatabase.CONFLICT_REPLACE);
        } catch (Exception ignored) {
            // 缓存写失败不影响主流程
        }
    }

    /** 返回 [body, ts]，没有则 null */
    String[] get(String key) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT body, ts FROM cache WHERE k = ?", new String[]{key})) {
            if (c.moveToFirst()) return new String[]{c.getString(0), String.valueOf(c.getLong(1))};
        } catch (Exception ignored) {
            // 读缓存失败按无缓存处理
        }
        return null;
    }

    void clear() {
        try {
            getWritableDatabase().delete("cache", null, null);
        } catch (Exception ignored) {
        }
    }
}