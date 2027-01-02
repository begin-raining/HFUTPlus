# 真机验收记录

## 设备

- 型号：vivo V2564A
- Android：16（SDK 36）
- 分辨率：1440 × 3168
- 密度：640 dpi（约 360dp 宽）
- 连接方式：USB 调试，`adb devices` 可见
- 当前安装包：`com.hfutplus.companion` / 0.20.0（2027-01-02 从 0.14.0 覆盖升级）

- 第二台验收机：vivo V2154A，Android 14（SDK 34），1080 × 2400，480 dpi；USB 调试。v0.11.0 用这台手机完成重连后的真机验收，v0.11.1 继续在其上安装验证，之后在 v0.18.1 / v0.19.0 / v0.20.0 / v0.21.0 上继续验收；2026-12-31 曾升级到 v0.16.0（versionCode 20）。

## 已验证

- `adb install --no-streaming -r -t --user 0 app-debug.apk` 可安装。
- 冷启动成功，首屏“第 13 周”真实课表正常渲染。
- 已对照教务系统核对第 1 周/第 13 周课程、教室、周次。
- 已核对作息：1-2 节 08:00-09:40，3-4 节 10:00-11:40，5-6 节 14:00-15:40，7-8 节 16:00-17:40。
- 课表：7 天 × 12 节、课程卡片、日期、当前周、周切换。
- 日程：周日期条、当天课程空状态、当天/逾期待办。
- 待做：列表、筛选、完成状态、添加弹窗。
- 我的：外观切换（浅色/深色/跟随系统）、学期设置、校园卡占位、关于。
- 深色模式：顶部渐变已修复，网格线可见。
- 小组件 provider 已注册（`dumpsys appwidget` 可见 `TodayWidgetReceiver`）。
- 最终版已覆盖安装，真实课表数据保留。
- 慧新易校自动读取已验证：App 内输入学号/密码 → 登录 → `queryCard` → 余额 106.23 元写入设置页。
- 账号/密码/token 只存在 `campus_card_secure.xml`，AES-GCM + Android Keystore；`run-as` 检查未发现明文。
- 低余额通知已验证：临时把阈值调到高于余额，系统通知成功出现；随后恢复阈值 30 元。
- v0.3.0 接口已用本人账号实测：账单 214 笔/本月支出 132.57 元；电费剩余 59.99 度；水控余额 1.84 元；天气 API 返回 15.1°C、降雨概率 100%。
- v0.3.0 已在真机安装点验：账单页 200 笔、本月支出 132.57 元；电费 59.99 度；水控 1.84 元；充值 WebView 能打开电费/水控缴费页；课表天气条显示“毛毛雨 15°、降雨概率 100%”。
- v0.3.0 通知实测：降雨通知 id=4201、水控低余额 id=4103 均成功 post；通知通道 `weather_rain`、`utility_low_balance` 已创建。
- v0.4.0 实测：账单分类（餐饮 88.80/其他 28.00/学习 15.50）、单笔详情；电费阈值改为 12.50 后立即生效，再恢复 10.00；校园卡“去充值”能打开支付宝，Android 11+ 需在 manifest 加 `<queries>` 才能检测到支付宝。
- v0.5.0/v0.5.1 真机点验：第 5 个“管家”Tab、5 个底部导航、本地规则回答、AI 配置弹窗、Key 保存状态均正常。
- v0.5.1 云模型实测：DeepSeek 返回“今天周一有 3 门课”，上下文日期已使用 Asia/Shanghai；此前 v0.5.0 误用 UTC 回答成“周日”，已修复。
- v0.6.0 实测：主用 DeepSeek 正常；临时把主用 Base URL 改坏后自动切到小米 MiMo；模型提案“添加交概率论作业（截止 12-08，高优先级）”，确认后出现在待做列表；测试待办已删除。
- v0.6.1 实测：课表左侧显示 08:00/08:55/10:00/10:55/14:00/14:55/15:50/16:45；日程显示 08:00-09:40、10:00-11:40；课表左滑到第 15 周、日程左滑到 12/09。
- v0.7.0 实测：学习通通知监听服务已在系统“通知使用权”中启用（`enabled_notification_listeners` 可见）；设置页“通知读取已授权”并打开开关。未伪造学习通真实通知，因此转待办链路待收到真实推送后验证。
- v0.10.0 接口实测：新 `snoNew` 登录成功；`getCampusCards` 返回余额；电费 408=39.55 度、浴室 448=10.88 元、洗衣机 416=13.30 元；`blade-pay/pay` 带签名 step1/step2 成功（未提交 step3，未扣款）。
- v0.10.0/v0.11.0 构建 APK 时 ADB 设备断开；v0.11.0 在重连的 V2154A 上已安装并完成验收：新 iOS 风格配色（浅色/深色）、6 个 Tab、倒数日空状态、慧新易校 `snoNew` 登录、校园卡余额 112.14 元、电费 38.92 度、浴室 10.88 元、洗衣机 13.30 元。
- v0.11.0 生活缴费绑定页：设置手机号并刷新后，浴室/洗衣机余额正常显示；电费、浴室、洗衣机三个充值页标题/余额/空密码校验正确；未输入支付密码，未发起扣款。
- v0.11.0 倒数日：预设“四六级考试”可保存，随后已删除测试项；发现“没有过期事件时仍显示已过去分组”的小问题，v0.11.1 修复。
- v0.11.1 已安装并验收：版本 `0.11.1`/versionCode 15；主题设置、校园卡连接与数据在覆盖安装后保留；新建未来倒数日时不显示“已过去”，删除后恢复空状态；测试项已清理；已恢复浅色主题。
- v0.12.0 已安装并验收：版本 `0.12.0`/versionCode 16；六套主题色 × 浅色/深色共 12 个组合逐一切换并截图检查，主题色同步主色、顶部渐变、纸张背景、机构封面、底部导航和 AI 页面，课程卡颜色保持不变。
- v0.12.0 持久化：`海棠 + 浅色`、`鸢尾 + 深色` 在覆盖安装和重启后保留；主题色切换时桌面小组件 Worker 连续执行成功（当前未在桌面添加小组件实例，未做桌面视觉验收）。最后恢复为 `晴空 + 浅色`。
- v0.12.0 对比度：六套色板的主色/白字、浅色选中底、深色按钮文字和深色选中底逐项计算，最低约 5.2:1。
- v0.13.0 应用内更新真机验收：在带更新模块的 v0.12.0 测试包中点击“检查更新”检测到 v0.13.0；点击“下载更新”完成后显示“v0.13.0 下载完成，校验通过”；点击“安装更新”进入系统“安装未知应用”授权页，授权返回后自动拉起系统包安装器。
- v0.13.0 下载/安装：vivo 安全守护提示未备案，勾选“已了解应用的风险检测结果”后点“继续安装”；随后系统通过 FileProvider 完成覆盖安装，版本变为 `0.13.0 / versionCode 17`，未卸载旧版。
- v0.13.0 数据保留：覆盖安装后课表仍在、校园卡仍为已连接（余额随机刷新）、生活用水绑定仍在；测试前创建的倒数日“四六级考试”和测试待办“update－keep－20261228”在更新后均保留，验证后已删除；海棠主题也保留，最终恢复为晴空浅色。
- v0.13.0 更新页自检：更新完成后再次“检查更新”显示“已是最新版本 v0.13.0”。
- V2564A 跨大版本覆盖升级：原先为 v0.9.1（versionCode 12，2026-12-08 安装），2026-12-29 用 `adb install -r` 安装 v0.13.0（versionCode 17）。安装前核对旧 APK 与 v0.13.0 APK 的签名证书 SHA-256 均为 `048638f5f2c0120b312e4df611cc4ba7b1989d128232f014ccf190b424837d64`，未卸载旧版。
- V2564A 升级前备份：`shared_prefs`、`databases`、`files`、`no_backup` 共约 48 KB（tar.gz），仅用于本次桌面回滚；注意其中的 Keystore 密文离开原机已不可解密。
- V2564A 升级后数据保留：主用 DeepSeek Key 与备用 MiMo Key 仍显示“Key 已保存”，AI 管家实测发送“今天有什么课？”收到 DeepSeek 上下文回答；待办仍为 10 项未完成 / 16 项已完成。说明 v0.9.1 → v0.13.0 大版本覆盖升级保留了 Room、DataStore 与 Keystore 密文。
- V2564A 升级后：校园卡显示未连接，其 `campus_card_secure.xml` 为空的 `<map />`；云运动为 0 个账号。这两项在升级前未做状态核对，如需使用请重新登录/导入。
- V2564A 升级后自检：版本与更新页显示 `0.13.0（17）`，点击“检查更新”显示“已是最新版本 v0.13.0”。
- 跨设备说明：Android Keystore 密钥不可导出；把 API Key/校园卡密码从一台手机原样拷到另一台手机无法解密。跨设备迁移需要单独的“导出（口令加密）→ 导入”功能，当前 v0.13.0 尚未实现。
- v0.14.0 在 V2564A 上从 v0.13.0（versionCode 17）覆盖升级到 v0.14.0（versionCode 18），未卸载旧版；AI 主备 Key 仍显示“Key 已保存”，AI 管家再次实测收到 DeepSeek 回答，上下文显示待办 11 项。
- v0.14.0 月历验收：2026 年 12 月网格 6 行，周一开始；课程（蓝）/待办（绿）/倒数日（橙）圆点齐全，左右滑动与顶部 `<`/`>` 可切换月份，“今天”可回到 2026-12-29，“月历/日视图”可切换。
- v0.14.0 任务倒计时验收：选择 2027-01-13 显示“算法设计与分析期末考试”“还有 15 天”和完整备注；选择 2027-02-12 显示测试倒数日“还有 45 天”（测试倒数日验证后已删除）。月历测试数据清理后“待做”保留 11 项未完成 / 16 项已完成。
- v0.14.0 数据核对：从截图加入的“算法设计与分析期末考试”（截止 2027-01-13、高优先级、卜晨阳老师通知、19 周周三 14:00-16:00、一页开卷 A4 纸）在“待做”和月历中均可见。
- v0.14.0 雨课堂待办：按第二张截图添加“雨课堂实验报告”（截止 2027-01-04，高优先级，两个实验合并一个 Word、文件命名和提交要求）与“雨课堂大作业”（截止 2027-01-09，高优先级，单独 Word + 源码附录、文件命名、优验收要求）；月历中分别显示“还有 6 天”“还有 11 天”和备注，待做为 13 项未完成 / 16 项已完成。
- v0.14.0 发布后自检：GitHub Release `v0.14.0` 已发布，V2564A 安装正式归档 APK 后运行正常；设置 → 版本与更新 → 检查更新显示“已是最新版本 v0.14.0”。
- v0.15.0 安装（2026-12-31）：在 V2154A 上从 v0.13.0（versionCode 17）覆盖安装到 v0.15.0（versionCode 19），未卸载旧版；经 vivo 安装器提示“继续安装”后成功。安装后校园卡仍为已连接，首页显示校园卡/水电余额，日程与待办仍有原来的 5 项未完成 / 1 项已完成，说明升级未清空数据。
- v0.15.0 首页：首屏显示问候/日期/周次/天气、校园卡余额、水电余额、快捷服务；向下滚动可看到今日课程（2 节）和待办卡片，首页快捷服务可进入课表/日程/待办/AI 管家/校园卡/账单/倒数日/付款码。底部导航为 首页 / 课表 / 日程 / 跑步 / 管家 / 我的。
- v0.15.0 导航：从“日程”顶部和首页快捷服务进入“待办”，待办页为全屏子页并带返回箭头；返回后分别回到日程/首页，底部导航随之恢复。快速连续切换 6 个 Tab 共 4 轮后，再点日程与我的均能正常切换，未复现“无法切换界面”。
- v0.15.0 付款码：从首页快捷服务和“我的 → 校园卡”均能成功进入；本人慧新易校账号返回了 20 位动态码并生成二维码，页面显示余额和倒计时。等待 60 秒以上后码发生变化；付款码页面窗口属性包含 `SECURE` 标志，退出后恢复；退出后 `logcat` 中未检索到 20 位连续数字。尚未在真实校园卡终端上完成消费验证，批次用完后的自动重新获取也未等待 20 分钟实测。
- v0.15.0 自动更新检测：启动应用后 `update_check` 中出现 `last_check_epoch_millis`，说明前台自动检查已执行；当前仓库最新 Release 不高于本版，因此没有“发现新版本”小圆点可验证，下载/安装流程沿用 v0.13.0 的已验证实现。
- v0.15.0 运行期间未在 `logcat` 中发现 `com.hfutplus.companion` 的 FATAL EXCEPTION/ANR；最终把手机停在首页顶部。
- v0.15.0 发布：GitHub Release `v0.15.0` 已创建，`app-debug.apk`、`SHA256.txt`、`RELEASE.md` 已上传；`app-debug.apk` 的 SHA-256 digest 为 `sha256:48926a42381893647da34ed9fa083df70f4d622746d8d3aebc4364c09e572645`，release 的 `draft=false`、`prerelease=false`，并已成为 latest release。
- v0.16.0 升级（2026-12-31）：V2154A 从 v0.15.0（versionCode 19，Room v2）覆盖安装到 v0.16.0（versionCode 20）；经 vivo 安装器的继续安装确认后成功，未卸载旧版。
- v0.16.0 Room 迁移：`PRAGMA user_version = 3`，`todos` 有 `bucket` 列，6 条旧待办迁移后全部为 `TODO`（5 未完成 / 1 已完成），没有丢失；数据库不含未清理的测试条目。
- v0.16.0 日程分区：日历 / 待办 / 收集箱三段切换正常；待办分区显示原 5 项未完成 + 1 项已完成，旧的无日期待办仍在待办分区；日历左右滑动切换、月历切换正常；从日程切到待办/收集箱不会误改日历。
- v0.16.0 收集箱：快速输入新增测试条目成功；点条目打开编辑，把“放到”从收集箱切到待办并保存后，条目从收集箱消失并出现在待办（待办未完成数 5→6）；再删除该测试条目，数量恢复 5 / 1；测试数据已清理。
- v0.16.0 首页快捷入口：点首页“待办”直接落在日程的待办分区，点首页“日程”直接落在日历分区。
- v0.16.0 真机运行期间没有 `com.hfutplus.companion` 的 FATAL EXCEPTION/ANR；安装后测试数据已清理，原有 6 条待办保留。
- v0.16.0 回退注意：数据库已升级到 v3，直接安装 v0.15.0 会因 Room 版本回退无法打开；回退需备份/接受清空数据。
- v0.16.0 发布：GitHub Release `v0.16.0` 已创建，`app-debug.apk`、`SHA256.txt`、`RELEASE.md` 已上传；APK 的 SHA-256 digest 为 `sha256:27451522241a51c3098ddf8e38e4a46067cf8a13ae382eadea2b50252d5399d5`，`draft=false`、`prerelease=false`，为 latest release。
- 本机 Android 模拟器 `hfut_test` 本次仍无法启动（一直 offline），相关尝试产生的 `crashpad_handler`/模拟器进程已全部清理；后面只用真机验收。
- v0.17.0（2027-01-01）自动验证：`assembleDebug`、`testDebugUnitTest` 39 项、`lintDebug` 全部通过；APK `versionCode=21`、`versionName=0.17.0`，签名证书 SHA-256 与旧版一致（`048638f5f2c0120b312e4df611cc4ba7b1989d128232f014ccf190b424837d64`）。
- v0.17.0 真机验收未完成：开发期间 V2154A 未出现在 `adb devices` 中，Windows 只识别到 USB 光驱/复合设备，ADB 接口随后消失；无法覆盖安装或操作页面。首次引导、设置指南、通知权限弹窗、跨页滚动、重看引导返回等交互待手机恢复 USB 调试后补验；CHANGELOG、Release 说明和待办清单均已标注这个缺口。
- v0.17.0 发布：GitHub Release `v0.17.0` 已创建，`app-debug.apk`、`SHA256.txt`、`RELEASE.md` 已上传；APK 的 SHA-256 digest 为 `sha256:15f09e67af9600537370549328145daef8e411dac6699dbb2e0b4ba86415819c`，`draft=false`、`prerelease=false`，为 latest release。
- v0.18.0 后端探测（2027-01-01，开发机，不使用真实账号）：解密官方学校列表 `https://sports.aiyyd.com:9011/api/app/schoolList`，合工大条目为 `schoolName=合肥工业大学, schoolCode=100, schoolUrl=http://210.45.246.53:8088/m-api/, schoolId=100`；`210.45.246.53:8088` 的 TCP 与 HTTP 从开发机可达，旧 `:8080` 超时。用随机生成的 deviceId/uuid 和加密请求体向 `/m-api/login/appLoginHGD` 提交明显不存在的学号 `0000000000`（仅用于验证协议，不是真实账号），新旧 appsecret/版本组合均返回 `该账号不存在，请联系管理员`，说明地址、版本、签名和加密请求体已被服务器接受；未验证真实账号登录。
- v0.18.0 自动验证：`assembleDebug`、`testDebugUnitTest` 48 项、`lintDebug` 通过；新增统计解析、错误文案和旧地址迁移测试。V2154A 仍不在 adb 设备列表，未进行真机 UI、真实学号登录、真实运动统计和一键重登实测。
- v0.18.0 连通性实现探测（2027-01-01）：用编译后的 `YunConnectivity.probe()` 对 `http://210.45.246.53:8088/m-api` 结果为 DNS 成功、TCP 38ms 可达、HTTP 200；对旧地址 `:8080` 则在 TCP 层 `Connect timed out`，结果中不再出现“需要校园网/学校 VPN”。
- v0.18.0 发布：GitHub Release `v0.18.0` 已创建，`app-debug.apk`、`SHA256.txt`、`RELEASE.md` 已上传；APK 的 SHA-256 digest 为 `sha256:dd8e14529bebe0cc365dcec72d94ac9cf50eb3332be6fd4e24d7d56b4c6771ff`，`draft=false`、`prerelease=false`，为 latest release。
- 真机连接恢复（2027-01-01 11:07）：V2154A 出现在 adb 设备列表（Android 14）。手机从 v0.16.0（versionCode 20）开始，先覆盖安装 v0.18.0，再安装 v0.18.1（versionCode 23）；没有卸载旧版。升级后校园卡余额 52.01、电费 116.06 度、浴室热水 11.56 元等旧数据仍在；安装过程中 vivo 仍会弹出“继续安装”确认，需要人工点击。
- v0.17 引导/设置指南真机补验：首次升级后打开应用先看到 4 页引导；第 1→2 页后按系统 Back 回到第 1 页；依次进入第 3/4 页；点“开始设置”进入四步指南；学期 CTA 跳转到“我的 → 学期设置”并滚动定位（学期卡片顶部可见）；指南第 2 步 Back 回第 1 步；通知步骤弹出系统通知权限框，选择“禁止”后状态仍为未允许；步骤 3 用“跳过这一步”、步骤 4 用“跳过并完成”回到设置页；从“我的”重看“设置指南”后按 Back 返回设置页；重看“新手引导”后按 Back 也回到设置页；“设置状态”显示云运动账号数随后变为“已保存 1 个账号”。引导层期间未发生底部导航或页面点击穿透。
- v0.18.1 真机发现并修复 2 个问题：
  - `YunApi` 手动写 `Accept-Encoding: gzip` 导致 OkHttp 不自动解压登录响应，手机报“响应解密失败”；移除手动头并增加 gzip 兜底后，真实学号登录成功。新增本地 `YunApiGzipTest` 回归测试。
  - 密码框没有指定密码键盘，vivo 中文输入法把密码中的字母合成中文，实际发送了错误密码；该框和 Token 框改用 `KeyboardType.Password` 后，通过 ADB 输入密码成功登录（文档不记录任何密码片段或长度）。
