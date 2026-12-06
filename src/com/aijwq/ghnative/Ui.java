package com.aijwq.ghnative;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 页面里反复出现的几种块：小节卡片、键值行、列表行、空态、加载态。 */
final class Ui {

    static ScrollView scroll(Context c, LinearLayout inner) {
        ScrollView sv = new ScrollView(c);
        sv.setFillViewport(true);
        sv.addView(inner, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return sv;
    }

    static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        int p = T.dp(c, 12);
        l.setPadding(p, p, p, p);
        return l;
    }

    /** 带标题的卡片 */
    static LinearLayout section(Context c, String title) {
        LinearLayout card = T.card(c);
        if (title != null && !title.isEmpty()) {
            TextView h = T.tv(c, title, 13, T.SUB, true);
            card.addView(h);
            View gap = new View(c);
            LinearLayout.LayoutParams gp = T.lp(LinearLayout.LayoutParams.MATCH_PARENT, T.dp(c, 8));
            card.addView(gap, gp);
        }
        return card;
    }

    static void gap(Context c, LinearLayout parent, int h) {
        parent.addView(new View(c), new LinearLayout.LayoutParams(1, T.dp(c, h)));
    }

    static void addCard(Context c, LinearLayout parent, LinearLayout card) {
        LinearLayout.LayoutParams p = T.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.bottomMargin = T.dp(c, 10);
        parent.addView(card, p);
    }

    /** 左标题右数值的一行 */
    static LinearLayout kv(Context c, String k, String v, boolean strong) {
        LinearLayout r = T.row(c);
        TextView kt = T.tv(c, k, 14, T.TEXT, false);
        r.addView(kt, T.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView vt = T.tv(c, v, strong ? 17 : 14, T.TEXT, true);
        r.addView(vt);
        return r;
    }

    /** 三列指标（今日排班顶部用） */
    static LinearLayout metrics(Context c, String[][] items) {
        LinearLayout row = T.row(c);
        for (String[] it : items) {
            LinearLayout box = new LinearLayout(c);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(Gravity.CENTER);
            TextView v = T.tv(c, it[0], 20, T.PRIMARY, true);
            TextView k = T.tv(c, it[1], 11, T.SUB, false);
            box.addView(v);
            box.addView(k);
            row.addView(box, T.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        }
        return row;
    }

    static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(T.LINE);
        v.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, T.dp(c, 1)));
        return v;
    }

    static TextView empty(Context c, String text) {
        TextView t = T.tv(c, text, 13, T.MUT, false);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, T.dp(c, 28), 0, T.dp(c, 28));
        return t;
    }

    static TextView loading(Context c) {
        TextView t = T.tv(c, "加载中…", 13, T.MUT, false);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, T.dp(c, 28), 0, T.dp(c, 28));
        return t;
    }

    static TextView button(Context c, String text, boolean primary) {
        TextView b = T.tv(c, text, 15, primary ? Color.WHITE : T.PRIMARY, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(0, T.dp(c, 12), 0, T.dp(c, 12));
        b.setBackground(T.round(primary ? T.PRIMARY : T.PRIMARY_SOFT, T.dp(c, 10), 0));
        return b;
    }

    private Ui() {}
}