package com.jingping.spamguard;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 纯 Java 规则 + 评分分类器 v1.5（不依赖 Android，可在电脑 JVM 上直接单测）。
 *
 * 判定顺序（从高到低）：
 *   1. 应用白名单                        -> 放行
 *   2. 渠道白名单 pkg|channelId（或 pkg|*）-> 放行
 *   3. 系统类别 promo / recommendation    -> 拦截
 *   4. 应用黑名单                        -> 拦截（只放纯垃圾/预装推广 App）
 *   5. 绝对保护词 / 用户 ! 保护词 / 验证码正则 -> 放行（永不让位，渠道黑名单也要让位）
 *   6. 渠道黑名单 pkg|channelId（或 pkg|*）-> 拦截
 *   7. 软保护词                          -> 若正文里同时出现强促销信号（强垃圾词 / 满减折扣 / 退订）
 *                                          则不让位、继续往下评分；否则放行
 *   8. 系统类别 call/alarm/event/err/progress/transport/navigation/sys/status -> 放行
 *   9. 渠道 ID 按分隔符切词后含渠道词      -> 拦截（整词匹配，避免 thread_msg/feedback 被误伤）
 *  10. 渠道名称含敏感词                  -> 拦截（但渠道名含「订单/物流/交易/验证码…」等功能词时豁免）
 *  11. 打分：垃圾词(+4/个) + 弱词(+2/个) + 折扣(满减/立减/几折/省X，+4)
 *            + 金额(X元，+2) + 诱导点击(+2) + 退订字样(+4) + 连续感叹号(+1) + 表情(+1)
 *      分数 >= 阈值 -> 拦截；否则放行
 *
 * 阈值：严格=2，标准=4，宽松=6。
 */
public final class Classifier {
    private Classifier() {}

    public static final int TH_STRICT = 2;
    public static final int TH_STANDARD = 4;
    public static final int TH_LOOSE = 6;

    /** 按 App 覆盖灵敏度：跟随全局。 */
    public static final int APP_DEFAULT = -2;
    /** 按 App 覆盖灵敏度：不拦截（该 App 所有通知直接放行）。 */
    public static final int APP_OFF = -1;

    /**
     * 解析「按 App 覆盖灵敏度」配置（每行 包名=loose|standard|strict|off，支持中文别名）。
     * 找不到匹配的包名返回 APP_DEFAULT。
     */
    public static int appThreshold(String overrides, String pkg) {
        if (overrides == null || pkg == null) return APP_DEFAULT;
        String p = pkg.trim().toLowerCase(Locale.ROOT);
        if (p.isEmpty()) return APP_DEFAULT;
        for (String line : overrides.split("\\r?\\n")) {
            String s = line.trim();
            if (s.isEmpty() || s.startsWith("#")) continue;
            int i = s.indexOf('=');
            if (i <= 0) continue;
            if (!s.substring(0, i).trim().toLowerCase(Locale.ROOT).equals(p)) continue;
            String m = s.substring(i + 1).trim().toLowerCase(Locale.ROOT);
            if (m.equals("off") || m.equals("disable") || m.equals("关闭") || m.equals("不拦截") || m.equals("0")) return APP_OFF;
            if (m.equals("loose") || m.equals("low") || m.equals("宽松") || m.equals("6")) return TH_LOOSE;
            if (m.equals("strict") || m.equals("严格") || m.equals("2")) return TH_STRICT;
            if (m.equals("standard") || m.equals("std") || m.equals("标准") || m.equals("4")) return TH_STANDARD;
            return APP_DEFAULT;
        }
        return APP_DEFAULT;
    }

    /**
     * 免打扰时段判断：startMin / endMin 为当天 0 点起的分钟数（如 23:00 = 1380）。
     * 支持跨零点的时段（start > end，如 23:00–07:00）；任一为负或 start == end 视为未设置。
     */
    public static boolean inQuietWindow(int startMin, int endMin, int nowMin) {
        if (startMin < 0 || endMin < 0 || startMin == endMin) return false;
        if (startMin < endMin) return nowMin >= startMin && nowMin < endMin;
        return nowMin >= startMin || nowMin < endMin;
    }

    /** 内置弱信号词：单独命中(+2)不够，和别的信号叠加才拦。 */
    private static final String[] WEAK_WORDS = {
            "上新", "新品", "推荐", "热点", "资讯", "快讯", "头条", "惊喜", "签到",
            "福利", "直播", "会员", "积分", "专享", "尊享", "别错过", "不容错过",
            "来看看", "快来看", "限时", "特惠", "领取", "活动", "预告",
            "关注", "精选", "好物", "成团", "好礼", "豪礼", "礼包", "首充", "试听", "额度", "金币", "宝箱"
    };

