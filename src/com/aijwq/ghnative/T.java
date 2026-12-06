package com.aijwq.ghnative;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 统一的视觉规格：颜色、圆角卡片、字号，全部在这里，别在页面里散写。 */
final class T {
    static final int PRIMARY = 0xFF0E7264;
    static final int PRIMARY_SOFT = 0xFFE6F2F0;
    static final int BG = 0xFFF3F5F7;
    static final int CARD = 0xFFFFFFFF;
    static final int LINE = 0xFFE6EAF0;
    static final int TEXT = 0xFF111827;
    static final int SUB = 0xFF6B7280;
    static final int MUT = 0xFF9AA3AF;
    static final int DANGER = 0xFFC0392B;
    static final int WARN_BG = 0xFFFFF6E5;
    static final int WARN_TX = 0xFF9A6212;

    static int dp(Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics());
    }

    static GradientDrawable round(int color, float radius, int strokeColor) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        d.setCornerRadius(radius);
        if (strokeColor != 0) d.setStroke(1, strokeColor);
        return d;
    }

    static TextView tv(Context c, String text, float sp, int color, boolean bold) {
        TextView v = new TextView(c);
        v.setText(text);
        v.setTextSize(sp);
        v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setLineSpacing(dp(c, 2), 1f);
        return v;
    }

    static LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(round(CARD, dp(c, 14), LINE));
        int p = dp(c, 14);
        l.setPadding(p, p, p, p);
        return l;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(android.view.Gravity.CENTER_VERTICAL);
        return l;
    }

    /** 小圆角标签：任务类型、状态 */
    static TextView chip(Context c, String text, int bg, int fg) {
        TextView v = tv(c, text, 11, fg, false);
        v.setBackground(round(bg, dp(c, 6), 0));
        int px = dp(c, 6), py = dp(c, 2);
        v.setPadding(px, py, px, py);
        return v;
    }

    static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    static LinearLayout.LayoutParams lp(int w, int h, float weight) {
        return new LinearLayout.LayoutParams(w, h, weight);
    }

    static void margin(View v, int l, int t, int r, int b) {
        Object o = v.getLayoutParams();
        if (o instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) o;
            p.setMargins(l, t, r, b);
            v.setLayoutParams(p);
        }
    }

    static int statusColor(String code) {
        if (code == null) return MUT;
        switch (code) {
            case "1":
            case "2":
            case "3":
                return PRIMARY;
            case "休":
            case "R":
                return 0xFF8B5CF6;
            default:
                return 0xFFB45309;
        }
    }

    private T() {}
}