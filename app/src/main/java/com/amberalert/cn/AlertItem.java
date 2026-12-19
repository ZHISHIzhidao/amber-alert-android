package com.amberalert.cn;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 一条儿童失踪紧急协查警情。 */
public class AlertItem {
    public String id = "";
    public String url = "";
    public String time = "";          // yyyy-MM-dd HH:mm
    public long timestamp = 0L;
    public String text = "";
    public String name = "一名儿童";
    public String ageGender = "";     // 例：8岁 · 女孩
    public String address = "";
    public String phone = "";
    public String provinceNorm = "";  // 例：河北
    public String cityNorm = "";      // 例：邢台
    public String regionLabel = "";   // 例：河北 · 邢台
    public List<String> images = new ArrayList<>();
    public double lat = 0d;           // 警情地点坐标（地理编码所得，0 表示未知）
    public double lon = 0d;
    public double distKm = -1d;       // 距用户距离（公里），<0 表示未知
    public boolean geoTried = false;
    public boolean demo = false;

    public boolean hasGeo() {
        return lat != 0d || lon != 0d;
    }

    public String titleName() {
        return "急寻 " + name;
    }

    public String summary() {
        StringBuilder sb = new StringBuilder();
        sb.append("急寻").append(name);
        if (ageGender != null && !ageGender.isEmpty()) sb.append("（").append(ageGender).append("）");
        if (address != null && !address.isEmpty()) sb.append("，在").append(address).append("走失");
        sb.append("。如有线索请迅速与警方联系");
        if (phone != null && !phone.isEmpty()) sb.append("：").append(phone);
        sb.append("。");
        return sb.toString();
    }

    public static String relTime(long ts) {
        if (ts <= 0) return "";
        long diff = System.currentTimeMillis() - ts;
        if (diff < 0) diff = 0;
        long min = diff / 60000L;
        if (min < 1) return "刚刚";
        if (min < 60) return min + " 分钟前";
        long hour = min / 60L;
        if (hour < 24) return hour + " 小时前";
        long day = hour / 24L;
        if (day < 30) return day + " 天前";
        return new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(new Date(ts));
    }

    public static String fmtDist(double km) {
        if (km < 0) return "";
        if (km < 1) return Math.round(km * 1000) + " 米";
        if (km < 10) return String.format(Locale.CHINA, "%.1f 公里", km);
        return Math.round(km) + " 公里";
    }

    public String toJson() {
        try {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("url", url);
            o.put("time", time);
            o.put("timestamp", timestamp);
            o.put("text", text);
            o.put("name", name);
            o.put("ageGender", ageGender);
            o.put("address", address);
            o.put("phone", phone);
            o.put("provinceNorm", provinceNorm);
            o.put("cityNorm", cityNorm);
            o.put("regionLabel", regionLabel);
            o.put("lat", lat);
            o.put("lon", lon);
            o.put("distKm", distKm);
            o.put("geoTried", geoTried);
            o.put("demo", demo);
            JSONArray arr = new JSONArray();
            for (String s : images) arr.put(s);
            o.put("images", arr);
            return o.toString();
        } catch (Exception e) {
            return "{}";
        }
    }

    public static AlertItem fromJson(String s) {
        AlertItem it = new AlertItem();
        try {
            JSONObject o = new JSONObject(s);
            it.id = o.optString("id", "");
            it.url = o.optString("url", "");
            it.time = o.optString("time", "");
            it.timestamp = o.optLong("timestamp", 0L);
            it.text = o.optString("text", "");
            it.name = o.optString("name", "一名儿童");
            it.ageGender = o.optString("ageGender", "");
            it.address = o.optString("address", "");
            it.phone = o.optString("phone", "");
            it.provinceNorm = o.optString("provinceNorm", "");
            it.cityNorm = o.optString("cityNorm", "");
            it.regionLabel = o.optString("regionLabel", "");
            it.lat = o.optDouble("lat", 0d);
            it.lon = o.optDouble("lon", 0d);
            it.distKm = o.optDouble("distKm", -1d);
            it.geoTried = o.optBoolean("geoTried", false);
            it.demo = o.optBoolean("demo", false);
            JSONArray arr = o.optJSONArray("images");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) it.images.add(arr.optString(i));
            }
        } catch (Exception ignored) {
        }
        return it;
    }
}
