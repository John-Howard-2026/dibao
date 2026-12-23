package com.dibao.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

/** 站点权限：按 host 记住定位/摄像头/麦克风的允许状态，没有手动设置过的站点一律拒绝。 */
public class SitePermissionManager {

    public static final String PERM_GEO = "geo";
    public static final String PERM_CAM = "cam";
    public static final String PERM_MIC = "mic";

    private static final String PREF_NAME = "dibao_site_permission";
    private static final String KEY_CONFIGURED = "configured";
    private static final String KEY_PROMPTED = "prompted";

    private static SitePermissionManager instance;

    private final SharedPreferences prefs;

    private SitePermissionManager(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static synchronized SitePermissionManager getInstance(Context context) {
        if (instance == null) {
            instance = new SitePermissionManager(context);
        }
        return instance;
    }

    public boolean isAllowed(String host, String permission) {
        if (host == null || permission == null) return false;
        return read(host).optBoolean(permission, false);
    }

    public void setAllowed(String host, String permission, boolean allowed) {
        if (host == null || permission == null) return;
        JSONObject obj = read(host);
        try {
            obj.put(permission, allowed);
            obj.put(KEY_CONFIGURED, true);
        } catch (Exception e) {
            LogUtil.log("保存站点权限失败", e);
        }
        save(host, obj);
    }

    /** 该站点是否已经因为“权限被拒”提示过一次，用来避免反复打扰 */
    public boolean isPrompted(String host) {
        if (host == null) return true;
        return read(host).optBoolean(KEY_PROMPTED, false);
    }

    public void markPrompted(String host) {
        if (host == null) return;
        JSONObject obj = read(host);
        try {
            obj.put(KEY_PROMPTED, true);
        } catch (Exception e) {
            LogUtil.log("保存权限提示状态失败", e);
        }
        save(host, obj);
    }

    public void clearHost(String host) {
        if (host == null) return;
        prefs.edit().remove(host).apply();
    }

    private JSONObject read(String host) {
        String json = prefs.getString(host, null);
        if (json == null) return new JSONObject();
        try {
            return new JSONObject(json);
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    private void save(String host, JSONObject obj) {
        prefs.edit().putString(host, obj.toString()).apply();
    }
}
