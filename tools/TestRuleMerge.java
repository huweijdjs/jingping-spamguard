import com.jingping.spamguard.RuleMerge;

import java.util.Map;

/** RuleMerge 单测（v1.6 规则导入合并，纯 Java）。 */
public class TestRuleMerge {
    static int pass = 0, fail = 0;

    static void check(String name, boolean ok, String detail) {
        if (ok) { pass++; System.out.println("PASS | " + name); }
        else { fail++; System.out.println("FAIL | " + name + " | " + detail); }
    }

    public static void main(String[] args) {
        // 1) 合并：本地保留、忽略大小写去重、只追加新条目
        RuleMerge.Merged m = RuleMerge.mergeLines("a\nb", "b\nc\nA", true);
        check("合并保序去重", m.text.equals("a\nb\nc") && m.added == 1 && m.skipped == 2,
                "text=" + m.text + " added=" + m.added + " skipped=" + m.skipped);

        // 2) 空值
        RuleMerge.Merged m2 = RuleMerge.mergeLines(null, null, true);
        check("空输入", m2.text.equals("") && m2.added == 0 && m2.skipped == 0, "text=" + m2.text);

        // 3) 导入里的注释行跳过、本地重复先折叠
        RuleMerge.Merged m3 = RuleMerge.mergeLines("x\nx\ny", "# c\nx\ny\nz", true);
        check("本地重复折叠+注释跳过", m3.text.equals("x\ny\nz") && m3.added == 1 && m3.skipped == 2,
                "text=" + m3.text + " added=" + m3.added + " skipped=" + m3.skipped);

        // 4) 纯文本前缀解析（中英文别名 + 等号/冒号/全角冒号）
        String raw = "# 注释\n// 也是注释\n黑名单=com.a\n白名单: com.b\n垃圾词=双十一\n" +
                "保护词：!家人\n渠道词=promo\n渠道黑名单=com.x|ch\nchanallow=com.y|*\n双十二\n";
        Map<String, String> f = RuleMerge.parsePlainText(raw);
        check("纯文本-黑名单", "com.a".equals(f.get("blacklist")), f.get("blacklist"));
        check("纯文本-白名单", "com.b".equals(f.get("whitelist")), f.get("whitelist"));
        check("纯文本-垃圾词+裸行归垃圾词", "双十一\n双十二".equals(f.get("spamwords")), f.get("spamwords"));
        check("纯文本-保护词", "!家人".equals(f.get("safewords")), f.get("safewords"));
        check("纯文本-渠道词", "promo".equals(f.get("channelwords")), f.get("channelwords"));
        check("纯文本-渠道黑名单", "com.x|ch".equals(f.get("chanblock")), f.get("chanblock"));
        check("纯文本-渠道白名单", "com.y|*".equals(f.get("chanallow")), f.get("chanallow"));

        // 5) 冲突统计（忽略大小写）
        int c = RuleMerge.countConflicts("com.a\nCOM.b", "com.B\ncom.c");
        check("冲突统计", c == 1, "c=" + c);

        System.out.println("-----------------------------");
        System.out.println("RuleMerge pass=" + pass + " fail=" + fail);
        if (fail > 0) System.exit(1);
    }
}
