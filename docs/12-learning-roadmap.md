# 从 HFUT+ 项目反推学习路线

这份路线不是“把市面上所有 Android 书看一遍”，而是回答三个问题：

1. 这个 App 到底用了哪些层？
2. 每一层最低要懂什么，才能自己改、自己排错？
3. 想再往下走（安全、逆向、AI、远程协作），下一步看什么？

> 前提：先会一点编程（变量、函数、循环、Git、命令行）。完全零基础先补 CS50x 或任意一门编程入门课。

---

## 一、这个 App 的知识地图

```text
Kotlin / JVM
  └─ 协程、Flow、空安全、集合、扩展函数、序列化
Android 平台
  ├─ Activity / Lifecycle / Intent / 权限
  ├─ Compose UI / Navigation / State / 主题
  ├─ Room / DataStore / 文件 / Keystore
  ├─ WorkManager / 通知 / AppWidget / Glance
  ├─ WebView / NotificationListenerService
  └─ 包可见性、网络配置、备份规则
网络与接口
  ├─ HTTP / HTTPS / JSON / 表单
  ├─ OkHttp / 拦截器 / 超时 / 重试
  ├─ OAuth2 密码模式、Bearer Token、Cookie
  └─ H5 页面、接口路径、参数、返回结构
架构与数据
  ├─ MVVM、Repository、手动 DI
  ├─ 端口/适配器（Gateway 接口）
  ├─ 离线优先、单一事实源、幂等、迁移
  └─ 错误处理、降级、去重、缓存
安全
  ├─ AES-GCM / Android Keystore
  ├─ 最小权限、日志脱敏、备份排除
  ├─ 密钥轮换、BYOK、隐私开关
  └─ 逆向的合法边界
AI 与远程
  ├─ Chat Completions / OpenAI 兼容协议
  ├─ 上下文构造、结构化输出、动作确认
  ├─ 主备模型、失败降级、审计
  └─ DSH 远程桥：鉴权、TLS、设备配对
工程化
  ├─ Gradle Kotlin DSL / KSP / 版本目录
  ├─ 单元测试 / Lint / 调试工具
  ├─ Git / SemVer / tag / APK 归档
  └─ 发布、回退、可观测性
```

---

## 二、按优先级学习

### P0：不学就改不动

#### 1. Kotlin 语言

必须会：

- `val/var`、空安全、`data class`、`sealed class`、`enum`
- 集合 `map/filter/groupBy/sortedBy`
- 扩展函数、作用域函数（`let/apply/run/also`）
- 泛型基础、接口、委托
- 协程：`suspend`、`launch`、`async`、`withContext`
- Flow：`map`、`combine`、`stateIn`、`first`、`collect`

项目对应：

- `core/model` 数据模型
- `CampusCardApi` 网络层
- `TimetableViewModel` 的 `combine + stateIn`
- `AssistantViewModel` 的协程和状态流

书/课：

- 官方文档：Kotlin docs（优先）
- JetBrains **Kotlin Koans**（免费，练语法）
- 《Kotlin in Action》（有第 2 版）
- 《Atomic Kotlin》（免费在线，适合边写边学）
- 《Kotlin Coroutines: Deep Dive》（协程进阶）

练习：

1. 给 `TodoItem` 增加 `tag` 字段，改完所有构造点。
2. 把 `TodoRepository` 的排序改成可配置。
3. 用 `Flow.combine` 做一个“今天课程 + 今天待办”的首页状态。

#### 2. Android 基础

必须懂：

- Activity 生命周期、`onCreate/onResume`
- Context、Application、资源、Manifest
- Intent、显式/隐式跳转、深链
- 运行时权限（通知、通知使用权）
- 应用沙箱、`filesDir`、`SharedPreferences`
- 进程与主线程；为什么网络/数据库不能阻塞主线程

项目对应：

- `MainActivity` 的 edge-to-edge、主题、onResume 同步
- `AndroidManifest.xml` 的权限、service、receiver
- `SettingsScreen` 的权限请求
- `StudyNotificationListener` 的系统绑定

书/课：

- **Android Basics with Compose**（Google 官方，免费，首选）
- 《Android Programming: The Big Nerd Ranch Guide》（第 5 版左右）
- Android Developers 官方培训路径

练习：

1. 给 App 加一个“关于”页面，走 Navigation。
2. 写一个显式 Intent，从设置页跳到待办页。
3. 把通知权限被拒绝的路径处理完整。

#### 3. Jetpack Compose

必须懂：

