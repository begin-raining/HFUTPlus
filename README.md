# HFUT+ 助手 / HFUTPlus

把合肥工业大学的 HFUT+ 小程序体验，做成一个**可维护、可扩展、离线优先**的 Android 客户端。

> 这是个人学习项目，不是学校官方客户端。项目不使用、不内置、不重新分发原小程序的代码或资源；学校接口只使用使用者本人的登录会话。UI 方向参考用户提供的截图；内置课表来自本人教务系统账号。

## 真机预览

| 课表 | 日程 |
|---|---|
| ![课表](docs/images/app-light.png) | ![日程](docs/images/app-agenda.png) |

| 待做 | 第 1 周 |
|---|---|
| ![待做](docs/images/app-todo.png) | ![第 1 周](docs/images/app-week1.png) |

## 日程月历

“日程 → 日历 → 月历”可以按整月查看课程、待办和倒数日，点日期查看当天事项与还剩天数。

![日程月历](docs/images/agenda-month.png)

## 六套主题色

| 浅色 | 深色 |
|---|---|
| ![六套主题色浅色预览](docs/images/theme-light.png) | ![六套主题色深色预览](docs/images/theme-dark.png) |

在“我的 → 外观 → 主题色”切换：晴空、翡翠湖、深海、鸢尾、海棠、落日。更多配色规则见 [docs/14-theme-countdown-exams.md](docs/14-theme-countdown-exams.md)。

## 现在有什么

