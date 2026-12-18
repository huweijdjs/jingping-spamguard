package com.jingping.spamguard;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 主界面 v1.1：状态 / 开关 / 灵敏度 / 拦截日志（可点「误拦」放行该渠道）/
 * 最近放行（可点「这是垃圾」学习拦截该渠道）/ 规则编辑。
 * 全部用代码搭 UI，不依赖 XML 布局与第三方库。
 */
public class MainActivity extends Activity {

    private static final int C_BG     = 0xFF0E1116;
    private static final int C_CARD   = 0xFF171C24;
    private static final int C_INPUT  = 0xFF0B0E13;
    private static final int C_LINE   = 0xFF2A323D;
    private static final int C_TXT    = 0xFFF2F5F9;
    private static final int C_DIM    = 0xFF8A93A3;
    private static final int C_ACC    = 0xFF4FE0B8;
    private static final int C_WARN   = 0xFFFF6B6B;
    private static final int C_ON     = 0xFF1F6E5B;
    private static final int C_OFF    = 0xFF333C49;

    private SharedPreferences sp;
    private TextView tvStatus, tvDesc, tvStats, tvSensDesc;
    private Button btnGrant, btnToggle, btnLoose, btnStd, btnStrict;
    private LinearLayout logBox, allowBox, todayBox;
    private TextView todayTitle;
    private EditText etImport;
    private EditText etBlack, etWhite, etSpam, etSafe, etChannel, etChanBlock, etChanAllow;
    private EditText etTestTitle, etTestText, etTestChn, etTestCid;
    private TextView tvTestOut;
    private LinearLayout undoBar;
    private TextView tvUndo;
    private static final int MAX_UNDO = 10;
    private BroadcastReceiver receiver;
    private boolean receiverOn = false;

    private int dp(int v) {
        return Math.round(getResources().getDisplayMetrics().density * v);
    }

