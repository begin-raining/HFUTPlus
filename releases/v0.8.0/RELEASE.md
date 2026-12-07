# v0.8.0

- Date: 2026-12-08
- versionName: 0.8.0
- versionCode: 10
- APK SHA256: 858fbf6093320fe7204b60553497d1aba950d18c7e1025d59bcd52562779e326

## Changes

- 新增“跑步”Tab，内嵌云运动协议。
- SM4-ECB + SM2(C1C3C2/04 前缀) + MD5 sign，默认每次请求随机 SM4 key。
- 支持 token 导入、学号密码登录、连接测试。
- 支持快速模式和内置合工大翡翠湖路线回放（1215 点 / 3.78 km）。
- 每周定时：选择周几和时分，每周可执行多次；AlarmManager + WorkManager。
- 定时结果通知；开机自动恢复下一次定时。
- token/设备标识/学号密码使用 Android Keystore AES-GCM 保存。
- 新增 BouncyCastle 依赖；APK 体积增加约 10 MB。

## Verification

- `:app:assembleDebug` 成功。
- `:app:testDebugUnitTest` 成功；新增 YunCryptoTest / YunTaskAssetTest：
  - SM4 输出与 Python gmssl 已知向量一致。
  - MD5 sign 与协议已知值一致。
  - SM2 输出 Base64 解码后以 `04` 开头。
  - 内置路线可解析，1215 个点、3.78 km。
- `:app:lintDebug` 成功；只有项目原有/依赖更新类 warning，无 lint error。
- 真机 `vivo V2564A` 安装、启动、切 Tab、token 对话框、登录对话框、定时开关均无崩溃。
- 测试定时保存后，`dumpsys alarm` 显示下一次 `2026-12-09 07:30`；关闭后变为 `alarm_cancelled`。

## Known issues

- 未提供真实云运动 token，未对学校服务器完成线上跑步验证；当前 PC 访问 `210.45.246.53:8080` 返回 502，可能依赖校园网/VPN。
- 未授予 `SCHEDULE_EXACT_ALARM` 时系统会使用 1 小时窗口的近似闹钟；需在页面点“允许精确闹钟”。
- 只内置翡翠湖一条路线；其他校区需替换 `assets/yun/tasklist_1.json`。
- 服务端可能校验配速、步频、点位数量；当前按 APK 字段构造。

## Rollback

```powershell
git checkout v0.7.0
adb install -r releases\v0.7.0\app-debug.apk
```
