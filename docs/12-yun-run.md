# 云运动模块

## 入口

底部“跑步”Tab，代码在：

```text
app/src/main/java/com/hfutplus/companion/feature/yun/
app/src/main/java/com/hfutplus/companion/data/yun/
app/src/main/assets/yun/tasklist_1.json
```

协议基线来自 `com.itzaonehax.yun` 1.3.9 的 `yun/core/crypto.pyc`、`api.pyc`、`login.pyc`、`history.pyc`，已改写为 Kotlin，不引入 Chaquopy。

## 协议

- Header sign：`md5("platform=android&utc=<utc>&uuid=<uuid>&appsecret=<md5key>")`
- 随机 SM4 key：16 字节，Base64
- `cipherKey`：SM2 C1C3C2，输出带 `04` 未压缩点前缀
- `content`：SM4-ECB + PKCS#7 + Base64
- `/run/splitPointCheating` 的明文先 gzip，再 SM4
- 响应同样用本次请求的 SM4 key 解密
- 历史明细：`gzip(SM4(JSON))`，通过 `YunApi.postBytes()` 保留原始 gzip 字节

实现文件：

```text
YunCrypto.kt          SM4 / SM2 / MD5 / gzip
YunApi.kt             default_post / login / start / split / finish / postBytes
YunRunEngine.kt       start -> splitPointCheating -> finish
YunTaskLoader.kt      读取 asset 或本地 tasklist
YunAccountStore.kt    多账号（Keystore AES-GCM）
YunHistoryRepository.kt  历史记录 -> 路线
YunRouteStore.kt      内置 + 本地路线库
YunLogStore.kt        最近 300 行运行日志
YunSchoolCatalog.kt   学校目录
YunConnectivity.kt    DNS / TCP 连通性检测
```

## 多账号与验证

- 账号列表保存在 `yun_accounts_secure.xml`，整个 JSON 用 Android Keystore AES-GCM 加密。
- 支持多个 token / 多套 deviceId / uuid / 学号密码。
- 点击账号行切换“当前账号”。
- 单账号“验证”：`/run/getHomeRunInfo`。
  - `ok`：token 有效且有进行中活动
  - `no_activity`：token 有效但没有活动
  - `invalid`：服务端明确返回无效
  - `error`：网络/解析异常
- “验证全部 Token”会逐个验证并刷新状态。
- 定时任务默认执行全部已启用账号。

## 学校与连通性

`YunSchoolCatalog` 内置常用学校：

```text
合肥工业大学  http://210.45.246.53:8080  id=100  appLoginHGD
合肥大学      http://210.45.88.131:9008/m-api id=112
安徽大学、安徽农业大学、安徽建筑大学、安徽师范大学...
```

“连通检测”做两件事：

1. DNS 解析 + TCP 连接 `host:port`
2. 有 token 时再调用 `/run/getHomeRunInfo` 验证接口

合工大 `210.45.246.53:8080` 在当前公网环境不可达；需要校园网或学校 VPN。界面会直接提示。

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
2. 点“选择学校”，确认 host / schoolId / 登录路径。
3. 点“连通检测”。如果合工大提示连接失败，先连接校园网/学校 VPN。
4. “导入 Token”或“学号登录”添加账号。
5. 点“验证”或“验证全部 Token”。
6. 选择快速模式或路线模式；路线模式可在路线库选择。
7. 选择周几、时分，打开“启用定时任务”。
8. 点“保存并应用定时”。
9. 首次使用 Android 12+ 时，点“允许精确闹钟”。

## 限制

- 只内置了合工大翡翠湖 `tasklist_1.json`，其他校区需要替换/新增路线。
- 服务端可能对配速、步频、点位数量做校验。
- 定时依赖系统闹钟与 WorkManager；国产 ROM 需要允许自启动和后台运行。
- 仅用于本人账号和授权环境。
