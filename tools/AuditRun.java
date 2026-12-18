package com.jingping.spamguard;

import java.util.ArrayList;
import java.util.List;

/**
 * 审查用基准库（v1.4 起）：两类语料走完整分类逻辑，统计误封（正常被拦）与漏拦（垃圾未拦）。
 *   A 组 NORMAL：正常、有用的通知，期望「放行」。任何一条被拦都是误封。
 *   B 组 SPAM  ：营销/推广类垃圾通知，期望「拦截」。任何一条未拦都是漏拦。
 * 用法：javac Classifier.java Defaults.java tools/AuditRun.java && java ... AuditRun [verbose]
 */
public class AuditRun {

    static class C {
        String label, pkg, title, text, ch, chn, cat;
        boolean spam; // true = 期望拦截；false = 期望放行
        C(String label, String pkg, String title, String text, String ch, String chn, String cat, boolean spam) {
            this.label = label; this.pkg = pkg; this.title = title; this.text = text;
            this.ch = ch; this.chn = chn; this.cat = cat; this.spam = spam;
        }
    }

    static C n(String label, String pkg, String ch, String chn, String title, String text) {
        return new C(label, pkg, title, text, ch, chn, "", false);
    }
    static C nCat(String label, String pkg, String ch, String chn, String cat, String title, String text) {
        return new C(label, pkg, title, text, ch, chn, cat, false);
    }
    static C s(String label, String pkg, String ch, String chn, String title, String text) {
        return new C(label, pkg, title, text, "default", "默认通知", "", true);
    }
    static C sCh(String label, String pkg, String ch, String chn, String title, String text) {
        return new C(label, pkg, title, text, ch, chn, "", true);
    }

    public static void main(String[] args) {
        boolean verbose = args.length > 0 && args[0].equals("-v");
        List<C> normal = normal();
        List<C> spam = spam();

        int fp = 0, tn = 0, fn = 0, tp = 0;
        List<String> fpList = new ArrayList<String>();
        List<String> fnList = new ArrayList<String>();

        for (C c : normal) {
            Classifier.Verdict v = judge(c);
            if (v.block) {
                fp++;
                fpList.add(c.label + " | " + c.pkg + " | " + c.title + " / " + c.text
                        + " | 原因=" + v.reason);
            } else tn++;
            if (verbose) System.out.println((v.block ? "误封 " : "放行 ") + c.label + " | " + v.reason + " | score=" + v.score);
        }
        for (C c : spam) {
            Classifier.Verdict v = judge(c);
            if (!v.block) {
                fn++;
                fnList.add(c.label + " | " + c.pkg + " | " + c.title + " / " + c.text
                        + " | 原因=" + (v.reason == null ? "无" : v.reason));
            } else tp++;
            if (verbose) System.out.println((v.block ? "拦截 " : "漏拦 ") + c.label + " | " + v.reason + " | score=" + v.score);
        }

        System.out.println("========== 审查结果 ==========");
        System.out.println("正常通知 " + normal.size() + " 条：放行 " + tn + "，误封 " + fp);
        System.out.println("垃圾通知 " + spam.size() + " 条：拦截 " + tp + "，漏拦 " + fn);
        if (!fpList.isEmpty()) {
            System.out.println("---- 误封清单 ----");
            for (String x : fpList) System.out.println("  [误封] " + x);
        }
        if (!fnList.isEmpty()) {
            System.out.println("---- 漏拦清单 ----");
            for (String x : fnList) System.out.println("  [漏拦] " + x);
        }
        System.out.println("SUMMARY normal=" + normal.size() + " fp=" + fp + " spam=" + spam.size() + " fn=" + fn);
    }

    static Classifier.Verdict judge(C c) {
        Classifier.Rules r = Classifier.Rules.parse(
                Defaults.BLACKLIST, Defaults.WHITELIST, Defaults.SPAM_WORDS,
                Defaults.SAFE_WORDS, Defaults.CHANNEL_WORDS, "", "");
        return Classifier.classify(r, c.pkg, c.title, c.text, c.ch, c.chn, c.cat, Classifier.TH_STANDARD);
    }