    private GradientDrawable round(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private GradientDrawable round(int color, int radiusDp, int stroke) {
        GradientDrawable g = round(color, radiusDp);
        g.setStroke(dp(1), stroke);
        return g;
    }

    private TextView mkText(String s, float sizeSp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        t.setLineSpacing(0f, 1.25f);
        return t;
    }

    private LinearLayout mkCard() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(round(C_CARD, 18, C_LINE));
        c.setPadding(dp(14), dp(14), dp(14), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(14);
        c.setLayoutParams(lp);
        return c;
    }

    private Button mkButton(String text, int bg, int fg) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTextColor(fg);
        b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        b.setBackground(round(bg, 14));
        b.setStateListAnimator(null);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(50));
        lp.topMargin = dp(10);
        b.setLayoutParams(lp);
        return b;
    }

    private Button mkSmallButton(String text, int bg, int fg) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(12);
        b.setTextColor(fg);
        b.setBackground(round(bg, 10));
        b.setStateListAnimator(null);
        b.setPadding(dp(10), 0, dp(10), 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
        lp.topMargin = dp(6);
        b.setLayoutParams(lp);
        return b;
    }

    private EditText mkEdit(int minLines) {
        EditText e = new EditText(this);
        e.setTextSize(13);
        e.setTextColor(C_TXT);
        e.setHintTextColor(0xFF6B7383);
        e.setBackground(round(C_INPUT, 12, C_LINE));
        e.setPadding(dp(10), dp(10), dp(10), dp(10));
        e.setMinLines(minLines);
        e.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        e.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return e;
    }

    private TextView mkLabel(String s) {
        TextView t = mkText(s, 12.5f, C_ACC);
        t.setPadding(dp(2), dp(12), 0, dp(6));
        return t;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sp = getSharedPreferences(SpamFilterService.PREFS, MODE_PRIVATE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(C_BG);
        root.setPadding(dp(18), dp(24), dp(18), dp(36));

        // 标题
        TextView title = mkText("净屏", 26, C_TXT);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        root.addView(title);
        TextView sub = mkText("垃圾通知识别 v1.7 · 卡片可折叠 · 同一 App 内区分营销与正常消息 · 今日拦截 · 规则导入 · 可撤回", 12.5f, C_DIM);
        sub.setPadding(0, dp(2), 0, 0);
        root.addView(sub);

        // 状态卡片
        LinearLayout card = mkCard();
        tvStatus = mkText("通知使用权：—", 17, C_TXT);
        tvStatus.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        card.addView(tvStatus);
        tvDesc = mkText("", 13, C_DIM);
        tvDesc.setPadding(0, dp(6), 0, 0);
        card.addView(tvDesc);
        btnGrant = mkButton("去开启「通知使用权」", C_ACC, 0xFF06231C);
        btnGrant.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openListenerSettings(); }
        });
        card.addView(btnGrant);
        root.addView(card);

        // 拦截开关
        btnToggle = mkButton("拦截开关：—", C_ON, 0xFFEAFFF8);
        btnToggle.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean cur = sp.getBoolean("enabled", true);
                sp.edit().putBoolean("enabled", !cur).apply();
                refreshStatus();
            }
        });
        root.addView(btnToggle);

        tvStats = mkText("已累计拦截 0 条垃圾通知", 13, C_DIM);
        tvStats.setPadding(dp(4), dp(8), 0, 0);
        root.addView(tvStats);

        // 撤回条：有可撤回的规则改动时显示
        undoBar = new LinearLayout(this);
        undoBar.setOrientation(LinearLayout.HORIZONTAL);
        undoBar.setGravity(android.view.Gravity.CENTER_VERTICAL);
        undoBar.setBackground(round(0xFF2A2416, 14, 0xFF5C4A1E));
        undoBar.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ulp.topMargin = dp(12);
        undoBar.setLayoutParams(ulp);
        tvUndo = mkText("", 12.5f, 0xFFF3D99B);
        tvUndo.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        undoBar.addView(tvUndo);
        Button btnUndo = mkSmallButton("撤回上一步", 0xFF6B5320, 0xFFFFE7B0);
        btnUndo.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)));
        btnUndo.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { doUndo(); }
        });
        undoBar.addView(btnUndo);
        undoBar.setVisibility(View.GONE);
        root.addView(undoBar);

        // 今日拦截（v1.6）
        LinearLayout todayCard = mkCard();
        todayTitle = mkText("今日拦截", 14, C_TXT);
        todayTitle.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        todayCard.addView(todayTitle);
        TextView tsub = mkText("只统计今天被撤掉的垃圾通知；完整记录与「误拦？放行此渠道」按钮在下方「最近拦截记录」里。", 12, C_DIM);
        tsub.setPadding(0, dp(4), 0, dp(4));
        todayCard.addView(tsub);
        todayBox = new LinearLayout(this);
        todayBox.setOrientation(LinearLayout.VERTICAL);
        todayCard.addView(todayBox);
        root.addView(todayCard);

        // 识别灵敏度
        LinearLayout sensCard = mkCard();
        TextView st = mkText("识别灵敏度", 14, C_TXT);
        st.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        sensCard.addView(st);
        tvSensDesc = mkText("", 12.5f, C_DIM);
        tvSensDesc.setPadding(0, dp(4), 0, dp(8));
        sensCard.addView(tvSensDesc);

        LinearLayout sensRow = new LinearLayout(this);
        sensRow.setOrientation(LinearLayout.HORIZONTAL);
        btnLoose = new Button(this);
        btnStd = new Button(this);
        btnStrict = new Button(this);
        sensRow.addView(sensBtn(btnLoose, "宽松", Classifier.TH_LOOSE));
        sensRow.addView(sensBtn(btnStd, "标准", Classifier.TH_STANDARD));
        sensRow.addView(sensBtn(btnStrict, "严格", Classifier.TH_STRICT));
        sensCard.addView(sensRow);
        root.addView(sensCard);

        // 规则测试台
        LinearLayout testCard = mkCard();
        TextView tt = mkText("规则测试台", 14, C_TXT);
        tt.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        testCard.addView(tt);
        TextView tdesc = mkText("粘贴一条通知的标题 / 正文 / 渠道，用当前编辑框里的规则（未保存的修改也生效）预演会不会被拦。", 12.5f, C_DIM);
        tdesc.setPadding(0, dp(4), 0, dp(8));
        testCard.addView(tdesc);

        etTestTitle = mkEdit(1);
        etTestTitle.setHint("标题，如：双十一狂欢开抢");
        testCard.addView(etTestTitle);

        etTestText = mkEdit(2);
        etTestText.setHint("正文，如：跨店满300减50，立即领取优惠券");
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(8);
        etTestText.setLayoutParams(tlp);
        testCard.addView(etTestText);

        etTestChn = mkEdit(1);
        etTestChn.setHint("渠道名（可选），如：活动优惠 / 订单物流");
        tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(8);
        etTestChn.setLayoutParams(tlp);
        testCard.addView(etTestChn);

        etTestCid = mkEdit(1);
        etTestCid.setHint("渠道ID（可选），如：promo");
        tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(8);
        etTestCid.setLayoutParams(tlp);
        testCard.addView(etTestCid);

        Button btnTest = mkButton("测试这条通知", C_ACC, 0xFF06231C);
        btnTest.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { runTest(); }
        });
        testCard.addView(btnTest);

        tvTestOut = mkText("", 13, C_TXT);
        tvTestOut.setPadding(dp(2), dp(8), dp(2), 0);
        tvTestOut.setVisibility(View.GONE);
        testCard.addView(tvTestOut);
        root.addView(testCard);

        // 拦截日志
        LinearLayout logCard = mkCard();
        TextView lt = mkText("最近拦截记录", 14, C_TXT);
        lt.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        logCard.addView(lt);
        TextView lsub = mkText("点「误拦？放行此渠道」后，这个 App 的这条通知渠道以后都会放行。", 12, C_DIM);
        lsub.setPadding(0, dp(4), 0, 0);
        logCard.addView(lsub);
        logBox = new LinearLayout(this);
        logBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.topMargin = dp(4);
        logBox.setLayoutParams(llp);
        logCard.addView(logBox);
        root.addView(logCard);

        // 最近放行（漏拦反馈）
        LinearLayout allowCard = mkCard();
        TextView at = mkText("最近放行的通知（漏拦就点它）", 14, C_TXT);
        at.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        allowCard.addView(at);
        TextView asub = mkText(
                "这里显示最近 40 条被放行的通知。如果某条其实是营销广告，点「这是垃圾」→ 以后同一渠道（同一 App 的同一类通知）直接拦截。",
                12, C_DIM);
        asub.setPadding(0, dp(4), 0, 0);
        allowCard.addView(asub);
        allowBox = new LinearLayout(this);
        allowBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.topMargin = dp(4);
        allowBox.setLayoutParams(alp);
        allowCard.addView(allowBox);
        root.addView(allowCard);

        // 规则编辑
        LinearLayout ruleCard = mkCard();
        TextView rt = mkText("拦截规则（可自由修改）", 14, C_TXT);
        rt.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        ruleCard.addView(rt);

        ruleCard.addView(mkLabel("黑名单应用（包名，每行一个）→ 整包全部拦截\n只建议放纯推广/预装 App；淘宝京东这类混合 App 请交给下面的规则区分"));
        etBlack = mkEdit(4);
        ruleCard.addView(etBlack);

        ruleCard.addView(mkLabel("白名单应用（包名，每行一个）→ 永不拦截"));
        etWhite = mkEdit(4);
        ruleCard.addView(etWhite);

        ruleCard.addView(mkLabel("垃圾关键词（每行一个）→ 命中一个 +4 分"));
        etSpam = mkEdit(5);
        ruleCard.addView(etSpam);

        ruleCard.addView(mkLabel("保护词（每行一个）→ 验证码/到账/考试等为「绝对保护词」永远放行；快递/订单/报名等为「软保护词」，文案里同时出现强促销词或满减折扣时会让位给评分。在词前加 ! 可强制为绝对保护词"));
        etSafe = mkEdit(5);
        ruleCard.addView(etSafe);

        ruleCard.addView(mkLabel("渠道 ID 关键词（英文，每行一个）→ 通知渠道 ID 含它就拦，如 promo"));
        etChannel = mkEdit(3);
        ruleCard.addView(etChannel);

        ruleCard.addView(mkLabel("渠道黑名单（每行一个，格式 包名|渠道ID，整 App 用 包名|*）→ 该渠道拦截（命中绝对保护词/验证码的除外）"));
        etChanBlock = mkEdit(2);
        ruleCard.addView(etChanBlock);

        ruleCard.addView(mkLabel("渠道白名单（每行一个，格式 包名|渠道ID，整 App 用 包名|*）→ 该渠道永久放行"));
        etChanAllow = mkEdit(2);
        ruleCard.addView(etChanAllow);

        Button btnSave = mkButton("保存规则", C_ACC, 0xFF06231C);
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                pushUndo("保存规则");
                sp.edit()
                  .putString("blacklist", etBlack.getText().toString())
                  .putString("whitelist", etWhite.getText().toString())
                  .putString("spamwords", etSpam.getText().toString())
                  .putString("safewords", etSafe.getText().toString())
                  .putString("channelwords", etChannel.getText().toString())
                  .putString("chanblock", etChanBlock.getText().toString())
                  .putString("chanallow", etChanAllow.getText().toString())
                  .apply();
                refreshUndoBar();
                Toast.makeText(MainActivity.this, "规则已保存（可撤回）", Toast.LENGTH_SHORT).show();
            }
        });
        ruleCard.addView(btnSave);

        Button btnDefault = mkButton("恢复默认规则", C_OFF, C_TXT);
        btnDefault.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                    .setTitle("恢复默认规则？")
                    .setMessage("将清空已学习的渠道黑/白名单并回到标准灵敏度。\n之后仍可点顶部「撤回上一步」还原。")
                    .setNegativeButton("取消", null)
                    .setPositiveButton("恢复默认", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) { doResetDefaults(); }
                    }).show();
            }
        });
        ruleCard.addView(btnDefault);

        Button btnClear = mkButton("清空拦截日志、最近放行与计数", C_OFF, C_TXT);
        btnClear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                    .setTitle("清空记录？")
                    .setMessage("将清空拦截日志、最近放行列表和统计计数。\n此操作不能撤回（规则不受影响）。")
                    .setNegativeButton("取消", null)
                    .setPositiveButton("清空", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) { doClearLogs(); }
                    }).show();
            }
        });
        ruleCard.addView(btnClear);
        root.addView(ruleCard);

        // 导入 / 导出规则（v1.6）
        LinearLayout impCard = mkCard();
        TextView it = mkText("导入其他规则（保留本地规则）", 14, C_TXT);
        it.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        impCard.addView(it);
        TextView idesc = mkText(
                "导入只做「合并」：本地已保存的 7 类规则一条不动，只把导入里多出来的新词 / 新包名 / 新渠道追加到末尾；" +
                "灵敏度保持本地不变；导入后可点顶部「撤回上一步」整体还原。\n" +
                "支持两种格式：① 本应用「导出」的 JSON；② 纯文本每行「字段=内容」，字段名可用：黑名单、白名单、垃圾词、保护词、渠道词、渠道黑名单、渠道白名单（也认 blacklist/whitelist/spamwords/safewords/channelwords/chanblock/chanallow）；" +
                "没有可识别前缀的行按「垃圾词」导入；# 或 // 开头的行是注释。", 12, C_DIM);
        idesc.setPadding(0, dp(4), 0, dp(8));
        impCard.addView(idesc);
        etImport = mkEdit(5);
        etImport.setHint("把要导入的规则粘贴到这里：JSON，或「垃圾词=满减暴击」这样的纯文本");
        impCard.addView(etImport);

        Button btnPaste = mkButton("从剪贴板粘贴到输入框", C_OFF, C_TXT);
        btnPaste.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pasteFromClipboard(); }
        });
        impCard.addView(btnPaste);

        Button btnImport = mkButton("导入并合并（保留本地规则）", C_ACC, 0xFF06231C);
        btnImport.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { doImportRules(); }
        });
        impCard.addView(btnImport);

        Button btnExport = mkButton("导出当前规则（复制 JSON 到剪贴板）", C_OFF, C_TXT);
        btnExport.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { doExportRules(); }
        });
        impCard.addView(btnExport);
        root.addView(impCard);

        // 风险提示与使用边界
        LinearLayout riskCard = mkCard();
        TextView rk = mkText("风险提示与使用边界", 14, C_TXT);
        rk.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        riskCard.addView(rk);
        TextView riskBody = mkText(
                "① 拦截发生在通知已经发布之后：提示音或横幅可能在撤掉前的一瞬间已经出现，无 root 无法做到事前静音。\n" +
                "② 渠道黑名单会拦掉该渠道的通知，唯一例外是命中「绝对保护词」或验证码正则（验证码、扣款、到账、考试、预警、行程等）。\n" +
                "③ 没有渠道信息的通知点「这是垃圾」会退化为拦截整个应用（会先弹确认框）；应用黑名单整包拦截优先于保护词，只建议放纯推广/预装 App，误加请用白名单覆盖或撤回。\n" +
                "④ 「恢复默认规则」「导入规则」可撤回；「清空日志、最近放行与计数」不能撤回。\n" +
                "⑤ 本应用会读取通知标题、正文、渠道与系统类别，这是通知使用权的固有权限；本应用未申请任何权限（含联网），数据只存本机。\n" +
                "⑥ 若系统把本应用强行停止或冻结，监听会暂停：请在 ColorOS「耗电管理」里允许后台行为与自启动，并在最近任务里锁定本应用。\n" +
                "⑦ Android 15 起系统会对检测到一次性验证码的通知内容做脱敏，本应用可能读不到其中数字（不影响放行）。",
                12, C_DIM);
        riskBody.setPadding(0, dp(6), 0, 0);
        riskCard.addView(riskBody);
        root.addView(riskCard);

        TextView foot = mkText(
                "说明：本应用通过系统「通知使用权」读取通知标题/正文/渠道信息并判断，" +
                "命中规则就调用系统接口撤掉该通知；不联网、不上传任何数据。" +
                "误拦放行、漏拦拦截、保存规则、恢复默认之后，都可以点上方「可撤回」条里的「撤回上一步」还原（最多 10 步）。" +
                "如果系统把本应用强行停止，重新打开一次即可恢复监听。",
                12, C_DIM);
        foot.setPadding(dp(4), dp(14), dp(4), 0);
        root.addView(foot);

        // v1.7：卡片折叠 —— 默认只展开「今日拦截」，其余卡片收起为一行标题，点标题展开/收起
        makeCollapsible(todayCard, "today", true);
        makeCollapsible(sensCard, "sens", false);
        makeCollapsible(testCard, "test", false);
        makeCollapsible(logCard, "log", false);
        makeCollapsible(allowCard, "allow", false);
        makeCollapsible(ruleCard, "rules", false);
        makeCollapsible(impCard, "import", false);
        makeCollapsible(riskCard, "risk", false);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(C_BG);
        sv.setFillViewport(true);
        sv.addView(root);
        setContentView(sv);

        loadRulesToUI();
        refreshSensitivity();

        receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                refreshStatus();
                refreshLog();
                refreshAllow();
                refreshToday();
            }
        };
    }

    // ---------- v1.7：卡片折叠 ----------

    /** 折叠/展开一张卡片：藏掉除标题以外的全部内容，并把箭头/提示改成对应状态。 */
    private void applyFold(LinearLayout body, TextView arrow, boolean open) {
        body.setVisibility(open ? View.VISIBLE : View.GONE);
        arrow.setText(open ? "收起 ▾" : "展开 ▸");
        arrow.setTextColor(open ? C_DIM : C_ACC);
    }

    /**
     * 把卡片第一个子 View（标题）改成可点击的折叠头：点标题展开/收起其余内容。
     * 折叠状态存在本机 SharedPreferences（ui_fold_<id>），下次打开 App 保持上次的选择。
     */
    private void makeCollapsible(final LinearLayout card, final String id, boolean defaultOpen) {
        if (card == null || card.getChildCount() < 2) return;
        final View head = card.getChildAt(0);
        card.removeViewAt(0);

        final LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        while (card.getChildCount() > 0) {
            View v = card.getChildAt(0);
            card.removeViewAt(0);
            body.addView(v);
        }

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(android.view.Gravity.CENTER_VERTICAL);
        header.setPadding(dp(2), dp(6), dp(2), dp(6));
        if (head instanceof TextView) ((TextView) head).setPadding(0, 0, 0, 0);
        header.addView(head, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView arrow = mkText("", 12.5f, C_ACC);
        header.addView(arrow);

        card.addView(header);
        card.addView(body);

        final String key = "ui_fold_" + id;
        final boolean open0 = sp.getBoolean(key, defaultOpen);
        applyFold(body, arrow, open0);
        header.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean now = body.getVisibility() == View.VISIBLE;
                applyFold(body, arrow, !now);
                sp.edit().putBoolean(key, !now).apply();
            }
        });
    }

    private View sensBtn(Button b, final String label, final int th) {
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        b.setStateListAnimator(null);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(42), 1f);
        lp.setMargins(dp(3), 0, dp(3), 0);
        b.setLayoutParams(lp);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                sp.edit().putInt("threshold", th).apply();
                refreshSensitivity();
            }
        });
        return b;
    }

    private void styleSens(Button b, boolean on) {
        b.setBackground(round(on ? C_ACC : C_OFF, 12));
        b.setTextColor(on ? 0xFF06231C : C_TXT);
    }

    private void refreshSensitivity() {
        int th = sp.getInt("threshold", Classifier.TH_STANDARD);
        styleSens(btnLoose, th == Classifier.TH_LOOSE);
        styleSens(btnStd, th == Classifier.TH_STANDARD);
        styleSens(btnStrict, th == Classifier.TH_STRICT);
        if (th == Classifier.TH_LOOSE) {
            tvSensDesc.setText("宽松（6 分）：只拦最明显的营销，需要「强垃圾词 + 其他信号」叠加。误拦最少。");
        } else if (th == Classifier.TH_STRICT) {
            tvSensDesc.setText("严格（2 分）：两个弱信号或任意一个强垃圾词就拦。漏拦更少，误拦可能略多。");
        } else {
            tvSensDesc.setText("标准（4 分，推荐）：命中一个强垃圾词，或弱/金额/诱导信号累计到 4 分就拦。");
        }
    }

    private void loadRulesToUI() {
        etBlack.setText(sp.getString("blacklist", Defaults.BLACKLIST));
        etWhite.setText(sp.getString("whitelist", Defaults.WHITELIST));
        etSpam.setText(sp.getString("spamwords", Defaults.SPAM_WORDS));
        etSafe.setText(sp.getString("safewords", Defaults.SAFE_WORDS));
        etChannel.setText(sp.getString("channelwords", Defaults.CHANNEL_WORDS));
        etChanBlock.setText(sp.getString("chanblock", ""));
        etChanAllow.setText(sp.getString("chanallow", ""));
    }

    private boolean isListenerEnabled() {
        try {
            String flat = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
            if (flat == null) return false;
            for (String s : flat.split(":")) {
                if (s.contains(getPackageName())) return true;
            }
        } catch (Throwable ignore) {}
        return false;
    }

    private void openListenerSettings() {
        try {
            startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
        } catch (Throwable t) {
            try { startActivity(new Intent(Settings.ACTION_SETTINGS)); } catch (Throwable ignore) {}
        }
    }

    private void refreshStatus() {
        boolean on = isListenerEnabled();
        boolean en = sp.getBoolean("enabled", true);
        tvStatus.setText("通知使用权：" + (on ? "已开启" : "未开启"));
        tvStatus.setTextColor(on ? C_ACC : C_WARN);
        tvDesc.setText(on
                ? "系统已允许「净屏」读取通知。保持下面的拦截开关为开启即可。"
                : "点下方按钮 → 在列表里找到「净屏」→ 打开开关；返回后这里会变成「已开启」。");
        btnGrant.setVisibility(on ? View.GONE : View.VISIBLE);
        btnToggle.setText(en ? "拦截开关：已开启（点我关闭）" : "拦截开关：已关闭（点我开启）");
        btnToggle.setBackground(round(en ? C_ON : C_OFF, 14));
        btnToggle.setTextColor(en ? 0xFFEAFFF8 : C_TXT);
        tvStats.setText("今日拦截 " + todayCount() + " 条 · 累计拦截 " + sp.getLong("blocked", 0L)
                + " 条 · 已放行 " + sp.getLong("allowed", 0L) + " 条正常通知");
    }

    private String appLabel(String pkg) {
        try {
            PackageManager pm = getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            return pm.getApplicationLabel(ai).toString();
        } catch (Throwable t) {
            return pkg;
        }
    }

    // ---------- 渠道学习：写规则 ----------

    private void addUniqueLine(String key, String line) {
        String cur = sp.getString(key, "");
        if (cur == null) cur = "";
        for (String s : cur.split("\\r?\\n")) {
            if (s.trim().equalsIgnoreCase(line)) return;
        }
        String out = cur.trim().isEmpty() ? line : cur.trim() + "\n" + line;
        sp.edit().putString(key, out).apply();
    }

    private void removeLine(String key, String line) {
        String cur = sp.getString(key, "");
        if (cur == null || cur.isEmpty()) return;
        StringBuilder sb = new StringBuilder();
        boolean removed = false;
        for (String s : cur.split("\\r?\\n")) {
            String t = s.trim();
            if (t.isEmpty()) continue;
            if (t.equalsIgnoreCase(line)) { removed = true; continue; }
            if (sb.length() > 0) sb.append("\n");
            sb.append(t);
        }
        if (removed) sp.edit().putString(key, sb.toString()).apply();
    }

    /** 误拦反馈：放行该渠道（没有渠道信息时放行整个应用）。 */
    private void learnAllow(String pkg, String ch) {
        if (pkg == null || pkg.isEmpty()) return;
        pushUndo("放行 " + (ch == null || ch.isEmpty() ? "应用 " + appLabel(pkg) : "渠道 " + pkg + "|" + ch));
        if (ch == null || ch.isEmpty()) {
            addUniqueLine("whitelist", pkg);
            Toast.makeText(this, "该通知没有渠道信息，已放行整个应用：" + appLabel(pkg), Toast.LENGTH_SHORT).show();
        } else {
            String key = pkg + "|" + ch;
            addUniqueLine("chanallow", key);
            removeLine("chanblock", key);
            removeLine("chanblock", pkg + "|*");
            Toast.makeText(this, "已放行该渠道：" + key + "（可撤回）", Toast.LENGTH_SHORT).show();
        }
        loadRulesToUI();
        refreshLog();
        refreshAllow();
        refreshUndoBar();
    }

    /** 漏拦反馈：拦截该渠道（没有渠道信息时先确认，再拦截整个应用）。 */
    private void learnBlock(final String pkg, final String ch) {
        if (pkg == null || pkg.isEmpty()) return;
        if (ch == null || ch.isEmpty()) {
            new AlertDialog.Builder(this)
                .setTitle("确认拦截整个应用？")
                .setMessage("这条通知没有渠道信息，确认后「" + appLabel(pkg) + "」的所有通知都会被拦截（命中绝对保护词/验证码的除外）。\n\n之后可以点顶部「撤回上一步」还原。")
                .setNegativeButton("取消", null)
                .setPositiveButton("拦截整个应用", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { applyLearnBlock(pkg, ch); }
                }).show();
            return;
        }
        applyLearnBlock(pkg, ch);
    }

    private void applyLearnBlock(String pkg, String ch) {
        pushUndo("拦截 " + (ch == null || ch.isEmpty() ? "应用 " + appLabel(pkg) : "渠道 " + pkg + "|" + ch));
        if (ch == null || ch.isEmpty()) {
            addUniqueLine("chanblock", pkg + "|*");
            removeLine("chanallow", pkg + "|*");
            Toast.makeText(this, "该通知没有渠道信息，已改为拦截整个应用：" + appLabel(pkg), Toast.LENGTH_SHORT).show();
        } else {
            String key = pkg + "|" + ch;
            addUniqueLine("chanblock", key);
            removeLine("chanallow", key);
            Toast.makeText(this, "以后拦截该渠道：" + key + "（可撤回）", Toast.LENGTH_SHORT).show();
        }
        loadRulesToUI();
        refreshLog();
        refreshAllow();
        refreshUndoBar();
    }

    private void refreshLog() {
        logBox.removeAllViews();
        JSONArray arr = new JSONArray();
        try { arr = new JSONArray(sp.getString("log", "[]")); } catch (Throwable ignore) {}
        if (arr.length() == 0) {
            logBox.addView(mkText("还没有拦截记录。拦到垃圾通知后会出现在这里。", 13, C_DIM));
            return;
        }
        SimpleDateFormat f = new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault());
        int shown = 0;
        for (int i = 0; i < arr.length() && shown < 25; i++) {
            final JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            shown++;
            final String pkg = o.optString("pkg", "");
            final String ch = o.optString("ch", "");
            final String chn = o.optString("chn", "");

            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setBackground(round(0xFF12171F, 12, C_LINE));
            item.setPadding(dp(10), dp(8), dp(10), dp(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(6);
            item.setLayoutParams(lp);

            String head = "[" + o.optString("hit", "?") + "] " + appLabel(pkg)
                    + "  " + f.format(new Date(o.optLong("t", 0L)));
            item.addView(mkText(head, 12, 0xFF7ED9C0));
            String t = o.optString("title", "");
            if (!t.isEmpty()) item.addView(mkText(t, 13, C_TXT));
            String tx = o.optString("text", "");
            if (!tx.isEmpty()) item.addView(mkText(tx, 12, C_DIM));
            String chLine = "";
            if (!chn.isEmpty() && !ch.isEmpty()) chLine = "渠道：" + chn + " (" + ch + ")";
            else if (!chn.isEmpty()) chLine = "渠道：" + chn;
            else if (!ch.isEmpty()) chLine = "渠道 ID：" + ch;
            if (!chLine.isEmpty()) {
                TextView cht = mkText(chLine, 11.5f, 0xFF7E8797);
                cht.setPadding(0, dp(4), 0, 0);
                item.addView(cht);
            }
            final String pkgF = pkg;
            final String chF = ch;
            item.addView(mkSmallButton(
                    ch.isEmpty() ? "误拦？放行此应用" : ("误拦？放行此渠道（" + shorten(chn.isEmpty() ? ch : chn, 10) + "）"),
                    0xFF223A34, 0xFF9FE8D2));
            Button fix = (Button) item.getChildAt(item.getChildCount() - 1);
            fix.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { learnAllow(pkgF, chF); }
            });
            logBox.addView(item);
        }
    }

    private void refreshAllow() {
        if (allowBox == null) return;
        allowBox.removeAllViews();
        JSONArray arr = new JSONArray();
        try { arr = new JSONArray(sp.getString("recent_allow", "[]")); } catch (Throwable ignore) {}
        if (arr.length() == 0) {
            allowBox.addView(mkText("还没有放行记录。开启后，被放行的通知会出现在这里供你纠正漏拦。", 13, C_DIM));
            return;
        }
        SimpleDateFormat f = new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault());
        int shown = 0;
        for (int i = 0; i < arr.length() && shown < 20; i++) {
            final JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            shown++;
            final String pkg = o.optString("pkg", "");
            final String ch = o.optString("ch", "");
            final String chn = o.optString("chn", "");

            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setBackground(round(0xFF12171F, 12, C_LINE));
            item.setPadding(dp(10), dp(8), dp(10), dp(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(6);
            item.setLayoutParams(lp);

            String head = appLabel(pkg) + "  " + f.format(new Date(o.optLong("t", 0L)))
                    + "  · " + o.optString("why", "无特征");
            item.addView(mkText(head, 12, 0xFFA7B4C8));
            String t = o.optString("title", "");
            if (!t.isEmpty()) item.addView(mkText(t, 13, C_TXT));
            String tx = o.optString("text", "");
            if (!tx.isEmpty()) item.addView(mkText(tx, 12, C_DIM));
            if (!chn.isEmpty() || !ch.isEmpty()) {
                TextView cht = mkText("渠道：" + (chn.isEmpty() ? ch : chn)
                        + (chn.isEmpty() || ch.isEmpty() ? "" : " (" + ch + ")"), 11.5f, 0xFF7E8797);
                cht.setPadding(0, dp(4), 0, 0);
                item.addView(cht);
            }
            final String pkgF = pkg;
            final String chF = ch;
            item.addView(mkSmallButton(
                    ch.isEmpty() ? "这是垃圾 · 拦截此应用" : ("这是垃圾 · 拦截此渠道（" + shorten(chn.isEmpty() ? ch : chn, 10) + "）"),
                    0xFF3A2426, 0xFFFFB4B4));
            Button mk = (Button) item.getChildAt(item.getChildCount() - 1);
            mk.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { learnBlock(pkgF, chF); }
            });
            allowBox.addView(item);
        }
    }

    private void doResetDefaults() {
        pushUndo("恢复默认规则");
        sp.edit()
          .putString("blacklist", Defaults.BLACKLIST)
          .putString("whitelist", Defaults.WHITELIST)
          .putString("spamwords", Defaults.SPAM_WORDS)
          .putString("safewords", Defaults.SAFE_WORDS)
          .putString("channelwords", Defaults.CHANNEL_WORDS)
          .putString("chanblock", "")
          .putString("chanallow", "")
          .putInt("threshold", Classifier.TH_STANDARD)
          .apply();
        loadRulesToUI();
        refreshSensitivity();
        refreshUndoBar();
        Toast.makeText(this, "已恢复默认规则（含清空已学习的渠道，可撤回）", Toast.LENGTH_SHORT).show();
    }

    private void doClearLogs() {
        sp.edit().putString("log", "[]").putString("recent_allow", "[]").putLong("blocked", 0L)
                .putString("day_key", "").putLong("day_blocked", 0L).apply();
        refreshStatus();
        refreshLog();
        refreshAllow();
        refreshToday();
        Toast.makeText(this, "已清空日志、最近放行与计数", Toast.LENGTH_SHORT).show();
    }

    // ---------- v1.6：今日拦截 ----------

    private static String dayKeyOf(long t) {
        return new SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(new Date(t));
    }

    private long todayCount() {
        String today = dayKeyOf(System.currentTimeMillis());
        return today.equals(sp.getString("day_key", "")) ? sp.getLong("day_blocked", 0L) : 0L;
    }

    private void refreshToday() {
        if (todayBox == null) return;
        todayBox.removeAllViews();
        JSONArray arr = new JSONArray();
        try { arr = new JSONArray(sp.getString("log", "[]")); } catch (Throwable ignore) {}
        String today = dayKeyOf(System.currentTimeMillis());
        SimpleDateFormat hf = new SimpleDateFormat("HH:mm", Locale.getDefault());
        int n = 0;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            long t = o.optLong("t", 0L);
            if (t <= 0 || !today.equals(dayKeyOf(t))) continue;
            n++;
            if (n > 30) continue; // 计数全部，只展示前 30 条
            final String pkg = o.optString("pkg", "");
            String head = hf.format(new Date(t)) + " · " + appLabel(pkg) + " · [" + o.optString("hit", "?") + "]";
            TextView h = mkText(head, 12, 0xFF7ED9C0);
            h.setPadding(0, dp(6), 0, 0);
            todayBox.addView(h);
            String title = o.optString("title", "");
            if (!title.isEmpty()) todayBox.addView(mkText(title, 13, C_TXT));
            String tx = o.optString("text", "");
            if (!tx.isEmpty()) todayBox.addView(mkText(tx, 12, C_DIM));
        }
        long cnt = Math.max(n, todayCount());
        String md = new SimpleDateFormat("MM-dd", Locale.getDefault()).format(new Date());
        todayTitle.setText("今日拦截（" + md + "）：" + cnt + " 条");
        if (cnt == 0) {
            todayBox.addView(mkText("今天还没有拦截到垃圾通知。", 13, C_DIM));
        } else if (n > 30) {
            todayBox.addView(mkText("今天已拦 " + cnt + " 条，这里只列最近 30 条；其余见下方「最近拦截记录」。", 12, C_DIM));
        }
    }

    // ---------- v1.6：规则导入 / 导出 ----------

    private static String jsonField(JSONObject o, String... names) {
        for (String n : names) {
            if (!o.has(n) || o.isNull(n)) continue;
            Object v = o.opt(n);
            if (v instanceof JSONArray) {
                JSONArray a = (JSONArray) v;
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < a.length(); i++) {
                    String s = a.optString(i, "").trim();
                    if (s.isEmpty()) continue;
                    if (sb.length() > 0) sb.append("\n");
                    sb.append(s);
                }
                return sb.toString();
            }
            if (v != null) return String.valueOf(v);
        }
        return "";
    }

    /** 解析导入文本（JSON 或纯文本）为 7 个规则字段；解析失败返回 null 并写入 notes。 */
    private Map<String, String> parseImport(String raw, StringBuilder notes) {
        Map<String, String> out = new HashMap<String, String>();
        String t = raw == null ? "" : raw.trim();
        if (t.startsWith("{")) {
            try {
                JSONObject o = new JSONObject(t);
                out.put("blacklist", jsonField(o, "blacklist", "black", "黑名单"));
                out.put("whitelist", jsonField(o, "whitelist", "white", "白名单"));
                out.put("spamwords", jsonField(o, "spamwords", "spam_words", "spam", "垃圾词", "垃圾关键词"));
                out.put("safewords", jsonField(o, "safewords", "safe_words", "safe", "保护词"));
                out.put("channelwords", jsonField(o, "channelwords", "channel_words", "channel", "渠道词", "渠道id"));
                out.put("chanblock", jsonField(o, "chanblock", "chan_block", "渠道黑名单"));
                out.put("chanallow", jsonField(o, "chanallow", "chan_allow", "渠道白名单"));
                return out;
            } catch (Throwable e) {
                notes.append("JSON 解析失败：").append(e.getMessage() == null ? "格式不对" : e.getMessage());
                return null;
            }
        }
        return RuleMerge.parsePlainText(t);
    }

    private void pasteFromClipboard() {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null || !cm.hasPrimaryClip()) {
                Toast.makeText(this, "剪贴板里没有内容", Toast.LENGTH_SHORT).show();
                return;
            }
            ClipData cd = cm.getPrimaryClip();
            if (cd == null || cd.getItemCount() == 0) {
                Toast.makeText(this, "剪贴板里没有内容", Toast.LENGTH_SHORT).show();
                return;
            }
            CharSequence cs = cd.getItemAt(0).coerceToText(this);
            etImport.setText(cs == null ? "" : cs.toString());
            Toast.makeText(this, "已粘贴到输入框，可点「导入并合并」", Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(this, "读取剪贴板失败，请手动长按输入框粘贴", Toast.LENGTH_SHORT).show();
        }
    }

    private void doImportRules() {
        String raw = etImport.getText().toString();
        if (raw.trim().isEmpty()) {
            Toast.makeText(this, "先把要导入的规则粘贴到输入框", Toast.LENGTH_SHORT).show();
            return;
        }
        StringBuilder notes = new StringBuilder();
        Map<String, String> imp = parseImport(raw, notes);
        if (imp == null) {
            new AlertDialog.Builder(this)
                .setTitle("导入失败")
                .setMessage(notes.toString() + "\n本地规则没有任何改动。")
                .setPositiveButton("好", null).show();
            return;
        }
        RuleMerge.Merged mBlack = RuleMerge.mergeLines(sp.getString("blacklist", Defaults.BLACKLIST), imp.get("blacklist"), true);
        RuleMerge.Merged mWhite = RuleMerge.mergeLines(sp.getString("whitelist", Defaults.WHITELIST), imp.get("whitelist"), true);
        RuleMerge.Merged mSpam = RuleMerge.mergeLines(sp.getString("spamwords", Defaults.SPAM_WORDS), imp.get("spamwords"), true);
        RuleMerge.Merged mSafe = RuleMerge.mergeLines(sp.getString("safewords", Defaults.SAFE_WORDS), imp.get("safewords"), true);
        RuleMerge.Merged mChan = RuleMerge.mergeLines(sp.getString("channelwords", Defaults.CHANNEL_WORDS), imp.get("channelwords"), true);
        RuleMerge.Merged mCB = RuleMerge.mergeLines(sp.getString("chanblock", ""), imp.get("chanblock"), true);
        RuleMerge.Merged mCA = RuleMerge.mergeLines(sp.getString("chanallow", ""), imp.get("chanallow"), true);

        int totalAdded = mBlack.added + mWhite.added + mSpam.added + mSafe.added
                + mChan.added + mCB.added + mCA.added;
        int totalSkipped = mBlack.skipped + mWhite.skipped + mSpam.skipped + mSafe.skipped
                + mChan.skipped + mCB.skipped + mCA.skipped;
        if (totalAdded == 0) {
            new AlertDialog.Builder(this)
                .setTitle("没有新规则可导入")
                .setMessage("导入内容里的条目全部与本地重复（跳过 " + totalSkipped + " 条）或是空的。\n本地规则没有改动。")
                .setPositiveButton("好", null).show();
            return;
        }
        pushUndo("导入规则");
        sp.edit()
          .putString("blacklist", mBlack.text)
          .putString("whitelist", mWhite.text)
          .putString("spamwords", mSpam.text)
          .putString("safewords", mSafe.text)
          .putString("channelwords", mChan.text)
          .putString("chanblock", mCB.text)
          .putString("chanallow", mCA.text)
          .apply();
        loadRulesToUI();
        refreshUndoBar();

        int conflictApp = RuleMerge.countConflicts(mWhite.text, mBlack.text);
        int conflictChan = RuleMerge.countConflicts(mCA.text, mCB.text);
        StringBuilder msg = new StringBuilder();
        msg.append("本地已有规则全部保留，只追加了导入里多出来的条目：\n");
        msg.append("黑名单应用 +").append(mBlack.added).append("（重复跳过 ").append(mBlack.skipped).append("）\n");
        msg.append("白名单应用 +").append(mWhite.added).append("（重复跳过 ").append(mWhite.skipped).append("）\n");
        msg.append("垃圾关键词 +").append(mSpam.added).append("（重复跳过 ").append(mSpam.skipped).append("）\n");
        msg.append("保护词 +").append(mSafe.added).append("（重复跳过 ").append(mSafe.skipped).append("）\n");
        msg.append("渠道词 +").append(mChan.added).append("（重复跳过 ").append(mChan.skipped).append("）\n");
        msg.append("渠道黑名单 +").append(mCB.added).append("（重复跳过 ").append(mCB.skipped).append("）\n");
        msg.append("渠道白名单 +").append(mCA.added).append("（重复跳过 ").append(mCA.skipped).append("）\n");
        msg.append("共新增 ").append(totalAdded).append(" 条，跳过重复 ").append(totalSkipped).append(" 条；灵敏度保持本地不变。\n");
        if (conflictApp + conflictChan > 0) {
            msg.append("\n注意：有 ").append(conflictApp + conflictChan)
               .append(" 个条目同时出现在白名单和黑名单里（白名单优先）。\n");
        }
        msg.append("\n不满意可点顶部「撤回上一步」整体还原。");
        new AlertDialog.Builder(this)
            .setTitle("导入完成（已合并）")
            .setMessage(msg.toString())
            .setPositiveButton("好", null).show();
        etImport.setText("");
    }

    private void doExportRules() {
        try {
            JSONObject o = new JSONObject();
            o.put("format", "jingping-rules");
            o.put("version", 1);
            o.put("blacklist", sp.getString("blacklist", Defaults.BLACKLIST));
            o.put("whitelist", sp.getString("whitelist", Defaults.WHITELIST));
            o.put("spamwords", sp.getString("spamwords", Defaults.SPAM_WORDS));
            o.put("safewords", sp.getString("safewords", Defaults.SAFE_WORDS));
            o.put("channelwords", sp.getString("channelwords", Defaults.CHANNEL_WORDS));
            o.put("chanblock", sp.getString("chanblock", ""));
            o.put("chanallow", sp.getString("chanallow", ""));
            o.put("threshold", sp.getInt("threshold", Classifier.TH_STANDARD));
            String txt = o.toString(2);
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null) {
                Toast.makeText(this, "无法访问剪贴板", Toast.LENGTH_SHORT).show();
                return;
            }
            cm.setPrimaryClip(ClipData.newPlainText("净屏规则", txt));
            new AlertDialog.Builder(this)
                .setTitle("已复制到剪贴板")
                .setMessage("当前 7 类规则（JSON，约 " + txt.length() + " 字）已复制。\n" +
                        "可以粘贴到备忘录，或发给别人在「导入其他规则」里合并导入（对方本地规则会保留）。")
                .setPositiveButton("好", null).show();
        } catch (Throwable t) {
            Toast.makeText(this, "导出失败：" + t.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    /** 把当前全部规则压入撤回栈（最多保留 MAX_UNDO 步）。 */
    private void pushUndo(String desc) {
        try {
            JSONArray arr = new JSONArray(sp.getString("undo_stack", "[]"));
            JSONObject o = new JSONObject();
            o.put("desc", desc);
            o.put("blacklist", sp.getString("blacklist", Defaults.BLACKLIST));
            o.put("whitelist", sp.getString("whitelist", Defaults.WHITELIST));
            o.put("spamwords", sp.getString("spamwords", Defaults.SPAM_WORDS));
            o.put("safewords", sp.getString("safewords", Defaults.SAFE_WORDS));
            o.put("channelwords", sp.getString("channelwords", Defaults.CHANNEL_WORDS));
            o.put("chanblock", sp.getString("chanblock", ""));
            o.put("chanallow", sp.getString("chanallow", ""));
            o.put("threshold", sp.getInt("threshold", Classifier.TH_STANDARD));
            JSONArray out = new JSONArray();
            out.put(o);
            for (int i = 0; i < arr.length() && out.length() < MAX_UNDO; i++) out.put(arr.get(i));
            sp.edit().putString("undo_stack", out.toString()).apply();
        } catch (Throwable ignore) {}
    }

    /** 撤回上一步：恢复最近的规则快照（含灵敏度与已学习的渠道）。 */
    private void doUndo() {
        try {
            JSONArray arr = new JSONArray(sp.getString("undo_stack", "[]"));
            if (arr.length() == 0) {
                refreshUndoBar();
                return;
            }
            JSONObject o = arr.optJSONObject(0);
            if (o == null) return;
            JSONArray rest = new JSONArray();
            for (int i = 1; i < arr.length(); i++) rest.put(arr.get(i));
            sp.edit()
              .putString("undo_stack", rest.toString())
              .putString("blacklist", o.optString("blacklist", Defaults.BLACKLIST))
              .putString("whitelist", o.optString("whitelist", Defaults.WHITELIST))
              .putString("spamwords", o.optString("spamwords", Defaults.SPAM_WORDS))
              .putString("safewords", o.optString("safewords", Defaults.SAFE_WORDS))
              .putString("channelwords", o.optString("channelwords", Defaults.CHANNEL_WORDS))
              .putString("chanblock", o.optString("chanblock", ""))
              .putString("chanallow", o.optString("chanallow", ""))
              .putInt("threshold", o.optInt("threshold", Classifier.TH_STANDARD))
              .apply();
            loadRulesToUI();
            refreshSensitivity();
            refreshLog();
            refreshAllow();
            refreshUndoBar();
            Toast.makeText(this, "已撤回：" + o.optString("desc", "上一步"), Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(this, "撤回失败", Toast.LENGTH_SHORT).show();
        }
    }

    private void refreshUndoBar() {
        if (undoBar == null) return;
        JSONArray arr = new JSONArray();
        try { arr = new JSONArray(sp.getString("undo_stack", "[]")); } catch (Throwable ignore) {}
        if (arr.length() == 0) {
            undoBar.setVisibility(View.GONE);
            return;
        }
        undoBar.setVisibility(View.VISIBLE);
        JSONObject first = arr.optJSONObject(0);
        String desc = first == null ? "上一步" : first.optString("desc", "上一步");
        tvUndo.setText("可撤回：" + desc + (arr.length() > 1 ? "（共 " + arr.length() + " 步）" : ""));
    }

    private void runTest() {
        String t = etTestTitle.getText().toString().trim();
        String x = etTestText.getText().toString().trim();
        String cn = etTestChn.getText().toString().trim();
        String cid = etTestCid.getText().toString().trim();
        if (t.isEmpty() && x.isEmpty()) {
            Toast.makeText(this, "先填一条通知的标题或正文", Toast.LENGTH_SHORT).show();
            return;
        }
        Classifier.Rules rr = Classifier.Rules.parse(
                etBlack.getText().toString(), etWhite.getText().toString(),
                etSpam.getText().toString(), etSafe.getText().toString(),
                etChannel.getText().toString(), etChanBlock.getText().toString(),
                etChanAllow.getText().toString());
        int th = sp.getInt("threshold", Classifier.TH_STANDARD);
        Classifier.Verdict v = Classifier.classify(rr, "com.test.app", t, x, cid, cn, th);
        tvTestOut.setVisibility(View.VISIBLE);
        if (v.block) {
            tvTestOut.setTextColor(C_WARN);
            tvTestOut.setText("判定：拦截\n原因：" + v.reason + "\n评分：" + v.score + "（阈值 " + th + "）");
        } else {
            tvTestOut.setTextColor(C_ACC);
            String why = v.reason == null ? "未命中任何垃圾特征" : v.reason;
            String extra = v.score > 0 ? "（当前评分 " + v.score + "，阈值 " + th + "）" : "";
            tvTestOut.setText("判定：放行\n原因：" + why + extra);
        }
    }

    private static String shorten(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
        refreshSensitivity();
        refreshLog();
        refreshAllow();
        refreshToday();
        refreshUndoBar();
        if (!receiverOn) {
            IntentFilter f = new IntentFilter();
            f.addAction(SpamFilterService.ACTION_LOG);
            f.addAction(SpamFilterService.ACTION_CONNECTED);
            try {
                if (Build.VERSION.SDK_INT >= 33) {
                    registerReceiver(receiver, f, Context.RECEIVER_NOT_EXPORTED);
                } else {
                    registerReceiver(receiver, f);
                }
                receiverOn = true;
            } catch (Throwable ignore) {}
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (receiverOn) {
            try { unregisterReceiver(receiver); } catch (Throwable ignore) {}
            receiverOn = false;
        }
    }
}
