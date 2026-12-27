# v0.11.0

- Date: 2026-12-28
- versionName: 0.11.0
- versionCode: 14
- APK SHA256: de10588a536c49a6fabf6d10f279f2c861229dd2ab76b841a1da7f3e6d501adf

## Changes

- iOS 风格主题配色，保留 HFUTPlus 原有布局。
- 新增“倒数日”：预设、手填日期、颜色、置顶、最近事件。
- 考试来源说明：HFUTBox 的考试是 WebVPN + EAMS5 自动读取，不是手填；本版先做手动倒数日。

## Known issues

- 考试自动同步（WebVPN/EAMS5）尚未接入。
- 倒数日目前无提醒通知。
- 构建时 ADB 设备断开，v0.10.0/v0.11.0 未完成真机 UI 点验。

## Rollback

```powershell
git checkout v0.11.0
adb install -r releases\v0.11.0\app-debug.apk
```
