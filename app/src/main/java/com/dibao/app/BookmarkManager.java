package com.dibao.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 书签的读写，数据存 SharedPreferences，新收藏的排在前面。 */
public class BookmarkManager {

    private static final String PREF_NAME = "dibao_bookmark";
    private static final String KEY_BOOKMARKS = "bookmarks";

    private static BookmarkManager instance;

    private final SharedPreferences prefs;
    private final List<Bookmark> bookmarks = new ArrayList<>();

    private BookmarkManager(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        load();
    }

    public static synchronized BookmarkManager getInstance(Context context) {
        if (instance == null) {
            instance = new BookmarkManager(context);
        }
        return instance;
    }

    private void load() {
        bookmarks.clear();
        String json = prefs.getString(KEY_BOOKMARKS, null);
        if (json == null) return;
        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                bookmarks.add(new Bookmark(
                        obj.optString("url"),
                        obj.optString("title"),
                        obj.optLong("time")));
            }
        } catch (Exception e) {
            LogUtil.log("解析书签失败", e);
        }
    }

    private void save() {
        try {
            JSONArray array = new JSONArray();
            for (Bookmark bookmark : bookmarks) {
                JSONObject obj = new JSONObject();
                obj.put("url", bookmark.getUrl());
                obj.put("title", bookmark.getTitle());
                obj.put("time", bookmark.getTime());
                array.put(obj);
            }
            prefs.edit().putString(KEY_BOOKMARKS, array.toString()).apply();
        } catch (Exception e) {
            LogUtil.log("保存书签失败", e);
        }
    }

    public List<Bookmark> getAll() {
        return new ArrayList<>(bookmarks);
    }

    public boolean contains(String url) {
        if (url == null) return false;
        for (Bookmark bookmark : bookmarks) {
            if (url.equals(bookmark.getUrl())) return true;
        }
        return false;
    }

    public void add(String url, String title) {
        if (url == null || url.isEmpty()) return;
        remove(url);
        bookmarks.add(0, new Bookmark(url, title == null ? "" : title, System.currentTimeMillis()));
        save();
    }

    public void remove(String url) {
        if (url == null) return;
        for (int i = bookmarks.size() - 1; i >= 0; i--) {
            if (url.equals(bookmarks.get(i).getUrl())) {
                bookmarks.remove(i);
            }
        }
        save();
    }

    public void updateTitle(String url, String title) {
        if (url == null) return;
        for (Bookmark bookmark : bookmarks) {
            if (url.equals(bookmark.getUrl())) {
                bookmark.setTitle(title == null ? "" : title);
                break;
            }
        }
        save();
    }
}
