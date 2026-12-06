package com.aijwq.ghnative;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 网络 + 会话 + 缓存三合一。
 * 约定：所有页面只调 get/post，回调一定在主线程；onData 里 ts>0 表示用的是缓存。
 */
final class Api {

    static final String HOST = "https://gh.aijwq.com";
    private static final String PREF = "gh_session";
    private static final ExecutorService POOL = Executors.newFixedThreadPool(3);
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static CacheDb cache;

    interface Cb {
        void onData(JSONObject data, long cacheTs, String offlineNote);

        void onError(String msg, boolean unauthorized);
    }

    static void init(Context c) {
        if (cache == null) cache = new CacheDb(c.getApplicationContext());
    }

    // ---------- 会话 ----------
    static SharedPreferences pref(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    static String token(Context c) {
        return pref(c).getString("token", "");
    }

    static JSONObject user(Context c) {
        try {
            String s = pref(c).getString("user", "");
            return s.isEmpty() ? null : new JSONObject(s);
        } catch (Exception e) {
            return null;
        }
    }

    static void saveSession(Context c, String token, JSONObject user) {
        pref(c).edit().putString("token", token).putString("user", user == null ? "" : user.toString()).apply();
    }

    static void patchUser(Context c, JSONObject user) {
        pref(c).edit().putString("user", user == null ? "" : user.toString()).apply();
    }

    static void logout(Context c) {
        pref(c).edit().clear().apply();
        if (cache != null) cache.clear();
    }

    static boolean online(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return true;
            NetworkInfo n = cm.getActiveNetworkInfo();
            return n != null && n.isConnected();
        } catch (Exception e) {
            return true;
        }
    }

    static String ts(long ms) {
        return new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(new Date(ms));
    }

    // ---------- 请求 ----------
    static void get(final Context ctx, final String path, final Cb cb) {
        init(ctx);
        POOL.execute(() -> {
            if (!online(ctx)) {
                String[] hit = cache.get(path);
                if (hit != null) {
                    final JSONObject o = parse(hit[0]);
                    final long t = Long.parseLong(hit[1]);
                    if (o != null) {
                        UI.post(() -> cb.onData(o, t, "离线 · 数据截止 " + ts(t)));
                        return;
                    }
                }
                UI.post(() -> cb.onError("没有网络，也没有缓存数据。连上网络后再刷一次。", false));
                return;
            }
            try {
                String[] res = call(ctx, "GET", path, null);
                int code = Integer.parseInt(res[0]);
                if (code >= 200 && code < 300) {
                    cache.put(path, res[1]);
                    final JSONObject o = parse(res[1]);
                    UI.post(() -> cb.onData(o, 0, null));
                    return;
                }
                if (code == 401) {
                    UI.post(() -> cb.onError(errMsg(res[1], "登录已失效，请重新登录"), true));
                    return;
                }
                String[] hit = cache.get(path);
                final String msg = errMsg(res[1], "请求失败（" + code + "）");
                if (hit != null) {
                    final JSONObject o = parse(hit[0]);
                    final long t = Long.parseLong(hit[1]);
                    if (o != null) {
                        UI.post(() -> cb.onData(o, t, msg + " · 显示缓存 " + ts(t)));
                        return;
                    }
                }
                UI.post(() -> cb.onError(msg, false));
            } catch (Exception e) {
                String[] hit = cache.get(path);
                if (hit != null) {
                    final JSONObject o = parse(hit[0]);
                    final long t = Long.parseLong(hit[1]);
                    if (o != null) {
                        UI.post(() -> cb.onData(o, t, "网络异常 · 数据截止 " + ts(t)));
                        return;
                    }
                }
                UI.post(() -> cb.onError("网络异常：" + brief(e), false));
            }
        });
    }

    static void post(final Context ctx, final String path, final String body, final Cb cb) {
        init(ctx);
        POOL.execute(() -> {
            if (!online(ctx)) {
                UI.post(() -> cb.onError("当前没有网络，这个操作需要联网。", false));
                return;
            }
            try {
                String[] res = call(ctx, "POST", path, body == null ? "{}" : body);
                int code = Integer.parseInt(res[0]);
                if (code >= 200 && code < 300) {
                    final JSONObject o = parse(res[1]);
                    UI.post(() -> cb.onData(o, 0, null));
                } else if (code == 401) {
                    UI.post(() -> cb.onError(errMsg(res[1], "登录已失效，请重新登录"), true));
                } else {
                    final String msg = errMsg(res[1], "操作失败（" + code + "）");
                    UI.post(() -> cb.onError(msg, false));
                }
            } catch (Exception e) {
                UI.post(() -> cb.onError("网络异常：" + brief(e), false));
            }
        });
    }

    private static String[] call(Context ctx, String method, String path, String body) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(HOST + "/api" + path).openConnection();
        conn.setRequestMethod(method);
        conn.setConnectTimeout(12000);
        conn.setReadTimeout(20000);
        conn.setRequestProperty("Accept", "application/json");
        conn.setRequestProperty("X-GH-Client", "native-android/2.0.0");
        conn.setRequestProperty("User-Agent", "GHNative/2.0.0 (Android)");
        String tk = token(ctx);
        if (tk != null && !tk.isEmpty()) conn.setRequestProperty("Authorization", "Bearer " + tk);
        if (body != null) {
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.getBytes(StandardCharsets.UTF_8));
            }
        }
        int code = conn.getResponseCode();
        InputStream is = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
        StringBuilder sb = new StringBuilder();
        if (is != null) {
            try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
            }
        }
        conn.disconnect();
        return new String[]{String.valueOf(code), sb.toString()};
    }

    private static JSONObject parse(String s) {
        try {
            return new JSONObject(s == null ? "{}" : s);
        } catch (Exception e) {
            return null;
        }
    }

    private static String errMsg(String raw, String fallback) {
        try {
            JSONObject o = new JSONObject(raw);
            Object m = o.opt("message");
            if (m instanceof org.json.JSONArray) {
                StringBuilder sb = new StringBuilder();
                org.json.JSONArray a = (org.json.JSONArray) m;
                for (int i = 0; i < a.length(); i++) sb.append(i > 0 ? "；" : "").append(a.optString(i));
                return sb.toString();
            }
            String s = o.optString("message", "");
            return s.isEmpty() ? fallback : s;
        } catch (Exception e) {
            return fallback;
        }
    }

    private static String brief(Exception e) {
        String m = e.getMessage();
        if (m == null) m = e.getClass().getSimpleName();
        return m.length() > 60 ? m.substring(0, 60) : m;
    }

    /** 轻量提示条 */
    static void toast(Context c, String msg, boolean bad) {
        Shell.toast(c, msg, bad);
    }

    private Api() {}
}