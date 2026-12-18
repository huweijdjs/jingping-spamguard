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
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.database.Cursor;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 主界面 v1.8：单页卡片可折叠。
 * 涵盖：状态/自检/观察模式、灵敏度（全局 + 按 App 覆盖 + 免打扰时段 + 重复推送节流）、
 * 规则测试台（可选真实 App 与系统类别）、拦截/放行记录（筛选 + 显示更多 + 评分明细）、
 * 规则勾选/整理/查找/渠道管理、导入合并（预览 + 文件选择）、清空可撤回、首次引导、浅色主题。
 * 全部用代码搭 UI，不依赖 XML 布局与第三方库。
 */
public class MainActivity extends Activity {

    // ---------- 主题色板（v1.8：深色 / 浅色跟随系统或手动切换） ----------

    private static final class Palette {
        int bg, card, input, line, txt, dim, acc, accFg, warn, on, onTxt, off;
        int item, hint, logHead, allowHead, chLine, obsHead;
        int undoBg, undoLine, undoTxt, undoBtnBg, undoBtnTxt;
        int goodBtnBg, goodBtnTxt, badBtnBg, badBtnTxt;
    }

    private static Palette darkPalette() {
        Palette p = new Palette();
        p.bg = 0xFF0E1116;
        p.card = 0xFF171C24;
        p.input = 0xFF0B0E13;
        p.line = 0xFF2A323D;
        p.txt = 0xFFF2F5F9;
        p.dim = 0xFF8A93A3;
        p.acc = 0xFF4FE0B8;
        p.accFg = 0xFF06231C;
        p.warn = 0xFFFF6B6B;
        p.on = 0xFF1F6E5B;
        p.onTxt = 0xFFEAFFF8;
        p.off = 0xFF333C49;
        p.item = 0xFF12171F;
        p.hint = 0xFF6B7383;
        p.logHead = 0xFF7ED9C0;
        p.allowHead = 0xFFA7B4C8;
        p.chLine = 0xFF7E8797;
        p.obsHead = 0xFFE8C16A;
        p.undoBg = 0xFF2A2416;
        p.undoLine = 0xFF5C4A1E;
        p.undoTxt = 0xFFF3D99B;
        p.undoBtnBg = 0xFF6B5320;
        p.undoBtnTxt = 0xFFFFE7B0;
        p.goodBtnBg = 0xFF223A34;
        p.goodBtnTxt = 0xFF9FE8D2;
        p.badBtnBg = 0xFF3A2426;
        p.badBtnTxt = 0xFFFFB4B4;
        return p;
    }

    private static Palette lightPalette() {
        Palette p = new Palette();
        p.bg = 0xFFF2F4F7;
        p.card = 0xFFFFFFFF;
        p.input = 0xFFF4F6F9;
        p.line = 0xFFD8DEE6;
        p.txt = 0xFF16202B;
        p.dim = 0xFF5A6575;
        p.acc = 0xFF0F7F6A;
        p.accFg = 0xFFFFFFFF;
        p.warn = 0xFFC5221F;
        p.on = 0xFF1F7A63;
        p.onTxt = 0xFFFFFFFF;
        p.off = 0xFFE4E9F0;
        p.item = 0xFFF7F9FB;
        p.hint = 0xFF8A94A3;
        p.logHead = 0xFF0E6B5A;
        p.allowHead = 0xFF4A5666;
        p.chLine = 0xFF6B7686;
        p.obsHead = 0xFF8A5A00;
        p.undoBg = 0xFFFFF6DC;
        p.undoLine = 0xFFE2C77A;
        p.undoTxt = 0xFF6B4E00;
        p.undoBtnBg = 0xFFE8C96A;
        p.undoBtnTxt = 0xFF3A2C00;
        p.goodBtnBg = 0xFFD9F2EA;
        p.goodBtnTxt = 0xFF0B5A4A;
        p.badBtnBg = 0xFFFBE0E0;
        p.badBtnTxt = 0xFF9B1C1C;
        return p;
    }

    private static final String[] OV_MODES = {"", "loose", "standard", "strict", "off"};
    private static final String[] OV_LABELS = {
            "跟随全局灵敏度", "宽松（6 分）", "标准（4 分）", "严格（2 分）", "不拦截（该 App 全部放行）"
    };

    private Palette T;
    private SharedPreferences sp;
    private ScrollView sv;
    private View rootView;

    private TextView tvStatus, tvDesc, tvStats, tvSensDesc, todayTitle, tvTestOut, tvUndo, tvAppearance;
    private Button btnGrant, btnToggle, btnObserve, btnLoose, btnStd, btnStrict;
    private Button btnAppOverride, btnQuiet, btnThrottle;
    private EditText etImport;
    private EditText etBlack, etWhite, etSpam, etSafe, etChannel, etChanBlock, etChanAllow;
    private EditText etTestTitle, etTestText, etTestChn, etTestCid, etTestPkg, etTestCat;
    private EditText etLogFilter, etAllowFilter;
    private LinearLayout logBox, allowBox, todayBox, undoBar, testActionRow;
    private LinearLayout testCard;

    private final Map<String, LinearLayout> foldBodies = new HashMap<String, LinearLayout>();
    private final Map<String, TextView> foldArrows = new HashMap<String, TextView>();
    private final Map<String, TextView> foldSummaries = new HashMap<String, TextView>();

    private int logLimit = 25;
    private int allowLimit = 20;
    private static final int REQ_FILE = 41;
    private static final int MAX_UNDO = 10;
    private BroadcastReceiver receiver;
    private boolean receiverOn = false;
    private boolean onboardingDialogShowing = false;

    // ---------- 基础 UI 工具 ----------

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
        c.setBackground(round(T.card, 18, T.line));
        c.setPadding(dp(14), dp(14), dp(14), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(14);
        c.setLayoutParams(lp);
        return c;
    }

    private LinearLayout mkRow() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(android.view.Gravity.CENTER_VERTICAL);
        r.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return r;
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

