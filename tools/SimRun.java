package com.jingping.spamguard;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 沙盘回放（无 Android 依赖，可在电脑 JVM 上直接运行）：
 * 用一条贴近真机使用场景的「通知流」把 Classifier + 学习逻辑完整跑一遍，
 * 对照每条通知的「期望」（A=应放行，B=应拦截）统计 漏拦 / 误拦，用来发现规则盲区。
 *
 * 编译运行：
 *   javac -encoding UTF-8 -d out src/com/jingping/spamguard/Classifier.java \
 *         src/com/jingping/spamguard/Defaults.java tools/SimRun.java
 *   java -cp out com.jingping.spamguard.SimRun
 */
public final class SimRun {

    static final class Prefs {
        String blacklist = Defaults.BLACKLIST;
        String whitelist = Defaults.WHITELIST;
        String spamwords = Defaults.SPAM_WORDS;
        String safewords = Defaults.SAFE_WORDS;
        String channelwords = Defaults.CHANNEL_WORDS;
        String chanblock = "";
        String chanallow = "";
        int threshold = Classifier.TH_STANDARD;
        int blocked = 0;
        int allowed = 0;
        final List<String> log = new ArrayList<String>();
        final List<String> allowLog = new ArrayList<String>();
    }

    static final class N {
        final String app, pkg, title, text, cid, cn, expect;

        N(String app, String pkg, String title, String text, String cid, String cn, String expect) {
            this.app = app;
            this.pkg = pkg;
            this.title = title;
            this.text = text;
            this.cid = cid;
            this.cn = cn;
            this.expect = expect;
        }
    }

    static N n(String app, String pkg, String title, String text, String cid, String cn, String expect) {
        return new N(app, pkg, title, text, cid, cn, expect);
    }

