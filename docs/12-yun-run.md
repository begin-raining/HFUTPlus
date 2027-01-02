# 云运动模块

## 入口

底部“跑步”Tab，代码在：

```text
app/src/main/java/com/hfutplus/companion/feature/yun/
app/src/main/java/com/hfutplus/companion/data/yun/
app/src/main/assets/yun/tasklist_1.json
```

协议基线来自 `com.itzaonehax.yun` 1.3.9 的 `yun/core/crypto.pyc`、`api.pyc`、`login.pyc`、`history.pyc`，已改写为 Kotlin，不引入 Chaquopy。v0.18.0 又对照了官方学校列表接口（2027-01-01）和公开的协议实现，修正了合工大服务器地址与统计字段解析。

## 协议

- Header sign：`md5("platform=android&utc=<utc>&uuid=<uuid>&appsecret=<md5key>")`
- 随机 SM4 key：16 字节，Base64
- `cipherKey`：SM2 C1C3C2，输出带 `04` 未压缩点前缀
- `content`：SM4-ECB + PKCS#7 + Base64
- `/run/splitPointCheating` 的明文先 gzip，再 SM4
- 响应同样用本次请求的 SM4 key 解密；OkHttp 负责 `Accept-Encoding: gzip` 的透明解压。不要手动写这个头，否则 OkHttp 不会自动解压（v0.18.1 修复的真实登录问题）。
- 学号登录/Token 输入框使用 `KeyboardType.Password`，避免中文输入法合成密码字母。
- 历史明细：`gzip(SM4(JSON))`，通过 `YunApi.postBytes()` 保留原始 gzip 字节
- 学期列表与历史列表的 SM4 明文也可能是 gzip；`YunHistoryRepository` 解析前检查 gzip magic，兼容两种返回

实现文件：

```text
YunCrypto.kt          SM4 / SM2 / MD5 / gzip
YunApi.kt             default_post / login / start / split / finish / postBytes
YunRunEngine.kt       start -> splitPointCheating -> finish
YunTaskLoader.kt      读取 asset 或本地 tasklist
YunAccountStore.kt    多账号（Keystore AES-GCM）
YunHistoryRepository.kt  历史记录、路线与运动统计
YunStats.kt           运动次数 / 任务次数 / 有效次数解析
YunErrors.kt          网络错误文案（不断言必须校园网）
YunRouteStore.kt      内置 + 本地路线库
YunLogStore.kt        最近 300 行运行日志
YunSchoolCatalog.kt   学校目录
YunConnectivity.kt    DNS / TCP / HTTP 网关连通性检测
```

## 运动统计

“跑步”页顶部是“本学期运动统计”渐变卡片，显示三项：

| 显示 | 来源 | 说明 |
|---|---|---|
| 运动次数 | `/run/crsReocordInfoList` 的 `data.sumNumber` | 当前学期记录数；接口缺字段时为 `—` |
| 任务次数 | `/run/getHomeRunInfo` 的 `raTargetNum`（顶层或 `cralist[0]`） | 本学期目标次数 |
| 有效次数 | `/run/getHomeRunInfo` 的 `qualifiedCount` | 有效/合格次数 |

同时显示 `qualifiedCount / raTargetNum` 的进度条和累计里程（`totalMileage`，缺失时回落到学期历史 `sumKm`）。`distance` 字段在不同版本/学校语义不稳定（真机出现“今日”大于累计值），v0.18.1 起不在页面展示。打开页面/切换账号/重登后自动刷新，右上角按钮可手动刷新。若首页成功但学期历史失败，有效/任务次数仍显示，运动次数显示 `—` 并提示未获取原因。

统计请求只读；日志只写次数和失败原因，不写密码、Token 或付款数据。

## 多账号与验证

- 账号列表保存在 `yun_accounts_secure.xml`，整个 JSON 用 Android Keystore AES-GCM 加密。
- 支持多个 token / 多套 deviceId / uuid / 学号密码。
- 点击账号行切换“当前账号”。
- 单账号“验证”：`/run/getHomeRunInfo`。
  - `ok`：token 有效且有进行中活动
  - `no_activity`：token 有效但没有活动
  - `invalid`：服务端明确返回无效
  - `error`：网络/解析异常
- “验证全部”会逐个验证并刷新状态。
- “一键重登”：对已保存学号/密码的账号逐个重新登录（`/login/appLoginHGD`），更新 Token 后再验证；Token 导入的账号没有密码，会跳过并提示。重登可能使官方 App 当前会话失效。
- 定时任务默认执行全部已启用账号（v0.9 起已有，v0.18.0 未扩展）。

## 学校与连通性

`YunSchoolCatalog` 内置常用学校：

```text
合肥工业大学  http://210.45.246.53:8088/m-api  id=100  appLoginHGD
合肥大学      http://210.45.88.131:9008/m-api  id=112
安徽大学、安徽农业大学、安徽建筑大学、安徽师范大学...
```

2027-01-01 查询官方学校列表（`https://sports.aiyyd.com:9011/api/app/schoolList`）得到合工大：

