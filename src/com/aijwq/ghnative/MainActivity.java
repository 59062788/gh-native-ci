package com.aijwq.ghnative;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;

public class MainActivity extends Activity {

    private FrameLayout root;
    private long lastBack = 0;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Api.init(this);
        root = new FrameLayout(this);
        root.setBackgroundColor(T.BG);
        setContentView(root);
        if (Api.token(this).isEmpty()) showLogin();
        else showMain();
    }

    void showLogin() {
        root.removeAllViews();
        root.addView(new LoginPage(this).build(this));
    }

    void showMain() {
        root.removeAllViews();
        View shell = Shell.build(this);
        int tab = getIntent() != null ? getIntent().getIntExtra("tab", -1) : -1;
        if (tab >= 0 && tab < 4) Shell.switchTo(tab);
        root.addView(shell, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
    }

    @Override
    protected void onNewIntent(Intent it) {
        super.onNewIntent(it);
        setIntent(it);
        if (!Api.token(this).isEmpty()) showMain();
    }

    @Override
    public void onBackPressed() {
        if (Api.token(this).isEmpty()) {
            super.onBackPressed();
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastBack < 2000) {
            super.onBackPressed();
        } else {
            lastBack = now;
            Shell.toast(this, "再按一次退出", false);
        }
    }
}