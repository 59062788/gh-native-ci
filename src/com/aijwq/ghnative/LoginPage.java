package com.aijwq.ghnative;

import android.app.Activity;
import android.graphics.Color;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

/** 登录页：工号 + 密码，登录成功把 token 和用户写进本地。 */
final class LoginPage {

    private final Activity act;
    private EditText no;
    private EditText pw;
    private TextView tip;
    private TextView btn;

    LoginPage(Activity a) {
        this.act = a;
    }

    View build(Activity a) {
        LinearLayout wrap = new LinearLayout(a);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setBackgroundColor(T.BG);
        wrap.setGravity(Gravity.CENTER);

        LinearLayout card = T.card(a);
        int p = T.dp(a, 22);
        card.setPadding(p, p, p, p);

        LinearLayout brandRow = T.row(a);
        TextView mark = T.tv(a, "GH", 12, Color.WHITE, true);
        mark.setBackground(T.round(T.PRIMARY, T.dp(a, 6), 0));
        mark.setPadding(T.dp(a, 7), T.dp(a, 3), T.dp(a, 7), T.dp(a, 3));
        brandRow.addView(mark);
        TextView brand = T.tv(a, "  工作分配", 13, T.SUB, false);
        brandRow.addView(brand);
        card.addView(brandRow);

        Ui.gap(a, card, 14);
        card.addView(T.tv(a, "登录工作台", 24, T.TEXT, true));
        Ui.gap(a, card, 6);
        card.addView(T.tv(a, "用工号登录，初始密码 123456；首次登录后请修改。", 12, T.SUB, false));

        Ui.gap(a, card, 18);
        card.addView(T.tv(a, "工号", 12, T.SUB, false));
        Ui.gap(a, card, 6);
        no = new EditText(a);
        style(no, "请输入工号");
        no.setInputType(InputType.TYPE_CLASS_TEXT);
        card.addView(no);

        Ui.gap(a, card, 12);
        card.addView(T.tv(a, "密码", 12, T.SUB, false));
        Ui.gap(a, card, 6);
        pw = new EditText(a);
        style(pw, "请输入密码");
        pw.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        card.addView(pw);

        Ui.gap(a, card, 14);
        tip = T.tv(a, "", 12, T.DANGER, false);
        tip.setVisibility(View.GONE);
        card.addView(tip);

        Ui.gap(a, card, 8);
        btn = Ui.button(a, "登录", true);
        btn.setOnClickListener(v -> submit());
        card.addView(btn, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        Ui.gap(a, card, 12);
        TextView foot = T.tv(a, "忘记密码请联系组长重置", 11, T.MUT, false);
        foot.setGravity(Gravity.CENTER);
        card.addView(foot);

        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cp.leftMargin = T.dp(a, 18);
        cp.rightMargin = T.dp(a, 18);
        wrap.addView(card, cp);

        ScrollView sv = new ScrollView(a);
        sv.setBackgroundColor(T.BG);
        sv.setFillViewport(true);
        sv.addView(wrap, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
        wrap.setGravity(Gravity.CENTER);
        return sv;
    }

    private void style(EditText e, String hint) {
        e.setHint(hint);
        e.setHintTextColor(T.MUT);
        e.setTextSize(15);
        e.setBackground(T.round(0xFFF7F8FA, T.dp(act, 10), T.LINE));
        int px = T.dp(act, 12), py = T.dp(act, 10);
        e.setPadding(px, py, px, py);
        e.setSingleLine(true);
    }

    private void submit() {
        String n = no.getText().toString().trim();
        String p = pw.getText().toString();
        if (n.isEmpty()) { fail("请输入工号"); return; }
        if (p.isEmpty()) { fail("请输入密码"); return; }
        tip.setVisibility(View.GONE);
        btn.setText("登录中…");
        btn.setAlpha(0.7f);

        JSONObject body = new JSONObject();
        try {
            body.put("employeeNo", n);
            body.put("password", p);
        } catch (Exception ignored) {
        }
        Api.post(act, "/auth/login", body.toString(), new Api.Cb() {
            @Override
            public void onData(JSONObject data, long cacheTs, String offlineNote) {
                btn.setText("登录");
                btn.setAlpha(1f);
                String token = data.optString("token", "");
                JSONObject user = data.optJSONObject("user");
                if (token.isEmpty()) { fail("登录返回异常，请重试"); return; }
                Api.saveSession(act, token, user);
                if (act instanceof MainActivity) ((MainActivity) act).showMain();
            }

            @Override
            public void onError(String msg, boolean unauthorized) {
                btn.setText("登录");
                btn.setAlpha(1f);
                fail(msg);
            }
        });
    }

    private void fail(String msg) {
        tip.setText(msg);
        tip.setVisibility(View.VISIBLE);
        Shell.toast(act, msg, true);
    }
}