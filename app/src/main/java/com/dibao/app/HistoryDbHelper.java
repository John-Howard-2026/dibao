// 文件：app/src/main/java/com/dibao/application/HistoryDbHelper.java
package com.dibao.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class HistoryDbHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "dibao_history.db";
    private static final int DB_VERSION = 1;
    private static final String TABLE_NAME = "history";

    public HistoryDbHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_NAME + " (" +
                   "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                   "url TEXT, " +
                   "title TEXT, " +
                   "time INTEGER)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_NAME);
        onCreate(db);
    }

    // 添加一条历史记录（同 URL 只保留最新一条）
    public void addHistory(String url, String title) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete(TABLE_NAME, "url = ?", new String[] { url });
        ContentValues values = new ContentValues();
        values.put("url", url);
        values.put("title", title);
        values.put("time", System.currentTimeMillis());
        db.insert(TABLE_NAME, null, values);
        db.close();
    }

    // 获取所有历史记录
    public Cursor getAllHistory() {
        SQLiteDatabase db = getReadableDatabase();
        return db.query(TABLE_NAME, null, null, null, null, null, "time DESC");
    }

    // 清空历史记录
    public void clearAll() {
        SQLiteDatabase db = getWritableDatabase();
        db.delete(TABLE_NAME, null, null);
        db.close();
    }
}