- v0.18.1 云运动真机验证：学校地址显示为 `http://210.45.246.53:8088/m-api`；学号密码登录成功并写入账号；顶部统计卡显示本学期运动次数 / 任务次数 / 有效次数、进度 100% 和累计里程（`distance` 字段语义不稳定，已从页面移除“今日距离”）；连通检测展开为 DNS（1 个地址）、TCP（55ms）、HTTP 200、云运动接口正常四步；一键重登显示“1/1 个账号有效”，账号状态变为“token 有效: T3”；重启应用后账号和统计仍在。
- v0.18.1 真机运行期间 `logcat` crash buffer 为空，未见 `com.hfutplus.companion` 的 FATAL EXCEPTION/ANR；未触发任何跑步/自动执行按钮。
- v0.18.1 自动验证：`testDebugUnitTest` 49 项（含 `YunApiGzipTest`）、`lintDebug`、`assembleDebug` 通过。
- v0.18.1 安装包核对：从手机拉取已安装的 `base.apk`，SHA-256 为 `cb68e39e210796843a25adcc1b1fa511c84da225d2ccbcf4651a55ffd3a91d48`，与本版构建/发布归档 APK 一致（`versionCode=23`、`versionName=0.18.1`）。
- v0.18.1 发布：GitHub Release `v0.18.1` 已创建，`app-debug.apk`（26,407,292 字节，digest `sha256:cb68e39e210796843a25adcc1b1fa511c84da225d2ccbcf4651a55ffd3a91d48`）、`SHA256.txt`、`RELEASE.md` 已上传；`draft=false`、`prerelease=false`，为 latest release。地址：`https://github.com/begin-raining/HFUTPlus/releases/tag/v0.18.1`。
- v0.19.0 教务同步（2027-01-01，V2154A / Android 14）：从 v0.18.1 覆盖安装（versionCode 23→24），未卸载、未清数据；校园卡连接、云运动账号、引导状态和 6 条待办（1 条已完成）保留。
  - 真机调试修复：CAS policy 的 `authFlag` 单独为 true 时不应阻断登录（只有 `phoneRequired` / `mailRequired` 等才提示补资料）；验证码输入框使用 `KeyboardType.Password` 后不再被中文输入法吞掉数字；EAMS 的 `room=null` 不再显示成 `"null"`；非标准时间 `19:20–21:00` 按 `periods` 数量映射节次。
  - 真实账号通过应用内统一身份认证登录成功；读取 2026-2027 学年第一学期：2026-09-07 开始、19 周、当前第 17 周、16 门 / 30 个时间段；确认导入后数据库为 16 门课 / 30 个时间段，学期总周数由种子数据的 20 更新为 19。
  - 导入后再次打开同步页显示“读取结果与本机课表一致，无需导入”，确认按钮禁用；杀进程/覆盖重装后仍可使用加密会话自动读取（无需重新输入密码或验证码）。
  - 备份对比：导入前后均为 6 条待办（其中 1 条已完成）；导入前后课表均为 16 门 / 30 个时间段，教师信息、空教室（3 个时间段）和颜色已按教务结果更新；SQLite 中没有 `room="null"`。
  - 安全存储核对：`portal_secure.xml` 中的 `cookies`、`username` 为 Keystore 加密值，未出现明文密码或学号；该文件已排除云备份与设备迁移备份。
  - 退出登录后登录表单会预填学号；用新的图片验证码重新登录成功。随后把本地总周数临时改为 20，再从“我的 → 教务同步”读取并确认恢复为 19，验证了仅学期设置差异时的预览与导入；同步卡显示上次导入时间。
  - 自动验证：`testDebugUnitTest` 59 项、`lintDebug`、`assembleDebug` 通过；真机运行期间 `logcat` crash buffer 为空，未见 `com.hfutplus.companion` 的 FATAL EXCEPTION/ANR。
  - 安装包核对：从手机拉取已安装的 `base.apk`，SHA-256 为 `40ba6bbbc584ca1c0f9208164c2f0a7f72b2d7801444ce1c744b07b5baeef78c`，与本版构建 APK 一致（`versionCode=24`、`versionName=0.19.0`）。
  - v0.19.0 发布：GitHub Release `v0.19.0` 已创建，`app-debug.apk`（26,439,807 字节，digest `sha256:40ba6bbbc584ca1c0f9208164c2f0a7f72b2d7801444ce1c744b07b5baeef78c`）、`SHA256.txt`、`RELEASE.md` 已上传；`draft=false`、`prerelease=false`，为 latest release。地址：`https://github.com/begin-raining/HFUTPlus/releases/tag/v0.19.0`。
  - 当前版本直接访问 HTTPS CAS 与教务服务；`jxglstu.hfut.edu.cn` 只提供 HTTP，已仅在 network security config 中对这个域允许明文。WebVPN 兜底、考试安排读取和验证码自动识别尚未接入。