```text
schoolName=合肥工业大学
schoolCode=100
schoolUrl=http://210.45.246.53:8088/m-api/
schoolId=100
loginIsInputBox=Y
```

旧版本默认保存的 `http://210.45.246.53:8080` 是过期入口；v0.18.0 启动读取 `YunSettings` 时会把“旧默认地址”自动迁移到新的 `8088/m-api`，用户自己填的其他地址不改。API 路径因此变成 `/m-api/login/appLoginHGD`、`/m-api/run/getHomeRunInfo` 等。

“连通检测”做这些只读步骤，并把每一步的结果直接展示在卡片里：

1. DNS 解析（地址个数与耗时）
2. TCP 连接 `host:port`
3. HTTP 网关（GET 服务器根路径；带与真实请求一致的 `version` 头，200–499 视为可达）
4. 有 Token 时再调用 `/run/getHomeRunInfo`；没有 Token 时只提示“接口未检查”

错误提示只陈述实际失败层和异常，不再写“合工大需要校园网/学校 VPN”。不同网络下结果可能不同；请以页面显示的 DNS/TCP/HTTP 结果为准。开发机 2027-01-01 探测：`210.45.246.53:8088` 可达，旧 `8080` 超时。

## 两种跑步模式

- **路线模式**：默认内置翡翠湖 `tasklist_1.json`（1215 点 / 3.78 km），按 10 点一组上报，最后不足 10 点用最后一个点补齐。
- **快速模式**：只调用 `/run/start`，再调用 `/run/finish`，用目标公里和配速生成 `recordMileage`、`duration`、`recodePace`。不发送点位。

## 路线库与抓取

- 路线库同时显示内置路线和 `filesDir/yun_routes/` 下的本地路线。
- “抓取最新历史路线”流程：
  `/run/listXnYearXqByStudentId` → `/run/crsReocordInfoList` → `/run/crsReocordInfo` → 解 gzip + SM4 → 保存 `tasklist_N.json`。
- 抓取后自动切换为当前路线。
- 本地路线可删除；内置路线不可删除。

## 运行日志

`YunLogStore` 保存最近 300 行：

- 登录开始/成功/失败
- token 验证结果
- 连通性检测
- 抓取路线
- 每个账号的跑步执行
- 账号删除/保存

日志不包含 token 或密码。

## 每周定时

- `scheduleEnabled`
- `weekdays`：ISO 周几，1=周一，7=周日
- `hour` / `minute`
- 每周执行次数 = 选中的周几数量

实现：

```text
YunScheduleScheduler  AlarmManager 计算下一次周几/时分
YunAlarmReceiver      到点后入队 WorkManager，并重新安排下一次
YunRunWorker          执行全部已启用账号
YunBootReceiver       开机后恢复下一次定时
```

Android 12+ 需要“允许精确闹钟”。没有该权限时会退回 `setAndAllowWhileIdle`，可能延迟。系统电池优化也可能影响后台执行。

## 凭证与备份

Keystore AES-GCM 保存：

- 多账号 token
- deviceId / uuid
- 学号 / 密码

以下文件已从云备份和设备迁移中排除：

```text
yun_secure.xml
yun_accounts_secure.xml
yun_logs.xml
```

## 使用步骤

1. 打开“跑步”Tab。
2. 点“选择学校”，确认 host / schoolId / 登录路径。合工大默认使用 `8088/m-api`。
3. 点“连通检测”。如果失败，按卡片里 DNS / TCP / HTTP / 接口的具体失败步骤排查网络、代理或自定义地址；不要默认认为必须连校园网。
4. “导入 Token”或“学号登录”添加账号。
5. 查看顶部“本学期运动统计”；点右上角可刷新。登录失效时点“一键重登”（需要保存过学号/密码）。
6. 点账号行的“验证”或“全部验证”。
7. 选择快速模式或路线模式；路线模式可在路线库选择。
8. 选择周几、时分，打开“启用定时任务”。
9. 点“保存并应用定时”。
10. 首次使用 Android 12+ 时，点“允许精确闹钟”。

## 限制

- 只内置了合工大翡翠湖 `tasklist_1.json`，其他校区需要替换/新增路线；v0.18.0 按既有安全边界**没有新增多路线库**。v0.24.0 重申了多路线/自动执行边界，没有新增路线文件或入口，详见 [29-yun-run-multi-route-boundary.md](29-yun-run-multi-route-boundary.md)。
- 服务端可能对配速、步频、点位数量做校验。
- 定时依赖系统闹钟与 WorkManager；国产 ROM 需要允许自启动和后台运行。该能力从 v0.9 保留，v0.18.0 没有扩展自动执行/定时逻辑。
- 仅用于本人账号和授权环境。
- 真机验收状态（2027-01-01，V2154A / Android 14，v0.18.1）：真实学号登录、统计三项计数与进度/累计里程、连通检测四步、一键重登（1/1 有效）和重登后统计刷新均通过；从 v0.16.0 覆盖升级未卸载，旧数据保留。登录问题在真机发现并修复：OkHttp gzip 响应未解压（手动 Accept-Encoding 导致）、中文输入法把密码字母合成中文（密码框键盘类型）；`YunApiGzipTest` 为前者提供回归测试。