    /** 占满一行的小按钮（42dp 高），用于卡片内的次级功能入口。 */
    private Button mkWideButton(String text) {
        Button b = mkSmallButton(text, T.off, T.txt);
        b.setTextSize(13);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(42));
        lp.topMargin = dp(8);
        b.setLayoutParams(lp);
        return b;
    }

    /** 一行放两个的小按钮。 */
    private Button mkHalfButton(String text) {
        Button b = mkSmallButton(text, T.off, T.txt);
        b.setTextSize(12.5f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(40), 1f);
        lp.topMargin = dp(8);
        lp.leftMargin = dp(3);
        lp.rightMargin = dp(3);
        b.setLayoutParams(lp);
        return b;
    }

    private EditText mkEdit(int minLines) {
        EditText e = new EditText(this);
        e.setTextSize(13);
        e.setTextColor(T.txt);
        e.setHintTextColor(T.hint);
        e.setBackground(round(T.input, 12, T.line));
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
        TextView t = mkText(s, 12.5f, T.acc);
        t.setPadding(dp(2), dp(12), 0, dp(6));
        return t;
    }

    private static String shorten(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }

    // ---------- onCreate ----------

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sp = getSharedPreferences(SpamFilterService.PREFS, MODE_PRIVATE);
        boolean dark = resolveDark();
        setTheme(dark ? android.R.style.Theme_Material_NoActionBar
                : android.R.style.Theme_Material_Light_NoActionBar);
        T = dark ? darkPalette() : lightPalette();

        LinearLayout root = new LinearLayout(this);
        rootView = root;
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(T.bg);
        root.setPadding(dp(18), dp(24), dp(18), dp(36));

        // 标题行（右侧：外观切换）
        LinearLayout titleRow = mkRow();
        TextView title = mkText("净屏", 26, T.txt);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        titleRow.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tvAppearance = mkText(appearanceLabel(), 12.5f, T.acc);
        tvAppearance.setPadding(dp(8), dp(6), 0, dp(6));
        tvAppearance.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { cycleAppearance(); }
        });
        titleRow.addView(tvAppearance);
        root.addView(titleRow);

        TextView sub = mkText("垃圾通知识别 v1.8 · 可折叠 · 观察模式 · 免打扰 · 节流 · 规则导入 · 可撤回", 12.5f, T.dim);
        sub.setPadding(0, dp(2), 0, 0);
        root.addView(sub);

        // 状态卡片
        LinearLayout card = mkCard();
        tvStatus = mkText("通知使用权：—", 17, T.txt);
        tvStatus.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        card.addView(tvStatus);
        tvDesc = mkText("", 13, T.dim);
        tvDesc.setPadding(0, dp(6), 0, 0);
        card.addView(tvDesc);
        btnGrant = mkButton("去开启「通知使用权」", T.acc, T.accFg);
        btnGrant.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openListenerSettings(); }
        });
        card.addView(btnGrant);
        btnObserve = mkButton("", T.off, T.txt);
        btnObserve.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean cur = sp.getBoolean("observe_mode", false);
                pushUndo(!cur ? "开启观察模式" : "关闭观察模式");
                sp.edit().putBoolean("observe_mode", !cur).apply();
                refreshStatus();
                refreshSensitivity();
                refreshUndoBar();
                Toast.makeText(MainActivity.this,
                        !cur ? "观察模式已开启：本该拦截的通知只记录、不撤掉" : "观察模式已关闭：恢复正常拦截",
                        Toast.LENGTH_SHORT).show();
            }
        });
        card.addView(btnObserve);
        LinearLayout statusRow = mkRow();
        Button btnSelfCheck = mkHalfButton("自检 & 系统设置");
        btnSelfCheck.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showSelfCheckDialog(); }
        });
        Button btnGuide = mkHalfButton("上手指引");
        btnGuide.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { restartOnboarding(); }
        });
        statusRow.addView(btnSelfCheck);
        statusRow.addView(btnGuide);
        card.addView(statusRow);
        root.addView(card);

        // 拦截开关
        btnToggle = mkButton("拦截开关：—", T.on, T.onTxt);
        btnToggle.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean cur = sp.getBoolean("enabled", true);
                sp.edit().putBoolean("enabled", !cur).apply();
                refreshStatus();
            }
        });
        root.addView(btnToggle);

        tvStats = mkText("已累计拦截 0 条垃圾通知", 13, T.dim);
        tvStats.setPadding(dp(4), dp(8), 0, 0);
        root.addView(tvStats);

        // 撤回条
        undoBar = new LinearLayout(this);
        undoBar.setOrientation(LinearLayout.HORIZONTAL);
        undoBar.setGravity(android.view.Gravity.CENTER_VERTICAL);
        undoBar.setBackground(round(T.undoBg, 14, T.undoLine));
        undoBar.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ulp.topMargin = dp(12);
        undoBar.setLayoutParams(ulp);
        tvUndo = mkText("", 12.5f, T.undoTxt);
        tvUndo.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        undoBar.addView(tvUndo);
        Button btnUndo = mkSmallButton("撤回上一步", T.undoBtnBg, T.undoBtnTxt);
        btnUndo.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)));
        btnUndo.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { doUndo(); }
        });
        undoBar.addView(btnUndo);
        undoBar.setVisibility(View.GONE);
        root.addView(undoBar);

        // 今日拦截
        LinearLayout todayCard = mkCard();
        todayTitle = mkText("今日拦截", 14, T.txt);
        todayTitle.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        todayCard.addView(todayTitle);
        TextView tsub = mkText(
                "只统计今天被撤掉的垃圾通知；带【观察】的是观察模式 / 免打扰时段本该拦但未撤的记录。完整记录与按钮在下方「最近拦截记录」。",
                12, T.dim);
        tsub.setPadding(0, dp(4), 0, dp(4));
        todayCard.addView(tsub);
        todayBox = new LinearLayout(this);
        todayBox.setOrientation(LinearLayout.VERTICAL);
        todayCard.addView(todayBox);
        root.addView(todayCard);

        // 识别灵敏度
        LinearLayout sensCard = mkCard();
        TextView st = mkText("识别灵敏度", 14, T.txt);
        st.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        sensCard.addView(st);
        tvSensDesc = mkText("", 12.5f, T.dim);
        tvSensDesc.setPadding(0, dp(4), 0, dp(8));
        sensCard.addView(tvSensDesc);

        LinearLayout sensRow = mkRow();
        btnLoose = new Button(this);
        btnStd = new Button(this);
        btnStrict = new Button(this);
        sensRow.addView(sensBtn(btnLoose, "宽松", Classifier.TH_LOOSE));
        sensRow.addView(sensBtn(btnStd, "标准", Classifier.TH_STANDARD));
        sensRow.addView(sensBtn(btnStrict, "严格", Classifier.TH_STRICT));
        sensCard.addView(sensRow);

        btnAppOverride = mkWideButton("");
        btnAppOverride.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showAppOverridePicker(); }
        });
        sensCard.addView(btnAppOverride);

        btnQuiet = mkWideButton("");
        btnQuiet.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showQuietDialog(); }
        });
        sensCard.addView(btnQuiet);

        btnThrottle = mkWideButton("");
        btnThrottle.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean cur = sp.getBoolean("throttle_enabled", true);
                pushUndo(!cur ? "开启重复节流" : "关闭重复节流");
                sp.edit().putBoolean("throttle_enabled", !cur).apply();
                refreshSensitivity();
                refreshUndoBar();
                Toast.makeText(MainActivity.this,
                        !cur ? "重复推送节流已开启：同 App 同渠道 10 分钟内第 6 条起拦截" : "重复推送节流已关闭",
                        Toast.LENGTH_SHORT).show();
            }
        });
        sensCard.addView(btnThrottle);
        root.addView(sensCard);

        // 规则测试台
        testCard = mkCard();
        TextView tt = mkText("规则测试台", 14, T.txt);
        tt.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        testCard.addView(tt);
        TextView tdesc = mkText(
                "粘贴一条通知的标题 / 正文 / 渠道 / App 包名 / 系统类别，用当前编辑框里的规则（未保存的修改也生效）预演判定；支持应用黑白名单、按 App 覆盖与系统类别。不模拟观察模式、免打扰与重复节流。",
                12.5f, T.dim);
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

        LinearLayout pcRow = mkRow();
        etTestPkg = mkEdit(1);
        etTestPkg.setHint("包名（默认 com.test.app）");
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.15f);
        plp.topMargin = dp(8);
        plp.rightMargin = dp(4);
        etTestPkg.setLayoutParams(plp);
        pcRow.addView(etTestPkg);
        etTestCat = mkEdit(1);
        etTestCat.setHint("系统类别（可选）promo");
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.topMargin = dp(8);
        clp.leftMargin = dp(4);
        etTestCat.setLayoutParams(clp);
        pcRow.addView(etTestCat);
        testCard.addView(pcRow);

        Button btnPickTestApp = mkSmallButton("选择已安装 App 填入包名", T.off, T.txt);
        btnPickTestApp.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTestAppPicker(); }
        });
        testCard.addView(btnPickTestApp);

        Button btnTest = mkButton("测试这条通知", T.acc, T.accFg);
        btnTest.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { runTest(); }
        });
        testCard.addView(btnTest);

        tvTestOut = mkText("", 13, T.txt);
        tvTestOut.setPadding(dp(2), dp(8), dp(2), 0);
        tvTestOut.setVisibility(View.GONE);
        testCard.addView(tvTestOut);

        testActionRow = new LinearLayout(this);
        testActionRow.setOrientation(LinearLayout.VERTICAL);
        testActionRow.setVisibility(View.GONE);
        testCard.addView(testActionRow);
        root.addView(testCard);

        // 拦截日志
        LinearLayout logCard = mkCard();
        TextView lt = mkText("最近拦截记录", 14, T.txt);
        lt.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        logCard.addView(lt);
        TextView lsub = mkText(
                "点「误拦？放行此渠道」后，这个 App 的这条通知渠道以后都会放行；带【观察】的是本该拦但未撤的记录。",
                12, T.dim);
        lsub.setPadding(0, dp(4), 0, 0);
        logCard.addView(lsub);
        etLogFilter = mkEdit(1);
        etLogFilter.setHint("筛选：App 名 / 标题关键词 / 命中原因");
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.topMargin = dp(8);
        etLogFilter.setLayoutParams(flp);
        etLogFilter.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { logLimit = 25; refreshLog(); }
        });
        logCard.addView(etLogFilter);
        logBox = new LinearLayout(this);
        logBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.topMargin = dp(4);
        logBox.setLayoutParams(llp);
        logCard.addView(logBox);
        root.addView(logCard);

        // 最近放行
        LinearLayout allowCard = mkCard();
        TextView at = mkText("最近放行的通知（漏拦就点它）", 14, T.txt);
        at.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        allowCard.addView(at);
        TextView asub = mkText(
                "这里显示最近 40 条被放行的通知。如果某条其实是营销广告，点「这是垃圾」→ 以后同一渠道（同一 App 的同一类通知）直接拦截。",
                12, T.dim);
        asub.setPadding(0, dp(4), 0, 0);
        allowCard.addView(asub);
        etAllowFilter = mkEdit(1);
        etAllowFilter.setHint("筛选：App 名 / 标题关键词 / 放行原因");
        LinearLayout.LayoutParams aflp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        aflp.topMargin = dp(8);
        etAllowFilter.setLayoutParams(aflp);
        etAllowFilter.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { allowLimit = 20; refreshAllow(); }
        });
        allowCard.addView(etAllowFilter);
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
        TextView rt = mkText("拦截规则（可自由修改）", 14, T.txt);
        rt.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        ruleCard.addView(rt);

        ruleCard.addView(mkLabel("黑名单应用（包名，每行一个）→ 整包全部拦截\n只建议放纯推广/预装 App；淘宝京东这类混合 App 请交给下面的规则区分"));
        etBlack = mkEdit(4);
        ruleCard.addView(etBlack);
        Button btnPickBlack = mkWideButton("从已安装应用勾选黑名单");
        btnPickBlack.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                pickAppsForList("黑名单应用", etBlack);
            }
        });
        ruleCard.addView(btnPickBlack);

        ruleCard.addView(mkLabel("白名单应用（包名，每行一个）→ 永不拦截"));
        etWhite = mkEdit(4);
        ruleCard.addView(etWhite);
        Button btnPickWhite = mkWideButton("从已安装应用勾选白名单");
        btnPickWhite.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                pickAppsForList("白名单应用", etWhite);
            }
        });
        ruleCard.addView(btnPickWhite);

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

        LinearLayout toolRow = mkRow();
        Button btnDedupe = mkHalfButton("去重并计数");
        btnDedupe.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { doDedupeRules(); }
        });
        Button btnFind = mkHalfButton("查找规则词");
        btnFind.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showFindRuleDialog(); }
        });
        toolRow.addView(btnDedupe);
        toolRow.addView(btnFind);
        ruleCard.addView(toolRow);

        Button btnManageCh = mkWideButton("管理渠道黑名单 / 白名单（点选删除）");
        btnManageCh.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showManageChannels(); }
        });
        ruleCard.addView(btnManageCh);

        Button btnSave = mkButton("保存规则", T.acc, T.accFg);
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
                refreshRuleSummary();
                refreshUndoBar();
                Toast.makeText(MainActivity.this, "规则已保存（可撤回）", Toast.LENGTH_SHORT).show();
            }
        });
        ruleCard.addView(btnSave);

        Button btnDefault = mkButton("恢复默认规则", T.off, T.txt);
        btnDefault.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                    .setTitle("恢复默认规则？")
                    .setMessage("将恢复 7 类默认规则，并清空：已学习渠道、按 App 覆盖、免打扰时段；观察模式关闭、节流开启。\n之后仍可点顶部「撤回上一步」还原。")
                    .setNegativeButton("取消", null)
                    .setPositiveButton("恢复默认", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) { doResetDefaults(); }
                    }).show();
            }
        });
        ruleCard.addView(btnDefault);

        Button btnClear = mkButton("清空拦截日志、最近放行与计数（可撤回）", T.off, T.txt);
        btnClear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                    .setTitle("清空记录？")
                    .setMessage("将清空拦截日志、最近放行列表和统计计数。\n清空前会自动存一份快照，点顶部「撤回上一步」可恢复；规则不受影响。")
                    .setNegativeButton("取消", null)
                    .setPositiveButton("清空", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) { doClearLogs(); }
                    }).show();
            }
        });
        ruleCard.addView(btnClear);
        root.addView(ruleCard);

        // 导入 / 导出规则
        LinearLayout impCard = mkCard();
        TextView it = mkText("导入其他规则（保留本地规则）", 14, T.txt);
        it.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        impCard.addView(it);
        TextView idesc = mkText(
                "导入只做「合并」：本地已保存的 7 类规则一条不动，只把导入里多出来的新词 / 新包名 / 新渠道追加到末尾；" +
                "灵敏度保持本地不变；先弹预览，确认后才写入，之后可点「撤回上一步」整体还原。\n" +
                "支持：① 本应用「导出」的 JSON；② 从 .txt / .json 文件读入（系统文件选择器，不需要存储权限）；" +
                "③ 纯文本每行「字段=内容」（黑名单=…、垃圾词=… 等）；④ 常见结构的其他 JSON（blacklist / whitelist / keywords / channels 等字段，按字段名递归识别，认不出的键不猜）。",
                12, T.dim);
        idesc.setPadding(0, dp(4), 0, dp(8));
        impCard.addView(idesc);
        etImport = mkEdit(5);
        etImport.setHint("把要导入的规则粘贴到这里：JSON，或「垃圾词=满减暴击」这样的纯文本");
        impCard.addView(etImport);

        Button btnPaste = mkButton("从剪贴板粘贴到输入框", T.off, T.txt);
        btnPaste.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pasteFromClipboard(); }
        });
        impCard.addView(btnPaste);

        Button btnFile = mkWideButton("从文件选择规则（.txt / .json）");
        btnFile.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickImportFile(); }
        });
        impCard.addView(btnFile);

        Button btnImport = mkButton("导入并合并（保留本地规则）", T.acc, T.accFg);
        btnImport.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { doImportRules(); }
        });
        impCard.addView(btnImport);

        Button btnExport = mkButton("导出当前规则（复制 JSON 到剪贴板）", T.off, T.txt);
        btnExport.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { doExportRules(); }
        });
        impCard.addView(btnExport);
        root.addView(impCard);

        // 风险提示与使用边界
        LinearLayout riskCard = mkCard();
        TextView rk = mkText("风险提示与使用边界", 14, T.txt);
        rk.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        riskCard.addView(rk);
        TextView riskBody = mkText(
                "① 拦截发生在通知已经发布之后：提示音或横幅可能在撤掉前的一瞬间已经出现，无 root 无法做到事前静音。\n" +
                "② 渠道黑名单会拦掉该渠道的通知，唯一例外是命中「绝对保护词」或验证码正则（验证码、扣款、到账、考试、预警、行程等）。\n" +
                "③ 没有渠道信息的通知点「这是垃圾」会退化为拦截整个应用（会先弹确认框）；应用黑名单整包拦截优先于保护词，只建议放纯推广/预装 App，误加请用白名单覆盖或撤回。\n" +
                "④ 保存规则、学习渠道、恢复默认、导入规则、按 App 覆盖、免打扰时段、观察模式、节流开关、清空记录都可撤回（最多 10 步）。\n" +
                "⑤ 本应用会读取通知标题、正文、渠道与系统类别，这是通知使用权的固有权限；本应用未申请任何权限（含联网、存储），数据只存本机。\n" +
                "⑥ 若系统把本应用强行停止或冻结，监听会暂停：请在 ColorOS「耗电管理」里允许后台行为与自启动，并在最近任务里锁定本应用；可用「自检 & 系统设置」按钮查看监听状态。\n" +
                "⑦ Android 15 起系统会对检测到一次性验证码的通知内容做脱敏，本应用可能读不到其中数字（不影响放行）。\n" +
                "⑧ 观察模式 / 免打扰时段：本该拦截的通知只写入记录（不计入拦截数、不撤掉）；关闭后恢复正常拦截。\n" +
                "⑨ 重复推送节流：只对本来「评分放行 / 无特征」的普通通知生效，同一 App 同一渠道 10 分钟内第 6 条起拦截；白名单、渠道白名单、保护词、验证码与系统类别通知豁免。",
                12, T.dim);
        riskBody.setPadding(0, dp(6), 0, 0);
        riskCard.addView(riskBody);
        Button btnGuide2 = mkWideButton("重新查看上手指引");
        btnGuide2.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { restartOnboarding(); }
        });
        riskCard.addView(btnGuide2);
        root.addView(riskCard);

        TextView foot = mkText(
                "说明：本应用通过系统「通知使用权」读取通知标题/正文/渠道信息并判断，" +
                "命中规则就调用系统接口撤掉该通知；不联网、不上传任何数据。" +
                "所有规则与设置改动都可以点上方「可撤回」条里的「撤回上一步」还原（最多 10 步）。" +
                "如果系统把本应用强行停止，重新打开一次即可恢复监听。",
                12, T.dim);
        foot.setPadding(dp(4), dp(14), dp(4), 0);
        root.addView(foot);

        // 卡片折叠：默认只展开「今日拦截」
        makeCollapsible(todayCard, "today", true, "");
        makeCollapsible(sensCard, "sens", false, "");
        makeCollapsible(testCard, "test", false, "");
        makeCollapsible(logCard, "log", false, "");
        makeCollapsible(allowCard, "allow", false, "");
        makeCollapsible(ruleCard, "rules", false, "7 类规则");
        makeCollapsible(impCard, "import", false, "JSON/文本/文件");
        makeCollapsible(riskCard, "risk", false, "");

        sv = new ScrollView(this);
        sv.setBackgroundColor(T.bg);
        sv.setFillViewport(true);
        sv.addView(root);
        setContentView(sv);
        setupWindow(dark, root);

        loadRulesToUI();
        refreshStatus();
        refreshSensitivity();
        refreshLog();
        refreshAllow();
        refreshToday();
        refreshUndoBar();

        receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                refreshStatus();
                refreshLog();
                refreshAllow();
                refreshToday();
            }
        };
    }

    // ---------- 主题与系统栏 ----------

    private boolean resolveDark() {
        int mode = sp.getInt("theme_mode", 0);
        if (mode == 1) return true;
        if (mode == 2) return false;
        return (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    private String appearanceLabel() {
        int mode = sp.getInt("theme_mode", 0);
        return "外观：" + (mode == 0 ? "跟随系统" : (mode == 1 ? "深色" : "浅色")) + " ▸";
    }

    private void cycleAppearance() {
        int next = (sp.getInt("theme_mode", 0) + 1) % 3;
        sp.edit().putInt("theme_mode", next).apply();
        recreate();
    }

    private void setupWindow(boolean dark, final LinearLayout root) {
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                getWindow().setDecorFitsSystemWindows(false);
                WindowInsetsController c = getWindow().getInsetsController();
                if (c != null) {
                    int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                            | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    c.setSystemBarsAppearance(dark ? 0 : mask, mask);
                }
                final int h = dp(18), top = dp(10), bot = dp(20);
                sv.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
                    @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets in) {
                        Insets bars = in.getInsets(WindowInsets.Type.systemBars()
                                | WindowInsets.Type.displayCutout());
                        root.setPadding(h, bars.top + top, h, bars.bottom + bot);
                        return in;
                    }
                });
            } else {
                getWindow().setStatusBarColor(T.bg);
                getWindow().setNavigationBarColor(T.bg);
                if (!dark) {
                    getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
                }
            }
        } catch (Throwable ignore) {}
    }

    // ---------- 卡片折叠 ----------

    private void applyFold(LinearLayout body, TextView arrow, boolean open) {
        body.setVisibility(open ? View.VISIBLE : View.GONE);
        arrow.setText(open ? "收起 ▾" : "展开 ▸");
        arrow.setTextColor(open ? T.dim : T.acc);
    }

    private void makeCollapsible(final LinearLayout card, final String id,
                                 boolean defaultOpen, String summaryText) {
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

        final TextView summary = mkText(summaryText == null ? "" : summaryText, 11.5f, T.dim);
        summary.setPadding(0, 0, dp(8), 0);
        header.addView(summary);

        final TextView arrow = mkText("", 12.5f, T.acc);
        header.addView(arrow);

        card.addView(header);
        card.addView(body);
        foldBodies.put(id, body);
        foldArrows.put(id, arrow);
        foldSummaries.put(id, summary);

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

    private void setFoldSummary(String id, String text) {
        TextView tv = foldSummaries.get(id);
        if (tv != null) tv.setText(text == null ? "" : text);
    }

    private void setFoldOpen(String id, boolean open) {
        LinearLayout body = foldBodies.get(id);
        TextView arrow = foldArrows.get(id);
        if (body == null || arrow == null) return;
        applyFold(body, arrow, open);
        sp.edit().putBoolean("ui_fold_" + id, open).apply();
    }

    private void scrollToView(final View target) {
        if (sv == null || target == null) return;
        sv.post(new Runnable() {
            @Override public void run() {
                try { sv.smoothScrollTo(0, Math.max(0, target.getTop() - dp(8))); } catch (Throwable ignore) {}
            }
        });
    }

    // ---------- 灵敏度 / 按 App 覆盖 / 免打扰 / 节流 ----------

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
                if (sp.getInt("threshold", Classifier.TH_STANDARD) == th) return;
                pushUndo("切换灵敏度：" + label);
                sp.edit().putInt("threshold", th).apply();
                refreshSensitivity();
                refreshUndoBar();
            }
        });
        return b;
    }

    private void styleSens(Button b, boolean on) {
        b.setBackground(round(on ? T.acc : T.off, 12));
        b.setTextColor(on ? T.accFg : T.txt);
    }

    private String hm(int minutes) {
        return String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60);
    }

    private int parseHm(String raw) {
        if (raw == null) return -1;
        String s = raw.trim().replace('：', ':');
        if (s.isEmpty()) return -1;
        try {
            int h, m;
            if (s.contains(":")) {
                String[] p = s.split(":");
                if (p.length != 2) return -1;
                h = Integer.parseInt(p[0].trim());
                m = Integer.parseInt(p[1].trim());
            } else if (s.length() >= 3 && s.length() <= 4) {
                int v = Integer.parseInt(s);
                h = v / 100;
                m = v % 100;
            } else {
                return -1;
            }
            if (h < 0 || h > 23 || m < 0 || m > 59) return -1;
            return h * 60 + m;
        } catch (Throwable t) {
            return -1;
        }
    }

    private LinkedHashMap<String, String> overrideMap() {
        LinkedHashMap<String, String> m = new LinkedHashMap<String, String>();
        String raw = sp.getString("app_overrides", "");
        if (raw == null) return m;
        for (String line : raw.split("\\r?\\n")) {
            String s = line.trim();
            if (s.isEmpty() || s.startsWith("#")) continue;
            int i = s.indexOf('=');
            if (i <= 0) continue;
            m.put(s.substring(0, i).trim(), s.substring(i + 1).trim());
        }
        return m;
    }

    private String ovModeLabel(String mode) {
        if ("loose".equals(mode)) return "宽松";
        if ("standard".equals(mode)) return "标准";
        if ("strict".equals(mode)) return "严格";
        if ("off".equals(mode)) return "不拦截";
        return "跟随全局";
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
        btnAppOverride.setText("按 App 覆盖灵敏度（已设 " + overrideMap().size() + " 个）");
        int qs = sp.getInt("quiet_start", -1);
        int qe = sp.getInt("quiet_end", -1);
        if (qs >= 0 && qe >= 0) {
            btnQuiet.setText("免打扰时段：" + hm(qs) + "–" + hm(qe) + "（只记录不拦）");
        } else {
            btnQuiet.setText("免打扰时段：未设置（点我设置）");
        }
        boolean thr = sp.getBoolean("throttle_enabled", true);
        btnThrottle.setText(thr
                ? "重复推送节流：开（同渠道 10 分钟第 6 条起拦）"
                : "重复推送节流：关（点我开启）");
        btnThrottle.setBackground(round(thr ? T.on : T.off, 12));
        btnThrottle.setTextColor(thr ? T.onTxt : T.txt);

        String sensName = th == Classifier.TH_LOOSE ? "宽松" : (th == Classifier.TH_STRICT ? "严格" : "标准");
        String sum = sensName + (thr ? " · 节流" : "");
        if (sp.getBoolean("observe_mode", false)) sum += " · 观察";
        setFoldSummary("sens", sum);
    }

    /**
     * 从已安装应用里选一个，设置它的专属灵敏度（宽松/标准/严格/不拦截/跟随全局）。
     */
    private void showAppOverridePicker() {
        final List<AppEntry> apps = loadLaunchableApps();
        if (apps.isEmpty()) {
            Toast.makeText(this, "没有读到可启动的已安装应用", Toast.LENGTH_SHORT).show();
            return;
        }
        final LinkedHashMap<String, String> map = overrideMap();
        String[] items = new String[apps.size()];
        for (int i = 0; i < apps.size(); i++) {
            AppEntry a = apps.get(i);
            String mode = map.get(a.pkg);
            items[i] = a.label + " · " + ovModeLabel(mode);
        }
        new AlertDialog.Builder(this)
            .setTitle("选择要单独设置的 App（全局：灵敏度）")
            .setItems(items, new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int which) {
                    AppEntry a = apps.get(which);
                    showAppModeDialog(a.label, a.pkg);
                }
            })
            .setNeutralButton("全部清除", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    if (overrideMap().isEmpty()) return;
                    pushUndo("清除按 App 覆盖");
                    sp.edit().putString("app_overrides", "").apply();
                    refreshSensitivity();
                    refreshUndoBar();
                    Toast.makeText(MainActivity.this, "已清除全部按 App 覆盖（可撤回）", Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton("关闭", null)
            .show();
    }

    private void showAppModeDialog(final String label, final String pkg) {
        LinkedHashMap<String, String> map = overrideMap();
        String curMode = map.get(pkg);
        if (curMode == null) curMode = "";
        int cur = 0;
        for (int i = 0; i < OV_MODES.length; i++) {
            if (OV_MODES[i].equals(curMode)) { cur = i; break; }
        }
        new AlertDialog.Builder(this)
            .setTitle(label + " · 灵敏度")
            .setSingleChoiceItems(OV_LABELS, cur, new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int which) {
                    d.dismiss();
                    LinkedHashMap<String, String> m = overrideMap();
                    String mode = OV_MODES[which];
                    if (mode.isEmpty()) m.remove(pkg); else m.put(pkg, mode);
                    pushUndo("按 App 设置 " + label);
                    StringBuilder sb = new StringBuilder();
                    for (Map.Entry<String, String> e : m.entrySet()) {
                        if (sb.length() > 0) sb.append("\n");
                        sb.append(e.getKey()).append('=').append(e.getValue());
                    }
                    sp.edit().putString("app_overrides", sb.toString()).apply();
                    refreshSensitivity();
                    refreshUndoBar();
                    Toast.makeText(MainActivity.this,
                            label + "：" + ovModeLabel(mode) + "（可撤回）", Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private void showQuietDialog() {
        int qs = sp.getInt("quiet_start", -1);
        int qe = sp.getInt("quiet_end", -1);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        box.addView(mkText("开始时间（24 小时制 HH:MM）", 12.5f, T.dim));
        final EditText e1 = mkEdit(1);
        e1.setHint("23:00");
        if (qs >= 0) e1.setText(hm(qs));
        box.addView(e1);
        TextView l2 = mkText("结束时间（支持跨零点，如 23:00 → 07:00）", 12.5f, T.dim);
        l2.setPadding(0, dp(10), 0, 0);
        box.addView(l2);
        final EditText e2 = mkEdit(1);
        e2.setHint("07:00");
        if (qe >= 0) e2.setText(hm(qe));
        box.addView(e2);
        TextView tip = mkText("时段内本该拦截的通知只记录（带【观察】标记），不撤掉、不计入拦截数。", 12, T.dim);
        tip.setPadding(0, dp(10), 0, 0);
        box.addView(tip);

        final AlertDialog dlg = new AlertDialog.Builder(this)
            .setTitle("免打扰时段（只记录，不拦）")
            .setView(box)
            .setPositiveButton("保存", null)
            .setNeutralButton("关闭时段", null)
            .setNegativeButton("取消", null)
            .create();
        dlg.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override public void onShow(DialogInterface d) {
                dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        int s = parseHm(e1.getText().toString());
                        int e = parseHm(e2.getText().toString());
                        if (s < 0 || e < 0) {
                            Toast.makeText(MainActivity.this, "时间格式不对，请填 HH:MM，如 23:00", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        if (s == e) {
                            Toast.makeText(MainActivity.this, "开始与结束不能相同；想关闭请点「关闭时段」", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        pushUndo("设置免打扰时段");
                        sp.edit().putInt("quiet_start", s).putInt("quiet_end", e).apply();
                        refreshSensitivity();
                        refreshUndoBar();
                        dlg.dismiss();
                        Toast.makeText(MainActivity.this,
                                "免打扰时段已设为 " + hm(s) + "–" + hm(e) + "（可撤回）", Toast.LENGTH_SHORT).show();
                    }
                });
                dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (sp.getInt("quiet_start", -1) < 0 && sp.getInt("quiet_end", -1) < 0) {
                            dlg.dismiss();
                            return;
                        }
                        pushUndo("关闭免打扰时段");
                        sp.edit().putInt("quiet_start", -1).putInt("quiet_end", -1).apply();
                        refreshSensitivity();
                        refreshUndoBar();
                        dlg.dismiss();
                    }
                });
            }
        });
        dlg.show();
    }

    // ---------- 状态 / 自检 / 引导 ----------

    private void refreshStatus() {
        boolean on = isListenerEnabled();
        boolean en = sp.getBoolean("enabled", true);
        tvStatus.setText("通知使用权：" + (on ? "已开启" : "未开启"));
        tvStatus.setTextColor(on ? T.acc : T.warn);
        tvDesc.setText(on
                ? "系统已允许「净屏」读取通知。保持下面的拦截开关为开启即可。"
                : "点下方按钮 → 在列表里找到「净屏」→ 打开开关；返回后这里会变成「已开启」。");
        btnGrant.setVisibility(on ? View.GONE : View.VISIBLE);
        btnToggle.setText(en ? "拦截开关：已开启（点我关闭）" : "拦截开关：已关闭（点我开启）");
        btnToggle.setBackground(round(en ? T.on : T.off, 14));
        btnToggle.setTextColor(en ? T.onTxt : T.txt);

        boolean obs = sp.getBoolean("observe_mode", false);
        btnObserve.setText(obs
                ? "观察模式：已开启（只看不拦 · 点我关闭）"
                : "观察模式：已关闭（开启后只记录本该拦的）");
        btnObserve.setBackground(round(obs ? T.undoBtnBg : T.off, 14));
        btnObserve.setTextColor(obs ? T.undoBtnTxt : T.txt);

        long obsToday = todayObserveCount();
        tvStats.setText("今日拦截 " + todayCount() + " 条"
                + (obsToday > 0 ? "（另有观察 " + obsToday + " 条）" : "")
                + " · 累计拦截 " + sp.getLong("blocked", 0L)
                + " 条 · 已放行 " + sp.getLong("allowed", 0L) + " 条正常通知");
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

    private void openAppDetails() {
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
        } catch (Throwable t) {
            Toast.makeText(this, "打不开应用详情页，请手动进入 设置 → 应用管理 → 净屏", Toast.LENGTH_SHORT).show();
        }
    }

    private void openSettingsIntent(Intent intent, String name) {
        try {
            startActivity(intent);
        } catch (Throwable t) {
            Toast.makeText(this, "本机打不开「" + name + "」页面，请手动进入系统设置", Toast.LENGTH_SHORT).show();
        }
    }

    private String ago(long ts) {
        if (ts <= 0) return "从未";
        long d = System.currentTimeMillis() - ts;
        if (d < 0) d = 0;
        long s = d / 1000L;
        if (s < 60) return "刚刚";
        long m = s / 60;
        if (m < 60) return m + " 分钟前";
        long h = m / 60;
        if (h < 24) return h + " 小时前";
        long days = h / 24;
        if (days < 30) return days + " 天前";
        return new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(new Date(ts));
    }

    private String buildSelfCheckText() {
        boolean on = isListenerEnabled();
        boolean conn = sp.getBoolean("connected", false);
        long ca = sp.getLong("connected_at", 0L);
        long le = sp.getLong("last_event", 0L);
        StringBuilder sb = new StringBuilder();
        sb.append("通知使用权：").append(on ? "已开启" : "未开启").append("\n");
        sb.append("监听服务：").append(conn ? "已连接" : "未连接（或刚刚重连，尚未上报）");
        if (conn && ca > 0) sb.append("，连接于 ").append(ago(ca));
        sb.append("\n最近监听到通知：").append(ago(le)).append("\n");
        sb.append("拦截开关：").append(sp.getBoolean("enabled", true) ? "开" : "关")
          .append(" · 观察模式：").append(sp.getBoolean("observe_mode", false) ? "开" : "关").append("\n\n");
        sb.append("提示：\n");
        if (!on) sb.append("· 尚未开启通知使用权：回主界面点「去开启『通知使用权』」。\n");
        if (on && !conn) sb.append("· 已授权但显示未连接：把系统设置界面划掉重进，或重启手机；也可以打开一次本应用。\n");
        sb.append("· 后台被杀：应用详情 → 耗电管理 → 允许后台活动 / 允许自启动；最近任务里给「净屏」加锁。\n");
        sb.append("· 很久没有监听记录：检查是否开了省电模式 / 应用速冻。");
        return sb.toString();
    }

    private void showSelfCheckDialog() {
        new AlertDialog.Builder(this)
            .setTitle("自检 & 系统设置")
            .setMessage(buildSelfCheckText())
            .setPositiveButton("应用详情", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) { openAppDetails(); }
            })
            .setNeutralButton("电池优化", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    openSettingsIntent(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS), "电池优化");
                }
            })
            .setNegativeButton("关闭", null)
            .show();
    }

    private void postShowOnboarding() {
        if (sv == null) { onboardingDialogShowing = false; return; }
        sv.postDelayed(new Runnable() {
            @Override public void run() { maybeShowOnboarding(); }
        }, 250);
    }

    private void showOnboard(AlertDialog.Builder b) {
        AlertDialog d = b.create();
        d.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface di) {
                onboardingDialogShowing = false;
            }
        });
        onboardingDialogShowing = true;
        d.show();
    }

    private void markOnboardDone() {
        sp.edit().putBoolean("onboard_done", true).putInt("onboard_step", 5).apply();
        onboardingDialogShowing = false;
    }

    private void restartOnboarding() {
        sp.edit().putBoolean("onboard_done", false).putInt("onboard_step", 1).apply();
        onboardingDialogShowing = false;
        maybeShowOnboarding();
    }

    private void maybeShowOnboarding() {
        if (onboardingDialogShowing || sp.getBoolean("onboard_done", false) || isFinishing()) return;
        int step = sp.getInt("onboard_step", 1);
        if (step < 1) step = 1;
        if (step == 1) {
            if (isListenerEnabled()) {
                sp.edit().putInt("onboard_step", 2).apply();
                step = 2;
            } else {
                showOnboardStep1();
                return;
            }
        }
        if (step == 2) { showOnboardStep2(); return; }
        if (step == 3) { showOnboardStep3(); return; }
        if (step == 4) { showOnboardStep4(); return; }
        sp.edit().putBoolean("onboard_done", true).apply();
    }

    private void showOnboardStep1() {
        showOnboard(new AlertDialog.Builder(this)
            .setTitle("上手指引 1/4 · 授权")
            .setMessage("净屏需要「通知使用权」才能读取系统通知并撤掉垃圾推送。\n\n"
                    + "点「去开启」→ 在列表里找到「净屏」→ 打开开关 → 返回本应用会自动进入下一步。\n\n"
                    + "本应用不联网、不申请任何权限，数据只存在本机。")
            .setPositiveButton("去开启", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) { openListenerSettings(); }
            })
            .setNegativeButton("稍后", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    sp.edit().putInt("onboard_step", 2).apply();
                    postShowOnboarding();
                }
            }));
    }

    private void showOnboardStep2() {
        showOnboard(new AlertDialog.Builder(this)
            .setTitle("上手指引 2/4 · 防杀")
            .setMessage("ColorOS 可能会在后台限制或冻结监听服务，导致拦截失效。建议：\n\n"
                    + "· 应用详情 → 耗电管理 → 允许后台活动 + 允许自启动\n"
                    + "· 最近任务里给「净屏」加把锁，别一键清理\n"
                    + "· 关闭省电模式下的应用速冻\n\n"
                    + "点「打开应用详情」直接跳到本应用的系统页面，设置完返回再点「下一步」。")
            .setPositiveButton("打开应用详情", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) { openAppDetails(); }
            })
            .setNeutralButton("下一步", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    sp.edit().putInt("onboard_step", 3).apply();
                    postShowOnboarding();
                }
            })
            .setNegativeButton("跳过引导", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) { markOnboardDone(); }
            }));
    }

    private void showOnboardStep3() {
        showOnboard(new AlertDialog.Builder(this)
            .setTitle("上手指引 3/4 · 自检")
            .setMessage(buildSelfCheckText())
            .setPositiveButton("下一步", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    sp.edit().putInt("onboard_step", 4).apply();
                    postShowOnboarding();
                }
            })
            .setNeutralButton("打开应用详情", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) { openAppDetails(); }
            })
            .setNegativeButton("跳过引导", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) { markOnboardDone(); }
            }));
    }

    private void showOnboardStep4() {
        showOnboard(new AlertDialog.Builder(this)
            .setTitle("上手指引 4/4 · 试测")
            .setMessage("最后一步：试一条通知。\n\n"
                    + "· 方式一：点「去试测」展开下方「规则测试台」，粘贴一条营销文案试判定。\n"
                    + "· 方式二：保持拦截开关开启，让任意 App 推送一条消息，回到本应用即可在「最近拦截记录 / 最近放行的通知」里看到它。\n\n"
                    + "以后可随时在「风险提示与使用边界」里点「重新查看上手指引」。")
            .setPositiveButton("去试测（展开测试台）", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    markOnboardDone();
                    setFoldOpen("test", true);
                    scrollToView(testCard);
                }
            })
            .setNegativeButton("完成", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) { markOnboardDone(); }
            }));
    }

    // ---------- 已安装应用列表 / 勾选器 ----------

    private static final class AppEntry {
        final String label, pkg;
        AppEntry(String label, String pkg) { this.label = label; this.pkg = pkg; }
    }

    private List<AppEntry> loadLaunchableApps() {
        LinkedHashMap<String, AppEntry> map = new LinkedHashMap<String, AppEntry>();
        try {
            PackageManager pm = getPackageManager();
            Intent main = new Intent(Intent.ACTION_MAIN);
            main.addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> ris = pm.queryIntentActivities(main, 0);
            if (ris != null) {
                for (ResolveInfo ri : ris) {
                    if (ri == null || ri.activityInfo == null) continue;
                    String pkg = ri.activityInfo.packageName;
                    if (pkg == null || pkg.isEmpty() || pkg.equals(getPackageName()) || map.containsKey(pkg)) continue;
                    String label;
                    try { label = ri.loadLabel(pm).toString(); } catch (Throwable t) { label = pkg; }
                    map.put(pkg, new AppEntry(label, pkg));
                }
            }
        } catch (Throwable ignore) {}
        List<AppEntry> list = new ArrayList<AppEntry>(map.values());
        Collections.sort(list, new Comparator<AppEntry>() {
            @Override public int compare(AppEntry a, AppEntry b) {
                int c = a.label.compareToIgnoreCase(b.label);
                return c != 0 ? c : a.pkg.compareTo(b.pkg);
            }
        });
        return list;
    }

    private void pickAppsForList(final String title, final EditText target) {
        final List<AppEntry> apps = loadLaunchableApps();
        if (apps.isEmpty()) {
            Toast.makeText(this, "没有读到可启动的已安装应用", Toast.LENGTH_SHORT).show();
            return;
        }
        Set<String> cur = new LinkedHashSet<String>();
        for (String line : target.getText().toString().split("\\r?\\n")) {
            String t = line.trim();
            if (!t.isEmpty()) cur.add(t.toLowerCase(Locale.ROOT));
        }
        final boolean[] checked = new boolean[apps.size()];
        String[] items = new String[apps.size()];
        for (int i = 0; i < apps.size(); i++) {
            AppEntry a = apps.get(i);
            checked[i] = cur.contains(a.pkg.toLowerCase(Locale.ROOT));
            items[i] = a.label + "  ·  " + a.pkg;
        }
        new AlertDialog.Builder(this)
            .setTitle(title + "（勾选后写入编辑框）")
            .setMultiChoiceItems(items, checked, new DialogInterface.OnMultiChoiceClickListener() {
                @Override public void onClick(DialogInterface d, int which, boolean isChecked) {
                    checked[which] = isChecked;
                }
            })
            .setPositiveButton("写入编辑框", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < apps.size(); i++) {
                        if (!checked[i]) continue;
                        if (sb.length() > 0) sb.append("\n");
                        sb.append(apps.get(i).pkg);
                    }
                    target.setText(sb.toString());
                    refreshRuleSummary();
                    Toast.makeText(MainActivity.this, "已更新编辑框，点「保存规则」生效", Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private void showTestAppPicker() {
        final List<AppEntry> apps = loadLaunchableApps();
        if (apps.isEmpty()) {
            Toast.makeText(this, "没有读到可启动的已安装应用", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] items = new String[apps.size()];
        for (int i = 0; i < apps.size(); i++) {
            items[i] = apps.get(i).label + "  ·  " + apps.get(i).pkg;
        }
        new AlertDialog.Builder(this)
            .setTitle("选择测试用 App")
            .setItems(items, new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int which) {
                    etTestPkg.setText(apps.get(which).pkg);
                }
            })
            .setNegativeButton("取消", null)
            .show();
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

    // ---------- 规则读写与学习 ----------

    private void loadRulesToUI() {
        etBlack.setText(sp.getString("blacklist", Defaults.BLACKLIST));
        etWhite.setText(sp.getString("whitelist", Defaults.WHITELIST));
        etSpam.setText(sp.getString("spamwords", Defaults.SPAM_WORDS));
        etSafe.setText(sp.getString("safewords", Defaults.SAFE_WORDS));
        etChannel.setText(sp.getString("channelwords", Defaults.CHANNEL_WORDS));
        etChanBlock.setText(sp.getString("chanblock", ""));
        etChanAllow.setText(sp.getString("chanallow", ""));
        refreshRuleSummary();
    }

    private void refreshRuleSummary() {
        if (etSpam == null || etSafe == null) return;
        setFoldSummary("rules", "垃圾词 " + RuleMerge.lineCount(etSpam.getText().toString())
                + " · 保护词 " + RuleMerge.lineCount(etSafe.getText().toString()));
    }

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

    // ---------- 日志 / 放行 / 今日 ----------

    private void refreshLog() {
        if (logBox == null) return;
        logBox.removeAllViews();
        JSONArray arr = new JSONArray();
        try { arr = new JSONArray(sp.getString("log", "[]")); } catch (Throwable ignore) {}
        setFoldSummary("log", "共 " + arr.length() + " 条");
        if (arr.length() == 0) {
            logBox.addView(mkText("还没有拦截记录。拦到垃圾通知后会出现在这里。", 13, T.dim));
            return;
        }
        String q = etLogFilter == null ? "" : etLogFilter.getText().toString().trim().toLowerCase(Locale.ROOT);
        SimpleDateFormat f = new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault());
        int shown = 0, matched = 0;
        for (int i = 0; i < arr.length(); i++) {
            final JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            final String pkg = o.optString("pkg", "");
            final String ch = o.optString("ch", "");
            final String chn = o.optString("chn", "");
            String title = o.optString("title", "");
            String text = o.optString("text", "");
            String hit = o.optString("hit", "?");
            if (!q.isEmpty()) {
                String hay = (appLabel(pkg) + " " + pkg + " " + title + " " + text + " " + hit).toLowerCase(Locale.ROOT);
                if (!hay.contains(q)) continue;
            }
            matched++;
            if (shown >= logLimit) continue;
            shown++;

            final boolean obs = o.optInt("obs", 0) == 1;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setBackground(round(T.item, 12, T.line));
            item.setPadding(dp(10), dp(8), dp(10), dp(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(6);
            item.setLayoutParams(lp);

            String head = (obs ? "【观察】" : "") + "[" + hit + "] " + appLabel(pkg)
                    + "  " + f.format(new Date(o.optLong("t", 0L)));
            item.addView(mkText(head, 12, obs ? T.obsHead : T.logHead));
            if (!title.isEmpty()) item.addView(mkText(title, 13, T.txt));
            if (!text.isEmpty()) item.addView(mkText(text, 12, T.dim));

            StringBuilder meta = new StringBuilder();
            if (!pkg.isEmpty()) meta.append("包名 ").append(pkg);
            int sc = o.optInt("sc", -999);
            if (sc != -999 && sc != 99) {
                if (meta.length() > 0) meta.append(" · ");
                meta.append("评分 ").append(sc);
            }
            String cat = o.optString("cat", "");
            if (!cat.isEmpty()) {
                if (meta.length() > 0) meta.append(" · ");
                meta.append("类别 ").append(cat);
            }
            if (meta.length() > 0) {
                TextView mt = mkText(meta.toString(), 11, T.chLine);
                mt.setPadding(0, dp(4), 0, 0);
                item.addView(mt);
            }

            String chLine = "";
            if (!chn.isEmpty() && !ch.isEmpty()) chLine = "渠道：" + chn + " (" + ch + ")";
            else if (!chn.isEmpty()) chLine = "渠道：" + chn;
            else if (!ch.isEmpty()) chLine = "渠道 ID：" + ch;
            if (!chLine.isEmpty()) {
                TextView cht = mkText(chLine, 11.5f, T.chLine);
                cht.setPadding(0, dp(4), 0, 0);
                item.addView(cht);
            }
            final String pkgF = pkg;
            final String chF = ch;
            item.addView(mkSmallButton(
                    ch.isEmpty() ? "误拦？放行此应用" : ("误拦？放行此渠道（" + shorten(chn.isEmpty() ? ch : chn, 10) + "）"),
                    T.goodBtnBg, T.goodBtnTxt));
            Button fix = (Button) item.getChildAt(item.getChildCount() - 1);
            fix.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { learnAllow(pkgF, chF); }
            });
            logBox.addView(item);
        }
        if (matched == 0) {
            logBox.addView(mkText("没有匹配「" + q + "」的记录。", 13, T.dim));
            return;
        }
        if (matched > logLimit) {
            Button more = mkWideButton("显示更多（还有 " + (matched - logLimit) + " 条）");
            more.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    logLimit += 25;
                    refreshLog();
                }
            });
            logBox.addView(more);
        }
    }

    private void refreshAllow() {
        if (allowBox == null) return;
        allowBox.removeAllViews();
        JSONArray arr = new JSONArray();
        try { arr = new JSONArray(sp.getString("recent_allow", "[]")); } catch (Throwable ignore) {}
        setFoldSummary("allow", "共 " + arr.length() + " 条");
        if (arr.length() == 0) {
            allowBox.addView(mkText("还没有放行记录。开启后，被放行的通知会出现在这里供你纠正漏拦。", 13, T.dim));
            return;
        }
        String q = etAllowFilter == null ? "" : etAllowFilter.getText().toString().trim().toLowerCase(Locale.ROOT);
        SimpleDateFormat f = new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault());
        int shown = 0, matched = 0;
        for (int i = 0; i < arr.length(); i++) {
            final JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            final String pkg = o.optString("pkg", "");
            final String ch = o.optString("ch", "");
            final String chn = o.optString("chn", "");
            String title = o.optString("title", "");
            String text = o.optString("text", "");
            String why = o.optString("why", "无特征");
            if (!q.isEmpty()) {
                String hay = (appLabel(pkg) + " " + pkg + " " + title + " " + text + " " + why
                        + " " + chn + " " + ch).toLowerCase(Locale.ROOT);
                if (!hay.contains(q)) continue;
            }
            matched++;
            if (shown >= allowLimit) continue;
            shown++;

            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setBackground(round(T.item, 12, T.line));
            item.setPadding(dp(10), dp(8), dp(10), dp(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(6);
            item.setLayoutParams(lp);

            String head = appLabel(pkg) + "  " + f.format(new Date(o.optLong("t", 0L)))
                    + "  · " + why;
            item.addView(mkText(head, 12, T.allowHead));
            if (!title.isEmpty()) item.addView(mkText(title, 13, T.txt));
            if (!text.isEmpty()) item.addView(mkText(text, 12, T.dim));
            if (!chn.isEmpty() || !ch.isEmpty()) {
                TextView cht = mkText("渠道：" + (chn.isEmpty() ? ch : chn)
                        + (chn.isEmpty() || ch.isEmpty() ? "" : " (" + ch + ")"), 11.5f, T.chLine);
                cht.setPadding(0, dp(4), 0, 0);
                item.addView(cht);
            }
            final String pkgF = pkg;
            final String chF = ch;
            item.addView(mkSmallButton(
                    ch.isEmpty() ? "这是垃圾 · 拦截此应用" : ("这是垃圾 · 拦截此渠道（" + shorten(chn.isEmpty() ? ch : chn, 10) + "）"),
                    T.badBtnBg, T.badBtnTxt));
            Button mk = (Button) item.getChildAt(item.getChildCount() - 1);
            mk.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { learnBlock(pkgF, chF); }
            });
            allowBox.addView(item);
        }
        if (matched == 0) {
            allowBox.addView(mkText("没有匹配「" + q + "」的放行记录。", 13, T.dim));
            return;
        }
        if (matched > allowLimit) {
            Button more = mkWideButton("显示更多（还有 " + (matched - allowLimit) + " 条）");
            more.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    allowLimit += 20;
                    refreshAllow();
                }
            });
            allowBox.addView(more);
        }
    }

    private static String dayKeyOf(long t) {
        return new SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(new Date(t));
    }

    private long todayCount() {
        String today = dayKeyOf(System.currentTimeMillis());
        return today.equals(sp.getString("day_key", "")) ? sp.getLong("day_blocked", 0L) : 0L;
    }

    private long todayObserveCount() {
        try {
            JSONArray arr = new JSONArray(sp.getString("log", "[]"));
            String today = dayKeyOf(System.currentTimeMillis());
            long n = 0;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null || o.optInt("obs", 0) != 1) continue;
                long t = o.optLong("t", 0L);
                if (t > 0 && today.equals(dayKeyOf(t))) n++;
            }
            return n;
        } catch (Throwable t) {
            return 0;
        }
    }

    private void refreshToday() {
        if (todayBox == null) return;
        todayBox.removeAllViews();
        JSONArray arr = new JSONArray();
        try { arr = new JSONArray(sp.getString("log", "[]")); } catch (Throwable ignore) {}
        String today = dayKeyOf(System.currentTimeMillis());
        SimpleDateFormat hf = new SimpleDateFormat("HH:mm", Locale.getDefault());
        int shown = 0, blockedLog = 0, obs = 0;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            long t = o.optLong("t", 0L);
            if (t <= 0 || !today.equals(dayKeyOf(t))) continue;
            boolean isObs = o.optInt("obs", 0) == 1;
            if (isObs) obs++; else blockedLog++;
            if (shown >= 30) continue;
            shown++;
            final String pkg = o.optString("pkg", "");
            String head = hf.format(new Date(t)) + " · " + appLabel(pkg)
                    + " · [" + (isObs ? "观察·" : "") + o.optString("hit", "?") + "]";
            TextView h = mkText(head, 12, isObs ? T.obsHead : T.logHead);
            h.setPadding(0, dp(6), 0, 0);
            todayBox.addView(h);
            String title = o.optString("title", "");
            if (!title.isEmpty()) todayBox.addView(mkText(title, 13, T.txt));
            String tx = o.optString("text", "");
            if (!tx.isEmpty()) todayBox.addView(mkText(tx, 12, T.dim));
        }
        long cnt = Math.max(blockedLog, todayCount());
        String md = new SimpleDateFormat("MM-dd", Locale.getDefault()).format(new Date());
        todayTitle.setText("今日拦截（" + md + "）：" + cnt + " 条"
                + (obs > 0 ? " · 观察 " + obs + " 条未撤" : ""));
        setFoldSummary("today", "今日 " + cnt + (obs > 0 ? " + " + obs + " 观察" : ""));
        int totalToday = blockedLog + obs;
        if (cnt == 0 && obs == 0) {
            todayBox.addView(mkText("今天还没有拦截到垃圾通知。", 13, T.dim));
        } else if (totalToday > 30) {
            todayBox.addView(mkText("今天共 " + totalToday + " 条记录，这里只列最近 30 条；其余见下方「最近拦截记录」。", 12, T.dim));
        }
    }

    // ---------- 规则工具箱 ----------

    private void doDedupeRules() {
        EditText[] boxes = {etBlack, etWhite, etSpam, etSafe, etChannel, etChanBlock, etChanAllow};
        int before = 0, after = 0;
        for (EditText box : boxes) {
            String old = box.getText().toString();
            String neu = RuleMerge.dedupe(old);
            before += RuleMerge.lineCount(old);
            after += RuleMerge.lineCount(neu);
            if (!neu.equals(old)) box.setText(neu);
        }
        refreshRuleSummary();
        Toast.makeText(this, "已整理编辑框：" + before + " 行 → " + after + " 行"
                + (before > after ? "（去除重复/空行 " + (before - after) + " 行）" : "（没有重复）")
                + "；点「保存规则」生效", Toast.LENGTH_LONG).show();
    }

    private void showFindRuleDialog() {
        final EditText q = mkEdit(1);
        q.setHint("要查找的词，如：双十一");
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        box.addView(q);
        new AlertDialog.Builder(this)
            .setTitle("在 7 类规则里查找")
            .setView(box)
            .setPositiveButton("查找", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    String key = q.getText().toString().trim();
                    if (key.isEmpty()) {
                        Toast.makeText(MainActivity.this, "先输入要查找的词", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    searchRulesFor(key);
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private void searchRulesFor(String key) {
        EditText[] boxes = {etBlack, etWhite, etSpam, etSafe, etChannel, etChanBlock, etChanAllow};
        String[] names = {"黑名单应用", "白名单应用", "垃圾关键词", "保护词", "渠道词", "渠道黑名单", "渠道白名单"};
        String k = key.toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder();
        int total = 0;
        for (int i = 0; i < boxes.length; i++) {
            for (String line : boxes[i].getText().toString().split("\\r?\\n")) {
                String t = line.trim();
                if (t.isEmpty()) continue;
                if (t.toLowerCase(Locale.ROOT).contains(k)) {
                    total++;
                    if (total <= 30) sb.append("[").append(names[i]).append("] ").append(t).append("\n");
                }
            }
        }
        String msg;
        if (total == 0) {
            msg = "没有哪条规则包含「" + key + "」。";
        } else {
            msg = "共找到 " + total + " 条" + (total > 30 ? "（只列前 30 条）" : "") + "：\n" + sb;
        }
        new AlertDialog.Builder(this)
            .setTitle("查找结果：" + key)
            .setMessage(msg)
            .setPositiveButton("好", null)
            .show();
    }

    private static String[] nonEmptyLines(String raw) {
        List<String> out = new ArrayList<String>();
        if (raw != null) {
            for (String line : raw.split("\\r?\\n")) {
                String t = line.trim();
                if (!t.isEmpty()) out.add(t);
            }
        }
        return out.toArray(new String[0]);
    }

    private static String removeLineFromText(String raw, String line) {
        if (raw == null || raw.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (String s : raw.split("\\r?\\n")) {
            String t = s.trim();
            if (t.isEmpty()) continue;
            if (t.equalsIgnoreCase(line)) continue;
            if (sb.length() > 0) sb.append("\n");
            sb.append(t);
        }
        return sb.toString();
    }

    private void showManageChannels() {
        final String[] linesBlock = nonEmptyLines(etChanBlock.getText().toString());
        final String[] linesAllow = nonEmptyLines(etChanAllow.getText().toString());
        final int nB = linesBlock.length, nA = linesAllow.length;
        if (nB + nA == 0) {
            Toast.makeText(this, "还没有渠道黑名单 / 白名单条目", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] items = new String[nB + nA];
        for (int i = 0; i < nB; i++) items[i] = "拦截 · " + linesBlock[i];
        for (int j = 0; j < nA; j++) items[nB + j] = "放行 · " + linesAllow[j];
        new AlertDialog.Builder(this)
            .setTitle("渠道名单（点一条移除；写入编辑框，保存后生效）")
            .setItems(items, new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int which) {
                    final boolean isBlock = which < nB;
                    final String line = isBlock ? linesBlock[which] : linesAllow[which - nB];
                    new AlertDialog.Builder(MainActivity.this)
                        .setTitle("移除这条？")
                        .setMessage(line + "\n\n只从编辑框移除；点「保存规则」后才真正生效，保存后可撤回。")
                        .setNegativeButton("取消", null)
                        .setPositiveButton("移除", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface dd, int w) {
                                EditText target = isBlock ? etChanBlock : etChanAllow;
                                target.setText(removeLineFromText(target.getText().toString(), line));
                                showManageChannels();
                            }
                        }).show();
                }
            })
            .setNegativeButton("关闭", null)
            .show();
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
          .putString("app_overrides", "")
          .putInt("quiet_start", -1)
          .putInt("quiet_end", -1)
          .putBoolean("observe_mode", false)
          .putBoolean("throttle_enabled", true)
          .apply();
        loadRulesToUI();
        refreshStatus();
        refreshSensitivity();
        refreshUndoBar();
        Toast.makeText(this, "已恢复默认规则（含清空已学渠道/按 App 覆盖/免打扰，可撤回）", Toast.LENGTH_SHORT).show();
    }

    private void doClearLogs() {
        pushUndoLogs("清空记录");
        sp.edit().putString("log", "[]").putString("recent_allow", "[]").putLong("blocked", 0L)
                .putString("day_key", "").putLong("day_blocked", 0L).apply();
        refreshStatus();
        refreshLog();
        refreshAllow();
        refreshToday();
        refreshUndoBar();
        Toast.makeText(this, "已清空日志、最近放行与计数（可撤回）", Toast.LENGTH_SHORT).show();
    }

    // ---------- 规则测试台 ----------

    private void runTest() {
        String t = etTestTitle.getText().toString().trim();
        String x = etTestText.getText().toString().trim();
        String cn = etTestChn.getText().toString().trim();
        String cid = etTestCid.getText().toString().trim();
        String pkg = etTestPkg.getText().toString().replace("\n", "").replace("\r", "").trim();
        String cat = etTestCat.getText().toString().replace("\n", "").replace("\r", "").trim();
        if (pkg.isEmpty()) pkg = "com.test.app";
        if (t.isEmpty() && x.isEmpty()) {
            Toast.makeText(this, "先填一条通知的标题或正文", Toast.LENGTH_SHORT).show();
            return;
        }
        Classifier.Rules rr = Classifier.Rules.parse(
                etBlack.getText().toString(), etWhite.getText().toString(),
                etSpam.getText().toString(), etSafe.getText().toString(),
                etChannel.getText().toString(), etChanBlock.getText().toString(),
                etChanAllow.getText().toString());
        int globalTh = sp.getInt("threshold", Classifier.TH_STANDARD);
        int ov = Classifier.appThreshold(sp.getString("app_overrides", ""), pkg);
        tvTestOut.setVisibility(View.VISIBLE);
        testActionRow.removeAllViews();
        testActionRow.setVisibility(View.GONE);

        String ovNote = "";
        if (ov != Classifier.APP_DEFAULT) {
            ovNote = "\n按 App 覆盖：" + (ov == Classifier.APP_OFF ? "不拦截"
                    : (ov == Classifier.TH_LOOSE ? "宽松" : (ov == Classifier.TH_STRICT ? "严格" : "标准")));
        }
        if (ov == Classifier.APP_OFF) {
            tvTestOut.setTextColor(T.acc);
            tvTestOut.setText("判定：放行\n原因：按 App 设置不拦截" + ovNote);
            return;
        }
        final int th = ov == Classifier.APP_DEFAULT ? globalTh : ov;
        Classifier.Verdict v = Classifier.classify(rr, pkg, t, x, cid, cn, cat, th);
        if (v.block) {
            tvTestOut.setTextColor(T.warn);
            tvTestOut.setText("判定：拦截\n原因：" + v.reason + "\n评分：" + v.score + "（阈值 " + th + "）" + ovNote);
        } else {
            tvTestOut.setTextColor(T.acc);
            String why = v.reason == null ? "未命中任何垃圾特征" : v.reason;
            String extra = v.score > 0 ? "（当前评分 " + v.score + "，阈值 " + th + "）" : "";
            tvTestOut.setText("判定：放行\n原因：" + why + extra + ovNote);
        }

        testActionRow.setVisibility(View.VISIBLE);
        final String pkgF = pkg;
        final String cidF = cid;
        if (v.block) {
            if (!cidF.isEmpty()) addTestAction("误拦：放行此渠道（加入渠道白名单）", true, pkgF, cidF);
            addTestAction("误拦：放行此 App（加入应用白名单）", true, pkgF, "");
        } else {
            if (!cidF.isEmpty()) addTestAction("这是垃圾：拦截此渠道", false, pkgF, cidF);
            addTestAction("这是垃圾：拦截此 App（整包渠道拦截）", false, pkgF, "");
        }
    }

    private void addTestAction(String label, final boolean allow, final String pkg, final String ch) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(12.5f);
        b.setTextColor(allow ? T.goodBtnTxt : T.badBtnTxt);
        b.setBackground(round(allow ? T.goodBtnBg : T.badBtnBg, 10));
        b.setStateListAnimator(null);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        lp.topMargin = dp(6);
        b.setLayoutParams(lp);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { confirmTestWrite(allow, pkg, ch); }
        });
        testActionRow.addView(b);
    }

    private void confirmTestWrite(final boolean allow, final String pkg, final String ch) {
        if (pkg == null || pkg.isEmpty() || "com.test.app".equals(pkg)) {
            Toast.makeText(this, "这是测试用默认包名，不是真实 App；先在「包名」栏填真实包名（可点「选择已安装 App 填入包名」）", Toast.LENGTH_LONG).show();
            return;
        }
        String target = allow
                ? (ch.isEmpty() ? "把「" + appLabel(pkg) + "」加入应用白名单（永不拦截）"
                                : "把渠道 " + pkg + "|" + ch + " 加入渠道白名单（永久放行）")
                : (ch.isEmpty() ? "拦截「" + appLabel(pkg) + "」整个 App 的通知渠道（" + pkg + "|*，绝对保护词/验证码除外）"
                                : "把渠道 " + pkg + "|" + ch + " 加入渠道黑名单");
        new AlertDialog.Builder(this)
            .setTitle("写入规则？")
            .setMessage("将" + target + "。\n写入后对新通知立即生效，可点顶部「撤回上一步」。")
            .setNegativeButton("取消", null)
            .setPositiveButton("写入", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    if (allow) learnAllow(pkg, ch); else applyLearnBlock(pkg, ch);
                    runTest();
                }
            })
            .show();
    }

    // ---------- 导入 / 导出 ----------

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

    private static String joinLines(List<String> lines) {
        StringBuilder sb = new StringBuilder();
        LinkedHashSet<String> seen = new LinkedHashSet<String>();
        if (lines != null) {
            for (String raw : lines) {
                if (raw == null) continue;
                String s = raw.trim();
                if (s.isEmpty()) continue;
                if (seen.add(s.toLowerCase(Locale.ROOT))) {
                    if (sb.length() > 0) sb.append("\n");
                    sb.append(s);
                }
            }
        }
        return sb.toString();
    }

    private static void addLine(Map<String, List<String>> acc, String field, String value) {
        if (field == null || value == null) return;
        List<String> l = acc.get(field);
        if (l != null) l.add(value);
    }

    /** 常见字段名（中英文）→ 内部 key；认不出的返回 null。 */
    private static String fieldForKey(String key) {
        String f = RuleMerge.fieldOf(key);
        if (f != null) return f;
        String k = key == null ? "" : key.trim().toLowerCase(Locale.ROOT)
                .replace("_", "").replace("-", "").replace(" ", "");
        if (k.equals("appblacklist") || k.equals("blockedapps") || k.equals("blocklist") || k.equals("应用黑名单")) return "blacklist";
        if (k.equals("appwhitelist") || k.equals("allowedapps") || k.equals("allowlist") || k.equals("应用白名单")) return "whitelist";
        if (k.equals("keywords") || k.equals("关键词") || k.equals("垃圾词库")) return "spamwords";
        if (k.equals("protectwords") || k.equals("allowwords") || k.equals("保护词库")) return "safewords";
        if (k.equals("channelblacklist") || k.equals("channelblock") || k.equals("blockedchannels") || k.equals("渠道黑名单")) return "chanblock";
        if (k.equals("channelwhitelist") || k.equals("channelallow") || k.equals("allowedchannels") || k.equals("渠道白名单")) return "chanallow";
        return null;
    }

    private static boolean isAllBoolean(JSONObject o) {
        JSONArray names = o.names();
        if (names == null || names.length() == 0) return false;
        for (int i = 0; i < names.length(); i++) {
            Object v = o.opt(names.optString(i));
            if (!(v instanceof Boolean)) return false;
        }
        return true;
    }

    private static boolean isPkgToArrayMap(JSONObject o) {
        JSONArray names = o.names();
        if (names == null || names.length() == 0) return false;
        for (int i = 0; i < names.length(); i++) {
            Object v = o.opt(names.optString(i));
            if (!(v instanceof JSONArray)) return false;
        }
        return true;
    }

    /** 递归识别常见字段结构的 JSON（v1.8）：只按明确的字段名归类，认不出的键不猜。 */
    private void collectJson(JSONObject o, String hintField, Map<String, List<String>> acc) {
        JSONArray names = o.names();
        if (names == null) return;
        for (int i = 0; i < names.length(); i++) {
            String k = names.optString(i);
            Object v = o.opt(k);
            if (v == null || v == JSONObject.NULL) continue;
            String direct = fieldForKey(k);
            // 特殊：{"channels": {"allow": [...], "block": [...]}}
            if (direct == null && (k.equalsIgnoreCase("channels") || k.equals("渠道")) && v instanceof JSONObject) {
                JSONObject chObj = (JSONObject) v;
                JSONArray cn = chObj.names();
                if (cn != null) {
                    for (int j = 0; j < cn.length(); j++) {
                        String ck = cn.optString(j);
                        String lk = ck.toLowerCase(Locale.ROOT);
                        String cf = (lk.contains("allow") || lk.contains("white") || lk.contains("白") || lk.contains("放行"))
                                ? "chanallow"
                                : ((lk.contains("block") || lk.contains("black") || lk.contains("deny")
                                        || lk.contains("黑") || lk.contains("拦")) ? "chanblock" : null);
                        if (cf == null) continue;
                        Object cv = chObj.opt(ck);
                        if (cv instanceof JSONArray) {
                            JSONArray arr = (JSONArray) cv;
                            for (int m = 0; m < arr.length(); m++) {
                                Object e = arr.opt(m);
                                if (e != null && !(e instanceof JSONObject) && !(e instanceof JSONArray))
                                    addLine(acc, cf, String.valueOf(e));
                            }
                        } else if (cv instanceof JSONObject) {
                            JSONObject pk = (JSONObject) cv;
                            JSONArray pn = pk.names();
                            if (pn != null) {
                                for (int m = 0; m < pn.length(); m++) {
                                    String pkg = pn.optString(m);
                                    Object pv = pk.opt(pkg);
                                    if (pv instanceof JSONArray) {
                                        JSONArray arr = (JSONArray) pv;
                                        for (int n = 0; n < arr.length(); n++) {
                                            Object e = arr.opt(n);
                                            if (e != null && !(e instanceof JSONObject) && !(e instanceof JSONArray))
                                                addLine(acc, cf, pkg + "|" + String.valueOf(e).trim());
                                        }
                                    } else if (pv != null && !(pv instanceof JSONObject) && !(pv instanceof JSONArray)) {
                                        addLine(acc, cf, pkg + "|" + String.valueOf(pv).trim());
                                    }
                                }
                            }
                        } else if (cv != null && !(cv instanceof JSONArray)) {
                            addLine(acc, cf, String.valueOf(cv));
                        }
                    }
                }
                continue;
            }
            String f = direct != null ? direct : hintField;
            if (v instanceof JSONObject) {
                JSONObject child = (JSONObject) v;
                JSONArray cn = child.names();
                int len = cn == null ? 0 : cn.length();
                if (len == 0) continue;
                if (f != null && isAllBoolean(child)) {
                    for (int j = 0; j < len; j++) {
                        String ck = cn.optString(j);
                        if (child.optBoolean(ck, false)) addLine(acc, f, ck);
                    }
                } else if (f != null && (f.equals("chanblock") || f.equals("chanallow")) && isPkgToArrayMap(child)) {
                    for (int j = 0; j < len; j++) {
                        String ck = cn.optString(j);
                        JSONArray arr = child.optJSONArray(ck);
                        if (arr == null) continue;
                        for (int m = 0; m < arr.length(); m++) {
                            Object e = arr.opt(m);
                            if (e != null && !(e instanceof JSONObject) && !(e instanceof JSONArray))
                                addLine(acc, f, ck + "|" + String.valueOf(e).trim());
                        }
                    }
                } else {
                    collectJson(child, f, acc);
                }
            } else if (v instanceof JSONArray) {
                JSONArray arr = (JSONArray) v;
                for (int j = 0; j < arr.length(); j++) {
                    Object e = arr.opt(j);
                    if (e == null || e == JSONObject.NULL) continue;
                    if (e instanceof JSONObject) collectJson((JSONObject) e, f, acc);
                    else if (e instanceof JSONArray) {
                        JSONArray inner = (JSONArray) e;
                        for (int m = 0; m < inner.length(); m++) {
                            Object ie = inner.opt(m);
                            if (f != null && ie != null && !(ie instanceof JSONObject) && !(ie instanceof JSONArray))
                                addLine(acc, f, String.valueOf(ie));
                        }
                    } else if (f != null) addLine(acc, f, String.valueOf(e));
                }
            } else {
                if (f == null) continue;
                if (v instanceof Boolean) { if ((Boolean) v) addLine(acc, f, k); }
                else addLine(acc, f, String.valueOf(v));
            }
        }
    }

    /** 解析导入文本（JSON 或纯文本）为 7 个规则字段；解析失败返回 null 并写入 notes。 */
    private Map<String, String> parseImport(String raw, StringBuilder notes) {
        Map<String, String> out = new HashMap<String, String>();
        for (String k : RuleMerge.KEYS) out.put(k, "");
        String t = raw == null ? "" : raw.trim();
        if (t.startsWith("\uFEFF")) t = t.substring(1).trim();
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
                boolean any = false;
                for (String k : RuleMerge.KEYS) {
                    if (!out.get(k).trim().isEmpty()) { any = true; break; }
                }
                if (!any) {
                    Map<String, List<String>> acc = new HashMap<String, List<String>>();
                    for (String k : RuleMerge.KEYS) acc.put(k, new ArrayList<String>());
                    collectJson(o, null, acc);
                    for (String k : RuleMerge.KEYS) out.put(k, joinLines(acc.get(k)));
                }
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

    private void pickImportFile() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            startActivityForResult(i, REQ_FILE);
        } catch (Throwable t) {
            Toast.makeText(this, "打不开系统文件选择器", Toast.LENGTH_SHORT).show();
        }
    }

    private String displayNameOf(Uri uri) {
        Cursor c = null;
        try {
            c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) return c.getString(idx);
            }
        } catch (Throwable ignore) {
        } finally {
            if (c != null) { try { c.close(); } catch (Throwable ignore) {} }
        }
        return null;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_FILE || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        InputStream in = null;
        try {
            in = getContentResolver().openInputStream(uri);
            if (in == null) throw new IllegalStateException("无法打开文件");
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            int total = 0;
            while ((n = in.read(buf)) > 0) {
                total += n;
                if (total > 300000) {
                    Toast.makeText(this, "文件太大（超过 300 KB），请只保留规则内容", Toast.LENGTH_LONG).show();
                    return;
                }
                bos.write(buf, 0, n);
            }
            String content = new String(bos.toByteArray(), "UTF-8");
            if (content.startsWith("\uFEFF")) content = content.substring(1);
            etImport.setText(content);
            String name = displayNameOf(uri);
            Toast.makeText(this, "已读入 " + (name == null ? "文件" : name) + "（" + content.length()
                    + " 字符），点「导入并合并」", Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Toast.makeText(this, "读取文件失败：" + (t.getMessage() == null ? "未知错误" : t.getMessage()), Toast.LENGTH_SHORT).show();
        } finally {
            if (in != null) { try { in.close(); } catch (Throwable ignore) {} }
        }
    }

    private void doImportRules() {
        String raw = etImport.getText().toString();
        if (raw.trim().isEmpty()) {
            Toast.makeText(this, "先把要导入的规则粘贴到输入框，或从文件读入", Toast.LENGTH_SHORT).show();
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
        final RuleMerge.Merged mBlack = RuleMerge.mergeLines(sp.getString("blacklist", Defaults.BLACKLIST), imp.get("blacklist"), true);
        final RuleMerge.Merged mWhite = RuleMerge.mergeLines(sp.getString("whitelist", Defaults.WHITELIST), imp.get("whitelist"), true);
        final RuleMerge.Merged mSpam = RuleMerge.mergeLines(sp.getString("spamwords", Defaults.SPAM_WORDS), imp.get("spamwords"), true);
        final RuleMerge.Merged mSafe = RuleMerge.mergeLines(sp.getString("safewords", Defaults.SAFE_WORDS), imp.get("safewords"), true);
        final RuleMerge.Merged mChan = RuleMerge.mergeLines(sp.getString("channelwords", Defaults.CHANNEL_WORDS), imp.get("channelwords"), true);
        final RuleMerge.Merged mCB = RuleMerge.mergeLines(sp.getString("chanblock", ""), imp.get("chanblock"), true);
        final RuleMerge.Merged mCA = RuleMerge.mergeLines(sp.getString("chanallow", ""), imp.get("chanallow"), true);

        final int totalAdded = mBlack.added + mWhite.added + mSpam.added + mSafe.added
                + mChan.added + mCB.added + mCA.added;
        final int totalSkipped = mBlack.skipped + mWhite.skipped + mSpam.skipped + mSafe.skipped
                + mChan.skipped + mCB.skipped + mCA.skipped;
        if (totalAdded == 0) {
            new AlertDialog.Builder(this)
                .setTitle("没有新规则可导入")
                .setMessage("导入内容里的条目全部与本地重复（跳过 " + totalSkipped + " 条）或是空的。\n本地规则没有改动。")
                .setPositiveButton("好", null).show();
            return;
        }
        int conflictApp = RuleMerge.countConflicts(mWhite.text, mBlack.text);
        int conflictChan = RuleMerge.countConflicts(mCA.text, mCB.text);
        StringBuilder msg = new StringBuilder();
        msg.append("以下是导入预览（还没有写入）。本地已有规则全部保留，只追加多出来的条目：\n");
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
        msg.append("\n确认后才会写入；写入后可点顶部「撤回上一步」整体还原。");
        new AlertDialog.Builder(this)
            .setTitle("导入预览（尚未写入）")
            .setMessage(msg.toString())
            .setNegativeButton("取消", null)
            .setPositiveButton("确认导入", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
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
                    etImport.setText("");
                    Toast.makeText(MainActivity.this, "已导入：新增 " + totalAdded + " 条，跳过重复 " + totalSkipped + " 条（可撤回）", Toast.LENGTH_LONG).show();
                }
            })
            .show();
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
            o.put("app_overrides", sp.getString("app_overrides", ""));
            o.put("quiet_start", sp.getInt("quiet_start", -1));
            o.put("quiet_end", sp.getInt("quiet_end", -1));
            o.put("throttle_enabled", sp.getBoolean("throttle_enabled", true));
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

    // ---------- 撤回栈 ----------

    private void pushUndo(String desc) {
        pushUndoInternal(desc, false);
    }

    /** 清空日志专用：额外快照日志、最近放行与计数。 */
    private void pushUndoLogs(String desc) {
        pushUndoInternal(desc, true);
    }

    private void pushUndoInternal(String desc, boolean withLogs) {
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
            o.put("app_overrides", sp.getString("app_overrides", ""));
            o.put("quiet_start", sp.getInt("quiet_start", -1));
            o.put("quiet_end", sp.getInt("quiet_end", -1));
            o.put("throttle_enabled", sp.getBoolean("throttle_enabled", true));
            o.put("observe_mode", sp.getBoolean("observe_mode", false));
            if (withLogs) {
                o.put("log", sp.getString("log", "[]"));
                o.put("recent_allow", sp.getString("recent_allow", "[]"));
                o.put("blocked", sp.getLong("blocked", 0L));
                o.put("allowed", sp.getLong("allowed", 0L));
                o.put("day_key", sp.getString("day_key", ""));
                o.put("day_blocked", sp.getLong("day_blocked", 0L));
            }
            JSONArray out = new JSONArray();
            out.put(o);
            for (int i = 0; i < arr.length() && out.length() < MAX_UNDO; i++) out.put(arr.get(i));
            sp.edit().putString("undo_stack", out.toString()).apply();
        } catch (Throwable ignore) {}
    }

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
            SharedPreferences.Editor ed = sp.edit()
              .putString("undo_stack", rest.toString())
              .putString("blacklist", o.optString("blacklist", Defaults.BLACKLIST))
              .putString("whitelist", o.optString("whitelist", Defaults.WHITELIST))
              .putString("spamwords", o.optString("spamwords", Defaults.SPAM_WORDS))
              .putString("safewords", o.optString("safewords", Defaults.SAFE_WORDS))
              .putString("channelwords", o.optString("channelwords", Defaults.CHANNEL_WORDS))
              .putString("chanblock", o.optString("chanblock", ""))
              .putString("chanallow", o.optString("chanallow", ""))
              .putInt("threshold", o.optInt("threshold", Classifier.TH_STANDARD))
              .putString("app_overrides", o.optString("app_overrides", ""))
              .putInt("quiet_start", o.optInt("quiet_start", -1))
              .putInt("quiet_end", o.optInt("quiet_end", -1))
              .putBoolean("throttle_enabled", o.optBoolean("throttle_enabled", true))
              .putBoolean("observe_mode", o.optBoolean("observe_mode", false));
            if (o.has("log")) ed.putString("log", o.optString("log", "[]"));
            if (o.has("recent_allow")) ed.putString("recent_allow", o.optString("recent_allow", "[]"));
            if (o.has("blocked")) ed.putLong("blocked", o.optLong("blocked", 0L));
            if (o.has("allowed")) ed.putLong("allowed", o.optLong("allowed", 0L));
            if (o.has("day_key")) ed.putString("day_key", o.optString("day_key", ""));
            if (o.has("day_blocked")) ed.putLong("day_blocked", o.optLong("day_blocked", 0L));
            ed.apply();
            loadRulesToUI();
            refreshStatus();
            refreshSensitivity();
            refreshLog();
            refreshAllow();
            refreshToday();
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

    // ---------- 生命周期 ----------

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
        maybeShowOnboarding();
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
