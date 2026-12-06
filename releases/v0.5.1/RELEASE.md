# v0.5.1

- Date: 2026-12-07
- versionName: 0.5.1
- versionCode: 6
- APK SHA256: 509d9d7a387efa8ec67a3fd8795da6a5a6f652c7775ef06a16cf40ef1924c5c3

## Changes

- 修复 AI 管家把 UTC 当成“今天”的时区问题：现在会把 Asia/Shanghai 的日期/星期发送给模型。
- 修复保存 API Key 后设置页状态不刷新的问题。
- 本地模式/云端模式的上下文标题区分。
- v0.5.0 的内置管家功能不变。

## Known issues

- 当前只保存一个模型 Key；DeepSeek 和小米 MiMo 二选一（Base URL/模型/Key 可改）。
- 写操作仍计划 v0.6.0。

## Rollback

```powershell
git checkout v0.5.1
adb install -r releases\v0.5.1\app-debug.apk
```