    // ---------------------------------------------------------------- 正常通知
    static List<C> normal() {
        List<C> l = new ArrayList<C>();
        // 白名单应用
        l.add(n("微信聊天", "com.tencent.mm", "chat", "聊天", "张三", "晚上一起吃饭吗？"));
        l.add(n("手机短信(银行)", "com.android.mms", "sms", "短信", "招商银行", "您尾号1234的账户支出人民币100.00元"));
        // 银行 / 支付 / 财务
        l.add(n("招行App支出", "cmb.pb", "txn", "交易提醒", "账户变动通知", "您尾号1234的账户于12月19日支出人民币100.00元"));
        l.add(n("工行App收入", "com.icbc", "txn", "账户通知", "收入提醒", "您尾号8888账户收入人民币8,500.00元"));
        l.add(n("建行信用卡账单", "com.chinamworld.main", "bill", "账单提醒", "信用卡账单", "您的龙卡信用卡本期账单已出，应还金额 3,200.00 元"));
        l.add(n("云闪付消费", "com.unionpay", "txn", "交易提醒", "消费提醒", "您尾号1234的银行卡消费人民币 56.00 元"));
        l.add(n("招行理财收益", "cmb.pb", "wealth", "理财通知", "收益提醒", "您持有的理财产品昨日收益 12.35 元"));
        l.add(n("支付宝余额宝", "com.eg.android.AlipayGphone", "income", "资金变动", "余额宝收益到账", "昨日收益 1.23 元已转入余额宝"));
        l.add(n("支付宝花呗账单", "com.eg.android.AlipayGphone", "bill2", "账单助手", "花呗账单已出", "本期账单 500.00 元，最后还款日 1 月 10 日"));
        l.add(n("个税退税", "cn.gov.tax.its", "notice", "服务提醒", "退税提醒", "您有一笔退税 520 元待领取，请及时确认"));
        l.add(n("公积金结息", "com.hnrecloud.hngjj", "gjj", "通知", "公积金结息", "您的住房公积金账户结息 123.45 元已入账"));
        l.add(n("医保账户", "cn.hsa.app", "notice", "消息通知", "医保账户变动", "您的医保个人账户入账 320.00 元"));
        l.add(n("社保缴费", "com.example.shebao", "notice", "通知", "社保缴费提醒", "2026年12月社保费已扣款 1,050.00 元"));
        // 电商物流 / 生活服务
        l.add(n("淘宝签收", "com.taobao.taobao", "logi", "交易物流", "包裹已签收", "您的订单已签收，感谢您的购买"));
        l.add(n("淘宝退款到账", "com.taobao.taobao", "trade", "交易物流", "退款通知", "退款已到账 200 元"));
        l.add(n("京东发货", "com.jingdong.app.mall", "logistics", "订单物流", "订单已发货", "您的订单已发货，点击查看物流详情"));
        l.add(n("京东白条账单", "com.jingdong.app.mall", "sys", "服务通知", "账单已出", "您的白条账单已出，点击查看"));
        l.add(n("顺丰派送", "com.sf.activity", "push", "物流动态", "快件通知", "您的快件正在派送中，请保持电话畅通"));
        l.add(n("菜鸟驿站取件码", "com.cainiao.wireless", "station", "取件通知", "取件码", "您的包裹已到驿站，取件码 3-2-1024"));
        l.add(n("丰巢", "com.fcbox.hivebox", "pickup", "取件提醒", "包裹待取", "您的包裹已存放至丰巢柜，请及时取件"));
        l.add(n("美团外卖", "com.sankuai.meituan", "order", "订单消息", "订单已送达", "您的美团订单已送达，点击查看详情"));
        l.add(n("饿了么", "me.ele", "order", "订单通知", "骑手已取餐", "骑手正在送餐，预计 12:30 送达"));
        l.add(n("滴滴行程结束", "com.sdu.didi.psnger", "trip", "行程通知", "行程结束", "行程结束，本次车费 23.50 元，已自动支付"));
        l.add(n("滴滴司机接单", "com.sdu.didi.psnger", "trip", "行程通知", "司机已接单", "司机已接单，预计 3 分钟到达上车点"));
        l.add(n("高德导航", "com.autonavi.minimap", "nav", "导航通知", "导航中", "正在导航 剩余 3.2 公里"));
        l.add(nCat("高德导航类别", "com.autonavi.minimap", "nav", "导航通知", "navigation", "导航中", "前方 500 米右转"));
        l.add(n("12306列车", "com.MobileTicket", "default", "出行通知", "出行提醒", "您购买的G1234次列车将在10:00开检"));
        l.add(n("12306候补", "com.MobileTicket", "default", "出行通知", "候补兑现成功", "您的候补订单已兑现，请及时支付"));
        l.add(n("航旅纵横值机", "com.umetrip.android.msky.app", "flight", "航班动态", "值机提醒", "您乘坐的CA1234航班已开放在线值机"));
        // 学校 / 考试 / 招聘
        l.add(n("论文答辩", "com.chaoxing.mobile", "notice", "教务通知", "答辩安排", "关于2027届毕业论文答辩安排的通知"));
        l.add(n("期末考试", "com.chaoxing.mobile", "notice", "教务通知", "考试安排", "2026-2027学年第一学期期末考试安排"));
        l.add(n("成绩发布", "com.chaoxing.mobile", "notice", "教务通知", "成绩发布", "您的期末成绩已发布，点击查看"));
        l.add(n("课程直播预告", "com.example.course", "course", "课程通知", "课程直播预告", "《财务管理》今晚19:00直播，点击进入课堂"));
        l.add(n("作业截止", "com.example.course", "hw", "作业通知", "作业提交提醒", "《经济数学》第三章作业将于23:59截止"));
        l.add(n("学习通签到", "com.chaoxing.mobile", "sign", "签到通知", "签到通知", "老师发起了签到，请在5分钟内完成"));
        l.add(n("面试邀请", "com.example.job", "notice", "求职通知", "面试邀请", "您有一场面试邀请待确认，请及时回复"));
        l.add(n("笔试通知", "com.example.job", "notice", "求职通知", "笔试通知", "请于明日10:00参加线上笔试"));
        // 政务 / 医疗 / 出行
        l.add(n("交管12123", "com.tmri.app.main", "notice", "业务提醒", "驾驶证到期", "您的驾驶证将于2027年1月到期，请及时换证"));
        l.add(n("医院挂号", "com.example.hospital", "reg", "就诊提醒", "挂号成功", "您已成功预约 12月20日 内科门诊"));
        l.add(n("医院报告", "com.example.hospital", "report", "报告通知", "检验报告已出", "您的检验报告已出，点击查看"));
        l.add(n("物业停水", "com.example.wuye", "notice", "小区通知", "停水通知", "因管网维修，明早8点至12点停水"));
        // 社交 / 内容 / 办公
        l.add(n("微博关注动态", "com.sina.weibo", "follow", "互动消息", "新微博", "你关注的人发布了新微博"));
        l.add(n("B站关注更新", "tv.danmaku.bili", "push", "动态通知", "关注的人更新了", "你关注的UP主更新了视频"));
        l.add(n("抖音评论", "com.ss.android.ugc.aweme", "comment", "互动消息", "新评论", "李四评论了你的视频：拍得真好"));
        l.add(n("抖音私信", "com.ss.android.ugc.aweme", "im", "私信", "新私信", "张三给你发了一条私信"));
        l.add(n("小红书点赞", "com.xingin.xhs", "like", "互动通知", "新点赞", "你的笔记获得 10 个赞"));
        l.add(n("钉钉会议", "com.alibaba.android.rimet", "meeting", "会议通知", "会议提醒", "10:00 开始的周会将在10分钟后开始"));
        l.add(n("钉钉打卡", "com.alibaba.android.rimet", "attendance", "考勤通知", "打卡提醒", "别忘记下班打卡"));
        l.add(n("企业微信审批", "com.tencent.wework", "approval", "审批通知", "审批通过", "你的报销申请已通过审批"));
        l.add(n("网易邮箱", "com.netease.mail", "mail", "邮件通知", "新邮件", "您有一封新邮件：关于项目进度"));
        l.add(n("百度网盘下载", "com.baidu.netdisk", "download", "下载通知", "下载完成", "3个文件下载完成，点击查看"));
        l.add(n("网易云每日推荐", "com.netease.cloudmusic", "daily", "每日推荐", "每日推荐", "为你推荐 30 首新歌"));
        l.add(n("系统更新", "com.coloros.ota", "update", "系统更新", "系统更新", "系统更新包 3.2GB 已下载完成"));
        l.add(n("应用更新", "com.heytap.market", "update", "更新通知", "应用更新", "3 个应用有可用更新"));
        l.add(n("运动步数", "com.heytap.shealth", "step", "健康提醒", "今日步数", "今日步数 8,000 步，消耗 320 千卡"));
        l.add(n("相册备份", "com.coloros.gallery3d", "backup", "备份通知", "云相册", "已备份 120 张照片"));
        l.add(n("论坛回复(thread_msg)", "com.example.forum", "thread_msg", "回复通知", "新回复", "张三回复了你的帖子"));
        l.add(n("运动记录(record_sync)", "com.heytap.shealth", "record_sync", "同步通知", "同步完成", "运动记录已同步"));
        l.add(n("意见反馈(feedback)", "com.example.app", "feedback", "反馈通知", "反馈已受理", "您提交的反馈已受理"));
        l.add(n("信用卡额度调升", "cmb.pb", "card", "卡片通知", "额度调整", "您的信用卡临时额度已调升至 50,000 元"));
        l.add(n("花呗额度提升", "com.eg.android.AlipayGphone", "notice", "服务提醒", "额度提升", "您的花呗额度已提升至 30000 元"));
        l.add(n("讲座直播预告", "com.chaoxing.mobile", "lecture", "讲座通知", "学术讲座", "《数字经济前沿》今晚19:30直播，点击进入"));
        l.add(n("物业费待缴", "com.example.wuye", "notice", "物业通知", "缴费提醒", "本月物业费 200.00 元待缴"));
        return l;
    }