- `@Composable`、重组（recomposition）
- 状态提升、`remember`、`mutableStateOf`
- `LazyColumn`、`items`、`key`
- `Modifier` 顺序、`padding/offset/weight`
- `BoxWithConstraints`（课表网格用到）
- `Surface`、`MaterialTheme`、颜色/字体
- `collectAsStateWithLifecycle`
- 手势：`pointerInput`、`detectHorizontalDragGestures`

项目对应：

- `TimetableScreen` 的网格和课程块
- `BillsScreen` 的列表和底部弹层
- `AssistantScreen` 的聊天 UI
- `SettingsScreen` 的大量卡片

书/课：

- 官方 Compose 文档 + Compose pathway
- 《Jetpack Compose by Tutorials》（Kodeco）
- Now in Android（官方开源示例，读代码）

练习：

1. 给课表加“今天”按钮。
2. 给课程详情加“复制教室”。
3. 把账单列表改成按分类筛选。

#### 4. Room、SQL 与数据流

必须懂：

- 表、主键、索引、外键、事务
- DAO、Entity、Relation
- Migration（版本升级不能丢数据）
- `Flow` 查询、`combine`
- 幂等 upsert、去重、缓存
- DataStore 存偏好设置
- 单一事实源：UI 只读 State，Repository 管数据

项目对应：

- `AppDatabase` v1→v2（bills）迁移
- `BillEntity` / `BillDao`
- `SettingsRepository` 的 DataStore
- `CampusCardRepository.syncBillsInternal`

书/课：

- Android Room 官方文档（首选）
- SQLBolt / SQLite 官方教程（补 SQL）
- CMU 15-445（想深入数据库内部时看）
- 《SQL Antipatterns》（避免常见建模错误）

练习：

1. 给 `TodoEntity` 加 `reminderAt`，写 Migration。
2. 给账单加“按商户搜索”的 DAO 查询。
3. 写一个 DAO 测试，验证 upsert 不重复。

### P1：能让你从“会写”到“写得稳”

#### 5. 网络、HTTP 与登录态

必须懂：

- URL、方法、Header、Body、状态码
- JSON、表单 `x-www-form-urlencoded`
- HTTPS/TLS 基础、证书、明文 HTTP 风险
- Cookie / Bearer Token / OAuth2
- 超时、重试、限流、错误映射
- OkHttp 拦截器、日志脱敏
- 接口逆向的合法边界

项目对应：

- `CampusCardApi` 的 OAuth 密码模式、Bearer Token
- `/charge/feeitem/getThirdData` 表单请求
- `network_security_config` 只放行学校 IP
- Bills 分页接口

书/课：

- 《HTTP 权威指南》或《图解 HTTP》
- 《OAuth 2 in Action》
- Stanford CS144（计算机网络，免费）
- 《计算机网络：自顶向下方法》

练习：

1. 用 MockWebServer 给 `CampusCardApi` 写单元测试。
2. 加一个脱敏日志拦截器，确保 token 不出现在 Logcat。
3. 给网络错误做“可重试/不可重试”分类。

#### 6. Android 系统能力

必须懂：

- WorkManager：周期任务、约束、唯一任务
- 通知渠道、通知权限、PendingIntent
- AppWidget / Glance
- WebView 与 JS、Cookie、混合内容
- NotificationListenerService
- 包可见性 `<queries>`（Android 11+）

项目对应：

- `CampusCardSyncWorker`、`WeatherSyncWorker`
- 低余额/降雨通知
- `TodayWidget`
- `RechargeScreen` 的 WebView
- `StudyNotificationListener`

书/课：

- Android 官方文档（WorkManager / notifications / widgets / WebView）
- 《Android Programming: The Big Nerd Ranch Guide》相关章节
- Glance 官方示例

练习：

1. 给待办加“每天 7:30 提醒”。
2. 给小组件加“下一节课倒计时”。
3. 处理手机重启后的提醒恢复。

#### 7. 架构、测试与工程化

必须懂：

- MVVM、Repository、UseCase（可选）
- 依赖倒置、端口/适配器
- 手动 DI vs Hilt（当前项目是手动 DI）
- 单元测试、Fake、MockWebServer
- Lint、Gradle Kotlin DSL、KSP
- Git 分支、tag、SemVer、回退

项目对应：

- `AppContainer` 的依赖装配
- `AssistantGateway` / `CampusCardGateway` 端口
- `tools/release.ps1`、`releases/vX.Y.Z`
- `LocalAssistantTest`

