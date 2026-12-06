package com.aijwq.ghnative;

import android.app.AlertDialog;
import android.content.Context;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

/** 我的：账号信息、修改密码、退出登录。 */
final class ProfilePage implements Shell.Page {

    private Context c;
    private LinearLayout host;

    @Override
    public View build(Context ctx) {
        c = ctx;
        host = Ui.col(ctx);
        host.setBackgroundColor(T.BG);
        ScrollView sv = Ui.scroll(ctx, host);
        sv.setBackgroundColor(T.BG);
        return sv;
    }

    @Override
    public void load(boolean force) {
        host.removeAllViews();
        JSONObject u = Api.user(c);
        if (u == null) {
            Shell.logout();
            return;
        }

        LinearLayout card = Ui.section(c, null);
        LinearLayout head = T.row(c);
        TextView avatar = T.tv(c, u.optString("name", "?").isEmpty() ? "?" : u.optString("name").substring(0, 1), 20, 0xFFFFFFFF, true);
        avatar.setGravity(Gravity.CENTER);
        avatar.setBackground(T.round(T.PRIMARY, T.dp(c, 22), 0));
        head.addView(avatar, T.lp(T.dp(c, 46), T.dp(c, 46)));

        LinearLayout info = new LinearLayout(c);
        info.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams ip = T.lp(0, -2, 1f);
        ip.leftMargin = T.dp(c, 12);
        info.addView(T.tv(c, u.optString("name"), 18, T.TEXT, true));
        info.addView(T.tv(c, u.optString("role") + " · " + u.optString("employeeNo"), 12, T.SUB, false));
        head.addView(info, ip);
        card.addView(head);

        Ui.gap(c, card, 12);
        card.addView(Ui.divider(c));
        Ui.gap(c, card, 10);
        card.addView(Ui.kv(c, "手机号", u.optString("phone", "").isEmpty() ? "未填写" : u.optString("phone", ""), false));
        Ui.addCard(c, host, card);

        LinearLayout act = Ui.section(c, "账号操作");
        TextView pwdBtn = Ui.button(c, "修改密码", false);
        pwdBtn.setOnClickListener(v -> changePassword());
        act.addView(pwdBtn, T.lp(-1, -2));
        Ui.gap(c, act, 10);
        TextView out = Ui.button(c, "退出登录", false);
        out.setTextColor(T.DANGER);
        out.setBackground(T.round(0xFFFDECEC, T.dp(c, 10), 0));
        out.setOnClickListener(v -> new AlertDialog.Builder(Shell.act)
                .setTitle("退出登录")
                .setMessage("退出后需要重新输入工号和密码。")
                .setNegativeButton("取消", null)
                .setPositiveButton("退出", (d, w) -> Shell.logout())
                .show());
        act.addView(out, T.lp(-1, -2));
        Ui.addCard(c, host, act);

        LinearLayout about = Ui.section(c, "关于");
        about.addView(Ui.kv(c, "客户端", "原生安卓 2.0.1", false));
        Ui.gap(c, about, 6);
        about.addView(Ui.kv(c, "服务器", "gh.aijwq.com", false));
        Ui.gap(c, about, 6);
        about.addView(T.tv(c, "断网时显示的是最近一次同步的数据，顶部黄条会标出截止时间。", 11, T.MUT, false));
        Ui.addCard(c, host, about);
    }

    private void changePassword() {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = T.dp(c, 16);
        box.setPadding(p, p, p, 0);

        EditText oldPw = field(box, "当前密码");
        EditText newPw = field(box, "新密码（至少 6 位）");
        EditText rePw = field(box, "再输一次新密码");

        new AlertDialog.Builder(Shell.act)
                .setTitle("修改密码")
                .setView(box)
                .setNegativeButton("取消", null)
                .setPositiveButton("确认修改", (d, w) -> submitPassword(oldPw.getText().toString(), newPw.getText().toString(), rePw.getText().toString()))
                .show();
    }

    private EditText field(LinearLayout parent, String hint) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setHintTextColor(T.MUT);
        e.setTextSize(14);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        e.setBackground(T.round(0xFFF7F8FA, T.dp(c, 10), T.LINE));
        e.setPadding(T.dp(c, 12), T.dp(c, 10), T.dp(c, 12), T.dp(c, 10));
        LinearLayout.LayoutParams lp = T.lp(-1, -2);
        lp.topMargin = T.dp(c, 8);
        parent.addView(e, lp);
        return e;
    }

    private void submitPassword(String oldPw, String newPw, String rePw) {
        if (oldPw.isEmpty()) { Shell.toast(c, "请输入当前密码", true); return; }
        if (newPw.length() < 6) { Shell.toast(c, "新密码至少 6 位", true); return; }
        if (!newPw.equals(rePw)) { Shell.toast(c, "两次输入的新密码不一致", true); return; }
        if (newPw.equals(oldPw)) { Shell.toast(c, "新密码不能和原密码相同", true); return; }

        JSONObject body = new JSONObject();
        try {
            body.put("oldPassword", oldPw);
            body.put("newPassword", newPw);
        } catch (Exception ignored) {
        }
        Shell.toast(c, "正在提交…", false);
        Api.post(c, "/auth/change-password", body.toString(), new Api.Cb() {
            @Override
            public void onData(JSONObject data, long ts, String note) {
                String token = data.optString("token", "");
                JSONObject u = Api.user(c);
                if (u != null) {
                    try {
                        u.put("mustChangePassword", false);
                    } catch (Exception ignored) {
                    }
                }
                if (!token.isEmpty()) Api.saveSession(c, token, u);
                else Api.patchUser(c, u);
                Shell.toast(c, "密码已更新", false);
            }

            @Override
            public void onError(String msg, boolean unauthorized) {
                // 改了密码 token 会失效，但原密码错不该登出：后台对这类错误返回 400
                Shell.toast(c, msg, true);
            }
        });
    }
}