- Kotlin + Jetpack Compose + Material 3，Android 8.0+（minSdk 26）。
- 主入口：**首页 / 课表 / 日程 / 跑步 / 管家 / 我的**（底部导航）；启动默认进入首页。
- 底部 Tab 横向切换（v0.21.0）：在首页/跑步/管家/我的内容区、课表和日程顶部标题区、底部导航栏左右滑动切换相邻 Tab，切换时页面横向平移 + 淡入淡出；课表网格内仍切周、日程日历内容区仍切日/月，避免误触。
- 首页（v0.24.0，HFUTBox 风格）：顶部实时课程胶囊、天气、当前周、校园卡余额（可隐藏/刷新）与电费/水控/洗衣机余额条；“常用”bento 快捷卡片和“教务 / 校园 / 教学”分组聚合；下方今日课程、待办、倒数日。启动/回前台自动检测 GitHub 新版本；首页待办下方显示“还有 N 天截止 / 今天截止 / 逾期 N 天”。详见 [docs/30-hfutbox-style-home.md](docs/30-hfutbox-style-home.md)。
- 课表网格：周切换、当前周、7 天、12 节、课程块、课程详情底部弹层；v0.21.0 起教务考试也会按时间出现在网格中（带“考试”标签、详情、颜色），最晚考试所在周即使超出教学周也可导航到。
- 教务课表同步（v0.19.0）：课表右上角云同步图标或“我的 → 教务同步 → 课表”；用学校统一身份认证（CAS）登录后读取本人教务系统当前学期课表（学期 / 第 1 周 / 总周数 / 当前周 / 课程 / 教师 / 教室 / 节次 / 周次），先显示新增、移除、变化课程和学期差异，确认后在一个 Room 事务里替换本地课表并更新学期设置。密码不保存；登录 Cookie / 学号加密保存在 Android Keystore，后台备份已排除。详见 [docs/22-jiaowu-sync.md](docs/22-jiaowu-sync.md)。
- 教务考试同步（v0.20.0）：“倒数日”右上角云图标或“我的 → 教务同步 → 考试”；复用加密会话只读 EAMS5 的 `exam-arrange` 表格，先显示完整考试列表和新增/移除/变化，再确认导入。考试会以“考试 · 时间 · 地点”写入倒数日，标“教务”来源；手动倒数日不受影响，颜色和置顶可自定义并在后续同步中保留。考试不再用“（考试）”长后缀挤占标题。详见 [docs/23-exam-sync.md](docs/23-exam-sync.md)。
- 成绩单（v0.24.0）：从首页“成绩单”或“我的 → 教务同步 → 查看成绩单”进入；复用统一身份认证会话只读 EAMS5 学期与成绩表，按学分统计加权均分/平均绩点/总学分，支持搜索、未出分筛选、排序和课程详情。成绩只在页面内存中显示，不保存、不写日志、不做 GPA 模拟；会话过期会提示重新登录。详见 [docs/28-grades.md](docs/28-grades.md)。
- 日程：日历 / 待办 / 收集箱三段；日历含周日期条、当天课程与考试时间线（按开始时间混排）、当天待办、逾期待办，支持“月历”视图，按日期查看课程与考试、任务、倒数日并显示还剩几天。首页待办快捷服务会直接打开待办分区。
- 日期输入：`TimeUtils.parseIsoOrNull` 兼容中文输入法产生的全角日期（如 `2027－01－05`）和横线两侧空格；待办截止日期与学期开始日期共用该解析入口。
- 待办：增删改查、优先级、截止日期、完成状态、筛选；点条目进入编辑，可在编辑里切换“待办 / 收集箱”。
- 收集箱：独立的随手记列表，输入后点 + 即保存；不安排时间，不进入日历/首页待办/AI 上下文；需要时可转为待办。旧版本的所有待办（包括没有日期的）升级后仍在待办。
- 新手引导（v0.17.0）：首次启动介绍非官方、本地优先和权限边界；随后 4 步账号设置指南（学期 / 校园卡 / 通知 / 可选 AI Key），每步可跳过、可回退，状态实时；设置页“设置状态”集中显示学期、慧新易校、云运动账号数、AI Key、通知权限和学习通通知读取。
- 设置：学期名称/第 1 周日期/总周数、外观（浅色/深色/跟随系统 + 晴空/翡翠湖/深海/鸢尾/海棠/落日六套主题色）、校园卡余额自动读取与阈值、清空本地数据。
- 慧新易校：学号/密码登录后自动读取余额；6 小时后台刷新 + 打开应用刷新；账号密码用 Android Keystore 加密。
- 低余额通知：校园卡/电费/水控低于阈值时发系统通知，每天最多一次，可在设置页开关并引导通知权限。
- 账单：分页拉取最近 200 笔消费，缓存到 Room，离线可查；支持单笔详情和分类统计。
- 生活缴费：电费 408、浴室热水 448、洗衣机 416；支持校园卡余额直接支付+官方 H5 兜底；阈值可调。
- 校园卡充值：跳转支付宝“校园派/校园一卡通”，选择合肥工业大学翡翠湖校区。
- 校园卡付款码（v0.15.0）：在线获取本人动态码，二维码 + 20 位数字码，每 60 秒轮换；不缓存离线码，不提供复制/分享，页面开启截屏保护；入口在首页快捷服务和“我的 → 校园卡”。
- 天气：课表页天气条，降雨概率高时通知带伞。
- AI 管家：第 5 个 Tab；DeepSeek 主用 + MiMo 备用；Key 存 Keystore；上下文预览；没 Key 也能本地回答。v0.22.0 起可从系统照片选择器附一张截图/照片，通过 OpenAI 兼容多模态请求识别其中的文字；图片只在点发送后上传，要求所选模型支持 `image_url` 输入。
- 云运动（v0.18.1）：第 4 个 Tab；修正合工大官方学校列表地址（`:8088/m-api`）并自动迁移旧默认地址；学号密码登录、Token 导入、全部验证、一键重登；顶部展示本学期“运动次数 / 任务次数 / 有效次数”、进度和累计里程；连通检测按 DNS / TCP / HTTP 网关 / 接口逐条展示，不再默认提示“需要校园网”；保留历史抓取路线、现有路线库、快速/路线模式和已有每周定时（未新增多路线或自动执行逻辑）。v0.18.1 已在 V2154A 上用真实账号验证登录、统计、连通检测和一键重登；多路线/自动执行边界见 [docs/29-yun-run-multi-route-boundary.md](docs/29-yun-run-multi-route-boundary.md)。
- AI 本地命令与操作（v0.22.0）：不配置模型也能说“我要跑步”“打开课表”“打开成绩单”“加个待办：明天交作业（日期明确）”“加个收集箱：买水”，本地识别后切页或弹出确认；配置模型后可识图、提议添加待办/收集箱、改截止、完成待办、添加倒数日，并可提议打开白名单页面。写操作和模型页面动作必须先确认；付款码、充值/缴费、登录/密码、自动跑步/代跑、自动签到、删除数据、安装更新不代操作。详见 [docs/25-ai-assistant-usage.md](docs/25-ai-assistant-usage.md)。
- 教学平台（v0.23.0）：“我的 → 教学平台”。学习通在内置 WebView 由本人登录后，只读读取作业清单、通知和教师课件（支持文件夹），Cookie 用 Keystore 加密保存；页面有作业/通知/课件/雨课堂四个页签。**真实学习通数据尚待在本人账号登录后补验**，本轮只验证了登录页和未登录提示；协议、解析和限制见 [docs/26-learning-platform.md](docs/26-learning-platform.md)。
- 雨课堂安全助手（v0.23.0）：只读取本机课表，在页面高亮今天正在上课/即将上课的课程，允许手动勾选“我已签到（仅本机记录）”并打开官方雨课堂网页；**不登录雨课堂、不调用签到接口、不自动签到**。参考实现原理和边界见 [docs/27-yuketang-checkin-principle.md](docs/27-yuketang-checkin-principle.md)。
- 学习通通知：授权通知使用权后，把系统推送转成待办（不登录、不读收件箱接口）。
- 桌面小组件：今日课程、待办数量、逾期/余额提醒；背景与强调色跟随主题色和深浅模式。
- 应用内更新：设置 → 版本与更新；读取公开 GitHub Release，校验 SHA-256、包名、versionCode 和签名后拉起系统安装器，覆盖安装保留本地数据。首次安装需要在系统里授权“安装未知应用”。v0.15.0 起应用启动/回前台时自动检测（每 12 小时最多一次），发现新版本会在“我的”Tab 显示小圆点。
- 预留接口：`CampusCardGateway`、`LedgerGateway`、`AssistantGateway`、`DshBridgeGateway`。
- 内置 **2026-2027 学年第一学期真实课表**：16 门课、30 个时间段，来自本人教务系统；首启由 `assets/timetable_2026_1.json` 解析导入。
- 真实课表已核对：第 13 周与教务系统一致，作息时间（1-2 节 08:00-09:40 等）一致。

