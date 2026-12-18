import com.jingping.spamguard.Classifier;
import com.jingping.spamguard.RuleMerge;
import com.jingping.spamguard.Throttle;

/** v1.8 新功能纯逻辑单测：免打扰时段 / 按 App 覆盖灵敏度 / 重复推送节流 / 规则整理。 */
public class TestFeatures {
    static int pass = 0, fail = 0;

    static void eq(String name, Object got, Object want) {
        boolean ok = (got == null) ? (want == null) : got.equals(want);
        if (ok) pass++;
        else { fail++; System.out.println("FAIL " + name + " got=" + got + " want=" + want); }
    }

    public static void main(String[] args) {
        // 1) 免打扰时段：跨零点 23:00–07:00
        int qs = 23 * 60, qe = 7 * 60;
        eq("quiet 23:00", Classifier.inQuietWindow(qs, qe, 23 * 60), true);
        eq("quiet 23:59", Classifier.inQuietWindow(qs, qe, 23 * 60 + 59), true);
        eq("quiet 00:00", Classifier.inQuietWindow(qs, qe, 0), true);
        eq("quiet 06:59", Classifier.inQuietWindow(qs, qe, 6 * 60 + 59), true);
        eq("quiet 07:00", Classifier.inQuietWindow(qs, qe, 7 * 60), false);
        eq("quiet 12:00", Classifier.inQuietWindow(qs, qe, 12 * 60), false);
        eq("quiet 22:59", Classifier.inQuietWindow(qs, qe, 22 * 60 + 59), false);
        // 同日时段 12:00–14:00
        eq("day 11:59", Classifier.inQuietWindow(12 * 60, 14 * 60, 11 * 60 + 59), false);
        eq("day 12:00", Classifier.inQuietWindow(12 * 60, 14 * 60, 12 * 60), true);
        eq("day 13:59", Classifier.inQuietWindow(12 * 60, 14 * 60, 13 * 60 + 59), true);
        eq("day 14:00", Classifier.inQuietWindow(12 * 60, 14 * 60, 14 * 60), false);
        // 未设置 / 空区间
        eq("quiet disabled", Classifier.inQuietWindow(-1, qe, 23 * 60), false);
        eq("quiet empty", Classifier.inQuietWindow(600, 600, 600), false);

        // 2) 按 App 覆盖灵敏度
        String ov = "com.a=strict\ncom.b=off\ncom.c=loose\ncom.d=standard\ncom.e=严格\ncom.f=不拦截\n com.g = loose \ncom.h=foo";
        eq("ov strict", Classifier.appThreshold(ov, "com.a"), Classifier.TH_STRICT);
        eq("ov off", Classifier.appThreshold(ov, "com.b"), Classifier.APP_OFF);
        eq("ov loose", Classifier.appThreshold(ov, "com.c"), Classifier.TH_LOOSE);
        eq("ov standard", Classifier.appThreshold(ov, "com.d"), Classifier.TH_STANDARD);
        eq("ov 中文 strict", Classifier.appThreshold(ov, "com.e"), Classifier.TH_STRICT);
        eq("ov 中文 off", Classifier.appThreshold(ov, "com.f"), Classifier.APP_OFF);
        eq("ov spaces", Classifier.appThreshold(ov, "com.g"), Classifier.TH_LOOSE);
        eq("ov bad value", Classifier.appThreshold(ov, "com.h"), Classifier.APP_DEFAULT);
        eq("ov unknown pkg", Classifier.appThreshold(ov, "com.zzz"), Classifier.APP_DEFAULT);
        eq("ov null", Classifier.appThreshold(null, "com.a"), Classifier.APP_DEFAULT);
        eq("ov empty", Classifier.appThreshold("", "com.a"), Classifier.APP_DEFAULT);

        // 3) 重复推送节流：同 key 10 分钟 5 条，第 6 条起拦
        Throttle t = new Throttle();
        long now = 1000000L, win = 10 * 60_000L;
        for (int i = 0; i < 5; i++) {
            eq("throttle allow #" + (i + 1), t.shouldThrottle("pkg|ch", now + i * 1000L, win, 5), false);
        }
        eq("throttle block #6", t.shouldThrottle("pkg|ch", now + 5000L, win, 5), true);
        eq("throttle block #7", t.shouldThrottle("pkg|ch", now + 6000L, win, 5), true);
        eq("throttle other key", t.shouldThrottle("pkg|other", now + 6000L, win, 5), false);
        // 窗口滑动：最早一条滑出后恢复放行
        eq("throttle after window", t.shouldThrottle("pkg|ch", now + win + 1L, win, 5), false);

        // 4) 规则整理：去重 / 计数
        eq("dedupe", RuleMerge.dedupe("A\n a \n\nB\nA\nC"), "A\nB\nC");
        eq("dedupe empty", RuleMerge.dedupe("  \n\n"), "");
        eq("dedupe null", RuleMerge.dedupe(null), "");
        eq("lineCount", RuleMerge.lineCount("# 注释\nA\n \nB\n# 注释2"), 2);
        eq("lineCount null", RuleMerge.lineCount(null), 0);

        System.out.println("Features pass=" + pass + " fail=" + fail);
        if (fail > 0) System.exit(1);
    }
}
