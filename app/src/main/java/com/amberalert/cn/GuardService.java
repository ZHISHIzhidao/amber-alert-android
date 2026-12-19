package com.amberalert.cn;

import android.app.Notification;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 前台守护服务：定时抓取官方公开警情，范围内出现新警情时发出安珀警报。 */
public class GuardService extends Service {
    public static final String ACTION_START = "com.amberalert.cn.START";
    public static final String ACTION_STOP = "com.amberalert.cn.STOP";
    public static final String ACTION_CHECK_NOW = "com.amberalert.cn.CHECK_NOW";
    public static final String ACTION_CONFIG_CHANGED = "com.amberalert.cn.CONFIG_CHANGED";
    public static final String ACTION_UPDATED = "com.amberalert.cn.ALERTS_UPDATED";

    public static volatile boolean checking = false;

    private Handler handler;
    private ExecutorService executor;
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            startCheck();
            scheduleNext();
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        handler = new Handler(Looper.getMainLooper());
        executor = Executors.newSingleThreadExecutor();
        AlertNotifier.ensureChannels(this);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            handler.removeCallbacksAndMessages(null);
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }
        boolean guardOn = Store.isGuardOn(this);
        if (guardOn || ACTION_CHECK_NOW.equals(action)) {
            goForeground();
        }
        if (ACTION_CONFIG_CHANGED.equals(action)) {
            updateGuardNotification();
            scheduleNext();
            return guardOn ? START_STICKY : START_NOT_STICKY;
        }
        scheduleNext();
        startCheck();
        return guardOn ? START_STICKY : START_NOT_STICKY;
    }

    private void goForeground() {
        Notification n = AlertNotifier.buildGuardNotification(this);
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(AlertNotifier.ID_GUARD, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
            } else {
                startForeground(AlertNotifier.ID_GUARD, n);
            }
        } catch (Exception ignored) {
        }
    }

    private void updateGuardNotification() {
        if (!Store.isGuardOn(this)) return;
        try {
            android.app.NotificationManager nm = (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(AlertNotifier.ID_GUARD, AlertNotifier.buildGuardNotification(this));
        } catch (Exception ignored) {
        }
    }

    private void scheduleNext() {
        handler.removeCallbacks(tick);
        if (Store.isGuardOn(this)) {
            long delay = Math.max(1, Store.getIntervalMin(this)) * 60_000L;
            handler.postDelayed(tick, delay);
        }
    }

    private void startCheck() {
        if (checking) return;
        checking = true;
        final Context app = getApplicationContext();
        executor.execute(() -> {
            try {
                AlertRepository.Result r = AlertRepository.refresh(app);
                if (r.ok) {
                    List<AlertItem> items = r.items;
                    Set<String> seen = Store.getSeen(app);
                    if (!Store.isBaselineDone(app)) {
                        // 首次运行：把当前已有的历史警情记为已读，不拿旧闻打扰用户
                        for (AlertItem it : items) seen.add(it.id);
                        Store.setBaselineDone(app, true);
                    } else {
                        List<AlertItem> fresh = new ArrayList<>();
                        long cutoff = System.currentTimeMillis() - 48L * 3600L * 1000L;
                        for (AlertItem it : items) {
                            if (seen.contains(it.id)) continue;
                            if (!Store.inScope(app, it)) continue;
                            if (it.timestamp > 0 && it.timestamp < cutoff) continue;
                            fresh.add(it);
                        }
                        for (AlertItem it : items) seen.add(it.id);
                        if (!fresh.isEmpty()) {
                            fresh.sort((a, b) -> Long.compare(b.timestamp, a.timestamp));
                            AlertItem top = fresh.get(0);
                            AlertRepository.enrichGeo(app, 3);
                            AlertItem latest = Store.findAlert(app, top.id);
                            AlertNotifier.showAlert(app, latest != null ? latest : top, fresh.size() - 1);
                        }
                    }
                    Store.saveSeen(app, seen);
                    AlertRepository.enrichGeo(app, 4);
                }
            } catch (Throwable t) {
                Store.setLastError(app, t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage());
            } finally {
                checking = false;
                handler.post(() -> {
                    try {
                        Intent u = new Intent(ACTION_UPDATED);
                        u.setPackage(getPackageName());
                        sendBroadcast(u);
                    } catch (Exception ignored) {
                    }
                    if (!Store.isGuardOn(GuardService.this)) {
                        stopForeground(true);
                        stopSelf();
                    } else {
                        updateGuardNotification();
                    }
                });
            }
        });
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (handler != null) handler.removeCallbacksAndMessages(null);
        if (executor != null) executor.shutdownNow();
        try {
            stopForeground(true);
        } catch (Exception ignored) {
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
