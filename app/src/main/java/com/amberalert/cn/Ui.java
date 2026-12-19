package com.amberalert.cn;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 界面基础工具：颜色、圆角背景、常用控件。全部纯代码绘制，不依赖 AndroidX。 */
public class Ui {
    public static final int BG = 0xFF0E0C0A;
    public static final int SURFACE = 0xFF1B1714;
    public static final int SURFACE2 = 0xFF28211B;
    public static final int AMBER = 0xFFFFB300;
    public static final int AMBER_LIGHT = 0xFFFFD54F;
    public static final int AMBER_DARK = 0xFFFF8F00;
    public static final int RED = 0xFFE53935;
    public static final int RED_DARK = 0xFF9A1414;
    public static final int TEXT = 0xFFF6F1E9;
    public static final int TEXT2 = 0xFFA79F94;
    public static final int TEXT3 = 0xFF6F675E;
    public static final int GREEN = 0xFF4CD07D;
    public static final int INK = 0xFF1B1206;
    public static final int STROKE = 0x1FFFFFFF;

    public static final int MP = ViewGroup.LayoutParams.MATCH_PARENT;
    public static final int WC = ViewGroup.LayoutParams.WRAP_CONTENT;

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static int sp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, c.getResources().getDisplayMetrics()));
    }

    public static GradientDrawable rd(int color, float radiusDp, Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    public static GradientDrawable rdStroke(int fill, float radiusDp, int strokeColor, float strokeDp, Context c) {
        GradientDrawable g = rd(fill, radiusDp, c);
        g.setStroke(dp(c, strokeDp), strokeColor);
        return g;
    }

    public static GradientDrawable grad(int[] colors, GradientDrawable.Orientation o, float radiusDp, Context c) {
        GradientDrawable g = new GradientDrawable(o, colors);
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    public static Drawable ripple(int rippleColor, Drawable content) {
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, null);
    }

    public static TextView tv(Context c, String text, float sizeSp, int color) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.18f);
        return t;
    }

    public static TextView bold(Context c, String text, float sizeSp, int color) {
        TextView t = tv(c, text, sizeSp, color);
        t.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        return t;
    }

    public static TextView medium(Context c, String text, float sizeSp, int color) {
        TextView t = tv(c, text, sizeSp, color);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    public static TextView pill(Context c, String text, int textColor, int bgColor) {
        TextView t = medium(c, text, 11f, textColor);
        t.setPadding(dp(c, 10), dp(c, 4), dp(c, 10), dp(c, 4));
        t.setBackground(rd(bgColor, 100f, c));
        t.setIncludeFontPadding(false);
        return t;
    }

    public static ImageView icon(Context c, int resId, int sizeDp, int tint) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(resId);
        iv.setColorFilter(tint);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp));
        iv.setLayoutParams(lp);
        return iv;
    }

    public static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static LinearLayout.LayoutParams lp(int w, int h, float weight) {
        return new LinearLayout.LayoutParams(w, h, weight);
    }

    public static void margins(View v, int l, int t, int r, int b) {
        ViewGroup.LayoutParams p = v.getLayoutParams();
        if (p instanceof ViewGroup.MarginLayoutParams) {
            ((ViewGroup.MarginLayoutParams) p).setMargins(dp(v.getContext(), l), dp(v.getContext(), t), dp(v.getContext(), r), dp(v.getContext(), b));
        }
    }

    public static View spacer(Context c, int hDp) {
        View v = new View(c);
        v.setLayoutParams(lp(1, dp(c, hDp)));
        return v;
    }

    public static TextView button(Context c, String text, int textColor, int bgColor, float radiusDp) {
        TextView t = bold(c, text, 15f, textColor);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14));
        t.setBackground(ripple(0x33FFFFFF, rd(bgColor, radiusDp, c)));
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    public static TextView outlineButton(Context c, String text, int textColor, int strokeColor) {
        TextView t = bold(c, text, 15f, textColor);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 16), dp(c, 13), dp(c, 16), dp(c, 13));
        t.setBackground(ripple(0x33FFFFFF, rdStroke(0x00000000, radiusDp(c), strokeColor, 1.2f, c)));
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    public static float radiusDp(Context c) {
        return 14f;
    }

    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(0x14FFFFFF);
        v.setLayoutParams(lp(MP, dp(c, 1)));
        return v;
    }
}
