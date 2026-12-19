package com.amberalert.cn;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AlertDetailActivity extends Activity {
    private AlertItem item;
    private LinearLayout photoSection, photoRow;
    private TextView bodyView, distanceView;
    private final ExecutorService pool = Executors.newFixedThreadPool(2);
    private boolean destroyed = false;

    private int d(float v) {
        return Ui.dp(this, v);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Ui.BG);
        getWindow().setNavigationBarColor(Ui.BG);

        String json = getIntent().getStringExtra(AlertNotifier.EXTRA_ITEM);
        if (json != null && !json.isEmpty()) {
            item = AlertItem.fromJson(json);
        } else {
            String id = getIntent().getStringExtra("id");
            item = id == null ? null : Store.findAlert(this, id);
        }
        if (item == null) {
            finish();
            return;
        }
        AlertItem cached = Store.findAlert(this, item.id);
        if (cached != null) {
            if (cached.images != null && !cached.images.isEmpty()) item.images = cached.images;
            if (cached.distKm >= 0 && item.distKm < 0) item.distKm = cached.distKm;
            if (cached.hasGeo()) { item.lat = cached.lat; item.lon = cached.lon; }
            if (cached.text != null && cached.text.length() > item.text.length()) item.text = cached.text;
        }
        buildUi();
        loadDetail();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (distanceView != null) updateDistance();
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

        TextView title = Ui.bold(this, "警情详情", 19, Ui.TEXT);
        title.setPadding(d(12), 0, 0, 0);
        top.addView(title, Ui.lp(0, Ui.WC, 1f));

        TextView share = Ui.medium(this, "转发扩散", 13, Ui.AMBER);
        share.setPadding(d(14), d(8), d(14), d(8));
        share.setBackground(Ui.ripple(0x33FFB300, Ui.rd(0x1FFFB300, 100, this)));
        share.setOnClickListener(v -> shareIt());
        top.addView(share);
        root.addView(top);

        if (item.demo) {
            TextView demo = Ui.medium(this, "演练模拟数据 · 非真实警情", 12, Ui.INK);
            demo.setGravity(Gravity.CENTER);
            demo.setPadding(d(12), d(8), d(12), d(8));
            demo.setBackground(Ui.rd(Ui.AMBER, 12, this));
            LinearLayout.LayoutParams dlp = Ui.lp(Ui.MP, Ui.WC);
            dlp.setMargins(0, d(12), 0, 0);
            root.addView(demo, dlp);
        }

        // 红色头部卡片
        LinearLayout head = Ui.col(this);
        head.setPadding(d(18), d(18), d(18), d(18));
        head.setBackground(Ui.grad(new int[]{0xFFB71C1C, 0xFFE53935}, GradientDrawable.Orientation.TL_BR, 22, this));
        LinearLayout.LayoutParams hlp = Ui.lp(Ui.MP, Ui.WC);
        hlp.setMargins(0, d(14), 0, 0);
        root.addView(head, hlp);

        LinearLayout chipRow = Ui.row(this);
        chipRow.addView(Ui.pill(this, "儿童失踪紧急发布", 0xFFB71C1C, 0xFFFFFFFF));
        if (item.regionLabel != null && !item.regionLabel.isEmpty()) {
            TextView rp = Ui.pill(this, item.regionLabel, 0xFFFFFFFF, 0x33FFFFFF);
            LinearLayout.LayoutParams rlp = Ui.lp(Ui.WC, Ui.WC);
            rlp.setMargins(d(6), 0, 0, 0);
            chipRow.addView(rp, rlp);
        }
        head.addView(chipRow);

        TextView name = Ui.bold(this, "急寻 " + item.name, 28, 0xFFFFFFFF);
        name.setPadding(0, d(12), 0, 0);
        head.addView(name);

        StringBuilder meta = new StringBuilder();
        if (item.ageGender != null && !item.ageGender.isEmpty()) meta.append(item.ageGender);
        if (meta.length() > 0) {
            TextView mv = Ui.medium(this, meta.toString(), 14, 0xFFFFE0B2);
            mv.setPadding(0, d(4), 0, 0);
            head.addView(mv);
        }
        String timeLine = "发布：" + item.time + (item.timestamp > 0 ? "（" + AlertItem.relTime(item.timestamp) + "）" : "");
        TextView tvTime = Ui.tv(this, timeLine, 12, 0xCCFFFFFF);
        tvTime.setPadding(0, d(8), 0, 0);
        head.addView(tvTime);

        // 照片区域（懒显示）
        photoSection = Ui.col(this);
        photoSection.setVisibility(View.GONE);
        LinearLayout.LayoutParams pslp = Ui.lp(Ui.MP, Ui.WC);
        pslp.setMargins(0, d(14), 0, 0);
        root.addView(photoSection, pslp);

        photoRow = Ui.col(this);
        photoSection.addView(photoRow);

        if (item.images != null && !item.images.isEmpty()) {
            renderPhotos();
        }

        // 警情内容
        LinearLayout bodyCard = sectionCard();
        bodyCard.addView(Ui.medium(this, "警情内容", 13, Ui.TEXT2));
        bodyView = Ui.tv(this, item.text == null ? "" : item.text, 15, Ui.TEXT);
        bodyView.setPadding(0, d(8), 0, 0);
        bodyView.setLineSpacing(0, 1.4f);
        bodyView.setTextIsSelectable(true);
        bodyCard.addView(bodyView);
        if (item.url != null && !item.url.isEmpty() && !item.demo) {
            TextView src = Ui.medium(this, "查看官方微博原文 ›", 13, Ui.AMBER);
            src.setPadding(0, d(12), 0, 0);
            src.setOnClickListener(v -> {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(item.url)));
                } catch (Exception ignored) {
                }
            });
            bodyCard.addView(src);
        }
        root.addView(bodyCard);

        // 地点与距离
        LinearLayout locCard = sectionCard();
        locCard.addView(Ui.medium(this, "走失地点", 13, Ui.TEXT2));
        LinearLayout locRow = Ui.row(this);
        locRow.setGravity(Gravity.TOP);
        locRow.setPadding(0, d(8), 0, 0);
        locRow.addView(Ui.icon(this, R.drawable.ic_location, 18, Ui.AMBER));
        TextView addr = Ui.tv(this, item.address == null || item.address.isEmpty() ? "官方通报未注明具体地址" : item.address, 15, Ui.TEXT);
        addr.setPadding(d(6), 0, 0, 0);
        addr.setLineSpacing(0, 1.3f);
        locRow.addView(addr, Ui.lp(0, Ui.WC, 1f));
        locCard.addView(locRow);

        distanceView = Ui.medium(this, "", 13, Ui.AMBER_LIGHT);
        distanceView.setPadding(0, d(10), 0, 0);
        locCard.addView(distanceView);
        updateDistance();
        root.addView(locCard);

        // 温馨提示
        LinearLayout tip = Ui.col(this);
        tip.setPadding(d(15), d(14), d(15), d(14));
        tip.setBackground(Ui.rd(0x1FFFB300, 18, this));
        LinearLayout.LayoutParams tlp = Ui.lp(Ui.MP, Ui.WC);
        tlp.setMargins(0, d(12), 0, 0);
        root.addView(tip, tlp);
        tip.addView(Ui.medium(this, "温馨提示", 13, Ui.AMBER_LIGHT));
        TextView tipBody = Ui.tv(this,
                "如发现疑似走失儿童或可疑人员，请先确保自身安全，切勿贸然上前或拍照惊扰；记住其体貌、衣着、去向和交通工具特征，立即拨打 110 或联系办案民警。也请勿转发未经官方确认的消息。",
                13, 0xE6FFE0B2);
        tipBody.setPadding(0, d(6), 0, 0);
        tipBody.setLineSpacing(0, 1.35f);
        tip.addView(tipBody);

        // 操作按钮
        boolean hasPhone = item.phone != null && !item.phone.isEmpty() && !"110".equals(item.phone);
        if (hasPhone) {
            TextView call = Ui.button(this, "联系办案民警  " + item.phone, 0xFFFFFFFF, Ui.RED, 16);
            LinearLayout.LayoutParams clp = Ui.lp(Ui.MP, Ui.WC);
            clp.setMargins(0, d(18), 0, 0);
            root.addView(call, clp);
            call.setOnClickListener(v -> dial(item.phone));
        }
        TextView call110 = hasPhone
                ? Ui.outlineButton(this, "拨打 110 报警", Ui.AMBER_LIGHT, 0xAAFFB300)
                : Ui.button(this, "拨打 110 报警", 0xFFFFFFFF, Ui.RED, 16);
        LinearLayout.LayoutParams c110lp = Ui.lp(Ui.MP, Ui.WC);
        c110lp.setMargins(0, d(hasPhone ? 10 : 18), 0, 0);
        root.addView(call110, c110lp);
        call110.setOnClickListener(v -> dial("110"));

        TextView shareBtn = Ui.outlineButton(this, "转发协查，让更多人看到", Ui.TEXT, 0x55FFFFFF);
        LinearLayout.LayoutParams slp = Ui.lp(Ui.MP, Ui.WC);
        slp.setMargins(0, d(10), 0, 0);
        root.addView(shareBtn, slp);
        shareBtn.setOnClickListener(v -> shareIt());
    }

    private LinearLayout sectionCard() {
        LinearLayout card = Ui.col(this);
        card.setPadding(d(16), d(15), d(16), d(15));
        card.setBackground(Ui.rd(Ui.SURFACE, 18, this));
        LinearLayout.LayoutParams lp = Ui.lp(Ui.MP, Ui.WC);
        lp.setMargins(0, d(12), 0, 0);
        card.setLayoutParams(lp);
        return card;
    }

    private void updateDistance() {
        if (distanceView == null) return;
        StringBuilder sb = new StringBuilder();
        if (item.distKm >= 0) {
            sb.append("距你约 ").append(AlertItem.fmtDist(item.distKm)).append("（按双方坐标直线估算）");
        } else if (!Store.hasLocation(this)) {
            sb.append("尚未定位：回到首页点击「重新定位」后可估算与你的距离");
        } else {
            sb.append("与你的距离暂无法估算（该地址未能解析出坐标，或警情地区不在当前范围）");
        }
        distanceView.setText(sb.toString());
    }

    private void renderPhotos() {
        photoSection.setVisibility(View.VISIBLE);
        photoRow.removeAllViews();
        TextView label = Ui.medium(this, "走失儿童照片（来自官方通报）", 13, Ui.TEXT2);
        label.setPadding(0, 0, 0, d(8));
        photoRow.addView(label);

        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout imgs = Ui.row(this);
        for (final String url : item.images) {
            final ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackground(Ui.rd(Ui.SURFACE2, 16, this));
            iv.setClipToOutline(true);
            iv.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), d(16));
                }
            });
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(d(170), d(210));
            ilp.setMargins(0, 0, d(10), 0);
            imgs.addView(iv, ilp);
            pool.execute(() -> {
                Bitmap bmp = HttpUtil.getBitmap(url);
                if (bmp != null && !destroyed) {
                    runOnUiThread(() -> {
                        if (!destroyed) iv.setImageBitmap(bmp);
                    });
                }
            });
        }
        hs.addView(imgs);
        photoRow.addView(hs);
        photoSection.setOnClickListener(v -> {
            // 点击照片区无操作
        });
    }

    private void loadDetail() {
        if (item.demo || item.url == null || item.url.isEmpty()) return;
        if (item.images != null && !item.images.isEmpty()) return; // 已有缓存图片
        pool.execute(() -> {
            try {
                String html = HttpUtil.get(item.url);
                final java.util.List<String> imgs = AlertParser.parseDetailImages(html);
                final String longer = AlertParser.parseDetailText(html);
                if (destroyed) return;
                boolean changed = false;
                if (!imgs.isEmpty()) {
                    item.images = imgs;
                    changed = true;
                }
                if (longer != null && longer.length() > item.text.length() + 4) {
                    item.text = longer;
                    changed = true;
                }
                if (changed) {
                    Store.updateAlert(getApplicationContext(), item);
                    runOnUiThread(() -> {
                        if (destroyed) return;
                        if (!imgs.isEmpty()) renderPhotos();
                        if (longer != null && longer.length() > bodyView.getText().length() + 4) bodyView.setText(longer);
                    });
                }
            } catch (Exception ignored) {
            }
        });
    }

    private void dial(String number) {
        try {
            startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + number)));
        } catch (Exception e) {
            Toast.makeText(this, "无法打开拨号盘，请手动拨打 " + number, Toast.LENGTH_SHORT).show();
        }
    }

    private void shareIt() {
        String text = "【儿童失踪紧急协查】" + item.summary();
        if (item.url != null && !item.url.isEmpty() && !item.demo) text += "\n原文：" + item.url;
        if (item.demo) text = "【演练·模拟数据】" + text;
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, "儿童失踪紧急协查 · 急寻" + item.name);
        i.putExtra(Intent.EXTRA_TEXT, text);
        try {
            startActivity(Intent.createChooser(i, "转发协查"));
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        pool.shutdownNow();
        super.onDestroy();
    }
}
