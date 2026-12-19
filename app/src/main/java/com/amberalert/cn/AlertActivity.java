package com.amberalert.cn;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.Ringtone;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.media.RingtoneManager;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 全屏安珀警报页：锁屏/亮屏直接弹出，响铃 + 振动，直到用户确认关闭。 */
public class AlertActivity extends Activity {
    private AlertItem item;
    private boolean demo = false;
    private boolean dismissed = false;

    private ImageView bigIcon;
    private MediaPlayer player;
    private Ringtone ringtone;
    private Vibrator vibrator;
    private ObjectAnimator pulse;

    private int d(float v) {
        return Ui.dp(this, v);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        }
        int red = 0xFF7F0D0D;
        getWindow().setStatusBarColor(red);
        getWindow().setNavigationBarColor(0xFF8E0E0E);
        handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        dismissed = false;
        stopAlarm();
        handleIntent(intent);
    }

    private void handleIntent(Intent intent) {
        String json = intent == null ? null : intent.getStringExtra(AlertNotifier.EXTRA_ITEM);
        if (json == null || json.isEmpty()) {
            AlertItem loaded = null;
            try {
                String id = Store.getLastAlertId(this);
                if (id != null) loaded = Store.findAlert(this, id);
            } catch (Exception ignored) {
            }
            if (loaded == null) {
                finish();
                return;
            }
            item = loaded;
        } else {
            item = AlertItem.fromJson(json);
            try {
                Store.setLastAlertId(this, item.id);
            } catch (Exception ignored) {
            }
        }
        demo = intent != null && intent.getBooleanExtra(AlertNotifier.EXTRA_DEMO, false) || item.demo;
        buildUi();
        startAlarm();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(d(20), d(16), d(20), d(20));
        root.setBackground(Ui.grad(new int[]{0xFF7F0D0D, 0xFFB71C1C, 0xFF8E0E0E},
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, 0, this));

        // 顶部标识
        LinearLayout chips = Ui.row(this);
        chips.setGravity(Gravity.CENTER);
        chips.addView(Ui.pill(this, "安珀警报 · AMBER ALERT", 0xFFFFFFFF, 0x33FFFFFF));
        if (demo) {
            TextView dp = Ui.pill(this, "演练 · 非真实警情", Ui.INK, Ui.AMBER_LIGHT);
            LinearLayout.LayoutParams dlp = Ui.lp(Ui.WC, Ui.WC);
            dlp.setMargins(d(8), 0, 0, 0);
            chips.addView(dp, dlp);
        }
        root.addView(chips);

        // 警报图标（呼吸闪烁）
        bigIcon = new ImageView(this);
        bigIcon.setImageResource(R.drawable.ic_stat_alert);
        bigIcon.setColorFilter(0xFFFFFFFF);
        LinearLayout.LayoutParams ilp = Ui.lp(d(88), d(88));
        ilp.setMargins(0, d(30), 0, 0);
        root.addView(bigIcon, ilp);

        TextView t1 = Ui.medium(this, "儿童失踪紧急协查", 15, 0xE6FFFFFF);
        t1.setLetterSpacing(0.12f);
        t1.setPadding(0, d(14), 0, 0);
        root.addView(t1);

        TextView name = Ui.bold(this, "急寻 " + item.name, 36, 0xFFFFFFFF);
        name.setPadding(0, d(4), 0, 0);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        root.addView(name);

        StringBuilder meta = new StringBuilder();
        if (item.ageGender != null && !item.ageGender.isEmpty()) meta.append(item.ageGender);
        if (item.time != null && !item.time.isEmpty()) {
            if (meta.length() > 0) meta.append("  ·  ");
            meta.append(item.time).append(" 发布");
        }
        if (item.distKm >= 0) {
            if (meta.length() > 0) meta.append("  ·  ");
            meta.append("距你约 ").append(AlertItem.fmtDist(item.distKm));
        }
        if (meta.length() > 0) {
            TextView mv = Ui.tv(this, meta.toString(), 13, 0xCCFFFFFF);
            mv.setGravity(Gravity.CENTER);
            mv.setPadding(0, d(8), 0, 0);
            mv.setMaxLines(2);
            root.addView(mv);
        }

        // 内容卡片（可滚动）
        ScrollView sc = new ScrollView(this);
        sc.setFillViewport(true);
        sc.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        LinearLayout.LayoutParams scLp = Ui.lp(Ui.MP, 0, 1f);
        scLp.setMargins(0, d(18), 0, 0);
        root.addView(sc, scLp);

        LinearLayout card = Ui.col(this);
        card.setPadding(d(16), d(15), d(16), d(15));
        card.setBackground(Ui.rd(0x26FFFFFF, 20, this));

        if (item.address != null && !item.address.isEmpty()) {
            LinearLayout ar = Ui.row(this);
            ar.setGravity(Gravity.TOP);
            ar.addView(Ui.icon(this, R.drawable.ic_location, 18, 0xFFFFFFFF));
            TextView addr = Ui.medium(this, item.address, 15, 0xFFFFFFFF);
            addr.setPadding(d(6), 0, 0, 0);
            addr.setLineSpacing(0, 1.25f);
            ar.addView(addr, Ui.lp(0, Ui.WC, 1f));
            card.addView(ar);
            View div = new View(this);
            div.setBackgroundColor(0x26FFFFFF);
            LinearLayout.LayoutParams divLp = Ui.lp(Ui.MP, d(1));
            divLp.setMargins(0, d(12), 0, d(12));
            card.addView(div, divLp);
        }

        TextView body = Ui.tv(this, item.text == null ? item.summary() : item.text, 15, 0xF2FFFFFF);
        body.setLineSpacing(0, 1.38f);
        card.addView(body);

        if (item.regionLabel != null && !item.regionLabel.isEmpty()) {
            TextView region = Ui.tv(this, "警情地区：" + item.regionLabel, 12, 0xB3FFFFFF);
            region.setPadding(0, d(12), 0, 0);
            card.addView(region);
        }
        sc.addView(card, new ScrollView.LayoutParams(Ui.MP, Ui.WC));

        // 操作按钮
        TextView detail = Ui.button(this, "查看完整详情", 0xFF7F0D0D, 0xFFFFFFFF, 16);
        LinearLayout.LayoutParams dlp = Ui.lp(Ui.MP, Ui.WC);
        dlp.setMargins(0, d(14), 0, 0);
        root.addView(detail, dlp);
        detail.setOnClickListener(v -> {
            Intent i = new Intent(this, AlertDetailActivity.class);
            i.putExtra(AlertNotifier.EXTRA_ITEM, item.toJson());
            startActivity(i);
        });

        LinearLayout btnRow = Ui.row(this);
        LinearLayout.LayoutParams blp = Ui.lp(Ui.MP, Ui.WC);
        blp.setMargins(0, d(10), 0, 0);
        root.addView(btnRow, blp);

        TextView call = Ui.button(this, "拨打 110", Ui.INK, Ui.AMBER, 16);
        LinearLayout.LayoutParams clp = Ui.lp(0, Ui.WC, 1f);
        clp.setMargins(0, 0, d(5), 0);
        btnRow.addView(call, clp);
        call.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:110")));
            } catch (Exception ignored) {
            }
        });

        TextView close = Ui.bold(this, "已了解，关闭警报", 15, 0xFFFFFFFF);
        close.setGravity(Gravity.CENTER);
        close.setPadding(d(12), d(14), d(12), d(14));
        close.setBackground(Ui.ripple(0x33FFFFFF, Ui.rdStroke(0x22FFFFFF, 16, 0x77FFFFFF, 1.2f, this)));
        LinearLayout.LayoutParams xlp = Ui.lp(0, Ui.WC, 1f);
        xlp.setMargins(d(5), 0, 0, 0);
        btnRow.addView(close, xlp);
        close.setOnClickListener(v -> dismiss());

        setContentView(root);
    }

    private void dismiss() {
        dismissed = true;
        AlertNotifier.cancelAlert(this);
        stopAlarm();
        finish();
    }

    private void startAlarm() {
        stopAlarm();
        if (Store.isSoundOn(this)) {
            if ("system".equals(Store.getSoundMode(this))) {
                playSystemAlarm();
            } else {
                playBuiltinAlarm();
            }
        }
        if (Store.isVibrateOn(this)) {
            try {
                Vibrator v;
                if (Build.VERSION.SDK_INT >= 31) {
                    VibratorManager vm = (VibratorManager) getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                    v = vm == null ? null : vm.getDefaultVibrator();
                } else {
                    v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
                }
                if (v != null && v.hasVibrator()) {
                    v.vibrate(VibrationEffect.createWaveform(new long[]{0, 700, 350, 700, 350, 1400}, 0));
                    vibrator = v;
                }
            } catch (Exception ignored) {
            }
        }
        try {
            pulse = ObjectAnimator.ofFloat(bigIcon, View.ALPHA, 1f, 0.3f);
            pulse.setDuration(520);
            pulse.setRepeatMode(ValueAnimator.REVERSE);
            pulse.setRepeatCount(ValueAnimator.INFINITE);
            pulse.start();
        } catch (Exception ignored) {
        }
    }

    /** 循环播放应用自带的安珀警报音（853Hz + 960Hz 双音脉冲，走系统闹钟音量通道）。 */
    private boolean playBuiltinAlarm() {
        try {
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
            mp.setAudioStreamType(AudioManager.STREAM_ALARM);
            android.content.res.AssetFileDescriptor afd = getResources().openRawResourceFd(R.raw.amber_alert);
            try {
                mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            } finally {
                afd.close();
            }
            mp.setLooping(true);
            mp.prepare();
            mp.start();
            player = mp;
            return true;
        } catch (Exception e) {
            player = null;
            return false;
        }
    }

    /** 取当前要播放的系统闹钟铃声：用户选定 > 系统默认闹钟铃声 > 铃声库中第一首闹钟铃声 */
    private Uri resolveAlarmUri() {
        String saved = Store.getAlarmSoundUri(this);
        if (!TextUtils.isEmpty(saved)) {
            try {
                Uri u = Uri.parse(saved);
                if (u != null) return u;
            } catch (Exception ignored) {
            }
        }
        try {
            Uri u = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM);
            if (u != null) return u;
        } catch (Exception ignored) {
        }
        try {
            Uri u = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (u != null) return u;
        } catch (Exception ignored) {
        }
        try {
            RingtoneManager rm = new RingtoneManager(this);
            rm.setType(RingtoneManager.TYPE_ALARM);
            if (rm.getCursor() != null && rm.getCursor().moveToFirst()) {
                Uri u = rm.getRingtoneUri(0);
                if (u != null) return u;
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    /** 循环播放手机当前设置的系统闹钟铃声（走系统闹钟音量通道，静音模式下也会响）。 */
    private boolean playSystemAlarm() {
        Uri uri = resolveAlarmUri();
        if (uri == null) return false;
        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        // Android 9+ 优先用 Ringtone 播放系统铃声并开启循环
        if (Build.VERSION.SDK_INT >= 28) {
            try {
                Ringtone r = RingtoneManager.getRingtone(this, uri);
                if (r != null) {
                    r.setAudioAttributes(attrs);
                    r.setLooping(true);
                    r.play();
                    ringtone = r;
                    return true;
                }
            } catch (Exception ignored) {
            }
        }
        // 回退 MediaPlayer，同样走 STREAM_ALARM 闹钟音量通道
        try {
            MediaPlayer mp = new MediaPlayer();
            mp.setDataSource(this, uri);
            mp.setAudioAttributes(attrs);
            mp.setAudioStreamType(AudioManager.STREAM_ALARM);
            mp.setLooping(true);
            mp.prepare();
            mp.start();
            player = mp;
            return true;
        } catch (Exception e) {
            player = null;
            return false;
        }
    }

    private void stopAlarm() {
        if (ringtone != null) {
            try {
                ringtone.stop();
            } catch (Exception ignored) {
            }
            ringtone = null;
        }
        if (player != null) {
            try {
                if (player.isPlaying()) player.stop();
            } catch (Exception ignored) {
            }
            try {
                player.release();
            } catch (Exception ignored) {
            }
            player = null;
        }
        if (vibrator != null) {
            try {
                vibrator.cancel();
            } catch (Exception ignored) {
            }
            vibrator = null;
        }
        if (pulse != null) {
            try {
                pulse.cancel();
            } catch (Exception ignored) {
            }
            pulse = null;
        }
        if (bigIcon != null) bigIcon.setAlpha(1f);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!dismissed && bigIcon != null && player == null && ringtone == null && vibrator == null) {
            startAlarm();
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (!dismissed) stopAlarm();
    }

    @Override
    protected void onDestroy() {
        stopAlarm();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        dismiss();
    }
}
