package com.jingping.spamguard;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 监听系统新通知：交给 Classifier 判定。
 *   拦截 -> cancelNotification() 撤掉，并记一条拦截日志（带渠道 ID / 渠道名 / 命中原因）。
 *   放行 -> 记入「最近放行」环形列表（最多 40 条），供用户在 App 里点「这是垃圾」反向学习该渠道。
 * 需要用户在「通知使用权」里手动勾选本应用，系统才会绑定此服务。
 */
public class SpamFilterService extends NotificationListenerService {

    public static final String PREFS = "spamguard";
    public static final String ACTION_LOG = "com.jingping.spamguard.LOG";
    public static final String ACTION_CONNECTED = "com.jingping.spamguard.CONNECTED";
    public static final int MAX_LOG = 150;
    public static final int MAX_ALLOW = 40;

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        try {
            sendBroadcast(new Intent(ACTION_CONNECTED).setPackage(getPackageName()));
        } catch (Throwable ignore) {}
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null) return;
        try {
            if (sbn.getPackageName().equals(getPackageName())) return;

            SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
            if (!sp.getBoolean("enabled", true)) return;

            Notification n = sbn.getNotification();
            if (n == null) return;

            // 来电、闹钟、日程事件直接放行，不参与垃圾判定
            String cat = n.category;
            if ("call".equals(cat) || "alarm".equals(cat) || "event".equals(cat)) {
                sp.edit().putLong("allowed", sp.getLong("allowed", 0L) + 1L).apply();
                return;
            }

            Bundle ex = n.extras;
            String title = charOf(ex, Notification.EXTRA_TITLE);
            String text = charOf(ex, Notification.EXTRA_TEXT);
            if (text.isEmpty()) text = charOf(ex, Notification.EXTRA_BIG_TEXT);
            String lines = linesOf(ex);
            if (!lines.isEmpty()) text = text.isEmpty() ? lines : (text + " " + lines);
            if (title.isEmpty() && text.isEmpty()) {
                CharSequence tk = n.tickerText;
                if (tk != null) text = tk.toString();
            }

            String channel = "";
            String channelName = "";
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                String cid = n.getChannelId();
                if (cid != null) channel = cid;
                channelName = channelNameOf(cid);
            }

            Classifier.Rules rules = Classifier.Rules.parse(
                    sp.getString("blacklist", Defaults.BLACKLIST),
                    sp.getString("whitelist", Defaults.WHITELIST),
                    sp.getString("spamwords", Defaults.SPAM_WORDS),
                    sp.getString("safewords", Defaults.SAFE_WORDS),
                    sp.getString("channelwords", Defaults.CHANNEL_WORDS),
                    sp.getString("chanblock", ""),
                    sp.getString("chanallow", ""));
            int threshold = sp.getInt("threshold", Classifier.TH_STANDARD);

            Classifier.Verdict v = Classifier.classify(
                    rules, sbn.getPackageName(), title, text, channel, channelName, cat, threshold);

            if (v.block) {
                cancelNotification(sbn.getKey());
                recordBlocked(sp, sbn.getPackageName(), title, text, channel, channelName,
                        v.reason == null ? "" : v.reason);
                broadcastLog();
            } else {
                bumpAllowed(sp);
                // 白名单应用 / 渠道白名单的放行是用户明确允许的，不必进「最近放行」占位置
                boolean trusted = v.reason != null
                        && (v.reason.startsWith("白名单") || v.reason.startsWith("渠道白名单"));
                if (!trusted) {
                    recordAllowed(sp, sbn.getPackageName(), title, text, channel, channelName,
                            v.reason == null ? "无特征" : v.reason);
                }
                broadcastLog();
            }
        } catch (Throwable t) {
            // 监听服务里绝不能抛异常，否则可能被系统解绑
        }
    }

    private void broadcastLog() {
        try {
            sendBroadcast(new Intent(ACTION_LOG).setPackage(getPackageName()));
        } catch (Throwable ignore) {}
    }

    /** 取通知渠道对用户显示的名称（如「活动优惠」「订单物流」），拿不到返回空串。 */
    private String channelNameOf(String channelId) {
        if (channelId == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return "";
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return "";
            NotificationChannel ch = nm.getNotificationChannel(channelId);
            if (ch == null || ch.getName() == null) return "";
            return ch.getName().toString();
        } catch (Throwable ignore) {
            return "";
        }
    }

    private static String charOf(Bundle b, String key) {
        if (b == null) return "";
        CharSequence cs = b.getCharSequence(key);
        return cs == null ? "" : cs.toString();
    }

    /** 合并 InboxStyle 的多行文本（EXTRA_TEXT_LINES），很多 App 把促销内容放在这里。 */
    private static String linesOf(Bundle b) {
        if (b == null) return "";
        try {
            CharSequence[] arr = b.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
            if (arr == null || arr.length == 0) return "";
            StringBuilder sb = new StringBuilder();
            for (CharSequence cs : arr) {
                if (cs == null) continue;
                String s = cs.toString().trim();
                if (s.isEmpty()) continue;
                if (sb.length() > 0) sb.append(" ");
                sb.append(s);
            }
            return sb.toString();
        } catch (Throwable ignore) {
            return "";
        }
    }

    private static void bumpAllowed(SharedPreferences sp) {
        try {
            sp.edit().putLong("allowed", sp.getLong("allowed", 0L) + 1L).apply();
        } catch (Throwable ignore) {}
    }

    private void recordBlocked(SharedPreferences sp, String pkg, String title, String text,
                               String ch, String chn, String hit) {
        try {
            JSONArray arr = new JSONArray(sp.getString("log", "[]"));
            JSONObject o = new JSONObject();
            o.put("t", System.currentTimeMillis());
            o.put("pkg", pkg);
            o.put("title", cut(title, 80));
            o.put("text", cut(text, 120));
            o.put("hit", hit);
            o.put("ch", cut(ch, 120));
            o.put("chn", cut(chn, 60));

            JSONArray out = new JSONArray();
            out.put(o);
            for (int i = 0; i < arr.length() && out.length() < MAX_LOG; i++) out.put(arr.get(i));

            // v1.6：按本地日期给「今日拦截」计数（跨天自动归零）
            String today = new SimpleDateFormat("yyyyMMdd", Locale.getDefault())
                    .format(new Date(System.currentTimeMillis()));
            long dayCount = today.equals(sp.getString("day_key", ""))
                    ? sp.getLong("day_blocked", 0L) + 1L : 1L;
            sp.edit()
              .putString("log", out.toString())
              .putLong("blocked", sp.getLong("blocked", 0L) + 1L)
              .putString("day_key", today)
              .putLong("day_blocked", dayCount)
              .apply();
        } catch (Throwable ignore) {}
    }

    private void recordAllowed(SharedPreferences sp, String pkg, String title, String text,
                               String ch, String chn, String reason) {
        try {
            JSONArray arr = new JSONArray(sp.getString("recent_allow", "[]"));
            // 相邻重复（同一 App 同一标题）不重复记，避免刷屏把列表顶掉
            if (arr.length() > 0) {
                JSONObject first = arr.optJSONObject(0);
                if (first != null && pkg.equals(first.optString("pkg"))
                        && cut(title, 80).equals(first.optString("title"))
                        && cut(ch, 120).equals(first.optString("ch"))) {
                    return;
                }
            }
            JSONObject o = new JSONObject();
            o.put("t", System.currentTimeMillis());
            o.put("pkg", pkg);
            o.put("title", cut(title, 80));
            o.put("text", cut(text, 120));
            o.put("ch", cut(ch, 120));
            o.put("chn", cut(chn, 60));
            o.put("why", cut(reason, 60));

            JSONArray out = new JSONArray();
            out.put(o);
            for (int i = 0; i < arr.length() && out.length() < MAX_ALLOW; i++) out.put(arr.get(i));
            sp.edit().putString("recent_allow", out.toString()).apply();
        } catch (Throwable ignore) {}
    }

    private static String cut(String s, int n) {
        if (s == null) return "";
        return s.length() <= n ? s : s.substring(0, n);
    }
}
