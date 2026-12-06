package com.aijwq.ghnative;

import android.app.AlertDialog;
import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.Map;

/** 考勤表：原生网格，横向滑动，姓名固定在最左侧。 */
final class AttendancePage implements Shell.Page {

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
        Api.get(c, "/attendance?year=" + year + "&month=" + month, new Api.Cb() {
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
        int days = d.optInt("daysInMonth", 30);
        JSONArray rows = d.optJSONArray("rows");
        JSONArray codes = d.optJSONArray("codes");

        // 代码 → 颜色/含义
        final Map<String, String> codeLabel = new LinkedHashMap<>();
        final Map<String, Integer> codeColor = new LinkedHashMap<>();
        if (codes != null) {
            for (int i = 0; i < codes.length(); i++) {
                JSONObject o = codes.optJSONObject(i);
                if (o == null) continue;
                String code = o.optString("code");
                codeLabel.put(code, o.optString("label"));
                String type = o.optString("type");
                codeColor.put(code, "work".equals(type) ? T.PRIMARY : ("leave".equals(type) ? 0xFF8B5CF6 : T.MUT));
            }
        }

        // 顶部：月份切换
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
        Ui.gap(c, head, 8);
        head.addView(T.tv(c, "左右滑动看完整月份，点姓名看当月汇总", 11, T.MUT, false));
        Ui.addCard(c, host, head);

        // 图例：紧凑排布，别让它占掉半屏（原来一人一行，把表格挤到屏幕外了）
        LinearLayout legendCard = Ui.section(c, "图例");
        LinearLayout line = null;
        int i2 = 0;
        for (Map.Entry<String, String> e : codeLabel.entrySet()) {
            if (i2 % 4 == 0) {
                line = T.row(c);
                LinearLayout.LayoutParams rp = T.lp(-1, -2);
                rp.topMargin = i2 == 0 ? 0 : T.dp(c, 6);
                legendCard.addView(line, rp);
            }
            LinearLayout item = T.row(c);
            item.addView(cellView(e.getKey(), codeColor.get(e.getKey())));
            LinearLayout.LayoutParams lp = T.lp(-2, -2);
            lp.leftMargin = T.dp(c, 5);
            item.addView(T.tv(c, e.getValue(), 11, T.SUB, false), lp);
            line.addView(item, T.lp(0, -2, 1f));
            i2++;
        }
        Ui.addCard(c, host, legendCard);

        if (rows == null || rows.length() == 0) {
            LinearLayout card = Ui.section(c, "考勤明细");
            card.addView(Ui.empty(c, "本月还没有考勤数据"));
            Ui.addCard(c, host, card);
            return;
        }

        // 表格
        LinearLayout tableCard = Ui.section(c, "考勤明细 · " + rows.length() + " 人");
        HorizontalScrollView hsv = new HorizontalScrollView(c);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout table = new LinearLayout(c);
        table.setOrientation(LinearLayout.VERTICAL);

        int tableW = T.dp(c, 66) + days * T.dp(c, 24) + T.dp(c, 56);

        // 表头
        LinearLayout headRow = T.row(c);
        headRow.addView(nameCell("姓名", true), T.lp(T.dp(c, 66), -2));
        for (int i = 1; i <= days; i++) {
            TextView h = T.tv(c, String.valueOf(i), 10, T.MUT, false);
            h.setGravity(Gravity.CENTER);
            headRow.addView(h, T.lp(T.dp(c, 24), -2));
        }
        headRow.addView(T.tv(c, " 出勤", 10, T.MUT, true));
        table.addView(headRow, T.lp(tableW, -2));
        Ui.gap(c, table, 4);
        table.addView(Ui.divider(c));

        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null) continue;
            LinearLayout tr = T.row(c);
            LinearLayout.LayoutParams trp = T.lp(tableW, -2);
            trp.topMargin = T.dp(c, 6);
            tr.setLayoutParams(trp);

            TextView nm = nameCell(row.optString("name", ""), false);
            nm.setOnClickListener(v -> showDetail(row, codeLabel));
            tr.addView(nm, T.lp(T.dp(c, 66), -2));

            JSONArray ds = row.optJSONArray("days");
            Map<Integer, String> dayCode = new LinkedHashMap<>();
            if (ds != null) {
                for (int j = 0; j < ds.length(); j++) {
                    JSONObject o = ds.optJSONObject(j);
                    if (o != null) dayCode.put(o.optInt("day"), o.optString("code"));
                }
            }
            for (int day = 1; day <= days; day++) {
                String code = dayCode.get(day);
                TextView cell = cellView(code, codeColor.get(code));
                tr.addView(cell, T.lp(T.dp(c, 24), -2));
            }
            JSONObject sum = row.optJSONObject("summary");
            String attend = sum == null ? "-" : String.valueOf(sum.optInt("attend", 0));
            tr.addView(T.tv(c, attend, 11, T.TEXT, true));

            table.addView(tr);
        }
        // 表格宽高显式给死：横向滚动容器里用 MATCH_PARENT 量出来会是 0，整张表会被裁没
        hsv.addView(table, new android.widget.FrameLayout.LayoutParams(tableW, android.widget.FrameLayout.LayoutParams.WRAP_CONTENT));
        tableCard.addView(hsv);
        Ui.addCard(c, host, tableCard);

