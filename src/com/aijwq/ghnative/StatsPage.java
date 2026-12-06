package com.aijwq.ghnative;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;

/** 统计：本月分配总量、每人的夜班/国假/双休/出勤、洗辊前二、均衡提示。 */
final class StatsPage implements Shell.Page {

    private Context c;
    private LinearLayout host;
    private int year;
    private int month;
    private boolean loading;
    private boolean loaded;

    @Override
    public View build(Context ctx) {
        c = ctx;
        Calendar now = Calendar.getInstance();
        if (year == 0) {
            year = now.get(Calendar.YEAR);
            month = now.get(Calendar.MONTH) + 1;
        }
        host = Ui.col(ctx);
        host.setBackgroundColor(T.BG);
        ScrollView sv = Ui.scroll(ctx, host);
        sv.setBackgroundColor(T.BG);
        return sv;
    }

    @Override
    public void load(boolean force) {
        if (loading) return;
        if (!force && loaded) return;
        loading = true;
        if (host.getChildCount() == 0) host.addView(Ui.loading(c), T.lp(-1, -2));
        Api.get(c, "/stats?year=" + year + "&month=" + month, new Api.Cb() {
            @Override
            public void onData(JSONObject d, long ts, String note) {
                loading = false;
                loaded = true;
                Shell.setOfflineNote(note);
                render(d);
            }

            @Override
            public void onError(String msg, boolean unauthorized) {
                loading = false;
                if (unauthorized) {
                    Shell.logout();
                    return;
                }
                host.removeAllViews();
                host.addView(Ui.empty(c, msg), T.lp(-1, -2));
            }
        });
    }

