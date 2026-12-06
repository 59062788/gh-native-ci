package com.aijwq.ghnative;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 外壳：顶部标题栏 + 内容区 + 底部四页签。
 * 页面自己负责内容，Shell 只管导航和全局提示条。
 */
final class Shell {

    static Context ctx;
    static Activity act;
    private static FrameLayout content;
    private static LinearLayout banner;
    private static TextView titleTv;
    private static TextView toastTv;
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static Runnable toastHide;
    private static final List<TextView> tabs = new ArrayList<>();
    private static final String[] TAB_NAMES = {"今日", "考勤", "统计", "我的"};
    private static Page[] pages = new Page[4];
    private static int current = -1;

    interface Page {
        View build(Context c);

        void load(boolean force);
    }

    static View build(Activity a) {
        ctx = a.getApplicationContext();
        act = a;
        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(T.BG);

        // ---- 标题栏 ----
        LinearLayout head = new LinearLayout(a);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setBackgroundColor(T.PRIMARY);
        int hp = T.dp(a, 14);
        head.setPadding(hp, T.dp(a, 12), hp, T.dp(a, 12));

        TextView mark = T.tv(a, "GH", 13, Color.WHITE, true);
        mark.setBackground(T.round(0x33FFFFFF, T.dp(a, 6), 0));
        mark.setPadding(T.dp(a, 7), T.dp(a, 3), T.dp(a, 7), T.dp(a, 3));
        head.addView(mark);
        titleTv = T.tv(a, "工作分配", 16, Color.WHITE, true);
        LinearLayout.LayoutParams tlp = T.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = T.dp(a, 10);
        head.addView(titleTv, tlp);

        TextView ver = T.tv(a, "原生 2.0.0", 10, 0xCCFFFFFF, false);
        head.addView(ver);

        root.addView(head, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        // ---- 离线提示条 ----
        banner = new LinearLayout(a);
        banner.setOrientation(LinearLayout.HORIZONTAL);
        banner.setGravity(Gravity.CENTER_VERTICAL);
        banner.setBackgroundColor(T.WARN_BG);
        int bp = T.dp(a, 12);
        banner.setPadding(bp, T.dp(a, 7), bp, T.dp(a, 7));
        banner.setVisibility(View.GONE);
        root.addView(banner, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        // ---- 内容 ----
        content = new FrameLayout(a);
        root.addView(content, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // ---- 底部导航 ----
        LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(Color.WHITE);
        bar.setPadding(0, 0, 0, 0);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < TAB_NAMES.length; i++) {
            final int idx = i;
            LinearLayout item = new LinearLayout(a);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setBaselineAligned(false);
            item.setClickable(true);
            item.setFocusable(true);

            View dot = new View(a);
            GradientDrawable dg = T.round(T.MUT, T.dp(a, 2), 0);
            dot.setBackground(dg);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(T.dp(a, 16), T.dp(a, 3));
            dlp.bottomMargin = T.dp(a, 5);
            item.addView(dot, dlp);

            TextView label = T.tv(a, TAB_NAMES[i], 12, T.MUT, false);
            label.setPadding(0, T.dp(a, 2), 0, T.dp(a, 2));
            item.addView(label);
            tabs.add(label);

            item.setOnClickListener(v -> {
                android.util.Log.i("GHSHELL", "tabclick " + idx);
                switchTo(idx);
            });
            bar.addView(item, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        }
        GradientDrawable topLine = new GradientDrawable();
        topLine.setColor(Color.WHITE);
        bar.setBackground(topLine);
        root.addView(bar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, T.dp(a, 54)));

        // 全局提示条（自绘，不依赖 Toast 的系统权限）：放在最外层 FrameLayout 里做浮层
        toastTv = T.tv(a, "", 13, Color.WHITE, false);
        toastTv.setBackground(T.round(0xEE111827, T.dp(a, 10), 0));
        int tp = T.dp(a, 12);
        toastTv.setPadding(tp, T.dp(a, 9), tp, T.dp(a, 9));
        toastTv.setVisibility(View.GONE);

        FrameLayout outer = new FrameLayout(a);
        outer.addView(root, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        flp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        flp.topMargin = T.dp(a, 110);
        toastTv.setMaxWidth(T.dp(a, 300));
        outer.addView(toastTv, flp);

        switchTo(0);
        final LinearLayout fBar = bar;
        final LinearLayout fHead = head;
        final FrameLayout fContent = content;
        outer.post(() -> {
            android.graphics.Rect r = new android.graphics.Rect();
            if (outer.getRootWindowInsets() != null) {
                outer.getRootWindowInsets().getSystemWindowInsetTop();
                r.set(outer.getRootWindowInsets().getSystemWindowInsetTop(),
                        outer.getRootWindowInsets().getSystemWindowInsetBottom(), 0, 0);
            }
            android.util.Log.i("GHATT", "outer=" + outer.getWidth() + "x" + outer.getHeight()
                    + " head=" + fHead.getHeight() + " content=" + fContent.getHeight()
                    + " bar=" + fBar.getHeight() + " barTop=" + fBar.getTop()
                    + " insetsTop=" + r.left + " insetsBottom=" + r.top
                    + " screen=" + act.getResources().getDisplayMetrics().heightPixels);
        });
        return outer;
    }

    static void switchTo(int idx) {
        if (current == idx) {
            if (pages[idx] != null) pages[idx].load(true);
            return;
        }
        current = idx;
        if (pages[idx] == null) {
            switch (idx) {
                case 0: pages[idx] = new TodayPage(); break;
                case 1: pages[idx] = new AttendancePage(); break;
                case 2: pages[idx] = new StatsPage(); break;
                default: pages[idx] = new ProfilePage(); break;
            }
        }
        content.removeAllViews();
        content.addView(pages[idx].build(act), new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        for (int i = 0; i < tabs.size(); i++) {
            tabs.get(i).setTextColor(i == idx ? T.PRIMARY : T.MUT);
            tabs.get(i).setTypeface(i == idx ? android.graphics.Typeface.DEFAULT_BOLD : android.graphics.Typeface.DEFAULT);
        }
        titleTv.setText(TAB_NAMES[idx] + (idx == 0 ? "排班" : idx == 1 ? "表" : idx == 2 ? "报表" : ""));
        pages[idx].load(true);
        banner.setVisibility(View.GONE);
    }

    static void setOfflineNote(String note) {
        banner.removeAllViews();
        if (note == null || note.isEmpty()) {
            banner.setVisibility(View.GONE);
            return;
        }
        TextView t = T.tv(ctx, "⚠ " + note, 12, T.WARN_TX, false);
        banner.addView(t);
        banner.setVisibility(View.VISIBLE);
    }

    static void toast(Context c, String msg, boolean bad) {
        if (toastTv == null) return;
        toastTv.setText(msg);
        toastTv.setBackground(T.round(bad ? 0xEEC0392B : 0xEE0E7264, T.dp(c, 10), 0));
        toastTv.setVisibility(View.VISIBLE);
        if (toastHide != null) UI.removeCallbacks(toastHide);
        toastHide = () -> toastTv.setVisibility(View.GONE);
        UI.postDelayed(toastHide, 2600);
    }

    static void logout() {
        Api.logout(ctx);
        if (act instanceof MainActivity) ((MainActivity) act).showLogin();
    }

    private Shell() {}
}