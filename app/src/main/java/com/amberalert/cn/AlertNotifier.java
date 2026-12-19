package com.amberalert.cn;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

/** 通知渠道与警报通知构建。 */
public class AlertNotifier {
    public static final String CH_GUARD = "amber_guard";
    public static final String CH_ALERT_SOUND = "amber_alert_sound";
    public static final String CH_ALERT_SILENT = "amber_alert_silent";
    public static final int ID_GUARD = 1001;
    public static final int ID_ALERT = 2001;

    public static final String EXTRA_ITEM = "item_json";
    public static final String EXTRA_DEMO = "demo";

    public static void ensureChannels(Context ctx) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        NotificationChannel guard = new NotificationChannel(CH_GUARD, "守护状态", NotificationManager.IMPORTANCE_LOW);
        guard.setDescription("常驻通知：显示安珀警报守护正在运行");
        guard.setShowBadge(false);
        guard.setSound(null, null);
        guard.enableVibration(false);
        nm.createNotificationChannel(guard);

        AudioAttributes alarm = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        NotificationChannel sound = new NotificationChannel(CH_ALERT_SOUND, "安珀警报（响铃+振动）", NotificationManager.IMPORTANCE_HIGH);
        sound.setDescription("收到新的儿童失踪紧急协查时以警报声和振动提醒");
        sound.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        sound.enableVibration(true);
        sound.setVibrationPattern(new long[]{0, 700, 350, 700, 350, 1400});
        Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (uri == null) uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        sound.setSound(uri, alarm);
        sound.enableLights(true);
        nm.createNotificationChannel(sound);

        NotificationChannel silent = new NotificationChannel(CH_ALERT_SILENT, "安珀警报（静音提醒）", NotificationManager.IMPORTANCE_HIGH);
        silent.setDescription("收到新的儿童失踪紧急协查时弹出提醒，不响铃、不振动（可在设置中重新开启）");
        silent.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        silent.setSound(null, null);
        silent.enableVibration(false);
        nm.createNotificationChannel(silent);
    }

    public static Notification buildGuardNotification(Context ctx) {
        ensureChannels(ctx);
        int interval = Store.getIntervalMin(ctx);
        Intent i = new Intent(ctx, MainActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(ctx, ID_GUARD, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        boolean on = Store.isGuardOn(ctx);
        return new Notification.Builder(ctx, CH_GUARD)
                .setSmallIcon(R.drawable.ic_stat_alert)
                .setContentTitle(on ? "安珀警报 · 守护中" : "安珀警报 · 正在检查警情")
                .setContentText(on ? "每 " + interval + " 分钟检查一次儿童失踪公开警情" : "正在获取官方公开警情…")
                .setContentIntent(pi)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setCategory(Notification.CATEGORY_SERVICE)
                .build();
    }

    /** 发出一条高优先级安珀警报通知；在允许的情况下会直接全屏弹出警报页。 */
    public static void showAlert(Context ctx, AlertItem it, int extraCount) {
        ensureChannels(ctx);
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        Intent intent = new Intent(ctx, AlertActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        intent.putExtra(EXTRA_ITEM, it.toJson());
        PendingIntent pi = PendingIntent.getActivity(ctx, ID_ALERT, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String title = "安珀警报 · 儿童失踪紧急协查";
        String text = it.summary();
        if (extraCount > 0) text = text + "（另有 " + extraCount + " 条新警情，请打开应用查看）";
        boolean sound = Store.isSoundOn(ctx) || Store.isVibrateOn(ctx);
        // 能全屏弹出警报页时，由警报页统一播放系统闹钟铃声，通知渠道保持静音避免“双响”；
        // 无法全屏时（如未授予锁屏全屏提醒权限），改由通知渠道用系统闹钟铃声提醒。
        String channel = CH_ALERT_SILENT;
        if (sound) {
            boolean full = true;
            if (Build.VERSION.SDK_INT >= 34) {
                try {
                    full = nm.canUseFullScreenIntent();
                } catch (Exception e) {
                    full = true;
                }
            }
            if (!full) channel = CH_ALERT_SOUND;
        }

        Notification.Builder b = new Notification.Builder(ctx, channel)
                .setSmallIcon(R.drawable.ic_stat_alert)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setPriority(Notification.PRIORITY_MAX)
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setShowWhen(true)
                .setWhen(System.currentTimeMillis())
                .setContentIntent(pi)
                .setFullScreenIntent(pi, true);
        try {
            nm.notify(ID_ALERT, b.build());
        } catch (SecurityException ignored) {
            // 没有通知权限时忽略；应用内界面仍会刷新列表
        }
    }

    public static void cancelAlert(Context ctx) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(ID_ALERT);
    }
}