    /** 渠道「用户可见名称」里的敏感词：命中就整条渠道拦掉。 */
    private static final String[] CH_NAME_WORDS = {
            "活动", "优惠", "促销", "福利", "推荐", "精选", "热点", "资讯", "直播",
            "上新", "特惠", "秒杀", "抽奖", "领券", "红包", "广告", "推广", "营销",
            "运营", "热榜", "看点"
    };

    /** 渠道名称里出现这些「功能性词」时，说明这条渠道大概率是业务通知，豁免渠道名拦截。 */
    private static final String[] CH_SAFE_NAME_WORDS = {
            "订单", "物流", "快递", "派送", "取件", "签收", "交易", "验证码", "到账",
            "还款", "预警", "天气", "聊天", "通话", "短信", "日历", "闹钟", "日程",
            "安全", "账户", "余额", "账单", "出行", "外卖", "行程", "航班", "列车",
            "考试", "成绩", "会议"
    };

    /** 绝对保护词：命中就放行，即使文案里同时有促销词（验证码、银行、考试、预警…）。 */
    private static final Set<String> HARD_SAFE = new HashSet<String>(Arrays.asList(
            "验证码", "校验码", "动态码", "预警", "台风", "暴雨", "寒潮", "高温", "大风",
            "雷电", "冰雹", "橙色", "红色预警", "到账", "入账", "还款", "扣款",
            "扣费", "转账", "收款", "余额", "电费", "水费", "燃气", "社保", "医保",
            "公积金", "逾期", "停水", "停电", "通话", "来电", "未接", "成绩", "准考证",
            "面试", "录用", "资格审查", "考试", "体检", "论文", "答辩", "家人", "值机",
            "登机", "检票", "航班", "列车", "停运"
    ));

    /** 强促销词：软保护词遇到它们（或折扣/退订）就不再无条件放行。 */
    private static final String[] HARD_PROMO = {
            "双十一", "双11", "618", "双十二", "大促", "秒杀", "抢购", "开抢", "特价",
            "优惠券", "领券", "优惠", "满减", "折扣", "包邮", "拼团", "砍价", "清仓",
            "甩卖", "红包", "抽奖", "免单", "返现", "省钱", "低价", "爆款", "会员日",
            "免费领", "0元购", "9块9", "1元购", "立即领取", "中奖",
            "限时", "特惠", "免费", "仅限", "名额有限", "豪礼", "首充", "试听", "拼单",
            "免息", "话费券", "流量券", "体验券", "代金券", "抵用券"
    };

    /** 折扣类写法：满x减y、立减x、直降x、x折、省x、￥x、券后x。 */
    private static final Pattern P_DISCOUNT = Pattern.compile(
            "(满\\s*\\d+(\\.\\d+)?\\s*减\\s*\\d+)|(立减\\s*\\d+)|(直降\\s*\\d+)|(\\d+(\\.\\d+)?\\s*折)" +
            "|(省\\s*\\d+)|(￥\\s*\\d+)|(¥\\s*\\d+)|(券后\\s*\\d+)" +
            "|(买\\s*[0-9一二三]\\s*送\\s*[0-9一二三])|(充\\s*\\d+\\s*送\\s*\\d+)|((?<![0-9.])0\\s*元)|(半价)");

    /** 普通金额：x元 / x块。 */
    private static final Pattern P_AMOUNT = Pattern.compile("(\\d+(\\.\\d+)?\\s*(元|块))");

    private static final Pattern P_CTA = Pattern.compile(
            "(点击|立即|马上|快去|速去|戳|前往|长按)[^。！？!?\\n]{0,8}" +
            "(领取|抢购|抢|参与|购买|下单|进入|打开|了解|预约|报名|下载)");

    private static final Pattern P_OTP = Pattern.compile(
            "(验证码|校验码|动态码|安全码|口令)[^0-9]{0,8}\\d{3,6}");

    private static final String EMOJIS = "🔥🎁💰🧧💥🎉✨⚡🎊🉐💸🛒🆓";

    /** Android 标准通知类别里的「宣传 / 推荐」：直接当垃圾处理。 */
    private static final String[] PROMO_CATS = {"promo", "recommendation"};