    static List<N> scenario() {
        List<N> s = new ArrayList<N>();
        // 白名单
        s.add(n("微信", "com.tencent.mm", "张三", "晚上一起吃饭吗", "chat", "聊天消息", "A"));
        s.add(n("微信", "com.tencent.mm", "家族群", "明天九点开会", "group", "群聊消息", "A"));
        // 纯垃圾 / 预装
        s.add(n("系统消息", "com.heytap.mcs", "推荐内容", "今日热点资讯", "default", "", "B"));
        s.add(n("游戏中心", "com.nearme.gamecenter", "新游上线", "点击查看", "default", "", "B"));
        // 淘宝
        s.add(n("淘宝", "com.taobao.taobao", "双十一狂欢开抢", "跨店满300减50，立即领取优惠券！", "default", "默认通知", "B"));
        s.add(n("淘宝", "com.taobao.taobao", "包裹已签收", "您的订单已签收，感谢使用", "logi", "交易物流", "A"));
        s.add(n("淘宝", "com.taobao.taobao", "淘宝", "你关注的店铺上新了", "c2", "默认通知", "B"));
        s.add(n("淘宝", "com.taobao.taobao", "消息", "为您推荐：猜你喜欢", "c3", "默认通知", "B"));
        s.add(n("淘宝", "com.taobao.taobao", "订单提醒", "您的订单已发货，点击查看物流详情", "logi2", "订单物流", "A"));
        s.add(n("淘宝", "com.taobao.taobao", "淘宝", "惊喜连连 限时特惠", "huodong", "活动优惠", "B"));
        s.add(n("淘宝", "com.taobao.taobao", "退款通知", "退款已到账 200元", "trade", "交易物流", "A"));
        // 京东
        s.add(n("京东", "com.jingdong.app.mall", "快递派送中", "您的快件正在派送，请保持电话畅通", "logistics", "订单物流", "A"));
        s.add(n("京东", "com.jingdong.app.mall", "京东", "满199减50 立即抢购", "promo", "促销活动", "B"));
        s.add(n("京东", "com.jingdong.app.mall", "特惠", "白条还款提醒：本月应还 520.00 元", "bill", "账单提醒", "A"));
        s.add(n("京东", "com.jingdong.app.mall", "京东白条", "账单分期享5折优惠", "sys", "服务通知", "B"));
        s.add(n("京东", "com.jingdong.app.mall", "账单已出", "您的白条账单已出，点击查看", "sys", "服务通知", "A"));
        // 美团
        s.add(n("美团", "com.sankuai.meituan", "外卖", "您的外卖订单已送达", "order", "订单消息", "A"));
        s.add(n("美团", "com.sankuai.meituan", "美团", "领红包 最高20元", "default", "默认通知", "B"));
        s.add(n("美团优选", "com.sankuai.meituan", "美团优选", "每日精选 新鲜好物", "select", "默认通知", "B"));
        // 拼多多
        s.add(n("拼多多", "com.xunmeng.pinduoduo", "拼多多", "恭喜你获得免单机会", "default", "默认通知", "B"));
        s.add(n("拼多多", "com.xunmeng.pinduoduo", "您的订单已签收", "感谢使用", "logistics", "订单物流", "A"));
        s.add(n("拼多多", "com.xunmeng.pinduoduo", "拼多多", "限时秒杀 1元购", "default", "默认通知", "B"));
        // 抖音
        s.add(n("抖音", "com.ss.android.ugc.aweme", "李四", "李四 评论了你的视频：厉害", "comments", "互动消息", "A"));
        s.add(n("抖音", "com.ss.android.ugc.aweme", "为你推荐", "为你推荐新视频", "default", "默认通知", "B"));
        s.add(n("抖音", "com.ss.android.ugc.aweme", "直播", "你关注的主播正在直播", "live", "直播通知", "B"));
        // 支付宝
        s.add(n("支付宝", "com.eg.android.AlipayGphone", "余额宝", "余额宝昨日收益1.23元", "default", "服务通知", "A"));
        s.add(n("支付宝", "com.eg.android.AlipayGphone", "花呗", "花呗分期享3期免息", "default", "服务通知", "B"));
        s.add(n("支付宝", "com.eg.android.AlipayGphone", "支付助手", "支付成功 20元", "pay", "交易提醒", "A"));
        s.add(n("支付宝", "com.eg.android.AlipayGphone", "优惠", "支付立减5元", "pay2", "优惠活动", "B"));
        // 滴滴
        s.add(n("滴滴出行", "com.sdu.didi.psnger", "行程结束", "行程结束，本次车费 23.50 元", "trip", "行程通知", "A"));
        s.add(n("滴滴出行", "com.sdu.didi.psnger", "出行优惠", "打车立减10元", "default", "默认通知", "B"));
        // 顺丰
        s.add(n("顺丰速运", "com.sf.activity", "快件通知", "您的快件已到达，点击查看详情", "push", "物流动态", "A"));
        // 运营商
        s.add(n("中国移动", "com.example.cmcc", "话费提醒", "本月话费 58 元已充值成功", "bill", "话费通知", "A"));
        s.add(n("中国移动", "com.example.cmcc", "优惠", "话费充值满100减20", "notice", "服务通知", "B"));
        // 银行
        s.add(n("招商银行", "com.example.bank", "动账提醒", "尾号1234储蓄卡扣款20元，余额1000.00元", "tx", "交易通知", "A"));
        s.add(n("招商银行", "com.example.bank", "验证码", "【招商银行】验证码 123456，5分钟内有效", "default", "验证码通知", "A"));
        s.add(n("招商银行", "com.example.bank", "信用卡", "信用卡账单分期享5折优惠", "mkt", "服务通知", "B"));
        // 铁路 12306
        s.add(n("铁路12306", "com.MobileTicket", "出行提醒", "您购买的G1234次列车将在10:00开检", "default", "出行通知", "A"));
        s.add(n("高德地图", "com.autonavi.minimap", "导航中", "正在导航 剩余 3.2 公里", "nav", "导航通知", "A"));
        return s;
    }

    public static void main(String[] args) {
        Prefs p = new Prefs();
        List<N> list = scenario();
        int ok = 0, missed = 0, wrong = 0;
        System.out.println("=== 沙盘回放：共 " + list.size() + " 条通知 ===");
        for (N it : list) {
            Classifier.Rules r = Classifier.Rules.parse(p.blacklist, p.whitelist, p.spamwords,
                    p.safewords, p.channelwords, p.chanblock, p.chanallow);
            Classifier.Verdict v = Classifier.classify(r, it.pkg, it.title, it.text, it.cid, it.cn, p.threshold);
            String got = v.block ? "B" : "A";
            String mark;
            if (got.equals(it.expect)) {
                mark = "OK  ";
                ok++;
            } else if ("A".equals(it.expect)) {
                mark = "误拦";
                wrong++;
            } else {
                mark = "漏拦";
                missed++;
            }
            if (v.block) {
                p.log.add("[" + v.reason + "] " + it.app + " | " + it.title + " | " + it.text);
            } else {
                p.allowLog.add("[" + (v.reason == null ? "无特征" : v.reason) + "] " + it.app + " | " + it.title + " | " + it.text);
            }
            System.out.println(String.format(Locale.ROOT, "%-4s 期望%s 实际%s | %-6s | %-10s | %-22s | 原因=%s",
                    mark, it.expect, got, it.app, it.cn, it.text, v.reason));
        }
        System.out.println("-------------------------------------------------");
        System.out.println("合计 " + list.size() + " 条：符合期望 " + ok + "，漏拦 " + missed + "，误拦 " + wrong);
    }
}
