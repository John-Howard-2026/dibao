package com.dibao.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;

/** 元素屏蔽规则：按站点 host 保存 CSS 选择器，页面加载后注入隐藏样式。 */
public class ElementBlockManager {

    private static final String PREF_NAME = "dibao_element_block";

    private static ElementBlockManager instance;

    private final SharedPreferences prefs;

    private ElementBlockManager(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static synchronized ElementBlockManager getInstance(Context context) {
        if (instance == null) {
            instance = new ElementBlockManager(context);
        }
        return instance;
    }

    public List<String> getRules(String host) {
        List<String> rules = new ArrayList<>();
        if (host == null) return rules;
        String json = prefs.getString(host, null);
        if (json == null) return rules;
        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                rules.add(array.getString(i));
            }
        } catch (Exception e) {
            LogUtil.log("解析屏蔽规则失败", e);
        }
        return rules;
    }

    public void addRule(String host, String selector) {
        if (host == null || selector == null || selector.isEmpty()) return;
        List<String> rules = getRules(host);
        if (rules.contains(selector)) return;
        rules.add(selector);
        save(host, rules);
    }

    /** 返回该站点拼好的 CSS，无规则时为空串。 */
    public String buildCss(String host) {
        StringBuilder sb = new StringBuilder();
        for (String rule : getRules(host)) {
            sb.append(rule).append("{display:none !important;}");
        }
        return sb.toString();
    }

    public void clearHost(String host) {
        if (host == null) return;
        prefs.edit().remove(host).apply();
    }

    private void save(String host, List<String> rules) {
        try {
            JSONArray array = new JSONArray();
            for (String rule : rules) {
                array.put(rule);
            }
            prefs.edit().putString(host, array.toString()).apply();
        } catch (Exception e) {
            LogUtil.log("保存屏蔽规则失败", e);
        }
    }
}