    private void render(JSONObject d) {
        host.removeAllViews();

        LinearLayout head = Ui.section(c, null);
        LinearLayout nav = T.row(c);
        TextView prev = T.tv(c, "‹ 上个月", 12, T.PRIMARY, false);
        prev.setPadding(0, T.dp(c, 4), 0, T.dp(c, 4));
        prev.setOnClickListener(v -> shiftMonth(-1));
        nav.addView(prev);
        TextView mid = T.tv(c, year + " 年 " + month + " 月", 14, T.TEXT, true);
        mid.setGravity(Gravity.CENTER);
        nav.addView(mid, T.lp(0, -2, 1f));
        TextView next = T.tv(c, "下个月 ›", 12, T.PRIMARY, false);
        next.setPadding(0, T.dp(c, 4), 0, T.dp(c, 4));
        next.setOnClickListener(v -> shiftMonth(1));
        nav.addView(next);
        head.addView(nav);
        Ui.gap(c, head, 12);
        head.addView(Ui.metrics(c, new String[][]{
                {String.valueOf(d.optInt("assignedCount", 0)), "本月分配条数"},
                {String.valueOf(count(d.optJSONArray("shiftDays"))), "参与人数"},
        }));
        String note = d.optString("note", "");
        if (!note.isEmpty()) {
            Ui.gap(c, head, 8);
            head.addView(T.tv(c, note, 11, T.MUT, false));
        }
        Ui.addCard(c, host, head);

        // 每人班次统计
        JSONArray shiftDays = d.optJSONArray("shiftDays");
        if (shiftDays != null && shiftDays.length() > 0) {
            LinearLayout card = Ui.section(c, "出勤与班次（按人）");
            LinearLayout hd = T.row(c);
            hd.addView(T.tv(c, "姓名", 10, T.MUT, false), T.lp(0, -2, 1f));
            for (String k : new String[]{"夜班", "国假", "双休", "出勤"}) {
                TextView t = T.tv(c, k, 10, T.MUT, false);
                t.setGravity(Gravity.CENTER);
                hd.addView(t, T.lp(T.dp(c, 42), -2));
            }
            card.addView(hd);
            Ui.gap(c, card, 4);
            for (int i = 0; i < shiftDays.length(); i++) {
                JSONObject o = shiftDays.optJSONObject(i);
                if (o == null) continue;
                LinearLayout r = T.row(c);
                LinearLayout.LayoutParams rp = T.lp(-1, -2);
                rp.topMargin = T.dp(c, 6);
                LinearLayout nameBox = new LinearLayout(c);
                nameBox.setOrientation(LinearLayout.VERTICAL);
                nameBox.addView(T.tv(c, o.optString("name"), 13, T.TEXT, false));
                nameBox.addView(T.tv(c, o.optString("role", ""), 10, T.MUT, false));
                r.addView(nameBox, T.lp(0, -2, 1f));
                r.addView(num(String.valueOf(o.optInt("night", 0)), o.optInt("night", 0) > 0), T.lp(T.dp(c, 42), -2));
                r.addView(num(String.valueOf(o.optInt("holiday", 0)), o.optInt("holiday", 0) > 0), T.lp(T.dp(c, 42), -2));
                r.addView(num(String.valueOf(o.optInt("weekend", 0)), false), T.lp(T.dp(c, 42), -2));
                r.addView(num(String.valueOf(o.optInt("workDays", 0)), false), T.lp(T.dp(c, 42), -2));
                card.addView(r, rp);
            }
            Ui.addCard(c, host, card);
        }

        // 洗辊前二天
        JSONArray wash = d.optJSONArray("shiftWashFirstTwo");
        if (wash != null && wash.length() > 0) {
            LinearLayout card = Ui.section(c, "各班前两天洗辊");
            LinearLayout hd = T.row(c);
            hd.addView(T.tv(c, "姓名", 10, T.MUT, false), T.lp(0, -2, 1f));
            for (String k : new String[]{"早班", "中班", "夜班", "合计"}) {
                TextView t = T.tv(c, k, 10, T.MUT, false);
                t.setGravity(Gravity.CENTER);
                hd.addView(t, T.lp(T.dp(c, 40), -2));
            }
            card.addView(hd);
            Ui.gap(c, card, 4);
            for (int i = 0; i < wash.length(); i++) {
                JSONObject o = wash.optJSONObject(i);
                if (o == null) continue;
                LinearLayout r = T.row(c);
                LinearLayout.LayoutParams rp = T.lp(-1, -2);
                rp.topMargin = T.dp(c, 6);
                LinearLayout box = new LinearLayout(c);
                box.setOrientation(LinearLayout.VERTICAL);
                box.addView(T.tv(c, o.optString("name"), 13, T.TEXT, false));
                box.addView(T.tv(c, o.optString("role", ""), 10, T.MUT, false));
                r.addView(box, T.lp(0, -2, 1f));
                r.addView(num(String.valueOf(o.optInt("early", 0)), false), T.lp(T.dp(c, 40), -2));
                r.addView(num(String.valueOf(o.optInt("mid", 0)), false), T.lp(T.dp(c, 40), -2));
                r.addView(num(String.valueOf(o.optInt("night", 0)), false), T.lp(T.dp(c, 40), -2));
                r.addView(num(String.valueOf(o.optInt("total", 0)), true), T.lp(T.dp(c, 40), -2));
                card.addView(r, rp);
            }
            Ui.addCard(c, host, card);
        }

        // 均衡提示
        JSONArray warns = d.optJSONArray("balanceWarnings");
        if (warns != null && warns.length() > 0) {
            LinearLayout card = Ui.section(c, "均衡提示");
            card.setBackground(T.round(T.WARN_BG, T.dp(c, 14), 0xFFF0DDB8));
            for (int i = 0; i < warns.length(); i++) {
                JSONObject w = warns.optJSONObject(i);
                if (w == null) continue;
                String txt = w.optString("role") + "：最高 " + w.optInt("max") + " / 最低 " + w.optInt("min")
                        + "，差 " + w.optInt("diff") + "（上限 " + w.optInt("limit") + "）";
                card.addView(T.tv(c, txt, 12, T.WARN_TX, false));
            }
            Ui.addCard(c, host, card);
        }
    }

    private TextView num(String text, boolean strong) {
        TextView t = T.tv(c, text, 13, strong ? T.PRIMARY : T.TEXT, strong);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private int count(JSONArray a) {
        return a == null ? 0 : a.length();
    }

    private void shiftMonth(int delta) {
        month += delta;
        if (month < 1) {
            month = 12;
            year--;
        } else if (month > 12) {
            month = 1;
            year++;
        }
        loaded = false;
        host.removeAllViews();
        host.addView(Ui.loading(c), T.lp(-1, -2));
        loading = false;
        load(true);
    }
}