# 跟着项目学开发与逆向

建议顺序：先能改 UI，再能改数据，最后碰外部接口。每阶段都配一个小任务。

## 1. Kotlin 与 Compose（1~2 周）

目标：看懂并修改 `feature/timetable`。

- Kotlin：`data class`、`sealed class`、扩展函数、空安全、协程、Flow。
- Compose：`@Composable`、状态提升、`remember`、`LazyColumn`、`BoxWithConstraints`、`Modifier`。
- 练习：
  1. 把课程卡片改成截图里的白字配色，观察对比度。
  2. 在课表顶部加“今天”按钮。
  3. 给课程详情加“复制教室”。

## 2. Room 与数据流（1 周）

目标：理解“UI 只读 State，仓库是唯一事实源”。

- 实体、DAO、关系、事务、迁移。
- `Flow` → `combine` → `stateIn`。
- 练习：
  1. 给 `TodoEntity` 加 `tag` 字段，写 Migration。
  2. 在待办页加“按优先级排序”开关。
  3. 写一个 DAO 测试，验证级联删除。

## 3. Android 系统能力（1 周）

- WorkManager、通知渠道、App Widget、Glance。
- 权限：通知（Android 13+）、精确闹钟（如果需要）。
- 练习：
  1. 给小组件加“下一节课”倒计时。
  2. 每天 7:30 发一条今日课程通知。
  3. 处理手机重启后的提醒恢复。

## 4. HTTP、登录与接口适配（1~2 周）

- HTTP 基础、Cookie、CSRF、重定向、JSON。
- OkHttp 拦截器、Retrofit、kotlinx.serialization。
- 登录态：WebView 手动登录 → 取 Cookie → 加密存储 → 请求时注入。
- 练习：
  1. 写一个只读的 `CampusCardGateway` 假实现，返回固定数据。
  2. 用 MockWebServer 写接口测试。
  3. 给网络层加脱敏日志拦截器。

## 5. 逆向工程（合法、最小必要）

先记住边界：**只分析你本人有权访问的客户端与流量；不绕过鉴权/加密/签名；不传播提取物。**

### 5.1 静态观察

- `adb shell pm list packages`、`dumpsys package`：包名、版本、Activity。
- `apkanalyzer` / `jadx`：只看公开 APK 的 Manifest、资源、字符串；不用于破解。
- 小程序：微信把代码放在加密缓存中，静态提取通常不可行，也不建议。

### 5.2 动态观察

- 截图 + `uiautomator dump`：拿到界面文字和控件边界。
- `adb logcat`：看崩溃、URL、第三方 SDK 初始化。
- `dumpsys activity`：看页面跳转、深链。
- 录屏：把操作路径固定下来，便于复现。

### 5.3 网络观察

- PCAPdroid（VPN 模式）+ mitmproxy：只抓自己的流量。
- 先看 HTTP 是否明文；HTTPS 需要证书，Android 7+ 默认不信任用户证书。
- 证书固定时停止，改走官方导出/手动录入。
- HAR 脱敏：删除 Cookie、Authorization、学号、手机号、token。

### 5.4 代码阅读

- 从入口 Activity、网络层、Repository 三层读。
- 先画时序图，再改代码。
- 不复制来源不明代码；不把反编译代码直接放进项目。

## 6. 系统设计（持续）

- 端口/适配器、依赖倒置、离线优先、幂等、回滚、可观测性。
- 安全：Keystore、最小权限、密钥轮换、日志脱敏。
- 产品：提醒的打扰成本、失败降级、空状态、可撤销操作。

## 7. 推荐练习顺序（对应项目）

1. 改课表颜色和字体 → 熟悉 Compose。
2. 加“课程编辑” → 熟悉 Room 写入。
3. 加“JSON 导入预览” → 熟悉解析/事务/错误处理。
4. 接教务系统 HTML → 熟悉真实数据。
5. 接慧新易校只读 → 熟悉登录态/网络。
6. 接大模型 → 熟悉结构化输出/确认流程。
7. 接 DSH → 熟悉鉴权/远程任务。

## 8. 调试工具清单

- Android Studio Logcat / Layout Inspector / Database Inspector。
- `adb`、`uiautomator`、`scrcpy`（可选）。
- `mitmproxy`、Wireshark、PCAPdroid。
- `jadx`（仅合法分析公开 APK）。
- Postman/Insomnia（手工验证接口）。
- `sqlite3`（查看 Room 数据库；debug 包可用 `run-as`）。