## 版本与回退

- 当前源码版本：`v0.24.0`
- **历史安装包**：每个版本都有对应的 Git tag 与 GitHub Release，附件包含 `app-debug.apk`、`SHA256.txt`、`RELEASE.md`（后几版还有 `ROLLBACK.md`），在 [Releases](https://github.com/begin-raining/HFUTPlus/releases) 下载
- 本机副本仍保留在 `releases/vX.Y.Z/`（APK 不进 Git，避免仓库体积膨胀）
- 回退源码：`git checkout v0.9.0`
- 回退 App：从对应 Release 下载 `app-debug.apk` 后 `adb install -r app-debug.apk`
- v0.16.0 起数据库为 Room v3（`todos.bucket`）；从 v0.16.0 直接回退到 v0.15.0 或更早版本，旧版无法打开新数据库，需先备份/导出或接受清空本地数据。
- v0.18.0 修正合工大云运动地址并自动迁移旧默认地址；回退到 v0.17.0 不丢数据，但旧版仍会使用已过期的 `:8080` 地址，云运动会连不上。
- v0.18.0 的真机登录存在 gzip 响应和中文输入法密码框两个问题，已在 v0.18.1 修复；回退到 v0.18.0 会重新遇到这两个问题，建议使用 v0.18.1。
- v0.19.0 新增教务同步；Room 仍为 v3，无数据库迁移。回退到 v0.18.1 会保留已有课表但不再有同步入口，`portal_secure.xml` 中的加密会话也不会被旧版使用。
- v0.20.0 新增考试安排同步；Room 仍为 v3，无数据库迁移。回退到 v0.19.0 会保留倒数日，但教务考试会以普通倒数日显示，旧版没有考试入口；若在旧版编辑/新增倒数日，来源字段会被旧版丢弃，再升级同步时可能重复添加考试，需要手动清理旧普通条目。
- v0.21.0 新增 Tab 横滑、考试入课表、日程课程与考试合并、首页待办剩余天数；Room 仍为 v3，无数据库迁移。回退到 v0.20.0 会失去这些展示与手势，倒数日、课程、待办保留；考试仍可在倒数日里看到。
- v0.22.0 新增 AI 图片识别、白名单页面动作、本地切页/添加待办口令和更多确认动作；Room 仍为 v3，无数据库迁移，不新增权限。回退到 v0.21.0 会失去图片识别和这些 AI 动作，原有课表、待办、倒数日保留。
- v0.23.0 新增教学平台（学习通只读）与雨课堂手动助手；新增 `study_secure.xml`（加密 Cookie）和 `study_yuketang_manual.xml`（手动勾选），Room 仍为 v3，无数据库迁移。回退到 v0.22.0 会失去教学平台入口和雨课堂助手，其他数据保留；学习通真实数据读取尚未在本人账号下真机验证。
- v0.24.0 新增 HFUTBox 风格首页、常用/教务/校园/教学服务分组和只读成绩单；Room 仍为 v3，无数据库迁移，仅新增 DataStore 的首页余额隐藏偏好。回退到 v0.23.0 会失去首页分组、成绩单和 AI 的“成绩”页面口令；课表、待办、倒数日、校园卡等数据保留。验证时因教务会话过期而清除的统一身份认证 Cookie 不会在回退时恢复，需要重新登录。
- 详细规范：[docs/09-versioning.md](docs/09-versioning.md)

## 快速开始

### Android Studio（推荐给日常开发）

1. 用 Android Studio 打开本目录。
2. 让 IDE 使用 **JDK 21**。
3. 等待 Gradle Sync，运行 `app`。
4. 如果 `local.properties` 的 `sdk.dir` 不是你机器上的路径，改成自己的 Android SDK 路径。

### 命令行（本仓库已验证的本地工具链）

```powershell
$env:JAVA_HOME = 'E:\DSH_WorkSpace\_toolchain\jdk\jdk-21.0.13.1+2'
$env:ANDROID_HOME = 'E:\DSH_WorkSpace\_toolchain\android-sdk'
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
$env:GRADLE_USER_HOME = 'E:\DSH_WorkSpace\_toolchain\gradle-home'
$env:TEMP = 'E:\DSH_WorkSpace\_toolchain\tmp'
$env:TMP = $env:TEMP

cd E:\DSH_WorkSpace\HFUTPlus
.\gradlew.bat :app:assembleDebug "-Duser.home=E:\DSH_WorkSpace\_toolchain\userhome"
```

产物：`app/build/outputs/apk/debug/app-debug.apk`。

> 当前机器的 `C:\Users\huang\.android` 无法写 debug keystore，因此命令显式把 `user.home` 指到 `_toolchain\userhome`。正常电脑不需要这个参数；也可以直接运行 `tools\build-debug.ps1`。

> 第一次构建会下载 Gradle 与依赖，需要网络。Gradle Wrapper 的 distributionUrl 指向腾讯镜像，避免 `services.gradle.org` 在当前网络下超时。

## 目录

```text
app/src/main/java/com/hfutplus/companion/
  core/model/          领域模型、周次表达式、作息时间、扩展端口
  core/design/         Compose 主题、课程配色、通用组件
  core/util/           日期/周次工具
  data/local/          Room 实体、DAO、数据库、首启导入
  data/import/         JSON 课表解析器（后续 HTML/HAR 导入复用）
  data/repository/     仓库与未配置网关的空实现
  data/settings/       DataStore 设置、引导状态
  data/portal/         教务 CAS/EAMS 会话、课表与考试解析（仅本人只读）
  data/study/          学习通加密会话、只读协议解析与雨课堂手动勾选
  data/yun/            云运动账号、Token、日志与路线存储
  data/update/         GitHub Releases 检查、校验与系统安装
  feature/home/        首页
  feature/onboarding/  首次引导与账号设置指南
  feature/timetable/   课表模式
  feature/study/       教学平台（学习通只读、雨课堂手动助手）
  feature/agenda/      日程模式
  feature/todo/        待办与收集箱（嵌在日程 Tab）
  feature/yun/         云运动助手
  feature/assistant/   AI 管家
  feature/campuscard/  动态付款码页面
  feature/settings/    我的/设置
  widget/              Glance 桌面小组件 + WorkManager
docs/                  架构、数据源、逆向采集、路线图、学习路径
tools/                 构建、安装、ADB 采集脚本
```

## 真机验收

1. 手机打开 USB 调试，连接电脑并允许 RSA。
2. 运行 `tools\check-env.ps1` 确认设备在线。
3. 运行 `tools\install-debug.ps1` 安装并启动，自动截图到 `captures/`。
4. 首次启动先看到 4 页引导（可跳过）；点“开始设置”进入学期 / 校园卡 / 通知 / AI Key 四步设置指南，再进入首页。课表当前周由学期开始日期计算（默认学期从 2026-09-07 开始）。
5. 切到“课表”“日程”“我的”；“我的”顶部“设置状态”可看到学期、校园卡、云运动、AI Key、通知权限、学习通通知读取的状态，并可重看设置指南/新手引导；从首页“待办”快捷服务会直接进入日程的待办分区，日程页可切换日历 / 待办 / 收集箱。
6. 长按桌面空白 → 小组件 → 找到“HFUT+ 助手”的“今日课表”。

## 文档

- [项目目标与边界](docs/01-project-charter.md)
- [要提供的信息与数据获取方式](docs/02-data-sources.md)
- [架构与扩展点](docs/03-architecture.md)
- [分阶段路线图](docs/04-roadmap.md)
- [学习路径](docs/05-learning-path.md)
- [API 调研记录](docs/06-api-notes.md)
- [慧新易校自动读取](docs/08-campus-card.md)
- [版本与回退规范](docs/09-versioning.md)
- [账单、生活缴费、充值与天气](docs/10-life-weather.md)
- [AI 管家设计与隐私](docs/11-assistant.md)
- [参考 HFUTBox 后的能力升级](docs/13-hfutbox-capabilities.md)
- [主题配色、倒数日与考试信息来源](docs/14-theme-countdown-exams.md)
- [应用内更新与数据保留](docs/15-in-app-updates.md)
- [日程月历视图](docs/16-month-calendar.md)
- [首页、底部导航与过渡动画](docs/17-home-and-navigation.md)
- [校园卡付款码（在线动态码）](docs/18-campus-payment-code.md)
- [2026-12-31 需求盘点与待办进度](docs/19-pending-backlog.md)
- [日程、待办、收集箱整合（Room v3）](docs/20-agenda-todo-inbox.md)
- [新手引导与账号设置指南](docs/21-onboarding-and-setup.md)
- [教务系统课表同步（v0.19.0）](docs/22-jiaowu-sync.md)
- [教务考试安排同步与倒数日（v0.20.0）](docs/23-exam-sync.md)
- [横向 Tab、考试入课表与日程课程（v0.21.0）](docs/24-tab-swipe-exam-timetable.md)
- [AI 管家使用与安全能力（v0.22.0）](docs/25-ai-assistant-usage.md)
- [教学平台：学习通只读读取（v0.23.0）](docs/26-learning-platform.md)
- [雨课堂签到原理与安全替代（v0.23.0）](docs/27-yuketang-checkin-principle.md)
- [教务成绩单（v0.24.0）](docs/28-grades.md)
- [云运动多路线与自动执行边界（v0.24.0）](docs/29-yun-run-multi-route-boundary.md)
- [HFUTBox 风格首页与教务/校园/教学聚合（v0.24.0）](docs/30-hfutbox-style-home.md)
- [第三方参考与许可说明](THIRD_PARTY_NOTICES.md)
- [云运动模块与每周定时](docs/12-yun-run.md)

## 重要假设（需要你确认）

1. 第 13 周对应 **2026-11-30 ~ 2026-12-06**，第 1 周为 **2026-09-07**，与教务系统页面一致。
2. 作息时间已按教务系统课表核对：1-2 节 08:00-09:40，3-4 节 10:00-11:40，5-6 节 14:00-15:40，7-8 节 16:00-17:40。配置在 `CampusSchedule.kt`。
3. 真实课表的周次/单双周/换教室已写入 `assets/timetable_2026_1.json`；后续接 HTML/HAR 时复用 `TimetableJsonImporter`。
4. “慧新易校”的登录、余额、账单、水电和付款码已接通；只使用本人账号会话，不伪造请求。
5. AI 管家已有真实调用；记账同步、DSH 远程桥仍只有接口和占位，没有假装可用。

## 许可与安全

- 不要提交 `local.properties`、cookie、token、账号密码、HAR 原文件（含敏感头）。
- 采集网络请求前先脱敏：删除 `Cookie`、`Authorization`、学号、手机号。
- 若遇到证书固定/加固/签名校验，不绕过；改用学校官方导出、手动录入或本人可见页面解析。
- 项目仅用于个人学习与互操作，不对外分发原小程序资源。
