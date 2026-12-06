# v0.2.0

- Date: 2026-12-07
- versionName: 0.2.0
- versionCode: 2
- APK SHA256: `3720d1e532000f76bf20bc3c389db3e232adeff5096a5208784a3a05ccfccfbd`

## Changes

- 新增低余额系统通知：余额低于阈值时提醒，每天最多一次。
- 新增通知权限引导；未授权时不会弹系统通知。
- 设置页可单独开关“低余额提醒”。
- 发布流程规范化：Git tag + `releases/vX.Y.Z/` + SHA256 + 回退说明。
- 修正浅色模式下状态栏图标对比度。
- 课表/日程/待办/校园卡余额自动同步延续 v0.1.0。

## Known issues

- 账单明细、水电用量、充值深链仍未接入。
- 通知去重按自然日；同一天余额反复低于阈值只提醒一次。
- Debug APK，未上架应用商店。

## Rollback

```powershell
git checkout v0.2.0
adb install -r releases\v0.2.0\app-debug.apk
```
