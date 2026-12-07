# v0.9.1

- Date: 2026-12-08
- versionName: 0.9.1
- versionCode: 12
- APK SHA256: 0075e22bb0e94dc4bbab67627526c8d47bbd48c70b2a3baa96efbfa343523eec

## Changes

- 网络错误提示完善：`No route to host`、`EHOSTUNREACH`、`Failed to connect` 统一提示连接校园网或学校 VPN。
- 保持 v0.9.0 的功能：多账号、验证全部 Token、学校目录与连通性、运行日志、历史抓取路线、路线库、每周定时。

## Verification

- `:app:assembleDebug` 成功。
- `:app:testDebugUnitTest` 成功。
- `:app:lintDebug` 成功，无 error。
- 真机 vivo V2564A 安装并启动，版本 `0.9.1 / 12`。

## 登录诊断结论

- 云端 `https://sports.aiyyd.com:8000` 能正常解密并返回业务 JSON，说明 SM2/SM4/sign 协议实现正常。
- 合工大 `http://210.45.246.53:8080` 在当前手机网络无法访问：
  - 手机 ping 100% packet loss；
  - App 连通检测返回 `EHOSTUNREACH (No route to host)`。
- 因此当前登录失败是网络入口问题，需要校园网或学校 VPN，不是加密实现问题。

## Rollback

```powershell
git checkout v0.9.0
adb install -r releases\v0.9.0\app-debug.apk
```
