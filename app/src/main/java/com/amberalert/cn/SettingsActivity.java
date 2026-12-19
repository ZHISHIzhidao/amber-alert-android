package com.amberalert.cn;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public class SettingsActivity extends Activity {
    private static final int REQ_SETTINGS = 202;
    private static final int REQ_RINGTONE = 203;

    private final String[] soundModeKeys = {"custom", "system"};
    private final String[] soundModeNames = {"自带安珀警报音", "系统闹钟铃声"};
    private final String[] soundModeDescs = {
            "使用应用自带的安珀警报音（853Hz + 960Hz 双音急促脉冲），循环播放直到点「已了解，关闭警报」",
            "改用手机当前设置的系统闹钟铃声循环播放；可在下方调用系统铃声选择器更换"
    };
    private final TextView[] soundModeChips = new TextView[2];
    private TextView tvSoundModeDesc;
    private TextView tvSoundName;

    private final String[] scopeKeys = {"city", "province", "nation"};
    private final String[] scopeNames = {"同城", "同省", "全国"};
    private final String[] scopeDescs = {
            "只提醒与你所在城市匹配的警情（适合只关注本地）",
            "提醒你所在省份的警情（推荐，兼顾及时与准确）",
            "提醒全国各地发布的公开警情（范围最大）"
    };
    private final TextView[] scopeChips = new TextView[3];
    private final int[] intervalKeys = {15, 30, 60};
    private final TextView[] intervalChips = new TextView[3];
    private TextView tvScopeDesc;

    private static class PermRow {
        TextView status;
        TextView action;
    }

    private PermRow rowNotif, rowLoc, rowFull, rowBattery;
    private boolean rendering = false;

    private int d(float v) {
        return Ui.dp(this, v);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Ui.BG);
        getWindow().setNavigationBarColor(Ui.BG);
        buildUi();
    }

    private void buildUi() {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setBackgroundColor(Ui.BG);
        LinearLayout root = Ui.col(this);
        root.setPadding(d(18), d(10), d(18), d(30));
        sv.addView(root, new ScrollView.LayoutParams(Ui.MP, Ui.WC));
        setContentView(sv);

        // 顶栏
        LinearLayout top = Ui.row(this);
        FrameLayout backWrap = new FrameLayout(this);
        backWrap.setBackground(Ui.ripple(0x33FFFFFF, Ui.rd(0x14FFFFFF, 100, this)));
        ImageView back = Ui.icon(this, R.drawable.ic_back, 22, Ui.TEXT);
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(d(22), d(22));
        blp.gravity = Gravity.CENTER;
        backWrap.addView(back, blp);
        backWrap.setOnClickListener(v -> finish());
        top.addView(backWrap, new LinearLayout.LayoutParams(d(40), d(40)));
        TextView title = Ui.bold(this, "设置", 19, Ui.TEXT);
        title.setPadding(d(12), 0, 0, 0);
        top.addView(title);
        root.addView(top);

        // 推送范围
        LinearLayout scopeCard = card(root);
        scopeCard.addView(sectionTitle("推送范围", "决定哪些地区的警情会触发安珀警报"));
        LinearLayout scopeRow = Ui.row(this);
        scopeRow.setPadding(0, d(12), 0, 0);
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView chip = Ui.bold(this, scopeNames[i], 14, Ui.TEXT);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(0, d(11), 0, d(11));
            LinearLayout.LayoutParams lp = Ui.lp(0, Ui.WC, 1f);
            lp.setMargins(i == 0 ? 0 : d(5), 0, i == 2 ? 0 : d(5), 0);
            chip.setLayoutParams(lp);
            chip.setClickable(true);
            chip.setOnClickListener(v -> {
                Store.setScope(this, scopeKeys[idx]);
                refreshChips();
                notifyConfigChanged();
            });
            scopeChips[i] = chip;
            scopeRow.addView(chip);
        }
        scopeCard.addView(scopeRow);
        tvScopeDesc = Ui.tv(this, "", 12, Ui.TEXT2);
        tvScopeDesc.setPadding(0, d(10), 0, 0);
        scopeCard.addView(tvScopeDesc);

        // 检查频率
        LinearLayout intervalCard = card(root);
        intervalCard.addView(sectionTitle("检查频率", "后台按该频率轮询官方公开页面；Android 系统限制最短约 15 分钟，频率越高耗电越多"));
        LinearLayout intRow = Ui.row(this);
        intRow.setPadding(0, d(12), 0, 0);
        String[] intNames = {"15 分钟", "30 分钟", "60 分钟"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView chip = Ui.bold(this, intNames[i], 14, Ui.TEXT);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(0, d(11), 0, d(11));
            LinearLayout.LayoutParams lp = Ui.lp(0, Ui.WC, 1f);
            lp.setMargins(i == 0 ? 0 : d(5), 0, i == 2 ? 0 : d(5), 0);
            chip.setLayoutParams(lp);
            chip.setClickable(true);
            chip.setOnClickListener(v -> {
                Store.setIntervalMin(this, intervalKeys[idx]);
                refreshChips();
                notifyConfigChanged();
            });
            intervalChips[i] = chip;
            intRow.addView(chip);
        }
        intervalCard.addView(intRow);

        // 警报方式
        LinearLayout alarmCard = card(root);
        alarmCard.addView(sectionTitle("警报方式", "收到新警情时全屏弹出警报页，并按以下设置响铃、振动"));
        alarmCard.addView(makeSwitchRow("警报声音", "开启后按下方「响铃方式」提醒，直到关闭警报", true));
        alarmCard.addView(dividerRow());
        alarmCard.addView(makeSwitchRow("振动提醒", "按“长振-短停”节奏持续振动", false));
        alarmCard.addView(dividerRow());
        alarmCard.addView(sectionTitle("响铃方式", "两种铃声均走系统闹钟音量通道，手机静音时也会响"));
        LinearLayout smRow = Ui.row(this);
        smRow.setPadding(0, d(12), 0, 0);
        for (int i = 0; i < 2; i++) {
            final int idx = i;
            TextView chip = Ui.bold(this, soundModeNames[i], 14, Ui.TEXT);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(0, d(11), 0, d(11));
            LinearLayout.LayoutParams lp = Ui.lp(0, Ui.WC, 1f);
            lp.setMargins(i == 0 ? 0 : d(5), 0, i == 0 ? d(5) : 0, 0);
            chip.setLayoutParams(lp);
            chip.setClickable(true);
            chip.setOnClickListener(v -> {
                Store.setSoundMode(this, soundModeKeys[idx]);
                refreshSoundMode();
            });
            soundModeChips[i] = chip;
            smRow.addView(chip);
        }
        alarmCard.addView(smRow);
        tvSoundModeDesc = Ui.tv(this, "", 12, Ui.TEXT2);
        tvSoundModeDesc.setPadding(0, d(10), 0, 0);
        tvSoundModeDesc.setLineSpacing(0, 1.25f);
        alarmCard.addView(tvSoundModeDesc);

        tvSoundName = Ui.medium(this, "", 13, Ui.TEXT2);
        tvSoundName.setPadding(0, d(12), 0, 0);
        alarmCard.addView(tvSoundName);
        TextView pick = Ui.medium(this, "选择系统闹钟铃声", 13, Ui.AMBER);
        pick.setGravity(Gravity.CENTER);
        pick.setPadding(0, d(10), 0, d(10));
        pick.setBackground(Ui.ripple(0x33FFB300, Ui.rd(0x1FFFB300, 12, this)));
        pick.setClickable(true);
        LinearLayout.LayoutParams plp = Ui.lp(Ui.MP, Ui.WC);
        plp.setMargins(0, d(8), 0, 0);
        alarmCard.addView(pick, plp);
        pick.setOnClickListener(v -> pickAlarmRingtone());

        // 权限与系统设置
        LinearLayout permCard = card(root);
        permCard.addView(sectionTitle("权限与系统设置", "以下权限用于保证警报能正常送达和弹出"));
        rowNotif = makePermRow(permCard, "通知权限", "接收安珀警报通知与常驻守护状态", true);
        rowLoc = makePermRow(permCard, "定位权限", "匹配附近警情并估算与你的距离", true);
        rowFull = makePermRow(permCard, "锁屏全屏提醒", "锁屏时直接弹出警报页（Android 14 及以上需单独允许）", true);
        rowBattery = makePermRow(permCard, "电池优化白名单", "加入白名单可降低后台守护被系统清理的概率", false);

        rowNotif.action.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, REQ_SETTINGS);
            } else {
                openNotificationSettings();
            }
        });
        rowLoc.action.setOnClickListener(v -> {
            if (!LocationHelper.hasPermission(this)) {
                requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_SETTINGS);
            } else {
                openAppDetails();
            }
        });
        rowFull.action.setOnClickListener(v -> {
            try {
                if (Build.VERSION.SDK_INT >= 34) {
                    startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + getPackageName())));
                } else {
                    openNotificationSettings();
                }
            } catch (Exception e) {
                openNotificationSettings();
            }
        });
        rowBattery.action.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception e) {
                try {
                    startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
                } catch (Exception ignored) {
                }
            }
        });

        // 关于
        LinearLayout about = card(root);
        about.addView(sectionTitle("关于安珀警报", "版本 " + versionName()));
        TextView ab = Ui.tv(this,
                "本应用是个人公益项目，不是公安部官方应用，也未接入公安内网或“团圆”系统。\n\n"
                        + "警情数据来自“公安部儿童失踪信息紧急发布平台”官方微博在新浪新闻的公开页面，约每 15 分钟起轮询一次；受网络与页面更新影响，提醒可能晚于警方和系统级渠道，内容也可能存在截断或识别偏差，请以官方发布为准。\n\n"
                        + "按照“团圆”系统的公开推送原则：失踪 1 小时内推送半径约 100 公里，2 小时约 200 公里，3 小时约 300 公里，超过 3 小时约 500 公里。本应用默认按“同省”范围提醒。\n\n"
                        + "发现儿童走失请立即拨打 110 报警，无需等待 24 小时。", 13, Ui.TEXT2);
        ab.setPadding(0, d(10), 0, 0);
        ab.setLineSpacing(0, 1.35f);
        about.addView(ab);

        refreshChips();
        refreshSoundMode();
        refreshPermRows();
    }

    private LinearLayout card(LinearLayout parent) {
        LinearLayout card = Ui.col(this);
        card.setPadding(d(16), d(16), d(16), d(16));
        card.setBackground(Ui.rd(Ui.SURFACE, 18, this));
        LinearLayout.LayoutParams lp = Ui.lp(Ui.MP, Ui.WC);
        lp.setMargins(0, d(14), 0, 0);
        parent.addView(card, lp);
        return card;
    }

    private View sectionTitle(String title, String desc) {
        LinearLayout col = Ui.col(this);
        col.addView(Ui.bold(this, title, 16, Ui.TEXT));
        TextView dv = Ui.tv(this, desc, 12, Ui.TEXT2);
        dv.setPadding(0, d(4), 0, 0);
        dv.setLineSpacing(0, 1.25f);
        col.addView(dv);
        return col;
    }

    private View makeSwitchRow(String title, String desc, boolean isSound) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, d(14), 0, d(2));
        LinearLayout col = Ui.col(this);
        col.addView(Ui.medium(this, title, 15, Ui.TEXT));
        TextView dv = Ui.tv(this, desc, 12, Ui.TEXT2);
        dv.setPadding(0, d(3), 0, 0);
        col.addView(dv);
        row.addView(col, Ui.lp(0, Ui.WC, 1f));

        Switch sw = new Switch(this);
        sw.setShowText(false);
        boolean initialChecked = isSound ? Store.isSoundOn(this) : Store.isVibrateOn(this);
        sw.setChecked(initialChecked);
        sw.setThumbTintList(android.content.res.ColorStateList.valueOf(initialChecked ? Ui.AMBER : 0xFF8A8178));
        sw.setTrackTintList(android.content.res.ColorStateList.valueOf(0x33FFFFFF));
        sw.setOnCheckedChangeListener((buttonView, checked) -> {
            if (isSound) Store.setSoundOn(this, checked);
            else Store.setVibrateOn(this, checked);
            ((Switch) buttonView).setThumbTintList(android.content.res.ColorStateList.valueOf(checked ? Ui.AMBER : 0xFF8A8178));
        });
        row.addView(sw);
        return row;
    }

    private View dividerRow() {
        View v = new View(this);
        v.setBackgroundColor(0x14FFFFFF);
        LinearLayout.LayoutParams lp = Ui.lp(Ui.MP, d(1));
        lp.setMargins(0, d(12), 0, 0);
        v.setLayoutParams(lp);
        return v;
    }

    private PermRow makePermRow(LinearLayout parent, String title, String desc, boolean divider) {
        if (divider) {
            View v = dividerRow();
            parent.addView(v);
        }
        PermRow pr = new PermRow();
        LinearLayout row = Ui.row(this);
        row.setPadding(0, d(13), 0, d(1));
        LinearLayout col = Ui.col(this);
        col.addView(Ui.medium(this, title, 15, Ui.TEXT));
        TextView dv = Ui.tv(this, desc, 12, Ui.TEXT2);
        dv.setPadding(0, d(3), 0, 0);
        col.addView(dv);
        row.addView(col, Ui.lp(0, Ui.WC, 1f));

        LinearLayout right = Ui.col(this);
        right.setGravity(Gravity.END);
        pr.status = Ui.medium(this, "—", 12, Ui.GREEN);
        right.addView(pr.status);
        pr.action = Ui.medium(this, "去设置", 12, Ui.AMBER);
        pr.action.setPadding(d(10), d(6), d(10), d(6));
        pr.action.setBackground(Ui.ripple(0x33FFB300, Ui.rd(0x1FFFB300, 100, this)));
        pr.action.setClickable(true);
        LinearLayout.LayoutParams alp = Ui.lp(Ui.WC, Ui.WC);
        alp.setMargins(0, d(4), 0, 0);
        right.addView(pr.action, alp);
        row.addView(right);
        parent.addView(row);
        return pr;
    }

    private void refreshChips() {
        String scope = Store.getScope(this);
        for (int i = 0; i < 3; i++) {
            boolean sel = scopeKeys[i].equals(scope);
            scopeChips[i].setBackground(sel
                    ? Ui.ripple(0x33000000, Ui.rd(Ui.AMBER, 12, this))
                    : Ui.ripple(0x22FFFFFF, Ui.rd(Ui.SURFACE2, 12, this)));
            scopeChips[i].setTextColor(sel ? Ui.INK : Ui.TEXT2);
            if (sel && tvScopeDesc != null) tvScopeDesc.setText(scopeDescs[i]);
        }
        int interval = Store.getIntervalMin(this);
        for (int i = 0; i < 3; i++) {
            boolean sel = intervalKeys[i] == interval;
            intervalChips[i].setBackground(sel
                    ? Ui.ripple(0x33000000, Ui.rd(Ui.AMBER, 12, this))
                    : Ui.ripple(0x22FFFFFF, Ui.rd(Ui.SURFACE2, 12, this)));
            intervalChips[i].setTextColor(sel ? Ui.INK : Ui.TEXT2);
        }
        refreshSoundMode();
    }

    private void refreshSoundMode() {
        String mode = Store.getSoundMode(this);
        for (int i = 0; i < 2; i++) {
            boolean sel = soundModeKeys[i].equals(mode);
            soundModeChips[i].setBackground(sel
                    ? Ui.ripple(0x33000000, Ui.rd(Ui.AMBER, 12, this))
                    : Ui.ripple(0x22FFFFFF, Ui.rd(Ui.SURFACE2, 12, this)));
            soundModeChips[i].setTextColor(sel ? Ui.INK : Ui.TEXT2);
            if (sel && tvSoundModeDesc != null) tvSoundModeDesc.setText(soundModeDescs[i]);
        }
        if (tvSoundName != null) tvSoundName.setText("当前闹钟铃声：" + currentAlarmSoundName());
    }

    private String currentAlarmSoundName() {
        try {
            String saved = Store.getAlarmSoundUri(this);
            if (TextUtils.isEmpty(saved)) return "跟随系统默认闹钟铃声";
            Ringtone r = RingtoneManager.getRingtone(this, Uri.parse(saved));
            String t = r == null ? null : r.getTitle(this);
            return TextUtils.isEmpty(t) ? "已选择的系统闹钟铃声" : t;
        } catch (Exception e) {
            return "跟随系统默认闹钟铃声";
        }
    }

    private void pickAlarmRingtone() {
        try {
            Intent i = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER);
            i.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM);
            i.putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "选择系统闹钟铃声");
            i.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true);
            i.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false);
            i.putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM));
            String saved = Store.getAlarmSoundUri(this);
            Uri existing = TextUtils.isEmpty(saved)
                    ? RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM)
                    : Uri.parse(saved);
            if (existing != null) i.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existing);
            startActivityForResult(i, REQ_RINGTONE);
        } catch (Exception e) {
            Toast.makeText(this, "系统未提供铃声选择器", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_RINGTONE && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
            String def = String.valueOf(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM));
            String defActual = String.valueOf(RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM));
            if (uri == null || uri.toString().equals(def) || uri.toString().equals(defActual)) {
                Store.setAlarmSoundUri(this, "");
            } else {
                Store.setAlarmSoundUri(this, uri.toString());
            }
            refreshSoundMode();
        }
    }

    private void refreshPermRows() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        boolean notif = nm == null || nm.areNotificationsEnabled();
        setPerm(rowNotif, notif, notif ? "已开启" : "未开启", "已开启", "去开启");

        boolean loc = LocationHelper.hasPermission(this);
        setPerm(rowLoc, loc, loc ? "已授权" : "未授权", "已授权", "去授权");

        boolean full = true;
        if (Build.VERSION.SDK_INT >= 34 && nm != null) {
            try {
                full = nm.canUseFullScreenIntent();
            } catch (Exception e) {
                full = true;
            }
        }
        setPerm(rowFull, full, full ? "已允许" : "未允许", "已允许", "去允许");

        boolean battery;
        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            battery = pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        } catch (Exception e) {
            battery = false;
        }
        setPerm(rowBattery, battery, battery ? "已加入白名单" : "未加入", "已加入", "去设置");
    }

    private void setPerm(PermRow pr, boolean ok, String okText, String okLabel, String badLabel) {
        if (pr == null) return;
        pr.status.setText(ok ? okText : "待设置");
        pr.status.setTextColor(ok ? Ui.GREEN : Ui.AMBER_LIGHT);
        pr.action.setText(ok ? "管理" : badLabel);
    }

    private void notifyConfigChanged() {
        if (Store.isGuardOn(this)) {
            try {
                Intent i = new Intent(this, GuardService.class);
                i.setAction(GuardService.ACTION_CONFIG_CHANGED);
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(i);
                else startService(i);
            } catch (Exception ignored) {
            }
        } else {
            Toast.makeText(this, "已保存，开启守护后生效", Toast.LENGTH_SHORT).show();
        }
    }

    private void openNotificationSettings() {
        try {
            Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            i.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            startActivity(i);
        } catch (Exception e) {
            openAppDetails();
        }
    }

    private void openAppDetails() {
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
        } catch (Exception ignored) {
        }
    }

    private String versionName() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            return pi.versionName == null ? "1.0.0" : pi.versionName;
        } catch (Exception e) {
            return "1.0.0";
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshPermRows();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        refreshPermRows();
        if (requestCode == REQ_SETTINGS && permissions != null) {
            boolean askedNotif = false;
            for (String p : permissions) {
                if ("android.permission.POST_NOTIFICATIONS".equals(p)) askedNotif = true;
            }
            if (askedNotif && Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
                // 用户拒绝过一次系统弹窗后不会再弹，引导去系统通知设置
                openNotificationSettings();
            }
        }
    }
}