- v0.20.0 考试安排同步（2027-01-01，V2154A / Android 14）：从 v0.19.0（versionCode 24）覆盖安装到 v0.20.0（versionCode 25），未卸载、未清数据。
  - 真实加密会话直接读取 EAMS 考试表格，得到 5 场考试（2 场已结束、3 场待考）；读取结果页显示完整课程、日期时间、考场、楼宇、校区，本地 0 场 → 导入后 5 场。
  - 确认导入后“倒数日”显示 3 条待考（11/12/13 天后）、2 条“已过去”和“教务”标签；标题使用课程名，副标题为“考试 · 时间 · 地点”。
  - 导入前添加的 1 条手动倒数日保留；测试结束后已删除。自定义某场考试为绿色并置顶后再次读取不产生差异，随后恢复默认橙色和未置顶。
  - 重复读取显示“读取结果与本机考试倒数日一致，无需导入”，确认按钮禁用。
  - 强制停止后冷启动，5 条考试倒数日和加密会话仍在；再次打开考试页可自动读取。
  - “我的 → 教务同步”卡片显示“课表”“考试”两个入口，以及上次课表导入、上次考试导入时间。首页最近倒数日显示考试标题、时间地点和还剩天数。
  - 数据库仍为 16 门课 / 30 个时间段，todos 6 条（1 条已完成），无 `room="null"`；`logcat` crash buffer 为空。
  - 本次没有再次执行退出登录后的验证码重新登录；考试读取复用 v0.19.0 登录后的会话，CAS 登录代码未改动。真实页面 5 行全部解析成功，“跳过无法解析行”只由单测覆盖。
  - 自动验证：`testDebugUnitTest` 70 项、`lintDebug`、`assembleDebug` 通过。
  - 安装包核对：从手机拉取已安装的 `base.apk`，SHA-256 为 `c8c8623f20652a120d1ef7cbc64d367fbb258090f2029f1b1e86ea4eb114e7ab`（26,705,873 字节），与本版构建/发布 APK 一致（`versionCode=25`、`versionName=0.20.0`）。
  - v0.20.0 发布：GitHub Release `v0.20.0` 已创建，`app-debug.apk`、`SHA256.txt`、`RELEASE.md` 已上传；APK digest 为 `sha256:c8c8623f20652a120d1ef7cbc64d367fbb258090f2029f1b1e86ea4eb114e7ab`，`draft=false`、`prerelease=false`，为 latest release。地址：`https://github.com/begin-raining/HFUTPlus/releases/tag/v0.20.0`。