书/课：

- 《Unit Testing Principles, Practices, and Patterns》
- 《重构》《代码整洁之道》（选读）
- Android 官方架构指南
- Gradle 官方文档

练习：

1. 把 `AssistantGateway` 换成一个 Fake，写 ViewModel 测试。
2. 给一个功能补 Lint 基线/修复 warning。
3. 用 tag + release 目录完整走一次回退。

#### 8. 安全

必须懂：

- 应用沙箱、最小权限
- Android Keystore、AES-GCM
- 密钥不进 Git/日志/备份
- 网络安全配置、证书固定（知道何时停止）
- 隐私数据最小化、上下文预览
- 供应链风险：不要内嵌来源不明 APK

项目对应：

- `AssistantKeyStore`、`CampusCardSessionStore`
- `data_extraction_rules` / `backup_rules`
- 支付宝 `<queries>`
- AI 上下文隐私开关

书/课：

- 《Android Security Internals》（较老，但基础好）
- 《Serious Cryptography》
- OWASP MASVS / MASTG（免费、持续更新）
- Android 官方安全文档

练习：

1. 用 `run-as` 确认 secure prefs 没有明文。
2. 给日志加统一脱敏。
3. 写一份“如果手机丢失，哪些数据会暴露”的威胁模型。

### P2：进阶与方向选择

#### 9. 逆向工程（合法、最小必要）

先明确边界：

- 只分析你本人有权访问的客户端/流量；
- 不绕过鉴权、加密、签名、证书固定；
- 不传播提取物；
- 不把反编译代码直接放进项目；
- 不用来伪造校园跑/代刷/绕过考核。

学习顺序：

1. Android 基础（Activity/Service/Manifest/资源）
2. `apkanalyzer` / `jadx` 看自己写的测试 APK
3. smali 基础、调用链
4. Frida 动态 hook（自己的测试 App）
5. 网络抓包：mitmproxy/PCAPdroid，只抓自己的流量
6. 证书固定时停止，改走官方导出/手动录入

书/课：

- **Android App Reverse Engineering 101**（Maddie Stone，免费在线）
- OWASP MASTG
- 《Practical Reverse Engineering》
- 《Reverse Engineering for Beginners》（免费）
- 《Android Hacker's Handbook》（较老，选读）

项目对应：

- H5 账单接口的路径/参数分析（合法、只读）
- `adb`/`uiautomator`/`logcat` 的调试方法
- 不针对校园跑 APK 做破解/内嵌

#### 10. AI 集成

必须懂：

- Chat Completions / OpenAI 兼容协议
- system/user 消息、上下文窗口、token
- 结构化输出（JSON）与解析
- 工具调用/动作提案
- 失败降级、主备模型
- 隐私：只发必要上下文；Key 用 Keystore
- 提示注入与不可信输出

项目对应：

- `OpenAiCompatibleAssistantGateway`
- `AssistantContextBuilder`
- `AssistantViewModel` 的本地降级
- 动作确认 + 审计（下一版）

书/课：

- DeepSeek / OpenAI 官方 API 文档
- 《AI Engineering》（Chip Huyen）
- 《Building LLM Apps》
- DeepLearning.AI 的 Prompt Engineering 短课

练习：

1. 给 AI 增加“只发送本周课程”的开关。
2. 用 JSON Schema 约束动作输出。
3. 写一个假模型，测试 401/超时/降级。

#### 11. 远程桥与系统设计

必须懂：

- 鉴权、短期令牌、TLS、设备配对
- 重放保护、白名单、审计
- 不把电脑端口直接暴露公网
- Tailscale/ZeroTier/内网穿透
- 任务队列、状态机、取消/超时

项目对应：

- `DshBridgeGateway`（目前占位）
- 未来的手机发任务、电脑执行、结果回传

书/课：

- 《Designing Data-Intensive Applications》
- 《Zero Trust Networks》
- 《Real-World Cryptography》
- Tailscale 官方文档

---

## 三、12 周执行计划（按项目学）

