package com.dibao.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * 记录本 App 自己下载合并出来的文件（HLS 分片合并等）。
 * 这类文件不经过系统 DownloadManager，下载管理页查不到，所以单独存一份。
 */
public class DownloadRecordManager {

    private static final String PREF_NAME = "dibao_download_record";
    private static final String KEY_RECORDS = "records";
    private static final int MAX_RECORDS = 100;

    public static class Record {
        public final String name;
        public final String path;
        public final long size;
        public final long time;

        Record(String name, String path, long size, long time) {
            this.name = name;
            this.path = path;
            this.size = size;
            this.time = time;
        }
    }

    private static DownloadRecordManager instance;

    private final SharedPreferences prefs;
    private final List<Record> records = new ArrayList<>();

    private DownloadRecordManager(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        load();
    }

    public static synchronized DownloadRecordManager getInstance(Context context) {
        if (instance == null) {
            instance = new DownloadRecordManager(context);
        }
        return instance;
    }

    private void load() {
        records.clear();
        String json = prefs.getString(KEY_RECORDS, null);
        if (json == null) return;
        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                records.add(new Record(
                        obj.optString("name"),
                        obj.optString("path"),
                        obj.optLong("size"),
                        obj.optLong("time")));
            }
        } catch (Exception e) {
            LogUtil.log("解析下载记录失败", e);
        }
    }

    private void save() {
        try {
            JSONArray array = new JSONArray();
            for (Record record : records) {
                JSONObject obj = new JSONObject();
                obj.put("name", record.name);
                obj.put("path", record.path);
                obj.put("size", record.size);
                obj.put("time", record.time);
                array.put(obj);
            }
            prefs.edit().putString(KEY_RECORDS, array.toString()).apply();
        } catch (Exception e) {
            LogUtil.log("保存下载记录失败", e);
        }
    }

    public List<Record> getAll() {
        return new ArrayList<>(records);
    }

    public void add(String name, String path, long size) {
        if (path == null || path.isEmpty()) return;
        remove(path);
        records.add(0, new Record(name == null ? "" : name, path, size, System.currentTimeMillis()));
        while (records.size() > MAX_RECORDS) {
            records.remove(records.size() - 1);
        }
        save();
    }

    public void remove(String path) {
        if (path == null) return;
        boolean changed = false;
        for (int i = records.size() - 1; i >= 0; i--) {
            if (path.equals(records.get(i).path)) {
                records.remove(i);
                changed = true;
            }
        }
        if (changed) save();
    }
}
