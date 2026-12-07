# v0.7.0

- Date: 2026-12-08
- versionName: 0.7.0
- versionCode: 9
- APK SHA256: 49b278bfa9995239414578afa60c919b4c8d3b4ad657c00a386ea136d82f7aee

## Changes

- 新增学习通通知监听服务（需系统“通知使用权”）。
- 学习通系统通知自动转成本地待办，备注标记来源；同一条通知去重。
- 设置页新增“学习通通知”卡片：开关、授权状态、跳转授权页。
- 不登录学习通、不读取收件箱接口；只处理系统推送。

## Known issues

- 没有系统推送的学习通消息不会同步；收件箱自动读取仍需要官方授权/API。
- 真实学习通推送未复现，转待办链路由真实通知触发时验证。
- AI 定时提醒/审计日志仍待下一版。

## Rollback

```powershell
git checkout v0.7.0
adb install -r releases\v0.7.0\app-debug.apk
```