| 周 | 主题 | 项目任务 | 验收 |
|---|---|---|---|
| 1 | Kotlin 基础 | 改 `TodoItem` 字段、修所有构造点 | 编译通过，理解空安全 |
| 2 | Compose 基础 | 改课表配色、加“今天”按钮 | 能解释重组和状态提升 |
| 3 | Room/Flow | 给待办加 `tag` + Migration | 旧数据不丢 |
| 4 | Repository/状态 | 做“今天课程+待办”首页 | UI 只读 State |
| 5 | WorkManager/通知 | 每天 7:30 今日课程通知 | 重启后仍可恢复 |
| 6 | HTTP/OkHttp | MockWebServer 测 `CampusCardApi` | 覆盖成功/401/超时 |
| 7 | 登录态/安全 | 脱敏日志 + Keystore 检查 | 无明文 token |
| 8 | 架构/测试 | 给 Assistant 写 Fake 测试 | 不依赖真模型 |
| 9 | 逆向基础 | 分析自己写的测试 APK | 画调用链，不碰校园跑 |
| 10 | AI 结构化输出 | 动作 JSON + 确认流 | 取消不落库 |
| 11 | 系统设计 | 写 DSH 配对/鉴权方案 | 不暴露公网端口 |
| 12 | 发布/回退 | tag、release、回滚演练 | 能回到旧版 |

每周至少：

- 读 1 个官方文档章节；
- 改 1 个小功能；
- 写 1 条测试或调试记录；
- 在 `docs/` 记 5 行“我学到了什么/哪里不懂”。

---

## 四、书单（不要一次全买）

### 先买/先看

1. 《Kotlin in Action》或《Atomic Kotlin》
2. 《Android Programming: The Big Nerd Ranch Guide》
3. 《Kotlin Coroutines: Deep Dive》
4. 《HTTP 权威指南》或《图解 HTTP》
5. 《Android Security Internals》（选读）
6. 《Serious Cryptography》

### 想深入系统时

7. 《深入理解计算机系统》（CSAPP）
8. 《操作系统导论》（OSTEP，免费）
9. 《计算机网络：自顶向下方法》
10. 《数据库系统概念》或 CMU 15-445
11. 《Designing Data-Intensive Applications》

### 逆向/安全

12. 《Practical Reverse Engineering》
13. 《Reverse Engineering for Beginners》（免费）
14. OWASP MASTG（在线）
15. Android App Reverse Engineering 101（在线）

### AI/远程

16. 《AI Engineering》
17. 《OAuth 2 in Action》
18. 《Zero Trust Networks》
19. 《Real-World Cryptography》

---

## 五、课程推荐

### 第一优先（免费/官方）

- **Android Basics with Compose** — Google
- **Kotlin Koans** — JetBrains
- Android Developers 官方 Compose/WorkManager/Room 文档
- **CS50x** — Harvard（补计算机基础）
- **Stanford CS144** — 计算机网络
- **CMU 15-445** — 数据库系统
- **MIT 6.1810 / 6.S081** — 操作系统（选学）
- **OWASP MASTG** — 移动安全测试
- **Android App Reverse Engineering 101** — Maddie Stone

### 第二优先（系统课/付费课）

- 《Android Programming》配套练习
- Kodeco 的 Compose/Android 课程
- Coursera/edX 的系统设计、密码学入门
- DeepLearning.AI 的 LLM 应用短课

---

## 六、怎么读这个项目的代码

不要从 `MainActivity` 一行行看到底。按功能纵向切：

1. 选一个功能，例如“校园卡刷新”。
2. 从 UI 点击入口开始：
   `SettingsScreen` → `SettingsViewModel` → `CampusCardRepository` → `CampusCardApi` → `SettingsRepository`。
3. 画一张时序图：
   UI 事件 → ViewModel → Repository → API/DB → State → UI。
4. 在关键点打断点/加日志。
5. 改一个小行为，跑测试。
6. 写 5 行笔记：输入、输出、失败路径、数据存哪、权限是什么。

推荐先纵向读这 5 条：

- 课表渲染
- 待办新增/完成
- 校园卡登录/刷新
- 账单缓存
- AI 管家问答与动作确认

---

## 七、最后的原则

1. **先平台，后逆向**：Android 基础不牢，逆向只能抄代码。
2. **先只读，后写入**：先分析接口/数据，再改数据库。
3. **先测试，后重构**：没有测试的重构是赌博。
4. **先合法，后技术**：不破解校园跑、不伪造轨迹、不绕过鉴权。
5. **一本书读三遍，不如一个功能改三遍**。
6. **每学一个概念，回到 HFUT+ 找一个对应文件**。

如果你按这条路线走，三个月后你应该能独立完成：

- 新增一个 Room 字段并迁移；
- 接一个 REST 接口并处理 401/超时；
- 写一个 WorkManager 定时提醒；
- 用 Compose 做一个新页面；
- 给 AI 加一个结构化动作并做确认；
- 用 Git tag 发布和回退一个版本。
