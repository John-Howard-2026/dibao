package com.dibao.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * 搜索引擎的读写与关键词拼装。数据存 SharedPreferences，首次使用时写入内置的 Bing。
 * URL 模板里用 test 作为关键词占位符，搜索时替换为编码后的关键词。
 */
public class SearchEngineManager {

    private static final String PREF_NAME = "dibao_search_engine_v2";
    private static final String KEY_ENGINES = "engines";
    private static final String PLACEHOLDER = "test";

    private static final String BUILTIN_NAME = "Bing";
    private static final String BUILTIN_URL = "https://cn.bing.com/search?q=test";
    private static final String BUILTIN_KEYWORD = "bing";

    private static SearchEngineManager instance;

    private final SharedPreferences prefs;
    private final List<SearchEngine> engines = new ArrayList<>();

    private SearchEngineManager(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        load();
    }

    public static synchronized SearchEngineManager getInstance(Context context) {
        if (instance == null) {
            instance = new SearchEngineManager(context);
        }
        return instance;
    }

    private void load() {
        engines.clear();
        String json = prefs.getString(KEY_ENGINES, null);
        if (json != null) {
            try {
                JSONArray array = new JSONArray(json);
                for (int i = 0; i < array.length(); i++) {
                    JSONObject obj = array.getJSONObject(i);
                    engines.add(new SearchEngine(
                            obj.optString("name"),
                            obj.optString("url"),
                            obj.optString("keyword"),
                            obj.optBoolean("default")));
                }
            } catch (Exception e) {
                LogUtil.log("解析搜索引擎配置失败", e);
            }
        }
        if (engines.isEmpty()) {
            engines.add(new SearchEngine(BUILTIN_NAME, BUILTIN_URL, BUILTIN_KEYWORD, true));
            save();
        }
    }

    private void save() {
        try {
            JSONArray array = new JSONArray();
            for (SearchEngine engine : engines) {
                JSONObject obj = new JSONObject();
                obj.put("name", engine.getName());
                obj.put("url", engine.getUrlTemplate());
                obj.put("keyword", engine.getKeyword());
                obj.put("default", engine.isDefault());
                array.put(obj);
            }
            prefs.edit().putString(KEY_ENGINES, array.toString()).apply();
        } catch (Exception e) {
            LogUtil.log("保存搜索引擎配置失败", e);
        }
    }

    public List<SearchEngine> getAll() {
        return new ArrayList<>(engines);
    }

    public SearchEngine getDefault() {
        for (SearchEngine engine : engines) {
            if (engine.isDefault()) return engine;
        }
        SearchEngine first = engines.get(0);
        first.setDefault(true);
        save();
        return first;
    }

    public void setDefault(SearchEngine engine) {
        for (SearchEngine e : engines) {
            e.setDefault(e == engine);
        }
        save();
    }

    public void add(SearchEngine engine) {
        if (engines.isEmpty()) {
            engine.setDefault(true);
        }
        engines.add(engine);
        save();
    }

    public void update(SearchEngine engine) {
        if (engines.indexOf(engine) < 0) {
            engines.add(engine);
        }
        save();
    }

    /** @return 是否真的删除了（至少保留一个引擎） */
    public boolean delete(SearchEngine engine) {
        if (engines.size() <= 1) return false;
        boolean wasDefault = engine.isDefault();
        engines.remove(engine);
        if (wasDefault) {
            engines.get(0).setDefault(true);
        }
        save();
        return true;
    }

    public String buildSearchUrl(String query) {
        String encoded = Uri.encode(query);
        return getDefault().getUrlTemplate().replace(PLACEHOLDER, encoded);
    }
}
