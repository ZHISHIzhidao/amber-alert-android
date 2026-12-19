package com.amberalert.cn;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 本地存储：设置、警情缓存、已读集合、最近定位。 */
public class Store {
    private static final String PREF = "amber_store";

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    // ---------- 设置 ----------
    public static boolean isGuardOn(Context c) { return sp(c).getBoolean("guard_on", false); }
    public static void setGuardOn(Context c, boolean v) { sp(c).edit().putBoolean("guard_on", v).apply(); }

    /** city / province / nation */
    public static String getScope(Context c) { return sp(c).getString("scope", "province"); }
    public static void setScope(Context c, String v) { sp(c).edit().putString("scope", v).apply(); }

    public static String scopeLabel(Context c) {
        switch (getScope(c)) {
            case "city": return "同城";
            case "nation": return "全国";
            default: return "同省";
        }
    }

    public static int getIntervalMin(Context c) { return sp(c).getInt("interval_min", 15); }
    public static void setIntervalMin(Context c, int v) { sp(c).edit().putInt("interval_min", v).apply(); }

    public static boolean isSoundOn(Context c) { return sp(c).getBoolean("sound_on", true); }
    public static void setSoundOn(Context c, boolean v) { sp(c).edit().putBoolean("sound_on", v).apply(); }

    public static boolean isVibrateOn(Context c) { return sp(c).getBoolean("vibrate_on", true); }
    public static void setVibrateOn(Context c, boolean v) { sp(c).edit().putBoolean("vibrate_on", v).apply(); }

    /** 响铃方式：ringtone=应用内循环播放系统闹钟铃声；clock=调用系统时钟计时器响铃 */
    public static String getSoundMode(Context c) {
        return "clock".equals(sp(c).getString("sound_mode", "ringtone")) ? "clock" : "ringtone";
    }
    public static void setSoundMode(Context c, String v) {
        sp(c).edit().putString("sound_mode", "clock".equals(v) ? "clock" : "ringtone").apply();
    }

    /** 用户选定的系统闹钟铃声 URI；空串表示跟随系统当前默认闹钟铃声 */
    public static String getAlarmSoundUri(Context c) { return sp(c).getString("alarm_sound_uri", ""); }
    public static void setAlarmSoundUri(Context c, String uri) { sp(c).edit().putString("alarm_sound_uri", uri == null ? "" : uri).apply(); }

    // ---------- 抓取状态 ----------
    public static long getLastFetch(Context c) { return sp(c).getLong("last_fetch", 0L); }
    public static void setLastFetch(Context c, long t) { sp(c).edit().putLong("last_fetch", t).apply(); }

    public static String getLastError(Context c) { return sp(c).getString("last_error", ""); }
    public static void setLastError(Context c, String e) { sp(c).edit().putString("last_error", e == null ? "" : e).apply(); }

    public static boolean isBaselineDone(Context c) { return sp(c).getBoolean("baseline_done", false); }
    public static void setBaselineDone(Context c, boolean v) { sp(c).edit().putBoolean("baseline_done", v).apply(); }

    public static Set<String> getSeen(Context c) {
        return new HashSet<>(sp(c).getStringSet("seen_ids", new HashSet<>()));
    }

    public static void saveSeen(Context c, Set<String> seen) {
        // 只保留最近 500 个 id，避免无限增长
        Set<String> copy = new HashSet<>(seen);
        if (copy.size() > 500) {
            List<String> list = new ArrayList<>(copy);
            copy = new HashSet<>(list.subList(list.size() - 500, list.size()));
        }
        sp(c).edit().putStringSet("seen_ids", copy).apply();
    }

    // ---------- 警情缓存 ----------
    public static List<AlertItem> getAlerts(Context c) {
        List<AlertItem> list = new ArrayList<>();
        String json = sp(c).getString("alerts_json", "");
        if (json == null || json.isEmpty()) return list;
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                list.add(AlertItem.fromJson(arr.optString(i)));
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    public static void saveAlerts(Context c, List<AlertItem> list) {
        JSONArray arr = new JSONArray();
        for (AlertItem it : list) arr.put(it.toJson());
        sp(c).edit().putString("alerts_json", arr.toString()).apply();
    }

    public static void updateAlert(Context c, AlertItem updated) {
        List<AlertItem> list = getAlerts(c);
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id.equals(updated.id)) {
                list.set(i, updated);
                saveAlerts(c, list);
                return;
            }
        }
    }

    public static AlertItem findAlert(Context c, String id) {
        for (AlertItem it : getAlerts(c)) if (it.id.equals(id)) return it;
        return null;
    }

    public static String getLastAlertId(Context c) { return sp(c).getString("last_alert_id", ""); }
    public static void setLastAlertId(Context c, String id) { sp(c).edit().putString("last_alert_id", id == null ? "" : id).apply(); }

    // ---------- 定位 ----------
    public static void saveLocation(Context c, double lat, double lon, float acc, String address, String province, String city) {
        sp(c).edit()
                .putLong("loc_time", System.currentTimeMillis())
                .putString("loc_lat", String.valueOf(lat))
                .putString("loc_lon", String.valueOf(lon))
                .putFloat("loc_acc", acc)
                .putString("loc_address", address == null ? "" : address)
                .putString("loc_province", province == null ? "" : province)
                .putString("loc_city", city == null ? "" : city)
                .apply();
    }

    public static boolean hasLocation(Context c) { return sp(c).getLong("loc_time", 0L) > 0; }
    public static long getLocTime(Context c) { return sp(c).getLong("loc_time", 0L); }
    public static double getLocLat(Context c) { try { return Double.parseDouble(sp(c).getString("loc_lat", "0")); } catch (Exception e) { return 0d; } }
    public static double getLocLon(Context c) { try { return Double.parseDouble(sp(c).getString("loc_lon", "0")); } catch (Exception e) { return 0d; } }
    public static float getLocAcc(Context c) { return sp(c).getFloat("loc_acc", 0f); }
    public static String getLocAddress(Context c) { return sp(c).getString("loc_address", ""); }
    public static String getRegionProvince(Context c) { return sp(c).getString("loc_province", ""); }
    public static String getRegionCity(Context c) { return sp(c).getString("loc_city", ""); }

    // ---------- 范围判断 ----------
    public static boolean inScope(Context ctx, AlertItem it) {
        String scope = getScope(ctx);
        if ("nation".equals(scope)) return true;
        String up = getRegionProvince(ctx);
        String uc = getRegionCity(ctx);
        if (up.isEmpty()) return true;              // 尚未定位：不过滤，避免漏报
        if (it.provinceNorm == null || it.provinceNorm.isEmpty()) return true; // 地区未识别：保守放行
        if (!up.equals(it.provinceNorm)) return false;
        if ("province".equals(scope)) return true;
        // city
        if (uc.isEmpty() || it.cityNorm == null || it.cityNorm.isEmpty()) return true;
        return uc.equals(it.cityNorm);
    }
}
