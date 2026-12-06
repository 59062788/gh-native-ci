package com.aijwq.ghnative;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 今日排班：日期切换 + 班次概况 + 按人分组的任务 + 负载均衡。 */
final class TodayPage implements Shell.Page {

    private Context c;
    private LinearLayout host;
    private String date;
    private boolean loading;
    private boolean firstLoad = true;

    @Override
    public View build(Context ctx) {
        c = ctx;
        if (date == null) date = new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Calendar.getInstance().getTime());
        host = Ui.col(ctx);
        host.setBackgroundColor(T.BG);
        ScrollView sv = Ui.scroll(ctx, host);
        sv.setBackgroundColor(T.BG);
        return sv;
    }

    @Override
    public void load(boolean force) {
        if (loading) return;
        if (!force && !firstLoad) return;
        loading = true;
        firstLoad = false;
        if (host.getChildCount() == 0) host.addView(Ui.loading(c), T.lp(-1, -2));
        Api.get(c, "/schedule/today?date=" + date, new Api.Cb() {
            @Override
            public void onData(JSONObject d, long ts, String note) {
                loading = false;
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

        // ---- 日期与班次 ----
        LinearLayout head = Ui.section(c, null);
        LinearLayout nav = T.row(c);
        TextView prev = T.tv(c, "‹ 前一天", 12, T.PRIMARY, false);
        prev.setPadding(0, T.dp(c, 4), 0, T.dp(c, 4));
        prev.setOnClickListener(v -> shiftDate(-1));
        nav.addView(prev);
        TextView mid = T.tv(c, d.optString("date", date) + " " + d.optString("weekday", ""), 13, T.TEXT, true);
        mid.setGravity(android.view.Gravity.CENTER);
        nav.addView(mid, T.lp(0, -2, 1f));
        TextView next = T.tv(c, "后一天 ›", 12, T.PRIMARY, false);
        next.setPadding(0, T.dp(c, 4), 0, T.dp(c, 4));
        next.setOnClickListener(v -> shiftDate(1));
        nav.addView(next);
        head.addView(nav);

        Ui.gap(c, head, 10);
        JSONObject shift = d.optJSONObject("shift");
        String shiftText = shift == null ? "无班次" : shift.optString("name", "") + " · " + shift.optString("time", "");
        head.addView(T.tv(c, shiftText, 12, T.SUB, false));

        // 在岗人数 = 各岗位在岗之和（assigned 是“已分配的条数”，不能直接当人数用）
        JSONArray groups = d.optJSONArray("loadByGroup");
        int onDuty = 0;
        if (groups != null) {
            for (int i = 0; i < groups.length(); i++) {
                JSONObject g = groups.optJSONObject(i);
                if (g != null) onDuty += g.optInt("onDuty", 0);
            }
        }
        int assigned = d.optInt("assigned", 0);
        int expected = d.optInt("expected", 0);

        Ui.gap(c, head, 12);
        head.addView(Ui.metrics(c, new String[][]{
                {String.valueOf(onDuty), "在岗人数"},
                {String.valueOf(d.optInt("leaveCount", 0)), "休假"},
                {String.valueOf(assigned), "已分配项"},
        }));

        if (expected > 0) {
            Ui.gap(c, head, 10);
            head.addView(T.tv(c, "应做 " + expected + " 项" + (assigned < expected ? "，还有 " + (expected - assigned) + " 项没人" : "，已排满"),
                    12, assigned < expected ? T.DANGER : T.SUB, false));
        }
        Ui.addCard(c, host, head);

        // ---- 休假人员 ----
        JSONArray leave = d.optJSONArray("leaveStaff");
        if (leave != null && leave.length() > 0) {
            LinearLayout card = Ui.section(c, "休假人员 " + leave.length());
            LinearLayout flow = new LinearLayout(c);
            flow.setOrientation(LinearLayout.VERTICAL);
            for (int i = 0; i < leave.length(); i++) {
                JSONObject o = leave.optJSONObject(i);
                if (o == null) continue;
                LinearLayout r = T.row(c);
                r.addView(T.tv(c, o.optString("name"), 14, T.TEXT, false), T.lp(0, -2, 1f));
                r.addView(T.tv(c, o.optString("role"), 11, T.MUT, false));
                String lt = o.optString("leaveType", "");
                TextView chip = T.chip(c, lt.contains("临时") ? "临时" : lt, 0xFFFDECEC, T.DANGER);
                LinearLayout.LayoutParams cp = T.lp(-2, -2);
                cp.leftMargin = T.dp(c, 8);
                r.addView(chip, cp);
                LinearLayout.LayoutParams rp = T.lp(-1, -2);
                rp.topMargin = T.dp(c, 5);
                flow.addView(r, rp);
            }
            card.addView(flow);
            Ui.addCard(c, host, card);
        }

        // ---- 任务（按人聚合）----
        LinearLayout taskCard = Ui.section(c, "人员任务");
        JSONArray as = d.optJSONArray("assignments");
        if (as == null || as.length() == 0) {
            taskCard.addView(Ui.empty(c, "今天还没有排班记录"));
        } else {
            Map<String, List<JSONObject>> byStaff = new LinkedHashMap<>();
            for (int i = 0; i < as.length(); i++) {
                JSONObject o = as.optJSONObject(i);
                if (o == null) continue;
                String key = o.optString("staffId") + "|" + o.optString("staffName") + "|" + o.optString("staffRole");
                byStaff.computeIfAbsent(key, k -> new ArrayList<>()).add(o);
            }
            boolean firstStaff = true;
            for (Map.Entry<String, List<JSONObject>> e : byStaff.entrySet()) {
                String[] meta = e.getKey().split("\\|");
                if (!firstStaff) {
                    Ui.gap(c, taskCard, 10);
                    taskCard.addView(Ui.divider(c));
                    Ui.gap(c, taskCard, 8);
                }
                firstStaff = false;
                LinearLayout hr = T.row(c);
                hr.addView(T.tv(c, meta.length > 1 ? meta[1] : "", 15, T.TEXT, true));
                LinearLayout.LayoutParams rlp = T.lp(-2, -2);
                rlp.leftMargin = T.dp(c, 6);
                hr.addView(T.tv(c, meta.length > 2 ? meta[2] : "", 11, T.MUT, false), rlp);
                LinearLayout.LayoutParams cntLp = T.lp(0, -2, 1f);
                hr.addView(new View(c), cntLp);
                hr.addView(T.tv(c, e.getValue().size() + " 项", 12, T.SUB, false));
                taskCard.addView(hr);

                for (JSONObject o : e.getValue()) {
                    LinearLayout r = T.row(c);
                    LinearLayout.LayoutParams rp = T.lp(-1, -2);
                    rp.topMargin = T.dp(c, 7);
                    r.setLayoutParams(rp);

                    LinearLayout left = new LinearLayout(c);
                    left.setOrientation(LinearLayout.VERTICAL);
                    TextView name = T.tv(c, o.optString("taskName"), 13, T.TEXT, false);
                    left.addView(name);
                    LinearLayout tagRow = T.row(c);
                    String cat = o.optString("category", "");
                    if (!cat.isEmpty()) tagRow.addView(T.chip(c, cat, T.PRIMARY_SOFT, T.PRIMARY));
                    JSONArray tags = o.optJSONArray("tags");
                    if (tags != null) {
                        // 分类已经显示过了，同名标签不再重复出，避免出现「面板绑定 面板绑定」
                        java.util.Set<String> seen = new java.util.HashSet<>();
                        seen.add(cat);
                        int shown = 0;
                        for (int i = 0; i < tags.length() && shown < 3; i++) {
                            String tg = tags.optString(i);
                            if (tg == null || tg.isEmpty() || !seen.add(tg)) continue;
                            TextView chip = T.chip(c, tg, 0xFFF1F3F6, T.SUB);
                            LinearLayout.LayoutParams cp = T.lp(-2, -2);
                            cp.leftMargin = T.dp(c, 5);
                            tagRow.addView(chip, cp);
                            shown++;
                        }
                    }
                    String remark = o.optString("remark", "");
                    if (!remark.isEmpty()) {
                        TextView chip = T.chip(c, remark, 0xFFEEF2FF, 0xFF3B5BDB);
                        LinearLayout.LayoutParams cp = T.lp(-2, -2);
                        cp.leftMargin = T.dp(c, 5);
                        tagRow.addView(chip, cp);
                    }
                    LinearLayout.LayoutParams tgp = T.lp(-1, -2);
                    tgp.topMargin = T.dp(c, 5);
                    left.addView(tagRow, tgp);
                    r.addView(left, T.lp(0, -2, 1f));

                    int cnt = o.optInt("countValue", 0);
                    if (cnt > 0) r.addView(T.tv(c, "×" + cnt, 13, T.SUB, true));
                    taskCard.addView(r);
                }
            }
        }
        Ui.addCard(c, host, taskCard);

        // ---- 负载均衡 ----
        JSONArray load = d.optJSONArray("loadByGroup");
        if (load != null && load.length() > 0) {
            LinearLayout card = Ui.section(c, "负载与均衡");
            for (int i = 0; i < load.length(); i++) {
                JSONObject g = load.optJSONObject(i);
                if (g == null) continue;
                JSONArray people = g.optJSONArray("people");
                int max = 0, min = Integer.MAX_VALUE;
                Map<String, Integer> counts = new LinkedHashMap<>();
                if (people != null) {
                    for (int j = 0; j < people.length(); j++) {
                        JSONObject p = people.optJSONObject(j);
                        if (p == null) continue;
                        int cnt = p.optInt("taskCount", 0) + p.optInt("bindCount", 0);
                        counts.put(p.optString("name"), cnt);
                        max = Math.max(max, cnt);
                        min = Math.min(min, cnt);
                    }
                }
                if (min == Integer.MAX_VALUE) min = 0;

                LinearLayout hr = T.row(c);
                hr.addView(T.tv(c, g.optString("group"), 13, T.TEXT, true), T.lp(0, -2, 1f));
                hr.addView(T.tv(c, "在岗 " + g.optInt("onDuty", 0), 11, T.MUT, false));
                LinearLayout.LayoutParams hp = T.lp(-1, -2);
                hp.topMargin = i == 0 ? 0 : T.dp(c, 10);
                card.addView(hr, hp);

                StringBuilder sb = new StringBuilder();
                for (Map.Entry<String, Integer> e : counts.entrySet()) {
                    if (sb.length() > 0) sb.append(" · ");
                    sb.append(e.getKey()).append(" ").append(e.getValue());
                }
                TextView line = T.tv(c, sb.toString(), 12, T.SUB, false);
                LinearLayout.LayoutParams lp2 = T.lp(-1, -2);
                lp2.topMargin = T.dp(c, 4);
                card.addView(line, lp2);

                if (counts.size() > 1) {
                    TextView diff = T.tv(c, "最忙 " + max + " / 最闲 " + min + " / 差 " + (max - min), 11,
                            (max - min) > 2 ? T.DANGER : T.MUT, false);
                    LinearLayout.LayoutParams lp3 = T.lp(-1, -2);
                    lp3.topMargin = T.dp(c, 2);
                    card.addView(diff, lp3);
                }
            }
            Ui.addCard(c, host, card);
        }

        // ---- 均衡警告 ----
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

    private void shiftDate(int delta) {
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA);
            Calendar cal = Calendar.getInstance();
            cal.setTime(f.parse(date));
            cal.add(Calendar.DAY_OF_MONTH, delta);
            date = f.format(cal.getTime());
        } catch (Exception ignored) {
            return;
        }
        host.removeAllViews();
        host.addView(Ui.loading(c), T.lp(-1, -2));
        loading = false;
        load(true);
    }
}