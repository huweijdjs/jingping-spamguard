package com.jingping.spamguard;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;

/**
 * 规则导入合并（v1.6，纯 Java，无 Android 依赖，可在电脑 JVM 上单测）。
 *
 * 设计原则：只做「合并」——本地已保存的 7 类规则一条都不动，只把导入内容里本地没有的条目追加到末尾；
 * 重复条目（忽略大小写）跳过。灵敏度不在合并范围内，保持本地设置不变。
 */
public final class RuleMerge {
    private RuleMerge() {}

    public static final String[] KEYS = {
            "blacklist", "whitelist", "spamwords", "safewords", "channelwords", "chanblock", "chanallow"
    };

    public static final class Merged {
        public String text;
        public int added;
        public int skipped;
    }

    /** 把 add 里本地没有的行追加到 local 末尾（忽略大小写去重），不改动 local 原有内容与原顺序。 */
    public static Merged mergeLines(String local, String add, boolean ignoreCase) {
        Merged m = new Merged();
        StringBuilder sb = new StringBuilder();
        HashSet<String> seen = new HashSet<String>();
        if (local != null) {
            for (String line : local.split("\\r?\\n")) {
                String t = line.trim();
                if (t.isEmpty()) continue;
                String k = ignoreCase ? t.toLowerCase(Locale.ROOT) : t;
                if (seen.add(k)) {
                    if (sb.length() > 0) sb.append("\n");
                    sb.append(t);
                }
            }
        }
        if (add != null) {
            for (String line : add.split("\\r?\\n")) {
                String t = line.trim();
                if (t.isEmpty() || t.startsWith("#")) continue;
                String k = ignoreCase ? t.toLowerCase(Locale.ROOT) : t;
                if (seen.add(k)) {
                    if (sb.length() > 0) sb.append("\n");
                    sb.append(t);
                    m.added++;
                } else {
                    m.skipped++;
                }
            }
        }
        m.text = sb.toString();
        return m;
    }

    /** 字段名（中英文别名）-> 内部 key；认不出返回 null。 */
    public static String fieldOf(String p) {
        if (p == null) return null;
        String s = p.trim().toLowerCase(Locale.ROOT).replace(" ", "");
        if (s.equals("blacklist") || s.equals("black") || s.equals("黑名单")) return "blacklist";
        if (s.equals("whitelist") || s.equals("white") || s.equals("白名单")) return "whitelist";
        if (s.equals("spamwords") || s.equals("spam_words") || s.equals("spam") || s.equals("垃圾词") || s.equals("垃圾关键词")) return "spamwords";
        if (s.equals("safewords") || s.equals("safe_words") || s.equals("safe") || s.equals("保护词")) return "safewords";
        if (s.equals("channelwords") || s.equals("channel_words") || s.equals("channel") || s.equals("渠道词") || s.equals("渠道id")) return "channelwords";
        if (s.equals("chanblock") || s.equals("chan_block") || s.equals("渠道黑名单")) return "chanblock";
        if (s.equals("chanallow") || s.equals("chan_allow") || s.equals("渠道白名单")) return "chanallow";
        return null;
    }

    /**
     * 解析纯文本导入：
     *   每行「字段=内容」或「字段：内容」或「字段:内容」，字段支持中英文别名（黑名单=com.x、垃圾词=双十一…）；
     *   # 或 // 开头的行是注释；没有可识别前缀的行按「垃圾词」导入。
     */
    public static Map<String, String> parsePlainText(String raw) {
        Map<String, StringBuilder> b = new HashMap<String, StringBuilder>();
        for (String k : KEYS) b.put(k, new StringBuilder());
        if (raw != null) {
            for (String line : raw.split("\\r?\\n")) {
                String t = line.trim();
                if (t.isEmpty() || t.startsWith("#") || t.startsWith("//")) continue;
                int idx = firstSep(t);
                if (idx > 0) {
                    String p = t.substring(0, idx).trim();
                    String v = t.substring(idx + 1).trim();
                    String key = fieldOf(p);
                    if (key != null) {
                        if (!v.isEmpty()) append(b.get(key), v);
                        continue;
                    }
                }
                append(b.get("spamwords"), t); // 无前缀行 → 当垃圾关键词
            }
        }
        Map<String, String> out = new HashMap<String, String>();
        for (String k : KEYS) out.put(k, b.get(k).toString());
        return out;
    }

    /** 文本整理：去首尾空白、去空行、忽略大小写去重，保留首次出现顺序（v1.8 规则工具箱）。 */
    public static String dedupe(String raw) {
        if (raw == null) return "";
        LinkedHashSet<String> seen = new LinkedHashSet<String>();
        StringBuilder sb = new StringBuilder();
        for (String line : raw.split("\\r?\\n")) {
            String t = line.trim();
            if (t.isEmpty()) continue;
            String k = t.toLowerCase(Locale.ROOT);
            if (seen.add(k)) {
                if (sb.length() > 0) sb.append("\n");
                sb.append(t);
            }
        }
        return sb.toString();
    }

    /** 统计非空、非注释行数（用于规则计数显示）。 */
    public static int lineCount(String raw) {
        if (raw == null) return 0;
        int n = 0;
        for (String line : raw.split("\\r?\\n")) {
            String t = line.trim();
            if (!t.isEmpty() && !t.startsWith("#")) n++;
        }
        return n;
    }

    /** 统计同时出现在两份名单里的条目数（忽略大小写），用于导入后的冲突提示。 */
    public static int countConflicts(String a, String b) {
        HashSet<String> set = new HashSet<String>();
        if (a != null) {
            for (String line : a.split("\\r?\\n")) {
                String t = line.trim().toLowerCase(Locale.ROOT);
                if (!t.isEmpty()) set.add(t);
            }
        }
        int n = 0;
        if (b != null) {
            for (String line : b.split("\\r?\\n")) {
                String t = line.trim().toLowerCase(Locale.ROOT);
                if (!t.isEmpty() && set.contains(t)) n++;
            }
        }
        return n;
    }

    private static int firstSep(String s) {
        int best = -1;
        int a = s.indexOf('=');
        if (a > 0) best = a;
        int b = s.indexOf('：');
        if (b > 0 && (best < 0 || b < best)) best = b;
        int c = s.indexOf(':');
        if (c > 0 && (best < 0 || c < best)) best = c;
        return best;
    }

    private static void append(StringBuilder sb, String v) {
        if (sb.length() > 0) sb.append('\n');
        sb.append(v);
    }
}