    /** Android 标准通知类别里偏「系统 / 事务」的：直接放行。 */
    private static final String[] SAFE_CATS = {
            "call", "alarm", "event", "err", "progress", "transport", "navigation", "sys", "status"
    };

    public static final class Verdict {
        public final boolean block;
        public final String reason;
        public final int score;

        Verdict(boolean block, String reason, int score) {
            this.block = block;
            this.reason = reason;
            this.score = score;
        }
    }

    public static final class Rules {
        public final Set<String> blacklist = new LinkedHashSet<String>();
        public final Set<String> whitelist = new LinkedHashSet<String>();
        public final Set<String> chanBlock = new LinkedHashSet<String>();
        public final Set<String> chanAllow = new LinkedHashSet<String>();
        public final List<String> spamWords = new ArrayList<String>();
        public final List<String> safeWords = new ArrayList<String>();
        public final Set<String> hardSafeExtra = new LinkedHashSet<String>();
        public final List<String> channelWords = new ArrayList<String>();

        public static Rules parse(String blacklist, String whitelist, String spamWords,
                                  String safeWords, String channelWords,
                                  String chanBlock, String chanAllow) {
            Rules r = new Rules();
            fillSet(r.blacklist, blacklist, true);
            fillSet(r.whitelist, whitelist, true);
            fillSet(r.chanBlock, chanBlock, true);
            fillSet(r.chanAllow, chanAllow, true);
            fillList(r.spamWords, spamWords, true);
            fillSafe(r.safeWords, r.hardSafeExtra, safeWords);
            fillChannelWords(r.channelWords, channelWords);
            return r;
        }

        private static void fillChannelWords(List<String> list, String raw) {
            if (raw == null) return;
            for (String line : raw.split("\\r?\\n")) {
                String s = line.trim();
                if (s.isEmpty() || s.startsWith("#")) continue;
                String t = normToken(s);
                if (!t.isEmpty()) list.add(t);
            }
        }

        private static void fillSafe(List<String> soft, Set<String> hard, String raw) {
            if (raw == null) return;
            for (String line : raw.split("\\r?\\n")) {
                String s = line.trim();
                if (s.isEmpty() || s.startsWith("#")) continue;
                if (s.startsWith("!")) {
                    String w = s.substring(1).trim().toLowerCase(Locale.ROOT);
                    if (!w.isEmpty()) hard.add(w);
                } else {
                    soft.add(s.toLowerCase(Locale.ROOT));
                }
            }
        }

        private static void fillSet(Set<String> set, String raw, boolean toLower) {
            if (raw == null) return;
            for (String line : raw.split("\\r?\\n")) {
                String s = line.trim();
                if (s.isEmpty() || s.startsWith("#")) continue;
                set.add(toLower ? s.toLowerCase(Locale.ROOT) : s);
            }
        }

        private static void fillList(List<String> list, String raw, boolean toLower) {
            if (raw == null) return;
            for (String line : raw.split("\\r?\\n")) {
                String s = line.trim();
                if (s.isEmpty() || s.startsWith("#")) continue;
                list.add(toLower ? s.toLowerCase(Locale.ROOT) : s);
            }
        }
    }