- V2564A 数据迁移（2027-01-02）：从 v0.14.0（versionCode 18，Room v2）覆盖安装到 v0.20.0（versionCode 25），使用 `adb install --no-streaming -r -t --user 0`，未卸载、未清数据；升级前已把 `databases / shared_prefs / files / no_backup` 打包备份到本机 `captures/v2564a-pre-v0200-backup-20270102.tar.gz`。
  - 包信息：`firstInstallTime=2026-12-06 22:43:43` 保持不变，`lastUpdateTime` 更新为 2027-01-02 18:58；签名证书 SHA-256 与发布 APK 相同；手机已安装 APK 与 v0.20.0 Release 的 SHA-256 一致（`c8c8623f20652a120d1ef7cbc64d367fbb258090f2029f1b1e86ea4eb114e7ab`）。
  - Room 升级：`hfutplus.db` 从 user_version 2 升到 3；`courses=16`、`sessions=30`、`todos=29`（21 已完成）、`bills=0`，迁移后 `todos.bucket` 全部为 `TODO`；旧数据库的待办备注、优先级、截止日期在界面中正常显示。
  - 加密资料与设置：`files/datastore/settings.preferences_pb` 与升级前字节一致；`assistant_secure.xml`、`campus_card_secure.xml`、`study_notice_seen.xml`、`yun_accounts_secure.xml`、`countdowns.xml` 也与升级前字节一致。升级后界面仍显示深色/晴空、学期 20 周、校园卡已连接（51.78 元）、电费/浴室/洗衣机读数、AI 管家已连接且 DeepSeek/MiMo Key 均已保存、通知已允许、学习通通知读取已授权。
  - 云运动仍为 0 个账号（升级前已是 0 个，相关密文文件保留不变）；没有教务会话（旧版未登录过统一身份认证），升级后显示未登录是预期状态。
  - 首次启动自然出现 v0.17.0 的新手引导；为核对主页/设置/课表/待办，本次点了“跳过”，所以 `onboarding.xml` 会记录引导完成；之后可在“我的”里重看。
  - 观察：该机使用深色主题，引导页大标题文字接近黑色、对比度偏低；不影响数据，本次未改代码，留待后续版本处理。
  - 没有把 V2154A 的测试数据或加密会话复制到 V2564A，也没有使用“清空本地数据”。升级过程 `logcat` crash buffer 为空。
