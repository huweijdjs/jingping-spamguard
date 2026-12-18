# 净屏 · 垃圾通知拦截器 v1.8（Android）

[![Android CI](https://github.com/huweijdjs/jingping-spamguard/actions/workflows/android.yml/badge.svg)](https://github.com/huweijdjs/jingping-spamguard/actions/workflows/android.yml)

一个约 65 KB、**不联网、零权限**的安卓小应用：读取系统通知（标题、正文、多行文本、渠道 ID、渠道名称、系统类别），用「保护词 + 渠道识别 + 评分」判断是不是垃圾推送，是就调用系统接口撤掉这条通知；不是就放行并记入计数与「最近放行」，供你一键纠正漏拦。App 内自带「规则测试台」「观察模式」「免打扰时段」「重复推送节流」「导入规则」「撤回上一步」「自检 & 系统设置」「上手指引」。

> 包名 `com.jingping.spamguard` ｜ 版本 1.8（versionCode 9）｜ minSdk 26（Android 8.0+）｜ targetSdk 35

## v1.8 新增：17 项优化逐条对照

| # | 优化项 | 做了什么 | 电脑端验证 |
| --- | --- | --- | --- |
| 1 | 专属应用图标 | 新增 `res/`：自绘矢量盾牌 + 斜杠前景 `ic_launcher_foreground.xml`，自适应图标 `mipmap-anydpi-v26/ic_launcher.xml`，深青底色；Manifest 绑定 `android:icon` / `roundIcon` | `aapt2 dump badging` 显示 `application-icon: res/mipmap-anydpi-v26/ic_launcher.xml` |
| 2 | 收起态摘要 | 每张折叠卡片的标题行右侧多一段小字摘要：今日 `今日 N + M 观察`、灵敏度 `标准 · 节流 · 观察`、规则 `垃圾词 N · 保护词 N`、日志/放行 `共 N 条` 等；不展开也看得见状态 | 编译 + `classes.dex` 字符串核对 |
| 3 | 应用勾选器 | 规则编辑里的黑名单 / 白名单各加「从已安装应用勾选」：列出手机可启动的 App（名称 + 包名，排除本应用），已在本名单的预勾选，多选后写回编辑框（点「保存规则」生效） | 编译通过；真机列表**未验证** |
| 4 | 记录页增强 | 拦截记录、放行记录各加筛选框（App 名 / 标题关键词 / 原因）；默认各显示 25 / 20 条，底部「显示更多（还有 N 条）」每次 +25 / +20；每条拦截补「包名 · 评分 · 系统类别」明细，观察条目带【观察】 | 编译通过；真机交互**未验证** |
| 5 | 清空日志可撤回 | `doClearLogs` 清空前调用 `pushUndoLogs`，快照额外保存 `log`、`recent_allow`、`blocked`、`allowed`、`day_key`、`day_blocked`；点「撤回上一步」整步恢复 | 编译通过；逻辑见 `MainActivity.doUndo` |
| 6 | 浅色主题 | 新增深色 / 浅色两套色板 `Palette`；标题右侧「外观：跟随系统 ▸」点按在 跟随系统 → 深色 → 浅色 之间循环（`theme_mode`）；跟随系统时读 `uiMode` 黑夜模式；切换主题调用 `recreate()`，对话框一起变浅色 | 编译通过；真机配色**未验证** |
| 7 | 观察模式 | 顶部新增开关（`observe_mode`）：开启后本该拦截的通知不调用 `cancelNotification`，只写日志并标 `obs=1`；今日卡片与拦截记录显示【观察】，不计入拦截数与今日拦截，只计入「观察 N 条」 | 服务为 Android 类，无 JVM 单测；编译通过，真机**未验证** |
| 8 | 按 App 覆盖灵敏度 | 灵敏度卡片新增「按 App 覆盖灵敏度（已设 N 个）」：从已安装 App 里选一个，设 跟随全局 / 宽松 / 标准 / 严格 / 不拦截（`off` 整个 App 直接放行）；存 `app_overrides` 每行 `包名=mode`；服务层先查覆盖再分类 | `TestFeatures`：`Classifier.appThreshold` 11 条断言全过 |
| 9 | 免打扰时段 | 灵敏度卡片新增「免打扰时段」：弹窗填开始 / 结束 `HH:MM`（支持跨零点如 23:00–07:00）；时段内本该拦截的通知只记录不撤（原因前缀「免打扰·」）；可一键关闭时段 | `TestFeatures`：`Classifier.inQuietWindow` 13 条断言全过 |
| 10 | 重复推送节流 | 新增 `Throttle.java`（纯 Java 滑动窗口）：本来「评分不足 / 无特征」被放行的普通通知，同一 App 同一渠道 10 分钟内第 6 条起拦截；白名单、渠道白名单、保护词、验证码、系统类别等被规则放行的通知不参与；灵敏度卡片有开关（默认开） | `TestFeatures`：`Throttle` 9 条断言全过 |
| 11 | 测试台升级 | 测试台新增「包名」「系统类别」输入 + 「选择已安装 App 填入包名」；判定走应用黑白名单、按 App 覆盖、系统类别；结果下方出现一键写入按钮（误拦 → 放行此渠道 / 此 App；这是垃圾 → 拦截此渠道 / 此 App），写入前弹确认框，默认测试包名 `com.test.app` 会拒绝写入 | 编译通过；真机交互**未验证** |
| 12 | 规则导入增强 | ① 新增「从文件选择规则（.txt / .json）」：`ACTION_OPEN_DOCUMENT` 系统文件选择器，**不加任何存储权限**，UTF-8 读入（≤300 KB，去 BOM）；② 导入改为先弹「导入预览（尚未写入）」逐类列出将新增 / 跳过的条数与冲突提示，点「确认导入」才写入（可撤回）；③ JSON 除本应用字段外，支持按常见字段名递归识别（`blacklist` / `whitelist` / `keywords` / `safewords` / `channels` 下 `allow`/`block`、`{"包名": true}` 布尔表、`{"包名": ["渠道"]}` 渠道表等），认不出的键不猜 | 编译通过；JVM 无 `org.json` 无法给这段加单测，真机**未验证** |
| 13 | 规则管理工具 | 规则卡片新增：「去重并计数」（7 个编辑框一起 trim + 忽略大小写去重，Toast 报前后行数，不自动保存）、「查找规则词」（在 7 类规则中查找并列出命中分类，最多 30 条）、「管理渠道黑名单 / 白名单」（合并列出两类渠道，点一条确认后从编辑框移除，保存后生效） | `TestFeatures`：`RuleMerge.dedupe / lineCount` 5 条断言全过 |
| 14 | GitHub Actions 与 Release | `.github/workflows/android.yml`：push / PR 自动跑 `check.sh` + `build.sh` 并上传 APK artifact；main 分支推送时读取 `AndroidManifest.xml` 的 `versionName`，自动创建 `v版本号` 标签与 Release，附 ASCII 文件名 `jingping-v版本号.apk`，已有同名资源则跳过；推 `v*` 标签也发 Release。`build.sh` 适配 `ANDROID_HOME` / `ANDROID_SDK_ROOT`；仓库 `signing/debug.keystore.b64` 内置调试签名密钥（Secret `KEYSTORE_B64` 优先），保证 CI 与本地同证书 `ba2df1b0…9ce8` | 已实际运行通过：Android CI run #7（commit `a0edf2b`）`success`；Release `v1.8` 已重建并附 `jingping-v1.8.apk`（66,131 字节，下载后 `apksigner` 验签证书 SHA-256 `ba2df1b0…9ce8`，可覆盖 v1.1–v1.7） |
| 15 | ColorOS 自检与深链 | 状态卡片新增「自检 & 系统设置」：显示通知使用权、监听服务是否已连接及连接时间（服务 `onListenerConnected/Disconnected` 写 `connected/connected_at`）、最近监听到通知的时间（`last_event`，每分钟最多写一次，避免多写盘）、拦截开关 / 观察模式；弹窗按钮「应用详情」`ACTION_APPLICATION_DETAILS_SETTINGS`、「电池优化」`ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`，打不开时 Toast 提示手动路径 | 编译通过；Intent 在 ColorOS 上的实际落点**未验证** |
| 16 | 首次安装引导 | 4 步向导（仅新装或未完成时出现，状态存 `onboard_step` / `onboard_done`）：1/4 授权（去开启→返回自动进下一步）→ 2/4 防杀（打开应用详情 / 下一步 / 跳过）→ 3/4 自检（实时状态）→ 4/4 试测（展开测试台并滚过去）。风险卡片有「重新查看上手指引」 | 编译通过；真机流程**未验证** |
| 17 | 真机联调 | **未完成**：云主机无 KVM 跑不了模拟器，Windows 笔记本 `adb devices` 为空，无法实机安装抓日志。已写「九、真机验收清单」供主人按步骤反馈；若把手机开 USB 调试连上 Windows 笔记本可继续实机联调 | 见验收清单 |

### v1.8 行为与边界补充

- **优先级**：应用白名单 → 渠道白名单 → 系统类别 `promo/recommendation` 拦截 → 应用黑名单 → 绝对保护词 / 验证码 → 渠道黑名单 → 软保护词 → 安全系统类别 → 渠道 ID 词 → 渠道名 → 评分；「按 App 不拦截（`off`）」在分类前直接放行（计已放行，不进「最近放行」）；按 App 覆盖的宽松 / 标准 / 严格替换全局阈值参与评分。
- **观察 / 免打扰**：命中拦截判定（含节流）后，若 `observe_mode=true` 或当前在免打扰时段，则不撤通知，只写观察日志（`obs=1`）；免打扰优先把原因前缀写成「免打扰·原因」。观察条目仍可点「误拦？放行此渠道」。
- **节流**：窗口 10 分钟、上限 5 条（`Throttle.WINDOW_MIN=10`、`Throttle.LIMIT=5`），第 6 条起拦截并记原因「重复推送节流（同渠道 10 分钟内第 6 条）」；只对分类结果为「放行且原因是 `无特征 / 评分不足`」的通知计数，被保护词、白名单、渠道白名单、系统类别等放行的不计数；系统 `call/alarm/event` 在最前面直接返回，不参与。被节流拦下的条目不占窗口，窗口内放行记录过期的会滚出。
- **撤回**：撤回栈（最多 10 步）快照包含 7 类规则 + 全局灵敏度 + 按 App 覆盖 + 免打扰时段 + 观察模式 + 节流开关；「清空记录」额外快照日志 / 最近放行 / 计数，所以清空也可撤回。切换灵敏度、开关观察模式、开关节流、按 App 覆盖、免打扰、学习渠道、保存规则、恢复默认、导入规则都会压一步快照。
- **导出 JSON** 额外包含 `app_overrides`、`quiet_start`、`quiet_end`、`throttle_enabled`，但导入只合并 7 类规则（灵敏度与这些设置保持本地不变）。
- **主题**：`theme_mode` 0=跟随系统（默认）/1=深色/2=浅色；`setTheme` 在 `setContentView` 之前选择 `Theme.Material(.Light).NoActionBar`；Android 11+（API 30）关闭系统栏自动留白并自读 `WindowInsets`（systemBars + displayCutout）设置根布局内边距，API 26–29 用状态栏 / 导航栏底色 + `SYSTEM_UI_FLAG_LIGHT_STATUS_BAR`。

<details>
<summary><b>历史记录：v1.7 卡片折叠（点击展开）</b></summary>

- 每张卡片收成一行标题，默认只展开「今日拦截」；点标题或「展开 ▸ / 收起 ▾」切换，折叠状态存 `ui_fold_<id>`。
- 新增 `makeCollapsible()` / `applyFold()`，把卡片标题包成折叠头、其余内容放进隐藏 body 容器。
- `check.sh` 通过（82/82、11/11、62+1 灰区、51/51、39/39）；真机点击未验证。

</details>

<details>
<summary><b>历史记录：v1.6 今日拦截 + 导入其他规则（点击展开）</b></summary>

- **今日拦截**：卡片列出当天被撤掉的垃圾通知（时间、App、命中原因、标题、正文）最多 30 条；服务按本地日期写 `day_key` / `day_blocked`，跨天归零；日志上限 150 条。
- **导入其他规则**：只做合并——本地已保存的 7 类规则不动，只追加新条目，忽略大小写去重；支持本应用 JSON 与「字段=内容」纯文本（黑名单 / 白名单 / 垃圾词 / 保护词 / 渠道词 / 渠道黑名单 / 渠道白名单及其英文别名），`#` 或 `//` 为注释；导入后可撤回。
- 新增 `tools/TestRuleMerge.java` 11 条单测；`check.sh` 扩为 4 步。

</details>

<details>
<summary><b>历史记录：v1.5 三轮审查 + 边界复审（点击展开）</b></summary>

- **第一轮 误封审查**：渠道 ID 从子串匹配改为按分隔符切词整词匹配（`thread_msg` 不再撞 `ad_`，`record_sync` 不再撞 `rec_`）；默认渠道词改为 token 列表；`ad_` / `_ad` 规范化为 `ad`。
- **第二轮 拦截能力审查**：软保护词删除「报名」；折扣正则新增 `0元`（带数字边界）；强促销让位词补充「限时 / 特惠 / 免费 / 仅限 / 名额有限 / 豪礼 / 首充 / 试听」。
- **第三轮 脚本与构建检查**：`check.sh` 全流程在干净环境重跑；`build.sh` 逐项核对。
- **第四轮 逐轮复审**：抓到并修复 `0元` 正则误伤「100.00 元」的回归（改为 `(?<![0-9.])0\s*元`）；审查基准从 7 条误封降回 1 条灰区。
- **审查基准**（`tools/AuditRun.java`）：正常通知 63 条 → 放行 62、灰区 1（网易云每日推荐）；垃圾通知 51 条 → 拦截 51/51、漏拦 0。
- **沙盘回放**（`tools/SimRun.java`）：39 条通知流 39/39。
- **单测**（`tools/TestClassifier.java`）：82 条全过。

</details>

## 判定顺序（v1.8，评分规则与 v1.5 相同）

1. 应用白名单 → 放行
2. 渠道白名单 `pkg|channelId`（或 `pkg|*`）→ 放行
3. 系统类别 `promo` / `recommendation` → 拦截
4. 应用黑名单 → 拦截（只放纯推广 / 预装 App）
5. 绝对保护词 / 用户 `!` 保护词 / 验证码正则 → 放行（永不让位）
6. 渠道黑名单 `pkg|channelId`（或 `pkg|*`）→ 拦截（让位于第 5 步）
7. 软保护词：若正文同时出现强促销信号（强垃圾词 / 满减折扣 / 退订）则不让位继续评分，否则放行
8. 系统类别 `call / alarm / event / err / progress / transport / navigation / sys / status` → 放行
9. 渠道 ID 按分隔符切词后命中渠道词 → 拦截（整词匹配）
10. 渠道名称命中敏感词 → 拦截（渠道名含「订单 / 物流 / 交易 / 验证码…」等功能词时豁免）
11. 评分：垃圾词（+4/个，最多 3 个）+ 弱词（+2/个，最多 2 个）+ 折扣（+4）+ 金额（+2）+ 诱导点击（+2）+ 退订字样（+4）+ 连续感叹号（+1）+ 表情（+1）；分数 ≥ 阈值 → 拦截，否则放行

阈值：严格 = 2，标准 = 4，宽松 = 6。按 App 覆盖阈值优先于全局；`off` 在分类前直接放行。

评分相关细节（v1.5 沿用）：
- 折扣写法：满 x 减 y、立减 x、直降 x、x 折、省 x、￥x、¥x、券后 x、买 x 送 x（含中文数字）、充 x 送 y、0 元（数字边界）、半价。
- 绝对保护词：验证码、校验码、动态码、预警、台风、暴雨、寒潮、高温、大风、雷电、冰雹、橙色、红色预警、到账、入账、还款、扣款、扣费、转账、收款、余额、电费、水费、燃气、社保、医保、公积金、逾期、停水、停电、通话、来电、未接、成绩、准考证、面试、录用、资格审查、考试、体检、论文、答辩、家人、值机、登机、检票、航班、列车、停运等。

## 一、安装与开启（一次就好）

1. 装 `dist/净屏-v1.8.apk`，或从 GitHub Releases 的 `v1.8` 下载 `jingping-v1.8.apk`；两者同为 66,131 字节、同一证书（SHA-256 `ba2df1b0…9ce8`），手机里已有 v1.1–v1.7：直接覆盖安装。若之前装的是 v1.0：签名不同，需先卸载再装。
2. 打开「净屏」→ 首次进入会出现 4 步上手指引：授权 → 防杀 → 自检 → 试测；也可以在标题下「上手指引」按钮或风险卡片里重新打开。
3. 授权：点「去开启」→ 在系统列表里找到「净屏」→ 打开开关 → 弹窗点「允许」→ 返回。
4. 回到「净屏」，顶部变成绿色「通知使用权：已开启」，拦截开关保持「已开启」即可。

> ColorOS 的「通知使用权」入口一般在：设置 → 通知与状态栏 → 通知使用权 / 特殊应用权限。

**关于 GitHub Actions 产物的签名**：仓库内置 `signing/debug.keystore.b64`（本地调试密钥的 base64），`build.sh` 在找不到 `debug.keystore` 且未提供 Secret 时会自动还原它，因此 CI 构建与 Release 里的 `jingping-v1.8.apk` 与本地发布证书一致，可直接覆盖 v1.1–v1.7。若以后想更换密钥：把新 `debug.keystore` 做 `base64 -w0` 存到仓库「Settings → Secrets and variables → Actions」的 Secret `KEYSTORE_B64`，它的优先级高于仓库内置密钥。注意：该密钥是自签名调试用途、口令写在 `build.sh`，只适合个人侧载分发，不用于应用商店等对密钥保密有要求的场景。

## 二、界面

单页，从上到下：标题行（右侧「外观：跟随系统 ▸」）→ 状态卡片（通知使用权、说明、「去开启」、「观察模式」开关、「自检 & 系统设置」「上手指引」）→ 拦截开关 → 统计（今日拦截 / 观察 / 累计 / 已放行）→ 可撤回条（有可撤回操作时出现）→ 8 张卡片：今日拦截（默认展开）、识别灵敏度、规则测试台、最近拦截记录、最近放行的通知、拦截规则、导入其他规则、风险提示与使用边界。

- 卡片默认收起成一行标题 + 右侧摘要 +「展开 ▸ / 收起 ▾」，点标题或箭头切换；折叠状态存 `ui_fold_<id>`。
- 识别灵敏度卡片：三档按钮 + 按 App 覆盖 + 免打扰时段 + 重复推送节流开关。
- 规则测试台：标题 / 正文 / 渠道名 / 渠道ID / 包名 / 系统类别 + 选择已安装 App + 测试结果 + 一键写入规则按钮。
- 拦截记录 / 放行记录：筛选框 + 列表 + 显示更多。
- 规则编辑：7 个文本框 + 黑/白名单应用勾选器 + 去重并计数 / 查找规则词 / 管理渠道名单 + 保存 / 恢复默认 / 清空记录（可撤回）。
- 导入其他规则：粘贴 / 从文件读入 / 预览后合并 / 导出 JSON。

## 三、权限与隐私

- 只用 `NotificationListenerService`（通知使用权），这是 Android 给第三方应用「读取并撤掉通知」的官方接口。
- Manifest **没有申请任何权限**（含联网、存储）；从文件读规则用的是系统 `ACTION_OPEN_DOCUMENT` 文件选择器（SAF），不需要存储权限；App 内没有网络代码，所有数据只存在本机 SharedPreferences（`spamguard`）。
- 会读取通知的标题、正文、多行文本、渠道 ID、渠道名称、系统类别，以及本机可启动应用列表（仅在你点「勾选应用」「测试台选择 App」或「按 App 覆盖」时用 PackageManager 查询，不上传）。
- 不读取通知以外的任何内容。

## 四、ColorOS 使用提示（让监听别被系统杀掉）

- 状态卡片点「自检 & 系统设置」：看「监听服务：已连接 / 未连接」与「最近监听到通知」时间；点「应用详情」跳到本应用系统页，进 耗电管理 → 允许后台活动 / 允许自启动；点「电池优化」可打开系统电池优化列表。
- 设置 → 应用 → 应用管理 → 净屏 → 耗电管理 → 允许后台活动 / 允许自启动（ColorOS 12+ 的官方路径）。
- 最近任务里给「净屏」加把锁，避免一键清理把它清掉；省电模式、应用速冻可能让监听暂停。
- 如果手动「强行停止」过它，通知使用权不会丢，但需要重新打开一次 App 让系统重新绑定服务。
- 安装完如果「通知使用权」列表里暂时没有「净屏」：把设置界面划掉重进一次，或重启手机。

## 五、双保险：各家 App 自己的开关（建议配合使用）

本 App 是「事后判断 + 撤掉」；能先在源头关掉的营销类，建议一并关掉，两层叠加最省心。

| 对象 | 路径 | 说明 |
| --- | --- | --- |
| 淘宝 App | 我的淘宝 → 设置 → 消息通知 | 可分别开关：交易物流通知、活动优惠、服务通知、淘宝乐园消息（淘金币/芭芭农场）、互动通知（评论/点赞/关注）、淘宝团队通知；保留交易物流与服务通知，关掉活动优惠、淘宝乐园、互动通知 |
| 天猫 App | 我 → 设置 → 消息提醒通知 | 同上，另有营销短信开关 |
| 京东 App | 消息中心 → 消息设置；或 账户设置 → 设置 → 推送消息设置 → 通知 | 关「商品和促销信息」推送 |
| 京东金融 | 我的 → 设置 → 消息设置 | 取消营销站内信、营销PUSH通知 |
| ColorOS 系统 | 设置 → 通知与状态栏 → 应用通知管理 → 选 App → 通知类别 | 系统层的「通知类别」就是渠道，可逐个关；左滑一条通知 → 设置（齿轮）→ 关闭此类通知 能直接定位到对应渠道 |

## 六、从源码重新构建 / 运行检查 / CI

```
bash check.sh                                        # 5 步检查：单测 82 + 合并 11 + 审查基准 + 沙盘 39 + v1.8 单测 38（只需 JDK 17）
JAVA_HOME=/home/user/jdk17 bash build.sh             # 构建 dist/净屏-v1.8.apk（需要 Android SDK）
KEYSTORE_B64="$(base64 -w0 debug.keystore)"          # 可选：覆盖仓库内置密钥（默认已用 signing/debug.keystore.b64）
```

- 依赖：`platforms/android-35/android.jar`、`build-tools/35.0.0`（aapt2 / d8 / zipalign / apksigner）和 JDK 17。`build.sh` 会按 `ANDROID_SDK` → `ANDROID_HOME` → `ANDROID_SDK_ROOT` → `/home/user/android-sdk` 顺序找 SDK，按 `JAVA_HOME` → `/home/user/jdk17` 找 JDK。
- 构建流程：aapt2 compile res → aapt2 link（带 res.zip）→ javac（Java 8 字节码）→ d8 → zip 进 classes.dex → zipalign → apksigner。
- 仓库只存放源码、脚本与调试签名密钥的 base64（`signing/debug.keystore.b64`），不含二进制 `dist/*.apk`；APK 用 `build.sh` 生成，本地 `debug.keystore` 不存在时依次尝试 Secret `KEYSTORE_B64` → 内置 `signing/debug.keystore.b64` → 临时生成。CI 的 `.github/workflows/android.yml` 在 push / PR 时跑 `check.sh` + `build.sh` 并上传 artifact；main 分支推送时读取 `AndroidManifest.xml` 的 `versionName`，若对应 Release 还没有 `jingping-v版本号.apk` 就创建（或重建）标签与 Release（run #7 成功，Release `v1.8` 已发布）。

源码结构：

```
.github/workflows/android.yml   CI：检查 + 构建 + 上传 APK；main 上按版本号自动发/重建 Release
AndroidManifest.xml
check.sh                  一键检查：5 步（单测 → 合并单测 → 审查基准 → 沙盘 → v1.8 新功能单测）
build.sh                  构建 APK（含 res 编译、可选 KEYSTORE_B64）
signing/
  debug.keystore.b64      调试签名密钥 base64（与本地 v1.1–v1.8 同证书，供 CI 还原）
res/
  drawable/ic_launcher_foreground.xml   自绘图标前景（盾牌 + 斜杠）
  mipmap-anydpi-v26/ic_launcher.xml     自适应图标
  values/colors.xml                     图标底色
src/com/jingping/spamguard/
  Classifier.java         纯 Java 规则+评分分类器；v1.8 加 appThreshold / inQuietWindow
  Defaults.java           默认名单
  Throttle.java           纯 Java 重复推送节流（v1.8）
  SpamFilterService.java  NotificationListenerService：分类 → 拦截 / 观察 / 节流 / 记账；连接状态与最近活动时间
  MainActivity.java       单页 UI（纯代码搭建，v1.8：折叠摘要、主题、观察、覆盖、免打扰、节流、测试台升级、筛选/更多、勾选器、规则工具箱、导入预览+文件、清空撤回、自检、引导、图标）
  RuleMerge.java          规则导入合并 + dedupe / lineCount（纯 Java）
tools/
  TestClassifier.java     单测 82 条
  TestRuleMerge.java      规则导入合并单测 11 条
  TestFeatures.java       v1.8 新功能单测 38 条（免打扰 / 按 App 覆盖 / 节流 / 规则整理）
  AuditRun.java           审查基准：正常 63 条（误封统计）+ 垃圾 51 条（漏拦统计）
  SimRun.java             沙盘回放：39 条通知流
debug.keystore            本地签名密钥（v1.1 起长期保留，用于覆盖升级；不入仓）
dist/净屏-v1.8.apk        本地构建产物（不入仓）
```

## 七、已验证 / 未验证

| 项目 | 状态 |
| --- | --- |
| 原单测 TestClassifier 82 条 | JDK 17 单测 **82/82** 通过 |
| 规则合并 TestRuleMerge 11 条 | **11/11** 通过 |
| v1.8 新功能 TestFeatures 38 条（免打扰时段 13、按 App 覆盖 11、节流 9、规则整理 5） | **38/38** 通过 |
| 审查基准 AuditRun（正常 63 / 垃圾 51） | 正常：放行 **62**、灰区 1（网易云每日推荐）；垃圾：拦截 **51/51**、漏拦 0 |
| 沙盘回放 SimRun 39 条 | **39/39** |
| `check.sh`（5 步） | 全部通过 |
| `build.sh` 构建 v1.8 | 通过；`apksigner verify` 通过（v2/v3 签名）；`zipalign -c` 通过 |
| APK 元数据 | `aapt2 dump badging`：`versionCode=9` / `versionName=1.8`；`uses-permission` 0 个；图标 `res/mipmap-anydpi-v26/ic_launcher.xml`；APK 66,131 字节（SHA-256 `cc925944…9009`） |
| 与 v1.1–v1.7 同签名可覆盖安装 | 证书 SHA-256 `ba2df1b0107015f24f716ce8c9e700efeca3871d9e2470d41e93122cbca69ce8` 一致 |
| `classes.dex` 关键功能字符串 | 含 观察模式 / 免打扰时段 / 重复推送节流 / 按 App 覆盖灵敏度 / 导入预览 / 上手指引 / 自检 & 系统设置 / 显示更多 / ui_fold_ 等 |
| GitHub Actions workflow | 已运行通过：Android CI run #7（`a0edf2b`）`conclusion=success`，含 5 步检查、构建 APK、上传 artifact 与发布/重建 Release；run #1 失败为早期缺 `res` 目录所致，已修复 |
| GitHub Release `v1.8` | 已发布 `净屏 v1.8`，标签指向 `a0edf2b`；附 `jingping-v1.8.apk`（66,131 字节，SHA-256 `d48415ad…6d99`，下载实测 HTTP 200）；`apksigner` 验签证书 SHA-256 `ba2df1b0…9ce8`（与本地 v1.1–v1.7 相同，可覆盖安装）；`aapt2` 验包名 `com.jingping.spamguard`、`versionCode=9` / `versionName=1.8` |
| 从 GitHub 克隆源码重新验证 | `git clone` 后 `check.sh` 5 步全部通过；无本地密钥时 `build.sh` 由内置 `signing/debug.keystore.b64` 还原密钥，构建出 66,131 字节 APK，证书 SHA-256 `ba2df1b0…9ce8`（与本地同签名） |
| 图标 / 浅色主题 / 边到边 insets 在真机上的渲染 | **未验证** |
| 应用勾选器、按 App 覆盖弹窗、免打扰弹窗、测试台写入、导入文件、导入预览、引导流程、自检 Intent 在真机上的点击与表现 | **未验证** |
| 观察模式 / 免打扰 / 节流 / 按 App 覆盖在真机真实通知上的行为 | **未验证**（逻辑层 `TestFeatures` 通过，服务层是 Android 类无法在 JVM 跑） |
| 在 ColorOS 17 真机上的安装、通知使用权授权、真实拦截、Android 15+ 验证码脱敏、后台保活 | **未验证**（Windows 笔记本 `adb devices` 为空、云主机无 KVM，跑不了安卓模拟器） |

## 八、已知边界

- 这是**规则 + 评分引擎**，不是机器学习：文案变了要补词，或者直接点「这是垃圾 · 拦截此渠道」。
- 审查基准与沙盘都是电脑 JVM 上的模拟语料，验证的是分类与学习逻辑；不能替代真机上各家 App 真实推送文案、ColorOS 后台限制的验证。
- 「网易云每日推荐」这类推荐流推送会被渠道名「推荐」/文案「为你推荐」拦掉，属于规则取舍（灰区）；想保留就把该 App 加入白名单。
- 绝对保护词是硬放行：营销文案恰好含「验证码」「成绩」「家人」等绝对保护词会被放行；这是为保住重要通知做的取舍。
- 软保护词遇到强促销信号会让位；渠道黑名单只对「绝对保护词 / 验证码」让位，对软保护词不让位。
- 有些 App 把所有推送塞进同一个渠道（如 `default`，名称「默认通知」），这时同一 App 内只能靠保护词 + 评分区分；隐晦营销得分不足会漏拦，点一下「这是垃圾 · 拦截此渠道」即可学习整个渠道。
- **观察模式 / 免打扰时段不撤通知**：它们只写观察日志（`obs=1`），不计入拦截数与今日拦截；「观察 N 条」只统计日志（上限 150 条）里当天的观察条目。免打扰时段只影响「本该拦截」的通知，不影响正常放行；`start == end` 视为未设置。
- **重复推送节流**只对分类原因 `无特征 / 评分不足` 的普通通知生效（同 App 同渠道、无渠道信息按 `包名|*` 计），10 分钟 5 条为上限，第 6 条起拦；白名单、渠道白名单、保护词、验证码、系统类别等放行不进计数。聊天类 App 请放白名单或按 App 设「不拦截」，否则群消息刷屏也可能被节流。节流计时在内存中，服务被系统重启后清零。
- **按 App 覆盖 `off`**：在分类前直接放行，优先级高于白名单 / 黑名单 / 保护词等全部规则（连应用黑名单也挡不住它），只计入已放行，不写「最近放行」。想只屏蔽某个 App 请用黑名单，不要用 `off`。
- **导入**：只合并 7 类规则、不覆盖；「从文件读入」用 SAF，未真机验证各家文件管理器对 `.json` 的 MIME 识别；非本应用的 JSON 只按明确字段名（`blacklist/whitelist/keywords/safewords/channels` 等）递归识别，认不出的键忽略（不会瞎猜导入），各家 App 的私有备份格式（如 DoNotNotify 的具体导出结构）未逐一核对，**不保证完全兼容**。
- **规则工具箱**的 去重 / 移除渠道 / 勾选 App 只改编辑框，必须点「保存规则」才写入；保存后不满意可撤回。
- **清空记录**可撤回，但撤回快照只保留最近 10 步内；再次清空或继续操作会挤掉旧快照。
- **主题**：浅色主题在真机上未验证；系统「强制深色」可能影响 AlertDialog 默认样式（我们的文字 / 背景色均为显式设置，但原生按钮文字颜色跟随系统主题）。
- **自检**：`connected` 依赖 `NotificationListenerService` 回调，手动「强行停止」后的状态可能滞后；`last_event` 只在收到其他 App 通知时更新（每分钟最多一次），很久没有通知时显示的时间偏旧属正常。
- **上手指引**首次升级后会再出现一次（老用户没有 `onboard_done` 记录），可点「跳过引导」或走完 4 步。
- 通知没有渠道信息时（极少数系统通知），「这是垃圾」会弹确认框后拦截整个应用（`包名|*`）；规则测试台的默认包名 `com.test.app` 不能写入规则，需要先选真实 App 包名。
- 只拦截「通知栏推送」，不碰短信（短信拦截需要成为默认短信应用，本 App 不做）。
- 无 root 不可能在通知响铃前拦下它：声音/横幅由系统在通知发布瞬间播放，本 App 只能随后撤掉通知栏里的那一条。
- 「今日拦截」按手机本地时区日期统计（跨零点归零），卡片内最多展示最近 30 条，计数为当日全部拦截数。
- 折叠只改变显示，不影响后台监听与拦截；收起后里面的按钮需要先展开才能点到；折叠状态记在本机，卸载或清除应用数据后回到默认。
- 应用图标为纯矢量自适应图标（minSdk 26），未提供各密度 PNG；极老启动器若不适配可能显示默认图标（未真机验证）。

## 九、真机验收清单（联调时按顺序打勾）

1. 覆盖安装 v1.8（不卸载旧版），桌面图标变成青绿色盾牌；打开 App 不崩、标题显示「v1.8」、外观按钮显示「外观：跟随系统 ▸」。
2. 首次进入弹出「上手指引 1/4」，走完 4 步（或点跳过）；返回后顶部状态为「通知使用权：已开启」；点「自检 & 系统设置」应显示「监听服务：已连接」。
3. 切「外观」到浅色 → App 重建且整体变浅色；再切回跟随系统；打开任意弹窗确认按钮文字可读。
4. 展开「识别灵敏度」：设「免打扰时段」为当前时间前后几分钟（如当前 14:05 就设 14:00–14:10），找一条会被拦的营销推送，确认通知**没被撤掉**且「今日拦截」出现【观察】条目；结束时段后恢复拦截。
5. 打开「观察模式」，再收一条垃圾推送：应留在通知栏、日志带【观察】、今日拦截不增加；关闭观察模式后恢复撤掉。
6. 同一 App 同一渠道连续发 6 条普通通知（可在开发者选项或让朋友连发）：第 6 条应被「重复推送节流」拦掉（记入拦截记录），前 5 条正常；关闭节流开关后不再拦。
7. 展开「规则编辑」：点「从已安装应用勾选白名单」，应列出已安装 App 并可勾选写回；点「去重并计数」「查找规则词」「管理渠道黑名单 / 白名单」各试一次；保存后点撤回条恢复。
8. 「规则测试台」选一个真实 App，填一条会被拦的标题 → 测试显示拦截 → 点「误拦：放行此渠道」→ 确认写入后测试结果变放行 → 撤回。
9. 「导入其他规则」：粘贴一条 `垃圾词=测试暴击` 点导入，应先弹预览，确认后撤回条出现「导入规则」；点「从文件选择规则」选一个 txt，确认能读入输入框。
10. 展开拦截记录：输入关键词筛选、点「显示更多」；点清空记录 → 撤回条出现「清空记录」→ 撤回恢复日志。
11. 若某步异常：把 `adb logcat -d | grep -i jingping` 或录屏发我，我会按现象修。

## 参考资料

- Android Developers. “Create and manage notification channels.” https://developer.android.google.cn/develop/ui/views/notifications/channels?hl=zh-cn
- Android Developers. “Behavior changes: all apps (Android 15).” https://developer.android.google.cn/about/versions/15/behavior-changes-all?hl=uk
- Android Developers. “NotificationListenerService.” https://developer.android.google.cn/reference/android/service/notification/NotificationListenerService
- Android Developers. “Open files using the Storage Access Framework.” https://developer.android.google.cn/guide/topics/providers/document-provider
- Anuj. *anujja/DoNotNotify*. GitHub, https://github.com/anujja/DoNotNotify
- *HelpFreedom/Trinotify*. GitHub, https://github.com/HelpFreedom/Trinotify
- “Walls Have Ears: Demystifying Notification Listener Usage in Android Apps.” ACM, 2025, https://dl.acm.org/doi/10.1145/3728898
- OPPO 官方支持. “应用通知消息如何关闭.” https://support.oppo.com/cn/self-service/#/articleDetail/?aid=2088176
- 杰昇通信. “淘宝 App 怎么关闭手机通知？” https://www.jyes.com.tw/news.php?act=view&id=6625
- 京东. “用户隐私政策.” https://plogin.m.jd.com/joinlogin/static/agreement.html?agreement=private_policy
