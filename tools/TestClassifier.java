import com.jingping.spamguard.Classifier;
import com.jingping.spamguard.Defaults;

public class TestClassifier {
    static int pass = 0, fail = 0;

    static Classifier.Rules def() {
        return Classifier.Rules.parse(Defaults.BLACKLIST, Defaults.WHITELIST, Defaults.SPAM_WORDS,
                Defaults.SAFE_WORDS, Defaults.CHANNEL_WORDS, "", "");
    }

    static void expect(String name, boolean wantBlock, Classifier.Verdict v) {
        boolean ok = v.block == wantBlock;
        System.out.println((ok ? "PASS" : "FAIL") + " | " + name + " | block=" + v.block
                + " reason=" + v.reason + " score=" + v.score);
        if (ok) pass++; else fail++;
    }

    public static void main(String[] a) {
        Classifier.Rules r = def();
        int S = Classifier.TH_STANDARD;

        // ---- 应用白/黑名单 ----
        expect("微信白名单放行", false,
                Classifier.classify(r, "com.tencent.mm", "张三", "晚上一起吃饭吗", "chat", "", S));
        expect("系统消息整包黑名单", true,
                Classifier.classify(r, "com.heytap.mcs", "系统消息", "欢迎使用", "default", "", S));
        expect("游戏中心整包黑名单", true,
                Classifier.classify(r, "com.nearme.gamecenter", "新游上线", "点击查看", "", "", S));

        // ---- 同一个 App 内区分：淘宝 ----
        expect("淘宝营销-双十一满减", true,
                Classifier.classify(r, "com.taobao.taobao", "淘宝",
                        "双十一狂欢开抢，跨店满300减50，立即领取优惠券！", "default", "默认通知", S));
        expect("淘宝营销-渠道名活动优惠", true,
                Classifier.classify(r, "com.taobao.taobao", "上新了", "来看看", "c1", "活动优惠", S));
        expect("淘宝物流-订单签收放行", false,
                Classifier.classify(r, "com.taobao.taobao", "包裹已签收",
                        "您的订单已签收，感谢使用", "logi", "交易物流", S));

        // ---- 同一个 App 内区分：京东 ----
        expect("京东物流-派送放行", false,
                Classifier.classify(r, "com.jingdong.app.mall", "快递派送中",
                        "您的快件正在派送，请保持电话畅通", "logistics", "订单物流", S));
        expect("京东营销-满减抢购", true,
                Classifier.classify(r, "com.jingdong.app.mall", "京东",
                        "会员专享 满199减50 立即抢购", "promo", "", S));
        expect("京东营销-渠道ID promo", true,
                Classifier.classify(r, "com.jingdong.app.mall", "今日新闻", "今日新闻速览",
                        "promo_channel", "", S));

        // ---- 同一个 App 内区分：美团外卖 ----
        expect("美团外卖-订单送达放行", false,
                Classifier.classify(r, "com.sankuai.meituan", "外卖", "您的外卖订单已送达",
                        "order", "", S));
        expect("美团营销-红包", true,
                Classifier.classify(r, "com.sankuai.meituan", "美团", "领红包 最高20元",
                        "default", "默认通知", S));

        // ---- 保护词优先 ----
        expect("银行扣款放行(尽管有金额)", false,
                Classifier.classify(r, "com.example.bank", "动账提醒",
                        "尾号1234储蓄卡扣款20元，余额1000.00元", "tx", "交易通知", S));
        expect("验证码放行", false,
                Classifier.classify(r, "com.example.bank", "验证码",
                        "【某银行】验证码123456，5分钟内有效", "default", "", S));
        expect("动态口令正则放行", false,
                Classifier.classify(r, "com.example.app", "安全提示",
                        "您的动态口令 456123，请勿泄露", "default", "", S));
        expect("天气预警放行", false,
                Classifier.classify(r, "com.example.weather", "气象台", "台风橙色预警",
                        "warn", "预警通知", S));
        expect("充值话费放行", false,
                Classifier.classify(r, "com.example.carrier", "话费提醒",
                        "本月话费100元已充值成功", "bill", "", S));

        // ---- 评分机制 ----
        expect("单弱词(今日推荐)标准下放行", false,
                Classifier.classify(r, "com.example.news", "推荐", "今日推荐", "c_default", "", S));
        expect("单弱词(今日推荐)严格下拦截", true,
                Classifier.classify(r, "com.example.news", "推荐", "今日推荐", "c_default", "",
                        Classifier.TH_STRICT));
        expect("双弱词(推荐+新品)标准下拦截", true,
                Classifier.classify(r, "com.example.shop", "推荐", "新品 编辑推荐", "default", "", S));
        expect("强词+弱词(会员日)标准拦截/宽松放行", true,
                Classifier.classify(r, "com.example.shop", "会员日", "会员日快乐", "default", "", S));
        expect("双弱词(推荐+新品)宽松下放行", false,
                Classifier.classify(r, "com.example.shop", "推荐", "新品 编辑推荐", "default", "",
                        Classifier.TH_LOOSE));
        expect("退订字样拦截", true,
                Classifier.classify(r, "com.example.shop", "温馨提示", "感谢阅读，回复T退订",
                        "default", "", S));
        expect("诱导点击(立即查看)拦截", true,
                Classifier.classify(r, "com.example.shop", "消息", "立即查看", "default", "", S));
        expect("普通点击查看详情不拦截(v1.5)", false,
                Classifier.classify(r, "com.example.shop", "消息", "点击查看详情", "default", "", S));
        expect("仅有金额(立减200元)拦截", true,
                Classifier.classify(r, "com.example.shop", "通知", "立减200元", "default", "", S));
        expect("无信号短句放行", false,
                Classifier.classify(r, "com.example.shop", "小提示", "明天见", "default", "", S));
        expect("空内容放行", false,
                Classifier.classify(r, "com.example.shop", "", "", "default", "", S));

        // ---- 渠道学习/渠道规则 ----
        Classifier.Rules r2 = Classifier.Rules.parse(
                "com.taobao.taobao", "", Defaults.SPAM_WORDS, Defaults.SAFE_WORDS,
                Defaults.CHANNEL_WORDS,
                "com.taobao.taobao|promo2\ncom.foo|*",
                "com.taobao.taobao|logi");
        expect("渠道白名单优先于应用黑名单", false,
                Classifier.classify(r2, "com.taobao.taobao", "包裹已签收", "您的订单已签收",
                        "logi", "交易物流", S));
        expect("渠道白名单不覆盖其他渠道→黑名单仍生效", true,
                Classifier.classify(r2, "com.taobao.taobao", "今日", "随便聊聊", "promo3", "", S));
        expect("渠道黑名单优先于保护词", true,
                Classifier.classify(r2, "com.taobao.taobao", "包裹签收", "您的订单已签收",
                        "promo2", "", S));
        expect("通配渠道黑名单 pkg|*", true,
                Classifier.classify(r2, "com.foo", "你好", "你好", "anything", "", S));

        // ---- v1.2：软保护词 / 强促销让位 / 渠道名豁免 / ! 绝对保护词 / 大小写 ----
        expect("软保护(订单)+物流CTA点击查看→放行", false,
                Classifier.classify(r, "com.taobao.taobao", "包裹已发货",
                        "您的订单已发货，点击查看物流详情", "logi", "订单物流", S));
        expect("软保护(订单)+满减抢购→拦截", true,
                Classifier.classify(r, "com.taobao.taobao", "订单特惠",
                        "订单满199减50，立即抢购", "default", "默认通知", S));
        expect("软保护(报名)+红包→拦截", true,
                Classifier.classify(r, "com.example.shop", "福利", "报名即送红包",
                        "default", "", S));
        expect("硬保护(验证码)压过促销词→放行", false,
                Classifier.classify(r, "com.example.app", "消息", "验证码123456 抢购红包",
                        "default", "", S));
        expect("软保护(支付)+立减→拦截", true,
                Classifier.classify(r, "com.eg.android.AlipayGphone", "优惠",
                        "支付立减5元", "default", "", S));
        expect("软保护(订单)+立减→拦截", true,
                Classifier.classify(r, "com.taobao.taobao", "通知",
                        "您的订单立减20元", "default", "", S));
        expect("渠道名含功能词(物流优惠)豁免渠道名拦截→放行", false,
                Classifier.classify(r, "com.jingdong.app.mall", "温馨提示",
                        "今晚八点准时开始", "c1", "物流优惠", S));
        expect("渠道名(优惠活动)仍被渠道名拦截", true,
                Classifier.classify(r, "com.jingdong.app.mall", "温馨提示",
                        "今晚八点准时开始", "c1", "优惠活动", S));

        Classifier.Rules r3 = Classifier.Rules.parse("", "", Defaults.SPAM_WORDS,
                "!测试保护", "", "", "");
        expect("用户 ! 绝对保护词压过强促销→放行", false,
                Classifier.classify(r3, "com.x", "测试保护", "测试保护 双十一 抢购", "", "", S));

        Classifier.Rules r4 = Classifier.Rules.parse("", "", "VIP", "", "", "", "");
        expect("用户英文垃圾词小写匹配(大小写不敏感)", true,
                Classifier.classify(r4, "com.x", "vip", "vip", "", "", S));

        // ---- v1.3：沙盘回放暴露的 8 个盲区修补 ----
        expect("滴滴行程车费放行", false,
                Classifier.classify(r, "com.sdu.didi.psnger", "行程结束",
                        "行程结束，本次车费 23.50 元", "trip", "行程通知", S));
        expect("顺丰快件+点击查看放行", false,
                Classifier.classify(r, "com.sf.activity", "快件通知",
                        "您的快件已到达，点击查看详情", "push", "物流动态", S));
        expect("信用卡账单分期5折拦截", true,
                Classifier.classify(r, "com.example.bank", "信用卡",
                        "信用卡账单分期享5折优惠", "mkt", "服务通知", S));
        expect("白条账单已出放行", false,
                Classifier.classify(r, "com.jingdong.app.mall", "账单已出",
                        "您的白条账单已出，点击查看", "sys", "服务通知", S));
        expect("关注+上新拦截", true,
                Classifier.classify(r, "com.taobao.taobao", "淘宝",
                        "你关注的店铺上新了", "c2", "默认通知", S));
        expect("精选+好物拦截", true,
                Classifier.classify(r, "com.sankuai.meituan", "美团优选",
                        "每日精选 新鲜好物", "select", "默认通知", S));
        expect("为你推荐拦截", true,
                Classifier.classify(r, "com.ss.android.ugc.aweme", "为你推荐",
                        "为你推荐新视频", "default", "默认通知", S));
        expect("花呗免息拦截", true,
                Classifier.classify(r, "com.eg.android.AlipayGphone", "花呗",
                        "花呗分期享3期免息", "default", "服务通知", S));
        expect("买1送1拦截", true,
                Classifier.classify(r, "com.example.video", "视频会员",
                        "视频会员买1送1", "default", "", S));
        expect("第二件半价拦截", true,
                Classifier.classify(r, "com.example.shop", "通知",
                        "第二件半价", "default", "", S));

        // ---- v1.4：渠道黑名单让位于绝对保护词 / 系统类别信号 ----
        Classifier.Rules rV14 = Classifier.Rules.parse(
                "", "", Defaults.SPAM_WORDS, Defaults.SAFE_WORDS, Defaults.CHANNEL_WORDS,
                "com.taobao.taobao|promo2", "com.taobao.taobao|logi");
        expect("渠道黑名单下验证码仍放行", false,
                Classifier.classify(rV14, "com.taobao.taobao", "验证码", "您的验证码 123456，请勿泄露",
                        "promo2", "", S));
        expect("渠道黑名单下银行扣款仍放行", false,
                Classifier.classify(rV14, "com.taobao.taobao", "动账", "尾号1234储蓄卡扣款20元",
                        "promo2", "", S));
        expect("渠道黑名单下软保护(订单)仍被拦", true,
                Classifier.classify(rV14, "com.taobao.taobao", "包裹签收", "您的订单已签收",
                        "promo2", "", S));
        expect("系统类别 promo 直接拦截", true,
                Classifier.classify(r, "com.example.shop", "今日上新", "来看看", "default", "", "promo", S));
        expect("系统类别 recommendation 直接拦截", true,
                Classifier.classify(r, "com.example.shop", "猜你喜欢", "推荐给你", "default", "", "recommendation", S));
        expect("白名单应用不受系统类别影响", false,
                Classifier.classify(r, "com.tencent.mm", "消息", "你好", "chat", "", "promo", S));
        expect("系统类别 progress 直接放行", false,
                Classifier.classify(r, "com.example.downloader", "下载中", "正在下载 50%", "dl", "", "progress", S));
        expect("系统类别 navigation 直接放行", false,
                Classifier.classify(r, "com.autonavi.minimap", "导航中", "正在导航 剩余 3.2 公里", "nav", "", "navigation", S));
        expect("系统类别 msg 不豁免垃圾文案", true,
                Classifier.classify(r, "com.example.shop", "消息", "双十一 抢购 红包", "m", "", "msg", S));
        expect("淘宝活动优惠渠道", true,
                Classifier.classify(r, "com.taobao.taobao", "淘宝", "惊喜连连 限时特惠", "huodong", "活动优惠", S));
        expect("淘宝交易物流渠道退款到账放行", false,
                Classifier.classify(r, "com.taobao.taobao", "退款通知", "退款已到账 200元", "trade", "交易物流", S));

        // ---- v1.5：误封审查修复 ----
        expect("v1.5 金额单独不再拦截(银行支出)", false,
                Classifier.classify(r, "cmb.pb", "账户变动通知", "您尾号1234的账户于12月19日支出人民币100.00元",
                        "txn", "交易提醒", S));
        expect("v1.5 银行收入", false,
                Classifier.classify(r, "com.icbc", "收入提醒", "您尾号8888账户收入人民币8,500.00元",
                        "txn", "账户通知", S));
        expect("v1.5 银联消费", false,
                Classifier.classify(r, "com.unionpay", "消费提醒", "您尾号1234的银行卡消费人民币 56.00 元",
                        "txn", "交易提醒", S));
        expect("v1.5 理财收益", false,
                Classifier.classify(r, "cmb.pb", "收益提醒", "您持有的理财产品昨日收益 12.35 元",
                        "wealth", "理财通知", S));
        expect("v1.5 个税退税", false,
                Classifier.classify(r, "cn.gov.tax.its", "退税提醒", "您有一笔退税 520 元待领取，请及时确认",
                        "notice", "服务提醒", S));
        expect("v1.5 课程直播预告", false,
                Classifier.classify(r, "com.example.course", "课程直播预告", "《财务管理》今晚19:00直播，点击进入课堂",
                        "course", "课程通知", S));
        expect("v1.5 医院检验报告", false,
                Classifier.classify(r, "com.example.hospital", "检验报告已出", "您的检验报告已出，点击查看",
                        "report", "报告通知", S));
        expect("v1.5 网盘下载完成", false,
                Classifier.classify(r, "com.baidu.netdisk", "下载完成", "3个文件下载完成，点击查看",
                        "download", "下载通知", S));
        expect("v1.5 渠道ID整词: thread_msg 不误伤", false,
                Classifier.classify(r, "com.example.forum", "新回复", "张三回复了你的帖子",
                        "thread_msg", "回复通知", S));
        expect("v1.5 渠道ID整词: feedback 不误伤", false,
                Classifier.classify(r, "com.example.app", "反馈已受理", "您提交的反馈已受理",
                        "feedback", "反馈通知", S));
        expect("v1.5 渠道ID整词: promo_channel 仍拦", true,
                Classifier.classify(r, "com.jingdong.app.mall", "京东", "您有一条新消息",
                        "promo_channel", "通知", S));
        expect("v1.5 渠道ID整词: hot_news 仍拦(hot)", true,
                Classifier.classify(r, "com.example.newsapp", "今日", "您有一条新消息",
                        "hot_news", "通知", S));
        expect("v1.5 100.00元不被当成0元", false,
                Classifier.classify(r, "com.example.wuye", "缴费提醒", "本月物业费 200.00 元待缴",
                        "notice", "物业通知", S));
        expect("v1.5 0元试听拦截", true,
                Classifier.classify(r, "com.example.train", "寒假集训营", "0元试听 仅限今天 点击报名",
                        "default", "默认通知", S));
        expect("v1.5 0元设计拦截", true,
                Classifier.classify(r, "com.example.zx", "免费量房", "0元设计 抢名额",
                        "default", "默认通知", S));
        expect("v1.5 限时特惠课程营销拦截(报名不再软保护)", true,
                Classifier.classify(r, "com.example.edu", "精品课程", "限时特惠 名额有限 点击报名",
                        "default", "默认通知", S));
        expect("v1.5 充1000送500拦截", true,
                Classifier.classify(r, "com.example.yimei", "周年庆", "充1000送500 限时",
                        "default", "默认通知", S));
        expect("v1.5 借贷广告拦截", true,
                Classifier.classify(r, "com.duxiaoman.wallet", "度小满", "最高可借20万元 日息低至0.02% 点击申请",
                        "default", "默认通知", S));
        expect("v1.5 拼单拦截", true,
                Classifier.classify(r, "com.xunmeng.pinduoduo", "拼单更便宜", "差1人成团，点击查看",
                        "default", "默认通知", S));
        expect("v1.5 积分兑换好礼拦截", true,
                Classifier.classify(r, "com.example.mobile", "积分提醒", "积分兑换好礼 即将过期",
                        "default", "默认通知", S));

        System.out.println("-----------------------------");
        System.out.println("pass=" + pass + " fail=" + fail);
        if (fail > 0) System.exit(1);
    }
}