    // ---------------------------------------------------------------- 垃圾通知
    static List<C> spam() {
        List<C> l = new ArrayList<C>();
        l.add(s("淘宝双11", "com.taobao.taobao", "promo", "活动优惠", "双11预售开启", "跨店满300减50，点击查看"));
        l.add(s("淘宝店铺上新", "com.taobao.taobao", "promo", "活动优惠", "你关注的店铺上新了", "新品已上架，快来看看"));
        l.add(s("淘宝直播推荐", "com.taobao.taobao", "live", "直播", "直播中", "主播推荐好物，点击进入直播间"));
        l.add(s("淘宝活动优惠", "com.taobao.taobao", "huodong", "活动优惠", "限时特惠", "惊喜连连 限时特惠"));
        l.add(s("京东白条分期", "com.jingdong.app.mall", "promo", "促销活动", "账单分期", "白条账单分期享5折优惠"));
        l.add(s("京东会员日", "com.jingdong.app.mall", "promo", "促销活动", "京东", "PLUS会员日 领券包邮"));
        l.add(s("京东为你推荐", "com.jingdong.app.mall", "recommend", "精选推荐", "京东", "为你推荐：冬季新品"));
        l.add(s("拼多多百亿补贴", "com.xunmeng.pinduoduo", "promo", "活动推荐", "限时秒杀", "百亿补贴 限时秒杀 砍价免费拿"));
        l.add(s("拼多多拼单", "com.xunmeng.pinduoduo", "promo", "活动推荐", "拼单更便宜", "差1人成团，点击查看"));
        l.add(s("抖音为你推荐", "com.ss.android.ugc.aweme", "recommend", "推荐", "为你推荐", "为你推荐新视频"));
        l.add(s("抖音开播", "com.ss.android.ugc.aweme", "live", "直播", "直播", "你关注的主播开播了"));
        l.add(s("抖音直播推荐", "com.ss.android.ugc.aweme", "live", "直播", "直播推荐", "来看看"));
        l.add(s("美团神券节", "com.sankuai.meituan", "promo", "活动优惠", "神券节", "天天领红包 满25减8"));
        l.add(s("美团优选精选", "com.sankuai.meituan.retail.v.android", "promo", "活动推荐", "美团优选", "每日精选 新鲜好物"));
        l.add(s("支付宝花呗免息", "com.eg.android.AlipayGphone", "promo", "活动推荐", "花呗", "花呗分期享3期免息"));
        l.add(s("支付宝集五福", "com.eg.android.AlipayGphone", "activity", "活动推荐", "集五福", "集五福 抽奖赢好礼"));
        l.add(s("滴滴打车券", "com.sdu.didi.psnger", "promo", "活动推荐", "滴滴", "打车券 立减10元"));
        l.add(s("滴滴邀请返现", "com.sdu.didi.psnger", "promo", "活动推荐", "滴滴", "邀请好友得现金 返现"));
        l.add(s("携程机票促销", "ctrip.android.view", "promo", "活动推荐", "机票狂欢周", "特价机票 低至1折"));
        l.add(s("招行信用卡分期", "cmb.pb", "promo", "营销活动", "信用卡分期", "手续费5折 立即办理"));
        l.add(s("平安银行开卡礼", "com.pingan.paces.ccms", "promo", "营销活动", "开卡福利", "新户首刷立减50元 抽奖"));
        l.add(s("移动5G套餐", "com.greenpoint.android.mc10086.activity", "promo", "营销活动", "中国移动", "升级5G套餐 享7折优惠 免费领会员"));
        l.add(s("众安医疗险", "com.zhongan.health.plus", "promo", "营销活动", "众安保险", "免费领取百万医疗险 限时"));
        l.add(s("度小满借贷", "com.duxiaoman.wallet", "promo", "活动推荐", "度小满", "最高可借20万元 日息低至0.02% 点击申请"));
        l.add(s("培训0元试听", "com.example.train", "promo", "课程推荐", "寒假集训营", "0元试听 仅限今天 点击报名"));
        l.add(s("装修0元设计", "com.example.zx", "promo", "活动推荐", "免费量房", "0元设计 抢名额"));
        l.add(s("医美充值", "com.example.yimei", "promo", "活动推荐", "周年庆", "充1000送500 限时"));
        l.add(s("游戏新服", "com.example.game", "promo", "活动推荐", "新服开启", "登录送豪礼 首充1元"));
        l.add(s("视频VIP 5折", "com.example.video", "promo", "会员活动", "VIP会员", "VIP会员限时5折 立即抢购"));
        l.add(s("积分兑换好礼", "com.example.mobile", "promo", "活动推荐", "积分提醒", "积分兑换好礼 即将过期"));
        l.add(s("教育精品课", "com.example.edu", "promo", "课程推荐", "精品课程", "限时特惠 名额有限 点击报名"));
        l.add(s("闲鱼降价", "com.taobao.idlefish", "promo", "活动推荐", "闲鱼", "你关注的宝贝降价了 直降50元"));
        l.add(s("小红书赢好礼", "com.xingin.xhs", "promo", "活动推荐", "参与话题", "参与话题赢好礼 点击参与"));
        l.add(s("外卖满减", "me.ele", "promo", "活动推荐", "外卖红包", "神券天天领 满20减5"));
        l.add(s("奶茶第二杯", "com.example.tea", "promo", "会员活动", "限时活动", "第二杯半价"));
        l.add(s("宽带免费升级", "com.example.bb", "promo", "活动推荐", "宽带", "免费升级 限时领取"));
        l.add(s("银行笔笔返现", "cmb.pb", "promo", "营销活动", "刷卡活动", "笔笔返现 刷卡金领取"));
        l.add(s("凭身份证借款", "com.example.loan", "promo", "活动推荐", "极速借款", "凭身份证即可借款 额度高 放款快"));
        l.add(s("房产抢购", "com.example.fang", "promo", "活动推荐", "学区房", "首付5万 抢购学区房"));
        l.add(s("游戏首充", "com.example.game2", "promo", "活动推荐", "新服", "首充6元送SSR 限时活动"));
        l.add(s("快递寄件券", "com.sf.activity", "promo", "活动推荐", "寄件优惠", "寄件立减3元 领券下单"));
        l.add(s("拼多多砍价", "com.xunmeng.pinduoduo", "promo", "活动推荐", "砍价免费拿", "还差1人砍价成功"));
        l.add(s("抖音开直播", "com.ss.android.ugc.aweme", "live", "直播", "开直播啦", "快来看看"));
        l.add(s("保险限时福利", "com.example.ins", "promo", "活动推荐", "专属保障", "限时福利 领取你的专属保障"));
        l.add(s("移动7折套餐", "com.greenpoint.android.mc10086.activity", "promo", "营销活动", "套餐优惠", "5G套餐 7折 优惠办理"));
        l.add(sCh("渠道名-活动优惠", "com.taobao.taobao", "huodong2", "活动优惠", "今日推荐", "看看这个"));
        l.add(sCh("渠道ID-promo", "com.jingdong.app.mall", "promo_channel", "通知", "京东", "您有一条新消息"));
        l.add(s("买一送一", "com.example.tea", "default", "默认通知", "限时活动", "全场买一送一"));
        l.add(s("话费券", "com.example.mobile", "default", "默认通知", "恭喜获得", "恭喜您获得 100 元话费券，点击领取"));
        l.add(s("签到领金币", "com.example.app", "default", "默认通知", "每日签到", "签到领金币"));
        l.add(s("宝箱好礼", "com.example.game", "default", "默认通知", "开宝箱", "开宝箱赢好礼"));
        return l;
    }
}
