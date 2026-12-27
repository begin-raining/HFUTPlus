# v0.11.1

- Date: 2026-12-28
- versionName: 0.11.1
- versionCode: 15
- APK SHA256: bf32eefea2d4e45474d80829188ac316cc0a40689f369442d08ccfdff7b75c62

## Changes

- 修复倒数日在没有过期事件时仍显示“已过去”分组标题。
- v0.11.0 真机验收覆盖：校园卡登录与余额、电费/浴室/洗衣机读取、三个充值页界面与空密码校验、浅色/深色主题。未发起真实支付。

## Rollback

```powershell
git checkout v0.11.1
adb install -r releases\v0.11.1\app-debug.apk
```
