package com.amberalert.cn;

import android.content.Context;
import android.location.Address;
import android.location.Geocoder;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 负责从官方公开页面抓取警情、合并缓存、地理编码计算距离。 */
public class AlertRepository {
    /** “公安部儿童失踪信息紧急发布平台”官方微博的新浪新闻公开存档页 */
    public static final String LIST_URL = "https://www.sina.cn/media/5918987931";
    public static final String OFFICIAL_WEIBO = "https://weibo.com/u/5918987931";

    public static class Result {
        public List<AlertItem> items = new ArrayList<>();
        public String error = "";
        public boolean ok = false;
    }

    public static Result refresh(Context ctx) {
        Context app = ctx.getApplicationContext();
        Result r = new Result();
        try {
            String html = HttpUtil.get(LIST_URL);
            List<AlertItem> parsed = AlertParser.parseList(html);
            if (parsed.isEmpty()) {
                throw new IOException("未从官方公开页面解析到警情，页面结构可能已调整");
            }
            Map<String, AlertItem> old = new HashMap<>();
            for (AlertItem it : Store.getAlerts(app)) old.put(it.id, it);
            for (AlertItem it : parsed) {
                AlertItem o = old.get(it.id);
                if (o != null) {
                    it.lat = o.lat;
                    it.lon = o.lon;
                    it.distKm = o.distKm;
                    it.geoTried = o.geoTried;
                    if (o.images != null && !o.images.isEmpty()) it.images = o.images;
                    if (o.text != null && o.text.length() > it.text.length()) it.text = o.text;
                }
                computeDistance(app, it);
            }
            Store.saveAlerts(app, parsed);
            Store.setLastFetch(app, System.currentTimeMillis());
            Store.setLastError(app, "");
            r.items = parsed;
            r.ok = true;
        } catch (Exception e) {
            r.error = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            Store.setLastError(app, r.error);
            r.items = Store.getAlerts(app);
            r.ok = false;
        }
        return r;
    }

    /** 对范围内且尚未尝试过的警情做地址 → 坐标解析，最多尝试 limit 条。 */
    public static void enrichGeo(Context ctx, int limit) {
        Context app = ctx.getApplicationContext();
        if (!Store.hasLocation(app)) return;
        boolean present;
        try {
            present = Geocoder.isPresent();
        } catch (Exception e) {
            present = false;
        }
        if (!present) return;
        List<AlertItem> list = Store.getAlerts(app);
        int tried = 0;
        boolean changed = false;
        Geocoder gc = new Geocoder(app, Locale.CHINA);
        for (AlertItem it : list) {
            if (tried >= limit) break;
            if (it.hasGeo() || it.geoTried) continue;
            if (!Store.inScope(app, it)) continue;
            if (it.address == null || it.address.length() < 3) { it.geoTried = true; changed = true; continue; }
            it.geoTried = true;
            tried++;
            changed = true;
            try {
                String q = it.address.startsWith("中国") ? it.address : "中国" + it.address;
                List<Address> res = gc.getFromLocationName(q, 1);
                if (res != null && !res.isEmpty() && res.get(0).hasLatitude() && res.get(0).hasLongitude()) {
                    it.lat = res.get(0).getLatitude();
                    it.lon = res.get(0).getLongitude();
                    computeDistance(app, it);
                }
            } catch (Exception ignored) {
            }
            try {
                Thread.sleep(250);
            } catch (InterruptedException ignored) {
            }
        }
        if (changed) Store.saveAlerts(app, list);
    }

    /** 用最近一次缓存重新计算所有警情距离（定位更新后调用）。 */
    public static void recomputeAllDistances(Context ctx) {
        Context app = ctx.getApplicationContext();
        List<AlertItem> list = Store.getAlerts(app);
        boolean changed = false;
        for (AlertItem it : list) {
            if (it.hasGeo()) {
                computeDistance(app, it);
                changed = true;
            }
        }
        if (changed) Store.saveAlerts(app, list);
    }

    public static void computeDistance(Context ctx, AlertItem it) {
        if (it.hasGeo() && Store.hasLocation(ctx)) {
            it.distKm = haversine(Store.getLocLat(ctx), Store.getLocLon(ctx), it.lat, it.lon);
        } else {
            it.distKm = -1d;
        }
    }

    public static double haversine(double lat1, double lon1, double lat2, double lon2) {
        double r = 6371.0088;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * r * Math.asin(Math.min(1d, Math.sqrt(a)));
    }
}
