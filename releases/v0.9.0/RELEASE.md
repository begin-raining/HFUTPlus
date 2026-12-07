# v0.9.0

- Date: 2026-12-08
- versionName: 0.9.0
- versionCode: 11
- APK SHA256: 1d56060063d683b18171d3a3fe62a48e391abeee1feb3a570174517af9cd9633

## Changes

- 云运动支持多账号：账号列表、当前账号切换、单账号验证、验证全部 Token。
- 新增学校目录与 DNS/TCP/接口连通性检测。
- 新增高级参数：自定义 host、deviceName、sysEdition、appEdition、登录路径。
- 新增持久化运行日志：最近 300 行，不含 token/密码。
- 新增“抓取最新历史路线”：学期 → 记录 → gzip+SM4 明细 → 本地 tasklist。
- 新增路线库：内置翡翠湖路线 + 本地抓取路线，可选择/删除。
- 登录失败时显示真实原因；OkHttp 增加 35s callTimeout，避免网络不可达时长时间卡住。
- 定时任务改为执行全部已启用账号。
- 合工大 host 增加校园网/VPN 提示。

## Verification

- `:app:assembleDebug` 成功。
- `:app:testDebugUnitTest` 成功：
  - SM4 与 Python gmssl 已知向量一致。
  - MD5 sign 与协议值一致。
  - SM2 输出带 `04` 前缀。
  - 内置路线可解析（1215 点 / 3.78 km）。
- `:app:lintDebug` 成功，无 error。
- 真机 vivo V2564A 安装并启动，账号/学校/日志/路线/定时 UI 无崩溃。
- 使用提供的账号验证登录链路：
  - 云端 `https://sports.aiyyd.com:8000` 返回业务 JSON，说明 SM2/SM4/sign 协议正常。
  - 合工大 `http://210.45.246.53:8080` 在当前手机网络 100% 丢包/`No route to host`，登录无法完成。
  - 结论：登录失败是网络入口问题，不是加密实现问题；需校园网或学校 VPN。

## Known issues

- 合工大服务器当前公网不可达；在校园网/VPN 外无法登录或验证 token。
- 未在校园网内完成真实跑步上报验证。
- 只内置翡翠湖一条路线；其他校区需新增路线。
- 服务端可能校验配速、步频、点位数量。

## Rollback

```powershell
git checkout v0.8.0
adb install -r releases\v0.8.0\app-debug.apk
```
