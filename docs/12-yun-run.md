# 云运动模块

## 入口

底部新增“跑步”Tab，代码在：

```text
app/src/main/java/com/hfutplus/companion/feature/yun/
app/src/main/java/com/hfutplus/companion/data/yun/
app/src/main/assets/yun/tasklist_1.json
```

协议基线来自 `com.itzaonehax.yun` 1.3.9 的 `yun/core/crypto.pyc`、`api.pyc`、`login.pyc`，已改写为 Kotlin，不引入 Chaquopy。

## 协议

- Header sign：`md5("platform=android&utc=<utc>&uuid=<uuid>&appsecret=<md5key>")`
- 随机 SM4 key：16 字节，Base64
- `cipherKey`：SM2 C1C3C2，输出带 `04` 未压缩点前缀
- `content`：SM4-ECB + PKCS#7 + Base64
- `/run/splitPointCheating` 的明文先 gzip，再 SM4
- 响应同样用本次请求的 SM4 key 解密

实现文件：

```text
YunCrypto.kt      SM4 / SM2 / MD5 / gzip
YunApi.kt         default_post / login / start / split / finish
YunRunEngine.kt   start -> splitPointCheating -> finish
YunTaskLoader.kt  读取 assets/yun/tasklist_1.json
```

## 两种模式

- **路线模式**：内置 `tasklist_1.json`，1215 个点，按 10 点一组上报，最后不足 10 点用最后一个点补齐。默认 3.78 km，适合翡翠湖示例路线。
- **快速模式**：只调用 `/run/start`，再调用 `/run/finish`，用目标公里和配速生成 `recordMileage`、`duration`、`recodePace`。不发送点位。

定时任务建议用路线模式；如果只想快速完成，选快速模式。

## 每周定时

设置项：

- `scheduleEnabled`
- `weekdays`：ISO 周几，1=周一，7=周日
- `hour` / `minute`
- 每周执行次数 = 选中的周几数量

实现：

```text
YunScheduleScheduler  AlarmManager 计算下一次周几/时分
YunAlarmReceiver      到点后入队 WorkManager，并重新安排下一次
YunRunWorker          执行一次跑步
YunBootReceiver       开机后恢复下一次定时
```

Android 12+ 需要“允许精确闹钟”。没有该权限时会退回 `setAndAllowWhileIdle`，可能延迟。系统电池优化也可能影响后台执行。

## 凭证

`YunCredentialStore` 使用 Android Keystore AES-GCM 保存：

- token
- deviceId
- uuid
- 学号 / 密码

`yun_secure.xml` 已从云备份和设备迁移中排除。UI 不打印 token。

## 使用步骤

1. 打开“跑步”Tab。
2. 选择“导入 Token”或“学号登录”。
3. 点“测试”确认 token 和学校服务器可用。
4. 选择快速模式或路线模式。
5. 选择周几、时分，打开“启用定时任务”。
6. 点“保存并应用定时”。
7. 首次使用 Android 12+ 时，点“允许精确闹钟”。

## 限制

- 只内置了合工大翡翠湖 `tasklist_1.json`，其他校区需要替换/新增路线资产。
- 服务端可能对配速、步频、点位数量做校验；本模块按 APK 字段构造，但未对真实账号做线上验证。
- 定时依赖系统闹钟与 WorkManager；国产 ROM 需要允许自启动和后台运行。
- 仅用于本人账号和授权环境。
