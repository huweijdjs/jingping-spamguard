package com.jingping.spamguard;

/** 默认规则。全部可在 App 里修改并保存在本机。 */
public final class Defaults {
    private Defaults() {}

    /**
     * 应用黑名单：只放「纯推广 / 纯预装内容」的包，整包所有通知都拦。
     * 淘宝、京东、拼多多、美团这类「既有垃圾又有物流/订单」的混合 App 不再放进黑名单，
     * 改由 保护词 + 渠道名 + 评分 来区分（在同一个 App 里只拦营销那条）。
     */
    public static final String BLACKLIST =
            "com.heytap.mcs\n" +
            "com.nearme.gamecenter\n" +
            "com.heytap.themestore\n" +
            "com.heytap.yoli\n" +
            "com.heytap.book\n" +
            "com.oplus.play\n" +
            "com.heytap.browser\n" +
            "com.baidu.searchbox";

    public static final String WHITELIST =
            "com.tencent.mm\n" +
            "com.tencent.mobileqq\n" +
            "com.android.mms\n" +
            "com.android.dialer\n" +
            "com.android.contacts\n" +
            "com.android.incallui\n" +
            "com.android.deskclock\n" +
            "com.coloros.alarmclock\n" +
            "com.coloros.weather2\n" +
            "com.coloros.weather.service\n" +
            "com.android.calendar";

    /** 强垃圾词：命中一个 +4，标准灵敏度下单独命中就拦。 */
    public static final String SPAM_WORDS =
            "双十一\n" +
            "双11\n" +
            "618\n" +
            "双十二\n" +
            "大促\n" +
            "秒杀\n" +
            "限时抢购\n" +
            "限时特惠\n" +
            "限时优惠\n" +
            "抢购\n" +
            "开抢\n" +
            "特价\n" +
            "优惠券\n" +
            "领券\n" +
            "优惠\n" +
            "满减\n" +
            "折扣\n" +
            "包邮\n" +
            "拼团\n" +
            "砍价\n" +
            "清仓\n" +
            "甩卖\n" +
            "红包\n" +
            "抽奖\n" +
            "免单\n" +
            "返现\n" +
            "省钱\n" +
            "低价\n" +
            "爆款\n" +
            "开播\n" +
            "猜你喜欢\n" +
            "热搜\n" +
            "点击领取\n" +
            "立即领取\n" +
            "立即查看\n" +
            "去看看\n" +
            "快来\n" +
            "中奖\n" +
            "为你推荐\n" +
            "免息\n" +
            "会员日\n" +
            "免费领\n" +
            "0元购\n" +
            "9块9\n" +
            "1元购\n" +
            "拼单\n" +
            "借款\n" +
            "放款\n" +
            "可借\n" +
            "日息\n" +
            "贷款\n" +
            "提现";

    /** 保护词：命中就放行（优先于渠道、评分）。 */
    public static final String SAFE_WORDS =
            "验证码\n" +
            "校验码\n" +
            "动态码\n" +
            "预警\n" +
            "台风\n" +
            "暴雨\n" +
            "寒潮\n" +
            "高温\n" +
            "大风\n" +
            "雷电\n" +
            "冰雹\n" +
            "橙色\n" +
            "红色预警\n" +
            "快递\n" +
            "签收\n" +
            "派送\n" +
            "派件\n" +
            "取件\n" +
            "取件码\n" +
            "包裹\n" +
            "订单\n" +
            "发货\n" +
            "已发货\n" +
            "退款\n" +
            "退货\n" +
            "到货\n" +
            "到账\n" +
            "入账\n" +
            "还款\n" +
            "账单\n" +
            "扣款\n" +
            "扣费\n" +
            "支付\n" +
            "转账\n" +
            "收款\n" +
            "充值\n" +
            "余额\n" +
            "话费\n" +
            "电费\n" +
            "水费\n" +
            "燃气\n" +
            "社保\n" +
            "医保\n" +
            "公积金\n" +
            "逾期\n" +
            "停水\n" +
            "停电\n" +
            "通话\n" +
            "来电\n" +
            "未接\n" +
            "会议\n" +
            "成绩\n" +
            "准考证\n" +
            "面试\n" +
            "录用\n" +
            "资格审查\n" +
            "考试\n" +
            "缴费\n" +
            "体检\n" +
            "论文\n" +
            "答辩\n" +
            "家人\n" +
            "提醒你\n" +
            "预约\n" +
            "挂号\n" +
            "候补\n" +
            "值机\n" +
            "登机\n" +
            "检票\n" +
            "航班\n" +
            "列车\n" +
            "停运\n" +
            "行程\n" +
            "车费\n" +
            "司机\n" +
            "快件\n" +
            "揽收\n" +
            "寄件\n" +
            "驿站\n" +
            "尾号\n" +
            "支出\n" +
            "收入\n" +
            "消费\n" +
            "收益\n" +
            "理财\n" +
            "退税\n" +
            "个税\n" +
            "发票\n" +
            "报销\n" +
            "工资\n" +
            "课程\n" +
            "课表\n" +
            "作业\n" +
            "上课\n" +
            "教学\n" +
            "教务\n" +
            "课堂\n" +
            "学校\n" +
            "学院\n" +
            "老师\n" +
            "班级\n" +
            "讲座\n" +
            "社团\n" +
            "团委\n" +
            "就业\n" +
            "招生\n" +
            "信用卡\n" +
            "花呗\n" +
            "白条";

    /** 通知渠道 ID（英文，小写）里的敏感词。 */
    public static final String CHANNEL_WORDS =
            "promo\n" +
            "promotion\n" +
            "promotions\n" +
            "ad\n" +
            "ads\n" +
            "advert\n" +
            "advertisement\n" +
            "marketing\n" +
            "recommend\n" +
            "recommendation\n" +
            "recommendations\n" +
            "rec\n" +
            "news\n" +
            "feed\n" +
            "activity\n" +
            "activities\n" +
            "campaign\n" +
            "coupon\n" +
            "discount\n" +
            "sale\n" +
            "sales\n" +
            "tuijian\n" +
            "guanggao\n" +
            "huodong\n" +
            "zixun\n" +
            "hot";
}