    /** 把渠道 ID 按非字母数字切词：thread_msg -> {thread, msg}。 */
    private static Set<String> tokensOf(String id) {
        Set<String> out = new LinkedHashSet<String>();
        String s = lower(id);
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) {
                cur.append(c);
            } else if (cur.length() > 0) {
                out.add(cur.toString());
                cur.setLength(0);
            }
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out;
    }

    /** 规则词同样只保留字母数字：ad_ / _ad -> ad，hot_ -> hot。 */
    private static String normToken(String w) {
        String s = lower(w);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) sb.append(c);
        }
        return sb.toString();
    }

    private static boolean matchChan(Set<String> set, String pkg, String ch) {
        if (set.isEmpty()) return false;
        if (set.contains(pkg + "|" + ch)) return true;
        return set.contains(pkg + "|*");
    }

    private static String lower(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT);
    }

    private static String join(List<String> list) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append("+");
            sb.append(list.get(i));
        }
        return sb.toString();
    }

    private static boolean containsAny(String s, String[] words) {
        for (String w : words) {
            if (s.contains(w)) return true;
        }
        return false;
    }

    /** 是否出现「强促销信号」：软保护词遇到它就不放行。 */
    private static boolean hasHardPromo(String content) {
        if (containsAny(content, HARD_PROMO)) return true;
        if (P_DISCOUNT.matcher(content).find()) return true;
        return content.contains("退订") || content.contains("回t") || content.contains("回 td")
                || content.contains("退t");
    }

    public static Verdict classify(Rules r, String pkg, String title, String text,
                                   String channelId, String channelName, int threshold) {
        return classify(r, pkg, title, text, channelId, channelName, "", threshold);
    }

    public static Verdict classify(Rules r, String pkg, String title, String text,
                                   String channelId, String channelName, String category, int threshold) {
        String p = lower(pkg);
        String ch = lower(channelId);
        String cat = lower(category);

        if (r.whitelist.contains(p)) return new Verdict(false, "白名单应用", 0);
        if (matchChan(r.chanAllow, p, ch)) return new Verdict(false, "渠道白名单", 0);
        if (containsAny(cat, PROMO_CATS)) return new Verdict(true, "系统类别:" + cat, 99);
        if (r.blacklist.contains(p)) return new Verdict(true, "黑名单应用", 99);

        String content = lower(title) + " " + lower(text);
        if (content.trim().isEmpty()) return new Verdict(false, null, 0);

        for (String w : r.hardSafeExtra) {
            if (!w.isEmpty() && content.contains(w)) return new Verdict(false, "绝对保护词:" + w, 0);
        }

        String softHit = null;
        for (String w : r.safeWords) {
            if (w.isEmpty() || !content.contains(w)) continue;
            if (HARD_SAFE.contains(w)) return new Verdict(false, "保护词:" + w, 0);
            if (softHit == null) softHit = w;
        }
        if (P_OTP.matcher(content).find()) return new Verdict(false, "验证码", 0);

        // v1.4：渠道黑名单让位于绝对保护词/验证码（防止把验证码、银行动账类一起拦掉）
        if (matchChan(r.chanBlock, p, ch)) return new Verdict(true, "渠道黑名单", 99);

        if (softHit != null && !hasHardPromo(content)) {
            return new Verdict(false, "保护词:" + softHit, 0);
        }
        if (containsAny(cat, SAFE_CATS)) return new Verdict(false, "系统类别:" + cat, 0);

        Set<String> chTokens = tokensOf(ch);
        if (!chTokens.isEmpty()) {
            for (String w : r.channelWords) {
                if (!w.isEmpty() && chTokens.contains(w)) return new Verdict(true, "渠道ID:" + w, 99);
            }
        }
        String cn = lower(channelName);
        if (!cn.isEmpty() && !containsAny(cn, CH_SAFE_NAME_WORDS)) {
            for (String w : CH_NAME_WORDS) {
                if (cn.contains(w)) return new Verdict(true, "渠道名:" + w, 99);
            }
        }

        int score = 0;
        List<String> why = new ArrayList<String>();

        int n = 0;
        for (String w : r.spamWords) {
            if (w.isEmpty()) continue;
            if (content.contains(w)) {
                score += 4;
                if (why.size() < 2) why.add(w);
                if (++n >= 3) break;
            }
        }
        n = 0;
        for (String w : WEAK_WORDS) {
            if (content.contains(w)) {
                score += 2;
                if (why.size() < 2) why.add(w);
                if (++n >= 2) break;
            }
        }
        if (P_DISCOUNT.matcher(content).find()) {
            score += 4;
            if (why.size() < 2) why.add("折扣");
        }
        if (P_AMOUNT.matcher(content).find()) {
            score += 2;
            if (why.size() < 2) why.add("金额");
        }
        if (P_CTA.matcher(content).find()) {
            score += 2;
            if (why.size() < 2) why.add("诱导点击");
        }
        if (content.contains("退订") || content.contains("回t") || content.contains("回 td")
                || content.contains("退t")) {
            score += 4;
            if (why.size() < 2) why.add("退订字样");
        }
        int ex = 0;
        for (int i = 0; i < content.length(); i++) {
            char c = content.charAt(i);
            if (c == '!' || c == '！') ex++;
        }
        if (ex >= 2) {
            score += 1;
            if (why.size() < 2) why.add("感叹号");
        }
        boolean emo = false;
        for (int i = 0; i < content.length() && !emo; i++) {
            if (EMOJIS.indexOf(content.charAt(i)) >= 0) emo = true;
        }
        if (emo) {
            score += 1;
            if (why.size() < 2) why.add("表情");
        }

        if (score >= threshold) {
            return new Verdict(true, "评分" + score + "(" + join(why) + ")", score);
        }
        return new Verdict(false, score > 0 ? "评分不足:" + score : null, score);
    }
}