- 主题色预览图：`docs/images/theme-light.png`、`docs/images/theme-dark.png`。
- v0.21.0 验证（2027-01-02，V2154A / Android 14）：从 v0.20.0（versionCode 25）覆盖安装到 v0.21.0（versionCode 26），未卸载、未清数据。
  - 包信息：`firstInstallTime=2026-12-28 00:42:57` 未变；`versionName=0.21.0`、`versionCode=26`；签名证书 SHA-256 仍为 `048638f5f2c0120b312e4df611cc4ba7b1989d128232f014ccf190b424837d64`。
  - 安装包核对：`app-debug.apk` 为 26,452,468 字节，SHA-256 `1b80fb6022dbc33387f5d6d1100fec63ec8659285541f39908f62e4f35e3946a`；从手机复制出的已安装 `base.apk` 哈希与构建 APK 相同。
  - 数据：Room `user_version=3`，`courses=16`、`sessions=30`、`todos=6`；`countdowns.xml` 中 5 条 `PORTAL_EXAM` 考试仍在，没有手动倒数日；顶部提示 5 项未完成 / 1 项已完成。
  - Tab 横滑：首页内容区左滑到课表；课表标题区左滑到日程；日程标题区左滑到跑步；底部导航栏在跑步页左滑到管家；上述切换带横向平移；在课表网格内左滑只切周（第 17→18 周），在日程日历内容区左滑只切日（12/30→12/31），Tab 不误切。
  - 考试入课表：第 17 周显示 12/30 14:00 的“离散数学”考试块，带“考试”标签、14:00 开始时间和“翠二教101”；点击弹层显示 12月30日·周三、14:00–16:00、翡翠湖校区·翠二教101。第 19 周也能显示 1/12、1/13、1/14 的 3 场考试。
  - 日程：12/30 日视图显示 2 节课程 + 1 场考试（08:00 跨文化交际英语、10:00 算法设计与分析、14:00 离散数学），排序正确；月历视图选中日显示“课程与考试”时间线、“待办与倒数日”分区，12/30 周边日期条有课程/待办/倒数日圆点。
  - 首页待办：为验证未来日期，临时添加“42”（截止 2027-01-05）；中文输入法实际写入全角 `2027－01－05`，归一化后日期校验通过；临时完成两条逾期待办后首页显示“42 · 还有 3 天截止”。验证后已删除测试待办，并恢复两条待办为未完成；最终数据库仍为 6 条待办（5 未完成 / 1 已完成），`title='42'` 的条目数为 0。
  - 本次没有重新执行教务登录或考试同步；只读已保存的 5 场考试。当前设备上的考试日期都在第 19 周内，未在真机触发“考试周”标签，`lastTimetableWeek()` 由 3 项单测覆盖。
  - 自动验证：`testDebugUnitTest` 84 项、`lintDebug`、`assembleDebug` 通过；真机运行后 `logcat -b crash -d` 无输出。
  - V2564A 本轮未出现在 `adb devices` 中，仍停留在 v0.20.0（前一次已完成数据迁移），未升级到 v0.21.0；重连后可用同一个 v0.21.0 APK 覆盖安装，Room 与 SharedPreferences 均无 schema/键变化。
  - v0.21.0 发布：GitHub Release `v0.21.0` 已创建，`app-debug.apk`（26,452,468 字节，digest `sha256:1b80fb6022dbc33387f5d6d1100fec63ec8659285541f39908f62e4f35e3946a`）、`SHA256.txt`、`RELEASE.md` 已上传；`draft=false`、`prerelease=false`，为 latest release。地址：`https://github.com/begin-raining/HFUTPlus/releases/tag/v0.21.0`。
