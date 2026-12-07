# v0.6.1

- Date: 2026-12-08
- versionName: 0.6.1
- versionCode: 8
- APK SHA256: 10998d1763c977a86bb38099cc997ce6fd37a531238a2ff20a24d83b9f68f4c3

## Changes

- 课表左侧节次列显示上课时间，课程块显示开始时间，详情显示完整起止时间。
- 第 7-8 节调整为 15:50-17:30。
- 课表左右滑切换上一周/下一周。
- 日程左右滑切换前一天/后一天。

## Known issues

- 课表手势从课程块上开始滑动时，点击区域可能优先消费手势；从空白处滑动更稳。
- 本次未包含校园跑自动化、学习通收件箱自动读取。

## Rollback

## Rollback

```powershell
git checkout v0.6.1
adb install -r releases\v0.6.1\app-debug.apk
```