        android.util.Log.i("GHATT", "tableW=" + tableW + " days=" + days + " rows=" + rows.length()
                + " tableChildren=" + table.getChildCount());
        host.post(() -> android.util.Log.i("GHATT",
                "hsv=" + hsv.getWidth() + "x" + hsv.getHeight()
                        + " table=" + table.getWidth() + "x" + table.getHeight()
                        + " card=" + tableCard.getWidth() + "x" + tableCard.getHeight()
                        + " host=" + host.getWidth() + "x" + host.getHeight()
                        + " firstRow=" + (table.getChildCount() > 0
                        ? table.getChildAt(0).getWidth() + "x" + table.getChildAt(0).getHeight() : "-")));
    }

    private TextView nameCell(String text, boolean header) {
        TextView t = T.tv(c, text, header ? 10 : 12, header ? T.MUT : T.TEXT, !header);
        t.setMaxLines(1);
        t.setPadding(T.dp(c, 2), T.dp(c, 4), 0, T.dp(c, 4));
        return t;
    }

    private TextView cellView(String code, Integer color) {
        TextView t = new TextView(c);
        t.setText(code == null ? "" : code);
        t.setTextSize(10);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(0xFFFFFFFF);
        t.setBackground(T.round(color == null ? 0x00FFFFFF : color, T.dp(c, 5), 0));
        t.setMinWidth(T.dp(c, 22));
        t.setMinHeight(T.dp(c, 22));
        LinearLayout.LayoutParams lp = T.lp(T.dp(c, 24), T.dp(c, 24));
        lp.rightMargin = T.dp(c, 0);
        t.setLayoutParams(lp);
        return t;
    }

    private void showDetail(JSONObject row, Map<String, String> labels) {
        StringBuilder sb = new StringBuilder();
        sb.append("工号 ").append(row.optString("employeeNo")).append("\n");
        sb.append("岗位 ").append(row.optString("role")).append(" · ").append(row.optString("status")).append("\n\n");
        JSONObject sum = row.optJSONObject("summary");
        if (sum != null) {
            int attend = sum.optInt("attend", 0);
            sb.append("出勤 ").append(attend).append(" 天\n");
            for (Map.Entry<String, String> e : labels.entrySet()) {
                String k = e.getKey();
                if ("1".equals(k) || "2".equals(k) || "3".equals(k)) continue;
                int v = sum.optInt(keyOf(k), -1);
                if (v > 0) sb.append(e.getValue()).append(" ").append(v).append(" 天\n");
            }
        }
        new AlertDialog.Builder(Shell.act)
                .setTitle(row.optString("name"))
                .setMessage(sb.toString())
                .setPositiveButton("关闭", null)
                .show();
    }

    /** 代码 → 汇总字段名（与后端 summary 的 key 对应） */
    private String keyOf(String code) {
        switch (code) {
            case "休": return "rest";
            case "年": return "annual";
            case "调": return "adjust";
            case "事": return "personal";
            case "病": return "sick";
            case "婚": return "marriage";
            case "丧": return "funeral";
            case "产": return "maternity";
            case "探": return "visit";
            case "差": return "trip";
            case "旷": return "absent";
            default: return code;
        }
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