- 双 Key 在 `assistant_secure.xml` 中为密文；源码/Git 无明文 Key。
- 慧新易校包名：`com.synjones.mobilegroup.ECampus`；账单/统计界面已看，账单接口还未接。

## 本机注意

- 当前 Windows 用户的 `C:\Users\huang\.android` 对部分 Java 进程写入受限，构建时用：
  `-Duser.home=E:\DSH_WorkSpace\_toolchain\userhome`。
- `adb` 写 `C:\Users\huang\AppData\Local\Temp\adb.log` 会失败，运行前设置：
  `$env:TEMP = 'E:\DSH_WorkSpace\_toolchain\tmp'`。
- vivo 覆盖安装可能弹系统确认；如果返回 `INSTALL_FAILED_ABORTED: User rejected permissions`，需要在手机上点“允许/安装”，不要绕过。
- 截屏用 `adb shell screencap -p /sdcard/x.png` + `adb pull`，不要用 PowerShell `>` 重定向（会写成 UTF-16 导致图片损坏）。

## 截图

- `docs/images/app-light.png`
- `docs/images/app-week1.png`
- `docs/images/app-agenda.png`
- `docs/images/app-todo.png`
- `docs/images/theme-light.png`
- `docs/images/theme-dark.png`
- `docs/images/agenda-month.png`
