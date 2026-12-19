package com.amberalert.cn;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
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

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int REQ_PERMS = 101;

    private TextView tvStatusTitle, tvStatusSub, tvStatCount, tvStatScope, tvStatUpdated;
    private TextView tvListHeader, tvLoc, tvRefresh;
    private LinearLayout statusCard, listContainer;
    private Switch swGuard;
    private boolean rendering = false;
    private boolean enableAfterNotifyGrant = false;
    private boolean receiverRegistered = false;

    private final BroadcastReceiver updateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refreshUi();
        }
    };

    private int d(float v) {
        return Ui.dp(this, v);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Ui.BG);
        getWindow().setNavigationBarColor(Ui.BG);
        AlertNotifier.ensureChannels(this);

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setBackgroundColor(Ui.BG);
        sv.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        LinearLayout root = Ui.col(this);
        root.setPadding(d(18), d(12), d(18), d(30));
        sv.addView(root, new ScrollView.LayoutParams(Ui.MP, Ui.WC));
        setContentView(sv);

        root.addView(buildHeader());
        root.addView(buildStatusCard());
        root.addView(buildStats());
        root.addView(buildLocationRow());
        root.addView(buildListHeader());
        listContainer = Ui.col(this);
        root.addView(listContainer);
        root.addView(buildInfoCard());
        root.addView(buildActions());

        refreshUi();
        maybeAskPermissions();
        if (LocationHelper.hasPermission(this)) requestLocation(false);
    }

    // ---------------- 界面构建 ----------------

    private View buildHeader() {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, d(6), 0, d(16));

        FrameLayout emblem = new FrameLayout(this);
        emblem.setBackground(Ui.grad(new int[]{0xFFFFD54F, 0xFFFF9800}, GradientDrawable.Orientation.TL_BR, 16, this));
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(d(30), d(30));
        ilp.gravity = Gravity.CENTER;
        emblem.addView(Ui.icon(this, R.drawable.ic_stat_alert, 30, Ui.INK), ilp);
        row.addView(emblem, new LinearLayout.LayoutParams(d(54), d(54)));

        LinearLayout titles = Ui.col(this);
        titles.setPadding(d(12), 0, 0, 0);
        titles.addView(Ui.bold(this, "安珀警报", 25, Ui.TEXT));
        TextView sub = Ui.tv(this, "儿童失踪紧急协查 · 全民守护", 12, Ui.TEXT2);
        sub.setPadding(0, d(2), 0, 0);
        titles.addView(sub);
        row.addView(titles, Ui.lp(0, Ui.WC, 1f));

        TextView settings = Ui.medium(this, "设置", 13, Ui.TEXT);
        settings.setPadding(d(14), d(8), d(14), d(8));
        settings.setBackground(Ui.ripple(0x33FFFFFF, Ui.rdStroke(Ui.SURFACE, 100, Ui.STROKE, 1f, this)));
        settings.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        row.addView(settings);
        return row;
    }

    private View buildStatusCard() {
        statusCard = Ui.row(this);
        statusCard.setPadding(d(18), d(16), d(14), d(16));
        statusCard.setClickable(true);
        statusCard.setFocusable(true);

        LinearLayout texts = Ui.col(this);
        tvStatusTitle = Ui.bold(this, "守护已暂停", 22, Ui.TEXT);
        tvStatusSub = Ui.tv(this, "点击开启守护", 12, Ui.TEXT2);
        tvStatusSub.setPadding(0, d(3), 0, 0);
        tvStatusSub.setLineSpacing(0, 1.2f);
        texts.addView(tvStatusTitle);
        texts.addView(tvStatusSub);
        statusCard.addView(texts, Ui.lp(0, Ui.WC, 1f));

        swGuard = new Switch(this);
        swGuard.setShowText(false);
        swGuard.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (rendering) return;
            onGuardToggleRequested(isChecked);
        });
        statusCard.addView(swGuard);
        statusCard.setOnClickListener(v -> onGuardToggleRequested(!Store.isGuardOn(this)));
        return statusCard;
    }

    private View buildStats() {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, d(10), 0, 0);
        row.setWeightSum(3f);
        TextView v1 = makeStatCard(row, "附近警情", "0 条", 0);
        TextView v2 = makeStatCard(row, "覆盖范围", "同省", 1);
        TextView v3 = makeStatCard(row, "最近更新", "--:--", 2);
        tvStatCount = v1;
        tvStatScope = v2;
        tvStatUpdated = v3;
        return row;
    }

    private TextView makeStatCard(LinearLayout parent, String label, String value, int index) {
        LinearLayout card = Ui.col(this);
        card.setPadding(d(13), d(12), d(10), d(12));
        card.setBackground(Ui.rd(Ui.SURFACE, 16, this));
        TextView tv = Ui.bold(this, value, 17, Ui.TEXT);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        TextView lb = Ui.tv(this, label, 11, Ui.TEXT2);
        lb.setPadding(0, d(3), 0, 0);
        card.addView(tv);
        card.addView(lb);
        LinearLayout.LayoutParams lp = Ui.lp(0, Ui.WC, 1f);
        lp.setMargins(index == 0 ? 0 : d(5), 0, index == 2 ? 0 : d(5), 0);
        parent.addView(card, lp);
        return tv;
    }

    private View buildLocationRow() {
        LinearLayout row = Ui.row(this);
        row.setPadding(d(13), d(11), d(10), d(11));
        row.setBackground(Ui.rd(Ui.SURFACE, 16, this));
        LinearLayout.LayoutParams rowLp = Ui.lp(Ui.MP, Ui.WC);
        rowLp.setMargins(0, d(10), 0, 0);
        row.setLayoutParams(rowLp);

        row.addView(Ui.icon(this, R.drawable.ic_location, 18, Ui.AMBER));

        LinearLayout col = Ui.col(this);
        col.setPadding(d(9), 0, d(8), 0);
        col.addView(Ui.tv(this, "当前位置（用于匹配附近警情与估算距离）", 11, Ui.TEXT2));
        tvLoc = Ui.tv(this, "尚未定位", 13, Ui.TEXT);
        tvLoc.setSingleLine(true);
        tvLoc.setEllipsize(TextUtils.TruncateAt.END);
        tvLoc.setPadding(0, d(2), 0, 0);
        col.addView(tvLoc);
        row.addView(col, Ui.lp(0, Ui.WC, 1f));

        TextView locate = Ui.medium(this, "重新定位", 12, Ui.AMBER);
        locate.setPadding(d(10), d(7), d(10), d(7));
        locate.setBackground(Ui.ripple(0x33FFB300, Ui.rd(0x1FFFB300, 100, this)));
        locate.setOnClickListener(v -> {
            if (!LocationHelper.hasPermission(this)) {
                requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_PERMS);
                return;
            }
            tvLoc.setText("正在定位…");
            requestLocation(true);
        });
        row.addView(locate);
        return row;
    }

    private View buildListHeader() {
        LinearLayout row = Ui.row(this);
        LinearLayout.LayoutParams lp = Ui.lp(Ui.MP, Ui.WC);
        lp.setMargins(0, d(20), 0, d(10));
        row.setLayoutParams(lp);

        tvListHeader = Ui.bold(this, "附近警情", 17, Ui.TEXT);
        row.addView(tvListHeader, Ui.lp(0, Ui.WC, 1f));

        tvRefresh = Ui.medium(this, "立即刷新", 12, Ui.AMBER);
        tvRefresh.setPadding(d(12), d(7), d(12), d(7));
        tvRefresh.setBackground(Ui.ripple(0x33FFB300, Ui.rd(0x1FFFB300, 100, this)));
        tvRefresh.setOnClickListener(v -> manualRefresh());
        row.addView(tvRefresh);
        return row;
    }

    private View buildInfoCard() {
        LinearLayout card = Ui.row(this);
        card.setPadding(d(14), d(13), d(14), d(13));
        card.setBackground(Ui.rd(Ui.SURFACE, 16, this));
        LinearLayout.LayoutParams lp = Ui.lp(Ui.MP, Ui.WC);
        lp.setMargins(0, d(14), 0, 0);
        card.setLayoutParams(lp);
        card.setGravity(Gravity.TOP);

        card.addView(Ui.icon(this, R.drawable.ic_info, 18, Ui.AMBER));
        LinearLayout col = Ui.col(this);
        col.setPadding(d(10), 0, 0, 0);
        col.addView(Ui.medium(this, "数据来源与说明", 13, Ui.TEXT));
        TextView body = Ui.tv(this,
                "警情来自“公安部儿童失踪信息紧急发布平台”官方微博的公开页面，本应用为非官方公益工具，未接入公安内网或“团圆”系统；后台每 15 分钟起轮询一次，可能晚于系统级预警。如发现线索，请先确保自身安全并立即拨打 110。",
                12, Ui.TEXT2);
        body.setPadding(0, d(5), 0, 0);
        body.setLineSpacing(0, 1.3f);
        col.addView(body);
        card.addView(col, Ui.lp(0, Ui.WC, 1f));
        return card;
    }

    private View buildActions() {
        TextView demo = Ui.outlineButton(this, "模拟警报（演练）", Ui.AMBER_LIGHT, 0x88FFB300);
        LinearLayout.LayoutParams lp = Ui.lp(Ui.MP, Ui.WC);
        lp.setMargins(0, d(16), 0, 0);
        demo.setLayoutParams(lp);
        demo.setBackground(Ui.ripple(0x33FFB300, Ui.rdStroke(0x22FFB300, 15, 0x88FFB300, 1.2f, this)));
        demo.setOnClickListener(v -> simulateAlert());
        return demo;
    }

    // ---------------- 数据渲染 ----------------

    private void refreshUi() {
        boolean on = Store.isGuardOn(this);
        int interval = Store.getIntervalMin(this);
        String scope = Store.scopeLabel(this);

        rendering = true;
        swGuard.setChecked(on);
        rendering = false;

        if (on) {
            Drawable activeBg = Ui.grad(new int[]{0xFFFFD54F, 0xFFFF9800}, GradientDrawable.Orientation.TL_BR, 22, this);
            statusCard.setBackground(Ui.ripple(0x33000000, activeBg));
            tvStatusTitle.setText("守护中");
            tvStatusTitle.setTextColor(Ui.INK);
            tvStatusSub.setText("每 " + interval + " 分钟检查 · 范围：" + scope + " · 点击可暂停");
            tvStatusSub.setTextColor(0xCC1B1206);
            swGuard.setThumbTintList(ColorStateList.valueOf(0xFFFFFFFF));
            swGuard.setTrackTintList(ColorStateList.valueOf(0x66000000));
        } else {
            Drawable bg = Ui.rdStroke(Ui.SURFACE, 22, Ui.STROKE, 1.2f, this);
            statusCard.setBackground(Ui.ripple(0x22FFFFFF, bg));
            tvStatusTitle.setText("守护已暂停");
            tvStatusTitle.setTextColor(Ui.TEXT);
            tvStatusSub.setText("点击开启守护，自动关注身边公开的儿童失踪警情");
            tvStatusSub.setTextColor(Ui.TEXT2);
            swGuard.setThumbTintList(ColorStateList.valueOf(0xFF8A8178));
            swGuard.setTrackTintList(ColorStateList.valueOf(0x33FFFFFF));
        }

        List<AlertItem> all = Store.getAlerts(this);
        List<AlertItem> shown = new ArrayList<>();
        for (AlertItem it : all) {
            if (Store.inScope(this, it)) shown.add(it);
        }
        shown.sort((a, b) -> Long.compare(b.timestamp, a.timestamp));

        tvStatCount.setText(shown.size() + " 条");
        tvStatScope.setText(scope);
        long lf = Store.getLastFetch(this);
        if (lf <= 0) {
            tvStatUpdated.setText("--:--");
        } else {
            SimpleDateFormat day = new SimpleDateFormat("yyyyMMdd", Locale.CHINA);
            String f = day.format(new Date(lf)).equals(day.format(new Date()))
                    ? new SimpleDateFormat("HH:mm", Locale.CHINA).format(new Date(lf))
                    : new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(new Date(lf));
            tvStatUpdated.setText(f);
        }

        if (Store.hasLocation(this)) {
            String addr = Store.getLocAddress(this);
            if (addr == null || addr.isEmpty()) addr = "已定位";
            String prov = Store.getRegionProvince(this);
            String city = Store.getRegionCity(this);
            if (prov != null && !prov.isEmpty() && !addr.contains(prov)) {
                addr = prov + (city == null || city.isEmpty() ? "" : city) + " · " + addr;
            }
            tvLoc.setText(addr);
        } else {
            tvLoc.setText("尚未定位，点击右侧「重新定位」");
        }

        tvListHeader.setText("附近警情 · " + scope + "（" + shown.size() + "）");
        tvRefresh.setText(GuardService.checking ? "刷新中…" : "立即刷新");

        listContainer.removeAllViews();
        if (shown.isEmpty()) {
            listContainer.addView(buildEmptyState());
        } else {
            int max = Math.min(shown.size(), 30);
            for (int i = 0; i < max; i++) {
                listContainer.addView(buildAlertCard(shown.get(i)));
            }
            if (shown.size() > max) {
                TextView more = Ui.tv(this, "仅显示最近 " + max + " 条，共 " + shown.size() + " 条", 12, Ui.TEXT3);
                more.setGravity(Gravity.CENTER);
                more.setPadding(0, d(6), 0, d(4));
                listContainer.addView(more);
            }
        }
    }

    private View buildEmptyState() {
        LinearLayout box = Ui.col(this);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(d(20), d(28), d(20), d(28));
        box.setBackground(Ui.rd(Ui.SURFACE, 18, this));
        ImageView ic = Ui.icon(this, R.drawable.ic_bell, 30, Ui.TEXT3);
        box.addView(ic);
        TextView t1 = Ui.medium(this, "暂无符合范围的警情", 15, Ui.TEXT2);
        t1.setPadding(0, d(10), 0, 0);
        t1.setGravity(Gravity.CENTER);
        box.addView(t1);
        TextView t2 = Ui.tv(this, "点击「立即刷新」获取官方公开警情，或在设置中调整推送范围", 12, Ui.TEXT3);
        t2.setPadding(0, d(6), 0, 0);
        t2.setGravity(Gravity.CENTER);
        box.addView(t2);
        return box;
    }

    private View buildAlertCard(AlertItem it) {
        LinearLayout card = Ui.col(this);
        card.setPadding(d(16), d(14), d(16), d(14));
        card.setBackground(Ui.ripple(0x22FFFFFF, Ui.rd(Ui.SURFACE, 18, this)));
        LinearLayout.LayoutParams lp = Ui.lp(Ui.MP, Ui.WC);
        lp.setMargins(0, 0, 0, d(10));
        card.setLayoutParams(lp);
        card.setClickable(true);

        LinearLayout top = Ui.row(this);
        boolean fresh = it.timestamp > 0 && System.currentTimeMillis() - it.timestamp < 24L * 3600L * 1000L;
        top.addView(Ui.pill(this, fresh ? "紧急协查" : "历史协查", fresh ? 0xFFFFFFFF : Ui.TEXT2, fresh ? Ui.RED : 0x22FFFFFF));
        if (it.regionLabel != null && !it.regionLabel.isEmpty()) {
            TextView rp = Ui.pill(this, it.regionLabel, Ui.AMBER_LIGHT, 0x1FFFB300);
            LinearLayout.LayoutParams rlp = Ui.lp(Ui.WC, Ui.WC);
            rlp.setMargins(d(6), 0, 0, 0);
            top.addView(rp, rlp);
        }
        View sp = new View(this);
        top.addView(sp, Ui.lp(0, 1, 1f));
        top.addView(Ui.tv(this, AlertItem.relTime(it.timestamp), 11, Ui.TEXT3));
        card.addView(top);

        TextView name = Ui.bold(this, "急寻 " + it.name, 18, Ui.TEXT);
        name.setPadding(0, d(10), 0, 0);
        card.addView(name);

        StringBuilder meta = new StringBuilder();
        if (it.ageGender != null && !it.ageGender.isEmpty()) meta.append(it.ageGender);
        if (it.distKm >= 0) {
            if (meta.length() > 0) meta.append("  ·  ");
            meta.append("距你约 ").append(AlertItem.fmtDist(it.distKm));
        }
        if (meta.length() > 0) {
            TextView mv = Ui.medium(this, meta.toString(), 12, Ui.AMBER_LIGHT);
            mv.setPadding(0, d(3), 0, 0);
            card.addView(mv);
        }

        if (it.address != null && !it.address.isEmpty()) {
            TextView addr = Ui.tv(this, it.address, 13, Ui.TEXT2);
            addr.setPadding(0, d(6), 0, 0);
            addr.setMaxLines(2);
            addr.setEllipsize(TextUtils.TruncateAt.END);
            card.addView(addr);
        }

        LinearLayout bottom = Ui.row(this);
        bottom.setPadding(0, d(10), 0, 0);
        bottom.addView(Ui.tv(this, it.time, 11, Ui.TEXT3), Ui.lp(0, Ui.WC, 1f));
        bottom.addView(Ui.medium(this, "查看详情 ›", 12, Ui.AMBER));
        card.addView(bottom);

        card.setOnClickListener(v -> {
            Intent i = new Intent(this, AlertDetailActivity.class);
            i.putExtra(AlertNotifier.EXTRA_ITEM, it.toJson());
            startActivity(i);
        });
        return card;
    }

    // ---------------- 交互逻辑 ----------------

    private void maybeAskPermissions() {
        String notif = "android.permission.POST_NOTIFICATIONS";
        boolean needLoc = !LocationHelper.hasPermission(this);
        boolean needNotif = Build.VERSION.SDK_INT >= 33 && checkSelfPermission(notif) != PackageManager.PERMISSION_GRANTED;
        if (needLoc || needNotif) {
            List<String> req = new ArrayList<>();
            if (needLoc) {
                req.add(Manifest.permission.ACCESS_FINE_LOCATION);
                req.add(Manifest.permission.ACCESS_COARSE_LOCATION);
            }
            if (needNotif) req.add(notif);
            requestPermissions(req.toArray(new String[0]), REQ_PERMS);
        }
    }

    private void onGuardToggleRequested(boolean wantOn) {
        if (wantOn) {
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
                enableAfterNotifyGrant = true;
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, REQ_PERMS);
                refreshUi();
                return;
            }
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null && !nm.areNotificationsEnabled() && Build.VERSION.SDK_INT < 33) {
                Toast.makeText(this, "请先在系统设置中开启本应用的通知权限", Toast.LENGTH_LONG).show();
                refreshUi();
                return;
            }
            enableGuard();
        } else {
            disableGuard();
        }
    }

    private void enableGuard() {
        Store.setGuardOn(this, true);
        Intent i = new Intent(this, GuardService.class);
        i.setAction(GuardService.ACTION_START);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i);
        else startService(i);
        Toast.makeText(this, "已开启守护", Toast.LENGTH_SHORT).show();
        if (LocationHelper.hasPermission(this)) requestLocation(false);
        refreshUi();
    }

    private void disableGuard() {
        Store.setGuardOn(this, false);
        stopService(new Intent(this, GuardService.class));
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(AlertNotifier.ID_GUARD);
        refreshUi();
    }

    private void manualRefresh() {
        if (GuardService.checking) {
            Toast.makeText(this, "正在刷新中，请稍候…", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent i = new Intent(this, GuardService.class);
        i.setAction(GuardService.ACTION_CHECK_NOW);
        try {
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i);
            else startService(i);
        } catch (Exception e) {
            Toast.makeText(this, "无法启动刷新：" + e.getMessage(), Toast.LENGTH_SHORT).show();
            return;
        }
        tvRefresh.setText("刷新中…");
        Toast.makeText(this, "正在获取官方公开警情…", Toast.LENGTH_SHORT).show();
        tvRefresh.postDelayed(this::refreshUi, 1200);
        tvRefresh.postDelayed(this::afterManualRefresh, 6000);
    }

    private void afterManualRefresh() {
        refreshUi();
        String err = Store.getLastError(this);
        if (err != null && !err.isEmpty()) {
            Toast.makeText(this, "刷新失败：" + err, Toast.LENGTH_LONG).show();
            Store.setLastError(this, "");
        }
    }

    private void requestLocation(boolean manual) {
        LocationHelper.refresh(this, (ok, msg) -> {
            refreshUi();
            if (manual) {
                Toast.makeText(this, ok ? "定位成功：" + msg : msg, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void simulateAlert() {
        AlertItem d = new AlertItem();
        d.id = "demo";
        d.demo = true;
        d.name = "王小安";
        d.ageGender = "7岁 · 男孩";
        d.address = "河北省邢台市清河县连庄镇（模拟地点）";
        d.provinceNorm = "河北";
        d.cityNorm = "邢台";
        d.regionLabel = "河北 · 邢台";
        d.timestamp = System.currentTimeMillis();
        d.time = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(new Date());
        d.phone = "110";
        d.text = "【演练】这是一条模拟警情：7岁男孩王小安于今日 16 时许在河北省邢台市清河县连庄镇附近走失，短发，身穿蓝色外套、深色长裤。如有线索，请迅速与警方联系：110。\n\n本条目为应用内演练数据，并非真实儿童失踪信息。";
        AlertRepository.computeDistance(this, d);
        Intent i = new Intent(this, AlertActivity.class);
        i.putExtra(AlertNotifier.EXTRA_ITEM, d.toJson());
        i.putExtra(AlertNotifier.EXTRA_DEMO, true);
        startActivity(i);
    }

    // ---------------- 生命周期 ----------------

    @Override
    protected void onStart() {
        super.onStart();
        if (!receiverRegistered) {
            IntentFilter f = new IntentFilter(GuardService.ACTION_UPDATED);
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(updateReceiver, f, Context.RECEIVER_NOT_EXPORTED);
            else registerReceiver(updateReceiver, f);
            receiverRegistered = true;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshUi();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (receiverRegistered) {
            try {
                unregisterReceiver(updateReceiver);
            } catch (Exception ignored) {
            }
            receiverRegistered = false;
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_PERMS) return;
        boolean locGranted = LocationHelper.hasPermission(this);
        boolean notifGranted = true;
        if (Build.VERSION.SDK_INT >= 33) {
            notifGranted = checkSelfPermission("android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED;
        }
        if (enableAfterNotifyGrant) {
            enableAfterNotifyGrant = false;
            if (notifGranted) enableGuard();
            else Toast.makeText(this, "未授予通知权限，无法开启守护", Toast.LENGTH_LONG).show();
        }
        if (locGranted) requestLocation(false);
        refreshUi();
    }

    @Override
    public void onBackPressed() {
        super.onBackPressed();
    }
}
