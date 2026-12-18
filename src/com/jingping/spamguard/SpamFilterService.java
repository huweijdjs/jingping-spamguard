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
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * 监听系统新通知：交给 Classifier 判定（v1.8）。
 *   拦截 -> cancelNotification() 撤掉，并记一条拦截日志（带渠道 ID / 渠道名 / 命中原因 / 评分 / 类别）。
 *   观察模式 / 免打扰时段 -> 本该拦截的只记录（obs=1，不撤、不计入拦截数）。
 *   重复推送节流 -> 本来已放行的普通通知，同一 App 同一渠道 10 分钟内第 6 条起拦截。
 *   放行 -> 记入「最近放行」环形列表（最多 40 条），供用户在 App 里点「这是垃圾」反向学习该渠道。
 * 需要用户在「通知使用权」里手动勾选本应用，系统才会绑定此服务。
 */
public class SpamFilterService extends NotificationListenerService {

    public static final String PREFS = "spamguard";
    public static final String ACTION_LOG = "com.jingping.spamguard.LOG";
    public static final String ACTION_CONNECTED = "com.jingping.spamguard.CONNECTED";
    public static final int MAX_LOG = 150;
    public static final int MAX_ALLOW = 40;

    private final Throttle throttle = new Throttle();
    private long lastEventWrite = 0L;

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        try {
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                    .putBoolean("connected", true)
                    .putLong("connected_at", System.currentTimeMillis())
                    .apply();
            sendBroadcast(new Intent(ACTION_CONNECTED).setPackage(getPackageName()));
        } catch (Throwable ignore) {}
    }

    @Override
    public void onListenerDisconnected() {
        super.onListenerDisconnected();
        try {
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                    .putBoolean("connected", false)
                    .apply();
        } catch (Throwable ignore) {}
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null) return;
        try {
            String pkg = sbn.getPackageName();
            if (pkg.equals(getPackageName())) return;

            SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
            long now = System.currentTimeMillis();
            touchLastEvent(sp, now);
            if (!sp.getBoolean("enabled", true)) return;

            Notification n = sbn.getNotification();
            if (n == null) return;

            // 来电、闹钟、日程事件直接放行，不参与垃圾判定
            String cat = n.category == null ? "" : n.category;
            if ("call".equals(cat) || "alarm".equals(cat) || "event".equals(cat)) {
                bumpAllowed(sp);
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

            // 按 App 覆盖灵敏度（v1.8）：off 整个 App 放行；其余用覆盖阈值
            String overrides = sp.getString("app_overrides", "");
            int appTh = Classifier.appThreshold(overrides, pkg);
            if (appTh == Classifier.APP_OFF) {
                bumpAllowed(sp);
                broadcastLog();
                return;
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
            int effTh = appTh == Classifier.APP_DEFAULT ? threshold : appTh;

            Classifier.Verdict v = Classifier.classify(
                    rules, pkg, title, text, channel, channelName, cat, effTh);

            boolean shouldBlock = v.block;
            String hitReason = v.reason;
            int score = v.score;

            // 重复推送节流（v1.8）：只对「评分不足 / 无特征」而被放行的普通通知生效
            if (!shouldBlock && sp.getBoolean("throttle_enabled", true)
                    && (v.reason == null || v.reason.startsWith("评分不足"))) {
                String key = pkg + "|" + (channel.isEmpty() ? "*" : channel);
                if (throttle.shouldThrottle(key, now,
                        Throttle.WINDOW_MIN * 60_000L, Throttle.LIMIT)) {
                    shouldBlock = true;
                    hitReason = "重复推送节流（同渠道 10 分钟内第 6 条）";
                    score = 99;
                }
            }

            if (shouldBlock) {
                boolean observe = sp.getBoolean("observe_mode", false);
                boolean quiet = false;
                int qs = sp.getInt("quiet_start", -1);
                int qe = sp.getInt("quiet_end", -1);
                if (qs >= 0 && qe >= 0) {
                    Calendar c = Calendar.getInstance();
                    int nowMin = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
                    quiet = Classifier.inQuietWindow(qs, qe, nowMin);
                }
                String reason = hitReason == null ? "" : hitReason;
                if (observe || quiet) {
                    if (quiet) reason = "免打扰·" + reason;
                    recordLog(sp, pkg, title, text, channel, channelName, reason, score, cat, true);
                } else {
                    cancelNotification(sbn.getKey());
                    recordLog(sp, pkg, title, text, channel, channelName, reason, score, cat, false);
                }
                broadcastLog();
            } else {
                bumpAllowed(sp);
                // 白名单应用 / 渠道白名单的放行是用户明确允许的，不必进「最近放行」占位置
                boolean trusted = v.reason != null
                        && (v.reason.startsWith("白名单") || v.reason.startsWith("渠道白名单"));
                if (!trusted) {
                    recordAllowed(sp, pkg, title, text, channel, channelName,
                            v.reason == null ? "无特征" : v.reason);
                }
                broadcastLog();
            }
        } catch (Throwable t) {
            // 监听服务里绝不能抛异常，否则可能被系统解绑
        }
    }

    /** 记录「服务还活着」：最多每分钟写一次，用于 App 内自检显示最近监听活动时间。 */
    private void touchLastEvent(SharedPreferences sp, long now) {
        if (now - lastEventWrite < 60_000L) return;
        lastEventWrite = now;
        try {
            sp.edit().putLong("last_event", now).apply();
        } catch (Throwable ignore) {}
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

    /** 写入一条日志；observe=true 表示观察模式/免打扰时段「本该拦截但未撤」。 */
    private void recordLog(SharedPreferences sp, String pkg, String title, String text,
                           String ch, String chn, String hit, int score, String cat, boolean observe) {
        try {
            JSONArray arr = new JSONArray(sp.getString("log", "[]"));
            JSONObject o = new JSONObject();
            o.put("t", System.currentTimeMillis());
            o.put("pkg", pkg);
            o.put("title", cut(title, 80));
            o.put("text", cut(text, 120));
            o.put("hit", hit);
            o.put("sc", score);
            if (cat != null && !cat.isEmpty()) o.put("cat", cut(cat, 24));
            o.put("ch", cut(ch, 120));
            o.put("chn", cut(chn, 60));
            if (observe) o.put("obs", 1);

            JSONArray out = new JSONArray();
            out.put(o);
            for (int i = 0; i < arr.length() && out.length() < MAX_LOG; i++) out.put(arr.get(i));

            SharedPreferences.Editor ed = sp.edit().putString("log", out.toString());
            if (!observe) {
                // v1.6：按本地日期给「今日拦截」计数（跨天自动归零）；观察条目不计数
                String today = new SimpleDateFormat("yyyyMMdd", Locale.getDefault())
                        .format(new Date(System.currentTimeMillis()));
                long dayCount = today.equals(sp.getString("day_key", ""))
                        ? sp.getLong("day_blocked", 0L) + 1L : 1L;
                ed.putLong("blocked", sp.getLong("blocked", 0L) + 1L)
                  .putString("day_key", today)
                  .putLong("day_blocked", dayCount);
            }
            ed.apply();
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
