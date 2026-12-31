# 首页、底部导航与过渡动画（v0.15.0 起）

## 首页

从 v0.15.0 开始，应用首个 Tab 是“首页”，启动后先看到今天最重要的信息，而不是直接落在课表网格。

首页的数据全部复用已有仓库，不新增网络请求，也不新增本地表：

- 顶部渐变大卡片：问候语、日期/星期、当前教学周和学期名、天气、最近同步的校园卡余额（或未连接时的绑定入口）、当前/下一节课程入口。
- 生活缴费：电费、水控、洗衣机余额，低于阈值时用错误色提示。
- 快捷服务：课表、日程、待办、AI 管家、校园卡、账单、倒数日、付款码。
- 今日课程：最多展示 4 节，显示时间、教室和课程名；支持进入课表查看全部。
- 待办：来自 `TODO` 分区的未完成事项，按截止日期/优先级排序，最多展示 3 项；支持一键进入日程 Tab 的待办分区。收集箱草稿不会混进首页待办。
- 倒数日：有未来倒数日时展示最近一项。

数据来源：

| 区块 | 来源 |
|---|---|
| 课程 | `CourseRepository.sessions`（Room） |
| 待办 | `TodoRepository.todos`（Room） |
| 校园卡/水电 | `CampusCardRepository.state` / `utilityState` |
| 天气 | `WeatherRepository.state` |
| 倒数日 | `CountdownStore.items` |
| 学期 | `SettingsRepository.settings` |

## 底部导航

底部现在是 6 项：**首页 / 课表 / 日程 / 跑步 / 管家 / 我的**。

“待办”不再占据底部 Tab：

- 入口在“日程”Tab 的待办分区，以及首页快捷服务和首页待办卡片；
- 首页点击“待办”时写入一次性 `AgendaSectionRequestStore` 请求，日程页直接打开“待办”分区；点“日程”则回到日历分区；
- 独立“收集箱”是日程 Tab 的第三个分区（v0.16.0）；它用独立的 `TodoBucket.INBOX` 保存，不与待办混用。详见 [日程、待办、收集箱整合](20-agenda-todo-inbox.md)。

## 切换修复

之前快速反复点底部 Tab 时偶尔“点不动”，这版做了以下收敛：

1. 用 NavController 当前的实时 route 做幂等判断，而不是只用上一帧的 Compose state；点击当前页时不重复导航。
2. 所有底部 Tab 共用 `openTab()`：`popUpTo(startDestination) { saveState = true }` + `launchSingleTop` + `restoreState`，不会不断叠加同一目的地的副本。
3. 首页内的快捷入口也调用同一个 `openTab()`，不再绕过保存/恢复逻辑。
4. v0.16.0 起，“待办”和“收集箱”是日程 Tab 内部的分区，不再是单独路由或全屏子页；分区请求只在进入日程时消费一次，不参与底部 Tab 的保存/恢复状态，避免“切到待办后点 Tab 又回到待办”的死循环。

## 过渡动画

`NavHost` 统一加了一组轻量过渡：

- 进入：220ms 淡入 + 260ms 轻微上移（屏幕高度的 1/18）；
- 退出：150ms 淡出；
- 返回：淡入 + 轻微下移，再淡出。

过渡只改视觉，不阻塞点击、不依赖外部动画库。后续如果要做按 Tab 编号方向的横向切换，可在现有 `openTab()` 之上增加路由顺序判断，不影响各页面。

## 自动检查更新

- `MainActivity.onResume` 会调用 `UpdateRepository.checkForUpdatesIfDue()`；
- 最多每 12 小时检查一次，时间戳写入 `SharedPreferences("update_check")`；
- 发现新版本时，“我的”底部 Tab 的图标出现小圆点；“我的 → 版本与更新”仍可手动检查、下载、安装；
- 下载与安装仍然必须由用户确认，不静默安装；
- 此前的手动检查、SHA-256 校验、包名/versionCode/签名校验、FileProvider 与授权返回逻辑均保持不变。

## 校验

- `:app:compileDebugKotlin` 通过。
- `:app:testDebugUnitTest` 通过。
- `:app:lintDebug` 通过。
- 版本升级没有改 Room schema、DataStore 键或已有账号凭据，因此覆盖安装不会清空已有数据。
- 2026-12-31 在 vivo V2154A（Android 14）上从 v0.13.0 覆盖安装验证 v0.15.0：首页、六项底部导航、日程/首页待办入口与返回（当时为全屏子页）、连续多轮快速切换 Tab 均正常；未出现无法切换界面，也没有崩溃日志。v0.16.0 改成 Tab 内分区后的验证见 [日程、待办、收集箱整合](20-agenda-todo-inbox.md) 与 `docs/07-device-notes.md`。
- 自动更新小圆点在本机无法实测“有更新”状态，因为仓库当时最新 Release 不高于已安装的 0.15.0；自动检查时间戳写入已验证。
