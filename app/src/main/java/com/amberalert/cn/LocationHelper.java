package com.amberalert.cn;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Criteria;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** 使用系统 LocationManager 获取一次定位并反查地名（不依赖 Google 服务）。 */
public class LocationHelper {

    public interface Callback {
        void onResult(boolean ok, String message);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static boolean hasPermission(Context c) {
        return c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || c.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    public static void refresh(Context ctx, Callback cb) {
        final Context app = ctx.getApplicationContext();
        if (!hasPermission(app)) {
            MAIN.post(() -> cb.onResult(false, "未授予定位权限"));
            return;
        }
        new Thread(() -> {
            boolean ok = false;
            String msg = "";
            try {
                LocationManager lm = (LocationManager) app.getSystemService(Context.LOCATION_SERVICE);
                Location best = null;
                if (lm != null) {
                    List<String> providers = lm.getProviders(true);
                    for (String p : providers) {
                        try {
                            Location l = lm.getLastKnownLocation(p);
                            if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
                        } catch (SecurityException | IllegalArgumentException ignored) {
                        }
                    }
                    boolean fresh = best != null && (System.currentTimeMillis() - best.getTime() < 5 * 60 * 1000L);
                    if (!fresh && lm != null) {
                        String provider = null;
                        if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) provider = LocationManager.GPS_PROVIDER;
                        else if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) provider = LocationManager.NETWORK_PROVIDER;
                        if (provider != null) {
                            Location cur = requestCurrent(lm, provider, app);
                            if (cur != null) best = cur;
                        }
                    }
                }
                if (best == null) {
                    msg = "暂时无法获取定位，请确认已开启系统定位服务";
                } else {
                    String address = "";
                    String province = Store.getRegionProvince(app);
                    String city = Store.getRegionCity(app);
                    try {
                        if (GeocoderPresent()) {
                            android.location.Geocoder gc = new android.location.Geocoder(app, Locale.CHINA);
                            List<Address> list = gc.getFromLocation(best.getLatitude(), best.getLongitude(), 1);
                            if (list != null && !list.isEmpty()) {
                                Address a = list.get(0);
                                StringBuilder sb = new StringBuilder();
                                appendPart(sb, a.getAdminArea());
                                appendPart(sb, a.getLocality());
                                appendPart(sb, a.getSubLocality());
                                appendPart(sb, a.getThoroughfare());
                                appendPart(sb, a.getSubThoroughfare());
                                address = sb.length() > 0 ? sb.toString() : joinLines(a);
                                province = AlertParser.normalizeProvince(a.getAdminArea() != null ? a.getAdminArea() : "");
                                String cRaw = (a.getLocality() != null && !a.getLocality().isEmpty()) ? a.getLocality() : a.getSubAdminArea();
                                city = AlertParser.normalizeCity(cRaw != null ? cRaw : "");
                            }
                        }
                    } catch (Exception ignored) {
                    }
                    if (address == null || address.isEmpty()) {
                        address = String.format(Locale.CHINA, "已定位（%.4f, %.4f）", best.getLatitude(), best.getLongitude());
                    }
                    Store.saveLocation(app, best.getLatitude(), best.getLongitude(), best.getAccuracy(), address, province, city);
                    AlertRepository.recomputeAllDistances(app);
                    ok = true;
                    msg = address;
                }
            } catch (Exception e) {
                msg = "定位失败：" + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
            }
            final boolean fok = ok;
            final String fmsg = msg;
            MAIN.post(() -> cb.onResult(fok, fmsg));
        }).start();
    }

    private static boolean GeocoderPresent() {
        try {
            return android.location.Geocoder.isPresent();
        } catch (Exception e) {
            return false;
        }
    }

    private static String joinLines(Address a) {
        StringBuilder sb = new StringBuilder();
        int n = a.getMaxAddressLineIndex();
        for (int i = 0; i <= n; i++) appendPart(sb, a.getAddressLine(i));
        return sb.toString();
    }

    private static void appendPart(StringBuilder sb, String part) {
        if (part == null || part.isEmpty()) return;
        if (sb.indexOf(part) >= 0) return;
        sb.append(part);
    }

    @SuppressLint("MissingPermission")
    private static Location requestCurrent(LocationManager lm, String provider, Context app) {
        final AtomicReference<Location> ref = new AtomicReference<>();
        final CountDownLatch latch = new CountDownLatch(1);
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                CancellationSignal cs = new CancellationSignal();
                lm.getCurrentLocation(provider, cs, app.getMainExecutor(), loc -> {
                    ref.set(loc);
                    latch.countDown();
                });
                latch.await(9, TimeUnit.SECONDS);
                cs.cancel();
            } else {
                LocationListener listener = new LocationListener() {
                    @Override public void onLocationChanged(Location location) {
                        ref.set(location);
                        latch.countDown();
                    }
                    @Override public void onStatusChanged(String p, int s, Bundle b) { }
                    @Override public void onProviderEnabled(String p) { }
                    @Override public void onProviderDisabled(String p) { }
                };
                lm.requestSingleUpdate(provider, listener, Looper.getMainLooper());
                latch.await(9, TimeUnit.SECONDS);
                lm.removeUpdates(listener);
            }
        } catch (Exception ignored) {
            try {
                Criteria c = new Criteria();
                c.setAccuracy(Criteria.ACCURACY_COARSE);
                Location l = lm.getLastKnownLocation(lm.getBestProvider(c, true));
                if (l != null) ref.set(l);
            } catch (Exception ignored2) {
            }
        }
        return ref.get();
    }
}
